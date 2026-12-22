package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ConnectedAccount
import com.example.data.model.ConnectionState
import com.example.data.model.CreatorPreferences
import com.example.data.model.MusicMood
import com.example.data.model.ProjectStatus
import com.example.data.model.PublishPlatform
import com.example.data.model.PublishStatus
import com.example.data.model.ScheduledPost
import com.example.data.model.VideoProject
import com.example.ui.components.CyanGlowActionButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassOutlineButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.InstagramMagenta
import com.example.ui.theme.NeuralIndigo
import com.example.ui.theme.PlasmaSky
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.YouTubeRed
import com.example.viewmodel.StreamUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ContentCalendarScreen(
    schedulesState: StreamUiState<List<ScheduledPost>>,
    onOpenYouTubeManager: () -> Unit,
    onOpenInstagramManager: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Content Calendar",
                subtitle = "Creator-approved schedules, releases, and Share Sheet exports"
            )
        }

        when (schedulesState) {
            is StreamUiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = ElectricCyan)
                    }
                }
            }
            is StreamUiState.Error -> {
                item {
                    GlassCard(borderColor = StatusCrimson.copy(alpha = 0.6f)) {
                        Text(schedulesState.message, color = StatusCrimson)
                    }
                }
            }
            is StreamUiState.Success -> {
                val list = schedulesState.data
                if (list.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No Scheduled Releases Yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "Approve a YouTube upload or Instagram Reel to log and track its release state here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    GlassOutlineButton(
                                        text = "YouTube",
                                        icon = Icons.Default.PlayCircle,
                                        accentColor = YouTubeRed,
                                        onClick = onOpenYouTubeManager,
                                        modifier = Modifier.weight(1f)
                                    )
                                    GlassOutlineButton(
                                        text = "Instagram",
                                        icon = Icons.Default.CameraAlt,
                                        accentColor = InstagramMagenta,
                                        onClick = onOpenInstagramManager,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(list, key = { it.id }) { post ->
                        val platformAccent = if (post.platform == PublishPlatform.YOUTUBE.name) YouTubeRed else InstagramMagenta
                        val statusAccent = when (PublishStatus.fromRaw(post.publishStatus)) {
                            PublishStatus.PUBLISHED -> StatusEmerald
                            PublishStatus.FAILED -> StatusCrimson
                            PublishStatus.EXPORTED_FALLBACK -> PlasmaSky
                            PublishStatus.APPROVED -> ElectricCyan
                            else -> StatusAmber
                        }
                        GlassCard(
                            borderColor = statusAccent.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calendar_post_${post.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(label = post.platform, accentColor = platformAccent)
                                StatusPill(label = post.publishStatus, accentColor = statusAccent)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = post.projectTitle.ifBlank { "Creator Release" },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${dateFormat.format(Date(post.scheduledForEpochMs))} • ${post.privacyStatus}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (post.statusDetail.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = post.statusDetail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElectricCyan
                                )
                            }
                            if (post.remoteUrl.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = post.remoteUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusEmerald
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnalyticsScreen(
    projectsState: StreamUiState<List<VideoProject>>,
    schedulesState: StreamUiState<List<ScheduledPost>>,
    accountsState: StreamUiState<List<ConnectedAccount>>,
    onConnectYouTube: () -> Unit,
    onConnectInstagram: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val projects = (projectsState as? StreamUiState.Success)?.data.orEmpty()
    val schedules = (schedulesState as? StreamUiState.Success)?.data.orEmpty()
    val accounts = (accountsState as? StreamUiState.Success)?.data.orEmpty()

    val ytAccount = accounts.firstOrNull { it.platform == PublishPlatform.YOUTUBE.name }
    val igAccount = accounts.firstOrNull { it.platform == PublishPlatform.INSTAGRAM.name }

    val exported16x9 = projects.count { it.export16x9Path.isNotBlank() }
    val exported9x16 = projects.count { it.export9x16Path.isNotBlank() }
    val exported1x1 = projects.count { it.export1x1Path.isNotBlank() }
    val publishedCount = schedules.count { it.publishStatus == PublishStatus.PUBLISHED.name }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("analytics_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ElectricCyan)
                }
                SectionHeader(
                    title = "Analytics",
                    subtitle = "Verified studio output & live OAuth channel metrics"
                )
            }
        }

        // Studio Output Summary (Real Firestore Telemetry)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Analytics, contentDescription = null, tint = ElectricCyan)
                    Text(
                        text = "Studio Export Output",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCell("Projects", projects.size.toString(), ElectricCyan, Modifier.weight(1f))
                    StatCell("Published", publishedCount.toString(), StatusEmerald, Modifier.weight(1f))
                    StatCell(
                        "Ready",
                        projects.count { it.status == ProjectStatus.READY_TO_PUBLISH.name || it.status == ProjectStatus.EDITED.name }.toString(),
                        NeuralIndigo,
                        Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCell("16:9 YT", exported16x9.toString(), YouTubeRed, Modifier.weight(1f))
                    StatCell("9:16 Reels", exported9x16.toString(), InstagramMagenta, Modifier.weight(1f))
                    StatCell("1:1 Square", exported1x1.toString(), PlasmaSky, Modifier.weight(1f))
                }
            }
        }

        // Live Connected Channel Metrics (Never Simulated)
        item {
            GlassCard(
                borderColor = YouTubeRed.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("YouTube Channel Metrics", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                    StatusPill(
                        label = ytAccount?.connectionState ?: ConnectionState.OAUTH_UNCONFIGURED.name,
                        accentColor = if (ytAccount?.connectionState == ConnectionState.CONNECTED.name) StatusEmerald else StatusAmber
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (ytAccount?.connectionState == ConnectionState.CONNECTED.name) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatCell("Subscribers", ytAccount.subscribersOrFollowers.toString(), YouTubeRed, Modifier.weight(1f))
                        StatCell("Total Views", ytAccount.totalViews.toString(), ElectricCyan, Modifier.weight(1f))
                    }
                } else {
                    Text(
                        text = "Connect YouTube OAuth to fetch real subscriber and view totals from YouTube Data API v3.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    GlassOutlineButton(
                        text = "Connect YouTube Channel",
                        icon = Icons.Default.PlayCircle,
                        accentColor = YouTubeRed,
                        onClick = onConnectYouTube,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            GlassCard(
                borderColor = InstagramMagenta.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Instagram Insights", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                    StatusPill(
                        label = igAccount?.connectionState ?: ConnectionState.OAUTH_UNCONFIGURED.name,
                        accentColor = if (igAccount?.connectionState == ConnectionState.CONNECTED.name) StatusEmerald else StatusAmber
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (igAccount?.connectionState == ConnectionState.CONNECTED.name) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatCell("Followers", igAccount.subscribersOrFollowers.toString(), InstagramMagenta, Modifier.weight(1f))
                        StatCell("Media Count", igAccount.totalViews.toString(), ElectricCyan, Modifier.weight(1f))
                    }
                } else {
                    Text(
                        text = igAccount?.capabilityNote?.ifBlank {
                            "Connect a Professional (Business/Creator) Instagram account via Meta OAuth to read live follower and media counts."
                        } ?: "Connect a Professional (Business/Creator) Instagram account via Meta OAuth to read live follower and media counts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    GlassOutlineButton(
                        text = "Connect Instagram Pro",
                        icon = Icons.Default.CameraAlt,
                        accentColor = InstagramMagenta,
                        onClick = onConnectInstagram,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    userDisplayName: String,
    userEmail: String,
    preferences: CreatorPreferences,
    isYouTubeOAuthConfigured: Boolean,
    isMetaOAuthConfigured: Boolean,
    onSavePreferences: (CreatorPreferences) -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var resolution by remember(preferences) { mutableStateOf(preferences.defaultExportResolution) }
    var musicMood by remember(preferences) { mutableStateOf(MusicMood.fromRaw(preferences.defaultMusicMood)) }
    var autoSubtitles by remember(preferences) { mutableStateOf(preferences.autoGenerateSubtitles) }
    var autoThumbnails by remember(preferences) { mutableStateOf(preferences.autoGenerateThumbnails) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ElectricCyan)
                }
                SectionHeader(
                    title = "Settings",
                    subtitle = "Creator defaults, OAuth diagnostics & Google account"
                )
            }
        }

        // Google Account Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userDisplayName.ifBlank { "Creator Account" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = userEmail.ifBlank { "Signed in with Google" },
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricCyan
                        )
                    }
                    StatusPill(label = "AUTHENTICATED", accentColor = StatusEmerald)
                }
                Spacer(modifier = Modifier.height(12.dp))
                GlassOutlineButton(
                    text = "Sign Out",
                    icon = Icons.AutoMirrored.Filled.Logout,
                    accentColor = StatusCrimson,
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_sign_out_button")
                )
            }
        }

        // Export & AI Pipeline Preferences
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = ElectricCyan)
                    Text(
                        text = "Autonomous Pipeline Defaults",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Default Clean Export Resolution",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("720P", "1080P", "4K").forEach { res ->
                        FilterChip(
                            selected = resolution == res,
                            onClick = { resolution = res },
                            label = { Text(res) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanContainer,
                                selectedLabelColor = ElectricCyan
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Default Royalty-Free Music Mood",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MusicMood.entries.forEach { mood ->
                        FilterChip(
                            selected = musicMood == mood,
                            onClick = { musicMood = mood },
                            label = { Text(mood.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanContainer,
                                selectedLabelColor = ElectricCyan
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                SettingToggleRow(
                    label = "Auto-generate synchronized subtitles",
                    checked = autoSubtitles,
                    onCheckedChange = { autoSubtitles = it }
                )
                SettingToggleRow(
                    label = "Auto-generate Nano Banana cover art on workflow",
                    checked = autoThumbnails,
                    onCheckedChange = { autoThumbnails = it }
                )
                Spacer(modifier = Modifier.height(12.dp))
                CyanGlowActionButton(
                    text = "Save Studio Preferences",
                    icon = Icons.Default.Save,
                    onClick = {
                        onSavePreferences(
                            preferences.copy(
                                defaultExportResolution = resolution,
                                defaultMusicMood = musicMood.name,
                                autoGenerateSubtitles = autoSubtitles,
                                autoGenerateThumbnails = autoThumbnails
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_save_preferences_button")
                )
            }
        }

        // OAuth Secrets Diagnostics
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = PlasmaSky)
                    Text(
                        text = "Official OAuth Configuration Status",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                DiagnosticRow(
                    label = "YouTube (Google Sign-In)",
                    configured = isYouTubeOAuthConfigured
                )
                Spacer(modifier = Modifier.height(6.dp))
                DiagnosticRow(
                    label = "Instagram (META_APP_ID)",
                    configured = isMetaOAuthConfigured
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "YouTube links directly with your Google Sign-In account. For direct Instagram Graph API Reels publishing, add META_APP_ID in AI Studio Secrets or use Gallery & System Share anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Brand Credit Card
        item {
            GlassCard(borderColor = ElectricCyan.copy(alpha = 0.4f), modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ElectricCyan)
                    Column {
                        Text(
                            text = "OM UNIVERSAL AI VIDEO MANAGER",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "MADE BY OM BRAHMAN • Zero-Watermark Creator Engine",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(borderColor = accent.copy(alpha = 0.35f), modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = accent,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidBlack,
                checkedTrackColor = ElectricCyan
            )
        )
    }
}

@Composable
private fun DiagnosticRow(
    label: String,
    configured: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground)
        StatusPill(
            label = if (configured) "CONFIGURED" else "SHARE FALLBACK",
            accentColor = if (configured) StatusEmerald else StatusAmber
        )
    }
}
