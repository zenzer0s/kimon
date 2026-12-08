@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.zenzeros.kimon.ui.settings.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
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
    val cookieShape = MaterialShapes.Cookie7Sided.toShape()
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

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        topBar = {
            KimonSettingsTopAppBar(
                title = "About",
                subtitle = "Version, updates & links",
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
                                .clip(cookieShape)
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
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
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
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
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
                    iconRes = R.drawable.ic_badge_check,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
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
                SettingsNavListItem(
                    title = stringResource(R.string.update_check_title),
                    subtitle = if (isCheckingUpdate) {
                        stringResource(R.string.update_checking)
                    } else {
                        "Latest stable release from GitHub"
                    },
                    iconRes = R.drawable.deployed_app_update,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    index = 0,
                    count = 4,
                    trailingContent = if (isCheckingUpdate) {
                        {
                            LoadingIndicator(modifier = Modifier.size(26.dp))
                        }
                    } else {
                        null
                    },
                    onClick = {
                        if (!isCheckingUpdate) {
                            isCheckingUpdate = true
                            scope.launch {
                                val result = UpdateChecker.checkForUpdate(context, force = true)
                                isCheckingUpdate = false
                                when (result) {
                                    is UpdateChecker.Result.UpdateAvailable ->
                                        openUrl(context, result.url)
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
                    iconRes = R.drawable.ic_download,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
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
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    index = 2,
                    count = 4,
                    onClick = null
                )
            }

            item {
                SettingsNavListItem(
                    title = "License",
                    subtitle = "PolyForm Noncommercial 1.0.0",
                    iconRes = R.drawable.ic_trophy,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    index = 3,
                    count = 4,
                    isExternal = true,
                    onClick = { openUrl(context, "$GITHUB_REPO_URL/blob/master/LICENSE.md") }
                )
            }

            item { Spacer(Modifier.height(32.dp)) }
        }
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
