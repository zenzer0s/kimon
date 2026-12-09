package com.zenzeros.kimon.service.sleep

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.SleepSegmentRequest
import com.zenzeros.kimon.data.repository.UserSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

class SleepMonitorManager(
    private val context: Context,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {

    companion object {
        private const val TAG = "SleepMonitorManager"
        private const val SLEEP_REQUEST_CODE = 4040
        private const val REVERIFY_INTERVAL_MS = 6L * 60L * 60L * 1000L
        private const val DEDUPE_COOLDOWN_MS = 2L * 60L * 1000L
    }

    private val registrationMutex = Mutex()

    @Volatile
    private var lastRegisteredWindowKey: String? = null

    @Volatile
    private var lastRegisteredAtMs: Long = 0L

    fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACTIVITY_RECOGNITION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun getSleepPendingIntent(): PendingIntent {
        val intent = Intent(context, SleepReceiver::class.java)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getBroadcast(context, SLEEP_REQUEST_CODE, intent, flags)
    }

    private fun buildSleepSegmentRequest(): SleepSegmentRequest {
        // Request both morning SleepSegmentEvents and periodic SleepClassifyEvents so Kimon
        // can score real sleep quality and reconstruct nights if GMS restarts mid-sleep.
        return SleepSegmentRequest.getDefaultSleepSegmentRequest()
    }

    /**
     * Ensures Google Sleep API registration is active if enabled in settings and permitted.
     * Serialized and throttled so concurrent calls from Application.onCreate, BootReceiver,
     * and MainActivity.onStart never race or duplicate PendingIntents, while still recovering
     * cleanly after GMS restarts.
     */
    suspend fun ensureRegisteredIfEnabled(
        userSettingsRepository: UserSettingsRepository,
        force: Boolean = false
    ) {
        if (!userSettingsRepository.sleepMonitoringEnabled.first() || !hasPermission()) return
        val bedHour = userSettingsRepository.targetBedtimeHour.first()
        val bedMin = userSettingsRepository.targetBedtimeMinute.first()
        val wakeHour = userSettingsRepository.targetWakeHour.first()
        val wakeMin = userSettingsRepository.targetWakeMinute.first()
        val windowKey = "$bedHour:$bedMin-$wakeHour:$wakeMin"
        val elapsed = System.currentTimeMillis() - lastRegisteredAtMs

        if (!force && lastRegisteredWindowKey == windowKey && elapsed < REVERIFY_INTERVAL_MS) {
            return
        }
        registerSuspend(bedHour, bedMin, wakeHour, wakeMin, force = force)
    }

    fun startSleepMonitoring(
        bedtimeHour: Int = 23,
        bedtimeMinute: Int = 0,
        wakeHour: Int = 7,
        wakeMinute: Int = 0,
        force: Boolean = false,
        onSuccess: () -> Unit = {},
        onFailure: (Exception) -> Unit = {}
    ) {
        scope.launch {
            val result = registerSuspend(bedtimeHour, bedtimeMinute, wakeHour, wakeMinute, force)
            withContext(Dispatchers.Main) {
                result.fold(
                    onSuccess = { onSuccess() },
                    onFailure = { err -> onFailure(err as? Exception ?: Exception(err)) }
                )
            }
        }
    }

    // requestSleepSegmentUpdates is guarded by the hasPermission() check below.
    @android.annotation.SuppressLint("MissingPermission")
    private suspend fun registerSuspend(
        bedtimeHour: Int,
        bedtimeMinute: Int,
        wakeHour: Int,
        wakeMinute: Int,
        force: Boolean
    ): Result<Unit> = registrationMutex.withLock {
        if (!hasPermission()) {
            val err = SecurityException("Missing ACTIVITY_RECOGNITION permission")
            Log.e(TAG, "[SleepMonitorManager] Cannot start Google Sleep API: $err")
            return Result.failure(err)
        }

        val windowKey = "$bedtimeHour:$bedtimeMinute-$wakeHour:$wakeMinute"
        val now = System.currentTimeMillis()
        if (!force && lastRegisteredWindowKey == windowKey && (now - lastRegisteredAtMs) < DEDUPE_COOLDOWN_MS) {
            Log.d(TAG, "[SleepMonitorManager] Skipping duplicate Sleep API registration ($windowKey)")
            return Result.success(Unit)
        }

        return try {
            Log.i(
                TAG,
                "[SleepMonitorManager] Registering Google Sleep API (SEGMENT_AND_CLASSIFY, window=$windowKey)..."
            )
            val request = buildSleepSegmentRequest()
            val pendingIntent = getSleepPendingIntent()
            val client = ActivityRecognition.getClient(context)

            val taskResult = suspendCancellableCoroutine<Result<Unit>> { cont ->
                client.requestSleepSegmentUpdates(pendingIntent, request)
                    .addOnSuccessListener {
                        if (cont.isActive) cont.resume(Result.success(Unit))
                    }
                    .addOnFailureListener { e ->
                        if (cont.isActive) cont.resume(Result.failure(e))
                    }
            }

            taskResult.onSuccess {
                lastRegisteredWindowKey = windowKey
                lastRegisteredAtMs = System.currentTimeMillis()
                Log.i(TAG, "[SleepMonitorManager] Google Sleep API successfully registered ($windowKey)!")
            }.onFailure { e ->
                Log.e(TAG, "[SleepMonitorManager] Failed to register Google Sleep API", e)
            }
            taskResult
        } catch (e: Exception) {
            Log.e(TAG, "[SleepMonitorManager] Error starting sleep monitoring", e)
            Result.failure(e)
        }
    }

    fun stopSleepMonitoring(onSuccess: () -> Unit = {}, onFailure: (Exception) -> Unit = {}) {
        scope.launch {
            val result = registrationMutex.withLock {
                try {
                    Log.i(TAG, "[SleepMonitorManager] Removing Google Play Services Sleep API updates...")
                    val pendingIntent = getSleepPendingIntent()
                    val client = ActivityRecognition.getClient(context)
                    val taskResult = suspendCancellableCoroutine<Result<Unit>> { cont ->
                        client.removeSleepSegmentUpdates(pendingIntent)
                            .addOnSuccessListener {
                                if (cont.isActive) cont.resume(Result.success(Unit))
                            }
                            .addOnFailureListener { e ->
                                if (cont.isActive) cont.resume(Result.failure(e))
                            }
                    }
                    lastRegisteredWindowKey = null
                    lastRegisteredAtMs = 0L
                    taskResult
                } catch (e: Exception) {
                    Log.e(TAG, "[SleepMonitorManager] Error stopping sleep monitoring", e)
                    Result.failure(e)
                }
            }
            withContext(Dispatchers.Main) {
                result.fold(
                    onSuccess = {
                        Log.i(TAG, "[SleepMonitorManager] Google Sleep API updates removed.")
                        onSuccess()
                    },
                    onFailure = { err -> onFailure(err as? Exception ?: Exception(err)) }
                )
            }
        }
    }
}
