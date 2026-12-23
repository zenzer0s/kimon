package com.zenzeros.kimon.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest

/**
 * In-app APK downloader, SHA-256 verifier, and system installer launcher for GitHub Releases.
 *
 * Downloads directly into `cacheDir/updates/` (no external storage permissions required)
 * and serves the verified APK via [FileProvider].
 */
object UpdateDownloader {

    private const val TAG = "UpdateDownloader"
    private const val UPDATES_DIR = "updates"
    private const val BUFFER_SIZE = 16 * 1024

    sealed interface DownloadState {
        data object Idle : DownloadState
        data class Downloading(
            val bytesDownloaded: Long,
            val totalBytes: Long
        ) : DownloadState {
            val progress: Float
                get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
        }
        data object Verifying : DownloadState
        data class ReadyToInstall(val apkFile: File, val version: String) : DownloadState
        data class Error(val message: String) : DownloadState
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val state: StateFlow<DownloadState> = _state.asStateFlow()

    @Volatile
    private var activeJob: Job? = null

    fun reset() {
        cancel()
        _state.value = DownloadState.Idle
    }

    fun cancel() {
        activeJob?.cancel()
        activeJob = null
        if (_state.value is DownloadState.Downloading || _state.value is DownloadState.Verifying) {
            _state.value = DownloadState.Idle
        }
    }

    fun startDownload(
        context: Context,
        update: UpdateChecker.Result.UpdateAvailable
    ) {
        val apkUrl = update.apkDownloadUrl
        if (apkUrl.isNullOrBlank()) {
            _state.value = DownloadState.Error("No APK asset found in this release.")
            return
        }

        activeJob?.cancel()
        val appContext = context.applicationContext
        activeJob = scope.launch {
            val updatesDir = File(appContext.cacheDir, UPDATES_DIR).apply { mkdirs() }
            val safeVersion = update.version.replace(Regex("[^0-9A-Za-z._-]"), "")
            val finalFile = File(updatesDir, "kimon-v$safeVersion.apk")
            val partFile = File(updatesDir, "kimon-v$safeVersion.apk.part")

            // Clean up older cached APKs / partials
            updatesDir.listFiles()?.forEach { f ->
                if (f.name != finalFile.name) {
                    f.delete()
                }
            }

            // If this exact version is already downloaded and passes checksum (if available), reuse it
            if (finalFile.exists() && finalFile.length() > 1_000_000L) {
                _state.value = DownloadState.Verifying
                val ok = verifyChecksumIfAvailable(finalFile, update.apkFileName, update.sha256Url)
                if (ok) {
                    _state.value = DownloadState.ReadyToInstall(finalFile, update.version)
                    return@launch
                } else {
                    finalFile.delete()
                }
            }

            _state.value = DownloadState.Downloading(0L, update.apkSizeBytes)

            var conn: HttpURLConnection? = null
            try {
                conn = openFollowingRedirects(apkUrl)
                if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                    _state.value = DownloadState.Error("Download failed (HTTP ${conn.responseCode})")
                    return@launch
                }

                val contentLength = conn.contentLengthLong.takeIf { it > 0L } ?: update.apkSizeBytes
                var downloaded = 0L
                var lastEmitMs = 0L

                conn.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        while (isActive) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 100L || (contentLength > 0L && downloaded >= contentLength)) {
                                _state.value = DownloadState.Downloading(downloaded, contentLength)
                                lastEmitMs = now
                            }
                        }
                        output.flush()
                    }
                }

                if (!isActive) {
                    partFile.delete()
                    _state.value = DownloadState.Idle
                    return@launch
                }

                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }

                _state.value = DownloadState.Verifying
                val checksumOk = verifyChecksumIfAvailable(finalFile, update.apkFileName, update.sha256Url)
                if (!checksumOk) {
                    finalFile.delete()
                    _state.value = DownloadState.Error("Checksum verification failed. Please retry.")
                    return@launch
                }

                _state.value = DownloadState.ReadyToInstall(finalFile, update.version)
            } catch (ce: CancellationException) {
                partFile.delete()
                _state.value = DownloadState.Idle
                throw ce
            } catch (e: Exception) {
                Log.e(TAG, "APK download failed", e)
                partFile.delete()
                _state.value = DownloadState.Error(e.localizedMessage ?: "Download failed")
            } finally {
                conn?.disconnect()
            }
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    fun openInstallPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun launchInstaller(context: Context, apkFile: File): Boolean {
        return try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch APK installer", e)
            false
        }
    }

    private fun openFollowingRedirects(url: String, maxRedirects: Int = 5): HttpURLConnection {
        var currentUrl = url
        repeat(maxRedirects) {
            val conn = (URI(currentUrl).toURL().openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "Kimon-Android")
                setRequestProperty("Accept", "application/octet-stream")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) {
                    throw IllegalStateException("Redirect without Location header")
                }
                currentUrl = URI(currentUrl).resolve(loc).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects while downloading APK")
    }

    private suspend fun verifyChecksumIfAvailable(
        apkFile: File,
        apkFileName: String?,
        sha256Url: String?
    ): Boolean = withContext(Dispatchers.IO) {
        if (sha256Url.isNullOrBlank()) return@withContext true
        val expectedHash = fetchExpectedSha256(sha256Url, apkFileName) ?: return@withContext true
        val actualHash = computeSha256(apkFile)
        val match = actualHash.equals(expectedHash, ignoreCase = true)
        if (!match) {
            Log.e(TAG, "SHA-256 mismatch: expected=$expectedHash actual=$actualHash")
        }
        match
    }

    private fun fetchExpectedSha256(sha256Url: String, apkFileName: String?): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = openFollowingRedirects(sha256Url)
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val targetName = apkFileName ?: "app-release.apk"
            val matchedLine = lines.firstOrNull { it.endsWith(targetName, ignoreCase = true) }
                ?: lines.firstOrNull { it.contains(".apk", ignoreCase = true) }
                ?: return null
            matchedLine.split(Regex("\\s+")).firstOrNull()?.takeIf { it.length == 64 }
        } catch (e: Exception) {
            Log.w(TAG, "Could not fetch SHA256SUMS.txt, skipping checksum check", e)
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = fis.read(buf)
                if (read == -1) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
