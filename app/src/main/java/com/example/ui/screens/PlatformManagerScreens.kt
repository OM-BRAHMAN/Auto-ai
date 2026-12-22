package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.AccountType
import com.example.data.model.ConnectedAccount
import com.example.data.model.ConnectionState
import com.example.data.model.PublishPlatform
import com.example.data.model.PublishPrivacy
import com.example.data.model.VideoProject
import com.example.social.LocalOAuthTokens
import com.example.ui.components.CyanGlowActionButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassOutlineButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.VideoPlayerPreview
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassElevatedSurface
import com.example.ui.theme.InstagramMagenta
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PlasmaSky
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.YouTubeRed
import com.example.viewmodel.PendingApprovalPackage
import com.example.viewmodel.ProcessingStatus
import com.example.viewmodel.StreamUiState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YouTubeManagerScreen(
    activeProject: VideoProject?,
    accountsState: StreamUiState<List<ConnectedAccount>>,
    oauthTokens: LocalOAuthTokens,
    isOAuthConfigured: Boolean,
    uploadStatus: ProcessingStatus,
    onConnectOAuth: () -> Unit,
    onDisconnectOAuth: () -> Unit,
    onSaveMetadata: (String, Map<String, Any>) -> Unit,
    onRequestApproval: (VideoProject, PublishPrivacy, Long?) -> Unit,
    onExportShareFallback: (String, String, String) -> Unit,
    onOpenInstagramManager: () -> Unit,
    onOpenEditor: () -> Unit,
    onClearUploadStatus: () -> Unit
) {
    val accounts = (accountsState as? StreamUiState.Success)?.data.orEmpty()
    val ytAccount = accounts.firstOrNull { it.platform == PublishPlatform.YOUTUBE.name }
    val isConnected = ytAccount?.connectionState == ConnectionState.CONNECTED.name &&
        oauthTokens.youtubeAccessToken.isNotBlank()

    var ytTitle by remember(activeProject?.id, activeProject?.ytTitle) {
        mutableStateOf(activeProject?.ytTitle?.ifBlank { activeProject.title }.orEmpty())
    }
    var ytDescription by remember(activeProject?.id, activeProject?.ytDescription) {
        mutableStateOf(activeProject?.ytDescription.orEmpty())
    }
    var ytTagsText by remember(activeProject?.id, activeProject?.ytTags) {
        mutableStateOf(activeProject?.ytTags?.joinToString(", ").orEmpty())
    }
    var ytHashtagsText by remember(activeProject?.id, activeProject?.ytHashtags) {
        mutableStateOf(activeProject?.ytHashtags?.joinToString(" ").orEmpty())
    }
    var ytChapters by remember(activeProject?.id, activeProject?.ytChapters) {
        mutableStateOf(activeProject?.ytChapters.orEmpty())
    }
    var ytPinnedComment by remember(activeProject?.id, activeProject?.ytPinnedComment) {
        mutableStateOf(activeProject?.ytPinnedComment.orEmpty())
    }
    var selectedPrivacy by remember { mutableStateOf(PublishPrivacy.PUBLIC) }
    var scheduleOffsetHours by remember { mutableStateOf(0) } // 0 = Publish immediately after approval

    LaunchedEffect(activeProject?.id, activeProject?.ytTitle, activeProject?.ytDescription) {
        if (activeProject != null) {
            if (ytTitle.isBlank()) ytTitle = activeProject.ytTitle.ifBlank { activeProject.title }
            if (ytDescription.isBlank()) ytDescription = activeProject.ytDescription
            if (ytTagsText.isBlank()) ytTagsText = activeProject.ytTags.joinToString(", ")
            if (ytHashtagsText.isBlank()) ytHashtagsText = activeProject.ytHashtags.joinToString(" ")
            if (ytChapters.isBlank()) ytChapters = activeProject.ytChapters
            if (ytPinnedComment.isBlank()) ytPinnedComment = activeProject.ytPinnedComment
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "YouTube Manager",
                subtitle = "Official YouTube Data API v3 publishing & SEO cockpit",
                trailing = {
                    GlassOutlineButton(
                        text = "IG Reels",
                        icon = Icons.Default.CameraAlt,
                        accentColor = InstagramMagenta,
                        onClick = onOpenInstagramManager,
                        modifier = Modifier
                            .width(124.dp)
                            .testTag("switch_to_instagram_manager")
                    )
                }
            )
        }

        if (uploadStatus !is ProcessingStatus.Idle) {
            item {
                ProcessingStatusBanner(status = uploadStatus, onDismiss = onClearUploadStatus)
            }
        }

        // OAuth Connection Card
        item {
            GlassCard(
                borderColor = if (isConnected) StatusEmerald.copy(alpha = 0.55f) else YouTubeRed.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PlayCircle, contentDescription = null, tint = YouTubeRed)
                        Column {
                            Text(
                                text = ytAccount?.handle?.ifBlank { "YouTube Channel" } ?: "YouTube Channel",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    isConnected -> "Google Account OAuth connected • Direct upload ready"
                                    !isOAuthConfigured -> "Google Sign-In configuration missing — Gallery & Share Sheet fallback active"
                                    else -> ytAccount?.capabilityNote?.ifBlank { "Tap below to link YouTube with your signed-in Google account" }
                                        ?: "Tap below to link YouTube with your signed-in Google account"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    StatusPill(
                        label = if (isConnected) "CONNECTED" else if (!isOAuthConfigured) "FALLBACK MODE" else "AUTHORIZE",
                        accentColor = if (isConnected) StatusEmerald else StatusAmber
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (isConnected) {
                        GlassOutlineButton(
                            text = "Disconnect Channel",
                            icon = Icons.Default.LinkOff,
                            accentColor = StatusCrimson,
                            onClick = onDisconnectOAuth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("yt_disconnect_oauth_button")
                        )
                    } else {
                        GlassOutlineButton(
                            text = "Connect YouTube with Google",
                            icon = Icons.Default.VerifiedUser,
                            accentColor = YouTubeRed,
                            onClick = onConnectOAuth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("yt_connect_oauth_button")
                        )
                    }
                }
            }
        }

        if (activeProject == null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No project selected yet. Import and edit a video in AI Video Editor before publishing to YouTube.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    CyanGlowActionButton(
                        text = "Open AI Video Editor",
                        icon = Icons.Default.Movie,
                        onClick = onOpenEditor,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            val renderedPath = activeProject.export16x9Path.ifBlank { activeProject.export9x16Path }
            val hasRenderedVideo = renderedPath.isNotBlank() && File(renderedPath).exists()

            // Rendered Asset Check
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Export Asset Preview",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        StatusPill(
                            label = if (hasRenderedVideo) "CLEAN MP4 READY" else "RENDER NEEDED",
                            accentColor = if (hasRenderedVideo) StatusEmerald else StatusAmber
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (hasRenderedVideo) {
                        VideoPlayerPreview(sourcePathOrUri = renderedPath, aspectRatio = 16f / 9f)
                    } else {
                        Text(
                            text = "No clean 16:9 export generated yet for \"${activeProject.title}\". Run the AI Editor export first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusAmber
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassOutlineButton(
                            text = "Render in AI Editor",
                            icon = Icons.Default.Movie,
                            onClick = onOpenEditor,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // SEO & Metadata Editor
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "AI-Generated YouTube Metadata",
                        style = MaterialTheme.typography.titleMedium,
                        color = ElectricCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberTextField(
                        value = ytTitle,
                        onValueChange = { ytTitle = it.take(100) },
                        label = "SEO Title (max 100 chars)",
                        tag = "yt_title_input"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberTextField(
                        value = ytDescription,
                        onValueChange = { ytDescription = it },
                        label = "Description",
                        minLines = 4,
                        tag = "yt_description_input"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberTextField(
                        value = ytTagsText,
                        onValueChange = { ytTagsText = it },
                        label = "Tags (comma separated)",
                        tag = "yt_tags_input"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberTextField(
                        value = ytHashtagsText,
                        onValueChange = { ytHashtagsText = it },
                        label = "Hashtags",
                        tag = "yt_hashtags_input"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberTextField(
                        value = ytChapters,
                        onValueChange = { ytChapters = it },
                        label = "Chapters",
                        minLines = 3,
                        tag = "yt_chapters_input"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberTextField(
                        value = ytPinnedComment,
                        onValueChange = { ytPinnedComment = it },
                        label = "Pinned Comment Suggestion",
                        minLines = 2,
                        tag = "yt_pinned_comment_input"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    GlassOutlineButton(
                        text = "Save YouTube Metadata",
                        icon = Icons.Default.Save,
                        onClick = {
                            onSaveMetadata(
                                activeProject.id,
                                mapOf(
                                    "ytTitle" to ytTitle.trim(),
                                    "ytDescription" to ytDescription.trim(),
                                    "ytTags" to ytTagsText.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                    "ytHashtags" to ytHashtagsText.split(Regex("\\s+")).map { it.trim() }.filter { it.isNotBlank() },
                                    "ytChapters" to ytChapters.trim(),
                                    "ytPinnedComment" to ytPinnedComment.trim()
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("yt_save_metadata_button")
                    )
                }
            }

            // Privacy & Scheduling + Approval Trigger
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Privacy & Scheduling",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(PublishPrivacy.PUBLIC, PublishPrivacy.UNLISTED, PublishPrivacy.PRIVATE).forEach { privacy ->
                            FilterChip(
                                selected = selectedPrivacy == privacy,
                                onClick = { selectedPrivacy = privacy },
                                label = { Text(privacy.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanContainer,
                                    selectedLabelColor = ElectricCyan
                                )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Release Timing (Privacy automatically set to Private if scheduled)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "Immediate", 1 to "+1 Hour", 24 to "+24 Hours", 72 to "+3 Days").forEach { (hours, label) ->
                            FilterChip(
                                selected = scheduleOffsetHours == hours,
                                onClick = { scheduleOffsetHours = hours },
                                leadingIcon = {
                                    Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanContainer,
                                    selectedLabelColor = ElectricCyan
                                )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    CyanGlowActionButton(
                        text = "Review & Approve Upload",
                        icon = Icons.Default.Publish,
                        enabled = hasRenderedVideo,
                        onClick = {
                            val updatedProject = activeProject.copy(
                                ytTitle = ytTitle.trim(),
                                ytDescription = ytDescription.trim(),
                                ytTags = ytTagsText.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                ytHashtags = ytHashtagsText.split(Regex("\\s+")).map { it.trim() }.filter { it.isNotBlank() },
                                ytChapters = ytChapters.trim(),
                                ytPinnedComment = ytPinnedComment.trim()
                            )
                            onSaveMetadata(
                                activeProject.id,
                                mapOf(
                                    "ytTitle" to updatedProject.ytTitle,
                                    "ytDescription" to updatedProject.ytDescription,
                                    "ytTags" to updatedProject.ytTags,
                                    "ytHashtags" to updatedProject.ytHashtags,
                                    "ytChapters" to updatedProject.ytChapters,
                                    "ytPinnedComment" to updatedProject.ytPinnedComment
                                )
                            )
                            val scheduledEpoch = if (scheduleOffsetHours > 0) {
                                System.currentTimeMillis() + (scheduleOffsetHours * 3_600_000L)
                            } else {
                                null
                            }
                            onRequestApproval(updatedProject, selectedPrivacy, scheduledEpoch)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("yt_review_approve_button")
                    )
                    if (hasRenderedVideo) {
                        Spacer(modifier = Modifier.height(10.dp))
                        GlassOutlineButton(
                            text = "Save Clean MP4 & Share Sheet",
                            icon = Icons.Default.Share,
                            onClick = {
                                onExportShareFallback(
                                    renderedPath,
                                    ytTitle.ifBlank { activeProject.title },
                                    "$ytTitle\n\n$ytDescription\n$ytHashtagsText"
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("yt_share_fallback_button")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InstagramManagerScreen(
    activeProject: VideoProject?,
    accountsState: StreamUiState<List<ConnectedAccount>>,
    oauthTokens: LocalOAuthTokens,
    isOAuthConfigured: Boolean,
    uploadStatus: ProcessingStatus,
    onConnectOAuth: () -> Unit,
    onDisconnectOAuth: () -> Unit,
    onSaveMetadata: (String, Map<String, Any>) -> Unit,
    onRequestApproval: (VideoProject, PublishPrivacy) -> Unit,
    onExportShareFallback: (String, String, String) -> Unit,
    onOpenEditor: () -> Unit,
    onClearUploadStatus: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val accounts = (accountsState as? StreamUiState.Success)?.data.orEmpty()
    val igAccount = accounts.firstOrNull { it.platform == PublishPlatform.INSTAGRAM.name }
    val isUnsupportedPersonal = igAccount?.accountType == AccountType.IG_PERSONAL_UNSUPPORTED.name ||
        igAccount?.connectionState == ConnectionState.UNSUPPORTED_ACCOUNT.name
    val isConnected = igAccount?.connectionState == ConnectionState.CONNECTED.name &&
        oauthTokens.instagramAccessToken.isNotBlank() &&
        oauthTokens.instagramUserId.isNotBlank()

    var igCaption by remember(activeProject?.id, activeProject?.igCaption) {
        mutableStateOf(activeProject?.igCaption.orEmpty())
    }
    var igHashtagsText by remember(activeProject?.id, activeProject?.igHashtags) {
        mutableStateOf(activeProject?.igHashtags?.joinToString(" ").orEmpty())
    }
    var igShortDesc by remember(activeProject?.id, activeProject?.igShortDesc) {
        mutableStateOf(activeProject?.igShortDesc.orEmpty())
    }
    var igCoverText by remember(activeProject?.id, activeProject?.igCoverText) {
        mutableStateOf(activeProject?.igCoverText.orEmpty())
    }
    var igEngagementCaption by remember(activeProject?.id, activeProject?.igEngagementCaption) {
        mutableStateOf(activeProject?.igEngagementCaption.orEmpty())
    }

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
                IconButton(onClick = onBack, modifier = Modifier.testTag("ig_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ElectricCyan)
                }
                SectionHeader(
                    title = "Instagram Manager",
                    subtitle = "Meta Graph API Reels publishing & cover captions"
                )
            }
        }

        if (uploadStatus !is ProcessingStatus.Idle) {
            item {
                ProcessingStatusBanner(status = uploadStatus, onDismiss = onClearUploadStatus)
            }
        }

        // Meta OAuth Status & Limitation Transparency Card
        item {
            GlassCard(
                borderColor = when {
                    isConnected -> StatusEmerald.copy(alpha = 0.55f)
                    isUnsupportedPersonal -> StatusAmber.copy(alpha = 0.65f)
                    else -> InstagramMagenta.copy(alpha = 0.5f)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = InstagramMagenta)
                        Column {
                            Text(
                                text = igAccount?.handle?.ifBlank { "Instagram Professional" } ?: "Instagram Professional",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    isConnected -> "Professional IG Account connected for Reels Graph API."
                                    isUnsupportedPersonal -> igAccount?.capabilityNote?.ifBlank {
                                        "Personal Instagram accounts cannot publish via Meta Graph API. Switch to Business/Creator linked to a Facebook Page, or export to Gallery & Share."
                                    }.orEmpty()
                                    !isOAuthConfigured -> "META_APP_ID not configured in AI Studio Secrets — Gallery & System Share Sheet active."
                                    else -> igAccount?.capabilityNote?.ifBlank {
                                        "Connect a Professional (Business/Creator) Instagram account via Meta OAuth."
                                    }.orEmpty()
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isUnsupportedPersonal) StatusAmber else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    StatusPill(
                        label = when {
                            isConnected -> "PRO CONNECTED"
                            isUnsupportedPersonal -> "PRO REQUIRED"
                            !isOAuthConfigured -> "SHARE MODE"
                            else -> "DISCONNECTED"
                        },
                        accentColor = if (isConnected) StatusEmerald else StatusAmber
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                if (isConnected) {
                    GlassOutlineButton(
                        text = "Disconnect Instagram",
                        icon = Icons.Default.LinkOff,
                        accentColor = StatusCrimson,
                        onClick = onDisconnectOAuth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ig_disconnect_oauth_button")
                    )
                } else {
                    GlassOutlineButton(
                        text = "Connect Meta OAuth (Pro Account)",
                        icon = Icons.Default.VerifiedUser,
                        accentColor = InstagramMagenta,
                        onClick = onConnectOAuth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ig_connect_oauth_button")
                    )
                }
            }
        }

        if (activeProject == null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Import and render a 9:16 Reel in AI Video Editor first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyanGlowActionButton(
                        text = "Open AI Video Editor",
                        icon = Icons.Default.Movie,
                        onClick = onOpenEditor,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            val reelPath = activeProject.export9x16Path.ifBlank { activeProject.export1x1Path }
            val hasReelVideo = reelPath.isNotBlank() && File(reelPath).exists()

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Reel Export Preview (9:16 / 1:1)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        StatusPill(
                            label = if (hasReelVideo) "WATERMARK FREE" else "RENDER NEEDED",
                            accentColor = if (hasReelVideo) StatusEmerald else StatusAmber
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (hasReelVideo) {
                        VideoPlayerPreview(
                            sourcePathOrUri = reelPath,
                            aspectRatio = if (activeProject.export9x16Path.isNotBlank()) 9f / 16f else 1f
                        )
                    } else {
                        Text(
                            text = "No clean 9:16 Reel MP4 exported yet for \"${activeProject.title}\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusAmber
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassOutlineButton(
                            text = "Render 9:16 in AI Editor",
                            icon = Icons.Default.Movie,
                            onClick = onOpenEditor,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "AI-Generated Instagram Content",
                        style = MaterialTheme.typography.titleMedium,
                        color = InstagramMagenta,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberTextField(
                        value = igCoverText,
                        onValueChange = { igCoverText = it.take(40) },
                        label = "Reel Cover Hook Text",
                        tag = "ig_cover_text_input"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberTextField(
                        value = igCaption,
                        onValueChange = { igCaption = it },
                        label = "Primary Reel Caption",
                        minLines = 3,
                        tag = "ig_caption_input"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberTextField(
                        value = igShortDesc,
                        onValueChange = { igShortDesc = it },
                        label = "Short Description",
                        minLines = 2,
                        tag = "ig_short_desc_input"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberTextField(
                        value = igEngagementCaption,
                        onValueChange = { igEngagementCaption = it },
                        label = "Engagement CTA Caption",
                        minLines = 2,
                        tag = "ig_engagement_input"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberTextField(
                        value = igHashtagsText,
                        onValueChange = { igHashtagsText = it },
                        label = "Instagram Hashtags",
                        tag = "ig_hashtags_input"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    GlassOutlineButton(
                        text = "Save Instagram Copy",
                        icon = Icons.Default.Save,
                        accentColor = InstagramMagenta,
                        onClick = {
                            onSaveMetadata(
                                activeProject.id,
                                mapOf(
                                    "igCaption" to igCaption.trim(),
                                    "igHashtags" to igHashtagsText.split(Regex("\\s+")).map { it.trim() }.filter { it.isNotBlank() },
                                    "igShortDesc" to igShortDesc.trim(),
                                    "igCoverText" to igCoverText.trim(),
                                    "igEngagementCaption" to igEngagementCaption.trim()
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ig_save_metadata_button")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyanGlowActionButton(
                        text = "Review & Approve Reel",
                        icon = Icons.Default.Publish,
                        enabled = hasReelVideo,
                        onClick = {
                            val updatedProject = activeProject.copy(
                                igCaption = igCaption.trim(),
                                igHashtags = igHashtagsText.split(Regex("\\s+")).map { it.trim() }.filter { it.isNotBlank() },
                                igShortDesc = igShortDesc.trim(),
                                igCoverText = igCoverText.trim(),
                                igEngagementCaption = igEngagementCaption.trim()
                            )
                            onSaveMetadata(
                                activeProject.id,
                                mapOf(
                                    "igCaption" to updatedProject.igCaption,
                                    "igHashtags" to updatedProject.igHashtags,
                                    "igShortDesc" to updatedProject.igShortDesc,
                                    "igCoverText" to updatedProject.igCoverText,
                                    "igEngagementCaption" to updatedProject.igEngagementCaption
                                )
                            )
                            onRequestApproval(updatedProject, PublishPrivacy.REELS_FEED)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ig_review_approve_button")
                    )
                    if (hasReelVideo) {
                        Spacer(modifier = Modifier.height(10.dp))
                        GlassOutlineButton(
                            text = "Save 9:16 MP4 & Share to IG",
                            icon = Icons.Default.Share,
                            accentColor = PlasmaSky,
                            onClick = {
                                onExportShareFallback(
                                    reelPath,
                                    igCoverText.ifBlank { activeProject.title },
                                    "$igCaption\n\n$igHashtagsText"
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ig_share_fallback_button")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ApprovalReviewDialog(
    approvalPackage: PendingApprovalPackage,
    onDismiss: () -> Unit,
    onConfirmPublish: (PendingApprovalPackage) -> Unit
) {
    var creatorApproved by remember(approvalPackage) { mutableStateOf(false) }
    val dateFormatter = remember { SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(24.dp),
            color = ObsidianSurface,
            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Creator Approval Gate",
                            style = MaterialTheme.typography.titleLarge,
                            color = ElectricCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Review clean export, cover, and metadata before publishing",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("approval_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close approval review", tint = MaterialTheme.colorScheme.onBackground)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Final Video Preview
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Final Edited Video", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                            StatusPill(label = "ZERO WATERMARK", accentColor = StatusEmerald)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        VideoPlayerPreview(
                            sourcePathOrUri = approvalPackage.videoFilePath,
                            aspectRatio = if (approvalPackage.platform == PublishPlatform.INSTAGRAM) 9f / 16f else 16f / 9f
                        )
                    }

                    // Thumbnail / Reel Cover Preview
                    if (approvalPackage.coverFilePath.isNotBlank() && File(approvalPackage.coverFilePath).exists()) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (approvalPackage.platform == PublishPlatform.YOUTUBE) "YouTube Thumbnail (1280x720)" else "Instagram Reel Cover",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            AsyncImage(
                                model = File(approvalPackage.coverFilePath),
                                contentDescription = "Approved thumbnail or cover preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(if (approvalPackage.platform == PublishPlatform.YOUTUBE) 16f / 9f else 9f / 16f)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }
                    }

                    // Metadata & Account Settings Review
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Release Summary", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                        Spacer(modifier = Modifier.height(8.dp))
                        ApprovalMetaRow("Platform", approvalPackage.platform.name)
                        ApprovalMetaRow("Target Account", approvalPackage.targetAccountLabel)
                        ApprovalMetaRow("Privacy / Feed", approvalPackage.privacy.label)
                        ApprovalMetaRow(
                            "Schedule",
                            approvalPackage.scheduledForEpochMs?.let { dateFormatter.format(Date(it)) } ?: "Publish Now"
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Title / Cover Hook", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(approvalPackage.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            if (approvalPackage.platform == PublishPlatform.YOUTUBE) "Description & Chapters" else "Reel Caption",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            approvalPackage.descriptionOrCaption.ifBlank { "(No description provided)" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (approvalPackage.hashtags.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Hashtags", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                approvalPackage.hashtags.joinToString(" "),
                                style = MaterialTheme.typography.bodySmall,
                                color = PlasmaSky
                            )
                        }
                        if (approvalPackage.tags.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Tags", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                approvalPackage.tags.joinToString(", "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Explicit Approval Checkbox (48.dp touch target)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (creatorApproved) StatusEmerald.copy(alpha = 0.14f) else GlassElevatedSurface,
                        border = BorderStroke(
                            1.dp,
                            if (creatorApproved) StatusEmerald else ElectricCyan.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { creatorApproved = !creatorApproved }
                            .testTag("approval_confirm_checkbox_row")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = creatorApproved,
                                onCheckedChange = { creatorApproved = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = StatusEmerald,
                                    checkmarkColor = VoidBlack
                                ),
                                modifier = Modifier.testTag("approval_confirm_checkbox")
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "I have inspected this watermark-free video, cover, and copy and explicitly approve publishing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Bottom Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlassOutlineButton(
                        text = "Cancel",
                        icon = Icons.Default.Close,
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cancel_approval_button")
                    )
                    CyanGlowActionButton(
                        text = "Approve & Publish",
                        icon = Icons.Default.CheckCircle,
                        enabled = creatorApproved,
                        onClick = { onConfirmPublish(approvalPackage) },
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("confirm_approve_publish_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun ApprovalMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CyberTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    tag: String,
    minLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        minLines = minLines,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ElectricCyan,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedLabelColor = ElectricCyan,
            focusedTextColor = MaterialTheme.colorScheme.onBackground,
            unfocusedTextColor = MaterialTheme.colorScheme.onBackground
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    )
}
