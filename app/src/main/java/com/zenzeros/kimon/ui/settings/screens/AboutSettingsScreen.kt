@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.settings.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.zenzeros.kimon.R
import com.zenzeros.kimon.ui.components.bouncyScroll
import com.zenzeros.kimon.ui.settings.components.KimonSettingsTopAppBar
import com.zenzeros.kimon.ui.settings.components.SettingsNavListItem
import com.zenzeros.kimon.ui.settings.components.SettingsSectionHeader
import com.zenzeros.kimon.ui.theme.KimonShapeDefaults.heroCardShape
import com.zenzeros.kimon.ui.theme.LocalAppFonts
import com.zenzeros.kimon.update.UpdateChecker
import com.zenzeros.kimon.update.UpdateDownloader
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val GITHUB_PROFILE_URL = "https://github.com/zenzer0s"
private const val GITHUB_REPO_URL = "https://github.com/zenzer0s/kimon"
private const val GITHUB_ISSUES_URL = "https://github.com/zenzer0s/kimon/issues"
private const val GITHUB_AVATAR_URL = "https://avatars.githubusercontent.com/u/151006009?v=4"
private const val TELEGRAM_SUPPORT_URL = "https://t.me/zenzer0s_support"
private const val BUYMEACOFFEE_URL = "https://buymeacoffee.com/zenzer0s"
private const val UPI_ID = "zenzero@slc"

@Composable
fun AboutSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val squircleShape = MaterialShapes.Cookie12Sided.toShape()

    val packageInfo = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0)
        } catch (_: Exception) {
            null
        }
    }
    val versionName = packageInfo?.versionName ?: "?"
    val versionCode = packageInfo?.longVersionCode ?: 0L
    val installedDate = remember(packageInfo) {
        packageInfo?.firstInstallTime?.let {
            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.getDefault()))
        } ?: "Installed"
    }

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<UpdateChecker.Result.UpdateAvailable?>(null) }
    var showUpdateSheet by remember { mutableStateOf(false) }
    var canInstallPackages by remember { mutableStateOf(UpdateDownloader.canRequestPackageInstalls(context)) }
    val downloadState by UpdateDownloader.state.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canInstallPackages = UpdateDownloader.canRequestPackageInstalls(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        topBar = {
            KimonSettingsTopAppBar(
                title = "About",
                onBack = onBack,
                scrollBehavior = scrollBehavior
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            contentPadding = innerPadding,
            modifier = Modifier
                .fillMaxSize()
                .bouncyScroll()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .padding(horizontal = 16.dp)
        ) {
            // --- 1. Expressive Brand Hero Card ---
            item {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = heroCardShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(R.mipmap.ic_launcher)
                                .build(),
                            contentDescription = "Kimon app icon",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(84.dp)
                                .clip(squircleShape)
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "KIMON",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = LocalAppFonts.current.topBarTitle,
                                fontWeight = FontWeight.Bold,
                                fontSize = 36.sp,
                                letterSpacing = 2.sp
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_sparkles),
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "v$versionName · Material 3 Expressive",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.5.sp
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Support Pills (UPI & Buy a Coffee)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    openUpiPayment(context, UPI_ID, "zenzeros")
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier.height(38.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.currency_rupee_upi),
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = "UPI",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    openUrl(context, BUYMEACOFFEE_URL)
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.height(38.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_buymeacoffee),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = "Coffee",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // --- 2. Developer Section ---
            item {
                SettingsSectionHeader(title = "Developer")
            }

            item {
                SettingsNavListItem(
                    title = "zenzeros",
                    subtitle = "Lead Developer",
                    subtitleColor = MaterialTheme.colorScheme.primary,
                    customLeadingContent = {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(GITHUB_AVATAR_URL)
                                .crossfade(true)
                                .build(),
                            placeholder = painterResource(R.drawable.ic_profile),
                            error = painterResource(R.drawable.ic_profile),
                            contentDescription = "zenzer0s avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                        )
                    },
                    index = 0,
                    count = 1,
                    isExternal = true,
                    onClick = { openUrl(context, GITHUB_PROFILE_URL) }
                )
            }

            // --- 3. Community Section ---
            item {
                SettingsSectionHeader(title = "Community")
            }

            item {
                SettingsNavListItem(
                    title = "Support Group",
                    subtitle = "t.me/zenzer0s_support",
                    iconRes = R.drawable.ic_telegram,
                    index = 0,
                    count = 3,
                    isExternal = true,
                    onClick = { openUrl(context, TELEGRAM_SUPPORT_URL) }
                )
            }

            item {
                SettingsNavListItem(
                    title = "GitHub Repository",
                    subtitle = "github.com/zenzer0s/kimon",
                    iconRes = R.drawable.ic_github,
                    index = 1,
                    count = 3,
                    isExternal = true,
                    onClick = { openUrl(context, GITHUB_REPO_URL) }
                )
            }

            item {
                SettingsNavListItem(
                    title = "Contribute & Feedback",
                    subtitle = "github.com/zenzer0s/kimon/issues",
                    iconRes = R.drawable.ic_feedback,
                    index = 2,
                    count = 3,
                    isExternal = true,
                    onClick = { openUrl(context, GITHUB_ISSUES_URL) }
                )
            }

            // --- 4. App Info Section ---
            item {
                SettingsSectionHeader(title = "App info")
            }

            item {
                val updateSubtitle = when (val st = downloadState) {
                    is UpdateDownloader.DownloadState.Downloading ->
                        if (st.totalBytes > 0L) {
                            "Downloading update · ${(st.progress * 100).toInt()}%"
                        } else {
                            "Downloading update…"
                        }
                    is UpdateDownloader.DownloadState.Verifying ->
                        "Verifying SHA-256 checksum…"
                    is UpdateDownloader.DownloadState.ReadyToInstall ->
                        "v${st.version} ready to install · Tap to install"
                    is UpdateDownloader.DownloadState.Error ->
                        "Update download failed · Tap to retry"
                    UpdateDownloader.DownloadState.Idle -> when {
                        isCheckingUpdate -> stringResource(R.string.update_checking)
                        availableUpdate != null -> "Update available: v${availableUpdate!!.version}"
                        else -> "Latest stable release from GitHub"
                    }
                }
                val isBusy = isCheckingUpdate ||
                    downloadState is UpdateDownloader.DownloadState.Downloading ||
                    downloadState is UpdateDownloader.DownloadState.Verifying

                SettingsNavListItem(
                    title = stringResource(R.string.update_check_title),
                    subtitle = updateSubtitle,
                    iconRes = R.drawable.deployed_app_update,
                    index = 0,
                    count = 4,
                    trailingContent = if (isBusy) {
                        {
                            LoadingIndicator(modifier = Modifier.size(26.dp))
                        }
                    } else {
                        null
                    },
                    onClick = {
                        if (availableUpdate != null || downloadState !is UpdateDownloader.DownloadState.Idle) {
                            showUpdateSheet = true
                            return@SettingsNavListItem
                        }
                        if (!isCheckingUpdate) {
                            isCheckingUpdate = true
                            scope.launch {
                                val result = UpdateChecker.checkForUpdate(context, force = true)
                                isCheckingUpdate = false
                                when (result) {
                                    is UpdateChecker.Result.UpdateAvailable -> {
                                        availableUpdate = result
                                        showUpdateSheet = true
                                    }
                                    is UpdateChecker.Result.UpToDate ->
                                        Toast.makeText(
                                            context,
                                            resources.getString(R.string.update_up_to_date, result.version),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    UpdateChecker.Result.Failed ->
                                        Toast.makeText(
                                            context,
                                            resources.getString(R.string.update_check_failed),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                }
                            }
                        }
                    }
                )
            }

            item {
                SettingsNavListItem(
                    title = "Installed Date",
                    subtitle = installedDate,
                    iconRes = R.drawable.ic_calendar,
                    index = 1,
                    count = 4,
                    onClick = null
                )
            }

            item {
                SettingsNavListItem(
                    title = "Version",
                    subtitle = "$versionName ($versionCode)",
                    iconRes = R.drawable.ic_hash,
                    index = 2,
                    count = 4,
                    onClick = null
                )
            }

            item {
                SettingsNavListItem(
                    title = "License",
                    subtitle = "PolyForm Noncommercial 1.0.0",
                    iconRes = R.drawable.ic_license,
                    index = 3,
                    count = 4,
                    isExternal = true,
                    onClick = { openUrl(context, "$GITHUB_REPO_URL/blob/master/LICENSE.md") }
                )
            }

            item { Spacer(Modifier.height(32.dp)) }
        }
    }

    if (showUpdateSheet) {
        val currentUpdate = availableUpdate
        val readyState = downloadState as? UpdateDownloader.DownloadState.ReadyToInstall
        if (currentUpdate != null || readyState != null) {
            InAppUpdateSheet(
                update = currentUpdate,
                downloadState = downloadState,
                canInstallPackages = canInstallPackages,
                onStartDownload = {
                    if (currentUpdate != null) {
                        UpdateDownloader.startDownload(context, currentUpdate)
                    }
                },
                onCancelDownload = { UpdateDownloader.cancel() },
                onRequestInstallPermission = {
                    UpdateDownloader.openInstallPermissionSettings(context)
                },
                onLaunchInstaller = { apkFile ->
                    if (!UpdateDownloader.launchInstaller(context, apkFile)) {
                        Toast.makeText(
                            context,
                            "Could not open Android package installer",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                onOpenGitHub = {
                    val url = currentUpdate?.url ?: "$GITHUB_REPO_URL/releases/latest"
                    openUrl(context, url)
                },
                onDismiss = { showUpdateSheet = false }
            )
        }
    }
}

@Composable
private fun InAppUpdateSheet(
    update: UpdateChecker.Result.UpdateAvailable?,
    downloadState: UpdateDownloader.DownloadState,
    canInstallPackages: Boolean,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onRequestInstallPermission: () -> Unit,
    onLaunchInstaller: (java.io.File) -> Unit,
    onOpenGitHub: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var autoLaunchedForVersion by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(downloadState, canInstallPackages) {
        val ready = downloadState as? UpdateDownloader.DownloadState.ReadyToInstall
        if (ready != null && canInstallPackages && autoLaunchedForVersion != ready.version) {
            autoLaunchedForVersion = ready.version
            onLaunchInstaller(ready.apkFile)
        }
    }

    val versionLabel = update?.version
        ?: (downloadState as? UpdateDownloader.DownloadState.ReadyToInstall)?.version
        ?: "Latest"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.deployed_app_update),
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Update available",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val sizeText = update?.apkSizeBytes?.takeIf { it > 0L }?.let { " · ${formatBytes(it)}" } ?: ""
                    Text(
                        text = "Kimon v$versionLabel$sizeText",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Release notes
            val notes = update?.releaseNotes?.trim()
            if (!notes.isNullOrEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "What's new",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = notes,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // State-specific progress & actions
            when (downloadState) {
                UpdateDownloader.DownloadState.Idle -> {
                    val hasApk = !update?.apkDownloadUrl.isNullOrBlank()
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = if (hasApk) onStartDownload else onOpenGitHub,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text(
                                text = if (hasApk) "Download & Install" else "Download on GitHub",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        if (hasApk) {
                            TextButton(
                                onClick = onOpenGitHub,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("View release on GitHub")
                            }
                        }
                    }
                }

                is UpdateDownloader.DownloadState.Downloading -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (downloadState.totalBytes > 0L) {
                            LinearProgressIndicator(
                                progress = { downloadState.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (downloadState.totalBytes > 0L) {
                                    "${(downloadState.progress * 100).toInt()}%"
                                } else {
                                    "Downloading…"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (downloadState.totalBytes > 0L) {
                                    "${formatBytes(downloadState.bytesDownloaded)} / ${formatBytes(downloadState.totalBytes)}"
                                } else {
                                    formatBytes(downloadState.bytesDownloaded)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedButton(
                            onClick = onCancelDownload,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Text("Cancel download")
                        }
                    }
                }

                UpdateDownloader.DownloadState.Verifying -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                        )
                        Text(
                            text = "Verifying SHA-256 checksum…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                is UpdateDownloader.DownloadState.ReadyToInstall -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!canInstallPackages) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "APK verified. Allow Kimon to install app updates in Android settings, then return here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                            Button(
                                onClick = onRequestInstallPermission,
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    text = "Allow installs from Kimon",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        } else {
                            Button(
                                onClick = { onLaunchInstaller(downloadState.apkFile) },
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    text = "Install v${downloadState.version}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }

                is UpdateDownloader.DownloadState.Error -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = downloadState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = onOpenGitHub,
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                            ) {
                                Text("GitHub")
                            }
                            Button(
                                onClick = onStartDownload,
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}

private fun openUrl(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "Could not open link: $url", Toast.LENGTH_SHORT).show()
    }
}

private fun openUpiPayment(context: Context, upiId: String, name: String) {
    try {
        val upiUri = Uri.parse("upi://pay?pa=$upiId&pn=$name&cu=INR")
        val upiIntent = Intent(Intent.ACTION_VIEW, upiUri)
        val chooser = Intent.createChooser(upiIntent, "Select UPI App to Pay")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    } catch (_: Exception) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = ClipData.newPlainText("UPI ID", upiId)
        clipboard?.setPrimaryClip(clip)
        Toast.makeText(context, "Copied UPI ID: $upiId", Toast.LENGTH_LONG).show()
    }
}
