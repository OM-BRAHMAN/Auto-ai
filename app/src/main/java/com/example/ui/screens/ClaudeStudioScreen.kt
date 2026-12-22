package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.StoryDurationPreset
import com.example.data.model.AspectRatioTarget
import com.example.data.model.ConnectedAccount
import com.example.data.model.ConnectionState
import com.example.data.model.PublishPlatform
import com.example.data.model.PublishPrivacy
import com.example.data.model.VideoProject
import com.example.ui.components.ClaudeStarburstEmblem
import com.example.ui.components.CyanGlowActionButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassOutlineButton
import com.example.ui.components.StatusPill
import com.example.ui.components.VideoPlayerPreview
import com.example.ui.navigation.StudioRoutes
import com.example.ui.theme.ClaudeCream
import com.example.ui.theme.ClaudeElevatedWarm
import com.example.ui.theme.ClaudeHairline
import com.example.ui.theme.ClaudeInk
import com.example.ui.theme.ClaudeMuted
import com.example.ui.theme.ClaudePureWhite
import com.example.ui.theme.ClaudeStone
import com.example.ui.theme.ClaudeTerminalBg
import com.example.ui.theme.ClaudeTerminalBorder
import com.example.ui.theme.ClaudeTerminalInk
import com.example.ui.theme.ClaudeTerracotta
import com.example.ui.theme.ClaudeTerracottaDeep
import com.example.ui.theme.ClaudeTerracottaSoft
import com.example.ui.theme.ClaudeWarmSurface
import com.example.ui.theme.InstagramMagenta
import com.example.ui.theme.InterFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.YouTubeRed
import com.example.viewmodel.FlowChatMessage
import com.example.viewmodel.FlowTerminalLine
import com.example.viewmodel.ProcessingStatus
import com.example.viewmodel.StreamUiState
import com.example.viewmodel.TerminalLevel
import java.io.File

private const val GOOGLE_FLOW_URL = "https://labs.google/fx/tools/flow"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClaudeChatFlowScreen(
    userDisplayName: String,
    messages: List<FlowChatMessage>,
    terminalLogs: List<FlowTerminalLine>,
    projects: List<VideoProject>,
    accountsState: StreamUiState<List<ConnectedAccount>>,
    selectedAspect: AspectRatioTarget,
    selectedDuration: StoryDurationPreset,
    autoConfirmYouTube: Boolean,
    processingStatus: ProcessingStatus,
    isRunning: Boolean,
    onSendPrompt: (String) -> Unit,
    onSelectAspect: (AspectRatioTarget) -> Unit,
    onSelectDuration: (StoryDurationPreset) -> Unit,
    onToggleAutoConfirmYouTube: (Boolean) -> Unit,
    onConnectYouTube: () -> Unit,
    onStitchFlowClips: (List<Uri>) -> Unit,
    onDownloadVideo: (String, String) -> Unit,
    onRequestYouTubeUpload: (VideoProject) -> Unit,
    onSelectProject: (String) -> Unit,
    onClearChat: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    var promptText by remember { mutableStateOf("") }
    var showStudioDrawerSheet by remember { mutableStateOf(false) }
    var showComposerOptionsSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showInlineTerminal by remember { mutableStateOf(false) }

    val clipMultiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onStitchFlowClips(uris)
        }
    }

    val accounts = (accountsState as? StreamUiState.Success)?.data.orEmpty()
    val ytAccount = accounts.firstOrNull { it.platform == PublishPlatform.YOUTUBE.name }
    val ytConnected = ytAccount?.connectionState == ConnectionState.CONNECTED.name
    val ytLabel = if (ytConnected) {
        ytAccount?.handle?.ifBlank { "YouTube Connected" } ?: "YouTube Connected"
    } else {
        "Connect YouTube"
    }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ClaudeCream)
            .imePadding()
    ) {
        // Claude Mobile Top Bar (= Menu Pill on Left, Search + Account/YouTube Pill on Right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("claude_menu_button"),
                shape = CircleShape,
                color = ClaudePureWhite,
                border = BorderStroke(1.dp, ClaudeHairline),
                shadowElevation = 1.dp,
                onClick = { showStudioDrawerSheet = true }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(2.dp)
                                .background(ClaudeInk, CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .width(11.dp)
                                .height(2.dp)
                                .background(ClaudeInk, CircleShape)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("claude_search_button"),
                    shape = CircleShape,
                    color = ClaudePureWhite,
                    border = BorderStroke(1.dp, ClaudeHairline),
                    shadowElevation = 1.dp,
                    onClick = { showSearchSheet = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search projects",
                            tint = ClaudeInk,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("claude_youtube_pill"),
                    shape = CircleShape,
                    color = ClaudePureWhite,
                    border = BorderStroke(
                        1.dp,
                        if (ytConnected) StatusEmerald.copy(alpha = 0.45f) else ClaudeHairline
                    ),
                    shadowElevation = 1.dp,
                    onClick = {
                        if (ytConnected) {
                            onNavigate(StudioRoutes.YOUTUBE_MANAGER)
                        } else {
                            onConnectYouTube()
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (ytConnected) Icons.Default.CheckCircle else Icons.Default.PersonOutline,
                            contentDescription = "YouTube Account",
                            tint = if (ytConnected) StatusEmerald else ClaudeInk,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (ytConnected) "YT Live" else "YT Sync",
                            style = MaterialTheme.typography.labelLarge,
                            color = ClaudeInk
                        )
                    }
                }
            }
        }

        // Main Chat / Empty Hero Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ClaudeStarburstEmblem(modifier = Modifier.size(56.dp))
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = if (userDisplayName.isNotBlank()) {
                            "What story today, ${userDisplayName.substringBefore(" ")}?"
                        } else {
                            "Stories, clips & YouTube?"
                        },
                        style = MaterialTheme.typography.displaySmall,
                        color = ClaudeInk,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // Plan / Account status pill modeled directly on screenshot
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("hero_status_pill"),
                        shape = CircleShape,
                        color = ClaudeWarmSurface,
                        border = BorderStroke(1.dp, ClaudeHairline),
                        onClick = {
                            if (ytConnected) showComposerOptionsSheet = true else onConnectYouTube()
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "$ytLabel ·",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ClaudeStone
                            )
                            Text(
                                text = if (ytConnected) "${selectedAspect.ratioLabel} · ${selectedDuration.label}" else "Connect YT",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = ClaudeInk
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // Quick 1-tap story starter chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickPromptChip(
                            label = "1 min Sad Kahani → YouTube",
                            onClick = {
                                onSelectAspect(AspectRatioTarget.REELS_9_16)
                                onSelectDuration(StoryDurationPreset.MIN_1)
                                onSendPrompt("Ek emotional sad kahani bana ke 1 minute ki mujhse confirm karke YouTube pe thumbnail laga ke daal")
                            }
                        )
                        QuickPromptChip(
                            label = "10s Cinematic Short",
                            onClick = {
                                onSelectAspect(AspectRatioTarget.REELS_9_16)
                                onSelectDuration(StoryDurationPreset.SEC_10)
                                onSendPrompt("Create a 10-second inspirational sunrise story clip for YouTube Shorts")
                            }
                        )
                        QuickPromptChip(
                            label = "2 min Tech Story 16:9",
                            onClick = {
                                onSelectAspect(AspectRatioTarget.YOUTUBE_16_9)
                                onSelectDuration(StoryDurationPreset.MIN_2)
                                onSendPrompt("Build a 2-minute futuristic AI creator documentary in 16:9")
                            }
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        FlowMessageCard(
                            message = msg,
                            projects = projects,
                            onDownload = onDownloadVideo,
                            onUploadYouTube = onRequestYouTubeUpload,
                            onOpenEditor = { projId ->
                                onSelectProject(projId)
                                onNavigate(StudioRoutes.AI_VIDEO_EDITOR)
                            }
                        )
                    }

                    if (isRunning || processingStatus is ProcessingStatus.Active) {
                        item(key = "live_pipeline_progress") {
                            LivePipelineProgressCard(
                                processingStatus = processingStatus,
                                latestLogs = terminalLogs.takeLast(5),
                                onOpenTerminal = { onNavigate(StudioRoutes.CLAUDE_TERMINAL) }
                            )
                        }
                    }
                }
            }
        }

        // Collapsible Inline Flow Terminal Drawer right above composer when toggled
        AnimatedVisibility(visible = showInlineTerminal) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                shape = RoundedCornerShape(16.dp),
                color = ClaudeTerminalBg,
                border = BorderStroke(1.dp, ClaudeTerminalBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Terminal,
                                contentDescription = null,
                                tint = ClaudeTerracotta,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "OM FLOW TERMINAL",
                                style = MaterialTheme.typography.labelMedium,
                                color = ClaudeTerminalInk
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF282722),
                                modifier = Modifier.minimumInteractiveComponentSize(),
                                onClick = { onNavigate(StudioRoutes.CLAUDE_TERMINAL) }
                            ) {
                                Text(
                                    text = "Full View",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ClaudeTerracotta,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            IconButton(onClick = { showInlineTerminal = false }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Hide terminal",
                                    tint = ClaudeTerminalInk
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    terminalLogs.takeLast(6).forEach { line ->
                        TerminalLogRow(line = line)
                    }
                }
            }
        }

        // Bottom Format & Sort Bar + Floating Claude Pill Composer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Bottom Sort / Format Bar (9:16 | 16:9 | 1:1 + 10s..10m + Flow Terminal)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sort_format_pill"),
                    shape = CircleShape,
                    color = ClaudePureWhite,
                    border = BorderStroke(1.dp, ClaudeTerracotta.copy(alpha = 0.45f)),
                    onClick = { showComposerOptionsSheet = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Sort Format & Duration",
                            tint = ClaudeTerracotta,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Sort: ${selectedAspect.ratioLabel} · ${selectedDuration.label} (${selectedDuration.clipCount}x10s)",
                            style = MaterialTheme.typography.labelLarge,
                            color = ClaudeInk
                        )
                        Icon(
                            imageVector = Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = ClaudeStone,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("inline_terminal_toggle"),
                    shape = CircleShape,
                    color = if (showInlineTerminal) ClaudeInk else ClaudeWarmSurface,
                    border = BorderStroke(1.dp, ClaudeHairline),
                    onClick = { showInlineTerminal = !showInlineTerminal }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = "Toggle Flow Terminal",
                            tint = if (showInlineTerminal) ClaudePureWhite else ClaudeInk,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Flow Terminal",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (showInlineTerminal) ClaudePureWhite else ClaudeInk
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("stitch_flow_clips_pill"),
                    shape = CircleShape,
                    color = ClaudeWarmSurface,
                    border = BorderStroke(1.dp, ClaudeHairline),
                    onClick = {
                        clipMultiPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Movie,
                            contentDescription = "Join Flow Clips",
                            tint = ClaudeTerracotta,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Stitch Clips",
                            style = MaterialTheme.typography.labelLarge,
                            color = ClaudeInk
                        )
                    }
                }
            }

            // Floating White Rounded Claude Pill Composer (+ | Ask OM Flow | Mic/Settings | Black Circle Send)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(32.dp),
                color = ClaudePureWhite,
                border = BorderStroke(1.dp, ClaudeHairline),
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showComposerOptionsSheet = true },
                        modifier = Modifier.testTag("composer_plus_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Adjust video duration, ratio, or import clips",
                            tint = ClaudeInk
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (promptText.isEmpty()) {
                            Text(
                                text = "Ask OM Flow (${selectedDuration.label}, ${selectedAspect.ratioLabel})...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = ClaudeStone,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            textStyle = TextStyle(
                                fontFamily = InterFamily,
                                fontSize = 15.sp,
                                color = ClaudeInk
                            ),
                            cursorBrush = SolidColor(ClaudeTerracotta),
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (promptText.isNotBlank() && !isRunning) {
                                        val p = promptText
                                        promptText = ""
                                        onSendPrompt(p)
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("claude_prompt_input")
                        )
                    }

                    IconButton(
                        onClick = { onNavigate(StudioRoutes.CLAUDE_TERMINAL) },
                        modifier = Modifier.testTag("composer_terminal_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = "Open Flow Terminal",
                            tint = ClaudeStone
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("composer_send_button"),
                        shape = CircleShape,
                        color = if (isRunning) ClaudeTerracotta else ClaudeInk,
                        onClick = {
                            if (promptText.isNotBlank() && !isRunning) {
                                val p = promptText
                                promptText = ""
                                onSendPrompt(p)
                            } else if (!isRunning) {
                                showComposerOptionsSheet = true
                            }
                        }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (promptText.isNotBlank()) {
                                    Icons.AutoMirrored.Filled.Send
                                } else {
                                    Icons.Default.GraphicEq
                                },
                                contentDescription = if (promptText.isNotBlank()) "Generate Story Video" else "Format & Flow Controls",
                                tint = ClaudePureWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // "+" & "Sort" Sheet: Aspect Ratio + Duration (10s to 10m) + Google Flow + Auto-YouTube Confirm
    if (showComposerOptionsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showComposerOptionsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ClaudePureWhite,
            contentColor = ClaudeInk
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Story Flow & Video Format",
                            style = MaterialTheme.typography.headlineSmall,
                            color = ClaudeInk
                        )
                        Text(
                            text = "Builds character first, generates 10-sec parts & stitches 1 clean MP4.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ClaudeStone
                        )
                    }
                }

                // Aspect Ratio Selection
                Text(
                    text = "ASPECT RATIO (SORT)",
                    style = MaterialTheme.typography.labelMedium,
                    color = ClaudeStone
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AspectRatioTarget.entries.forEach { ratio ->
                        val active = ratio == selectedAspect
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ratio_option_${ratio.name}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) ClaudeInk else ClaudeWarmSurface,
                            border = BorderStroke(1.dp, if (active) ClaudeInk else ClaudeHairline),
                            onClick = { onSelectAspect(ratio) }
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = ratio.ratioLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (active) ClaudePureWhite else ClaudeInk,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = when (ratio) {
                                        AspectRatioTarget.REELS_9_16 -> "Shorts / Reels"
                                        AspectRatioTarget.YOUTUBE_16_9 -> "YouTube HD"
                                        AspectRatioTarget.SQUARE_1_1 -> "Square Feed"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) ClaudePureWhite.copy(alpha = 0.8f) else ClaudeStone
                                )
                            }
                        }
                    }
                }

                // Duration Selection (10s, 1m, 2m, 5m, 10m max)
                Text(
                    text = "VIDEO DURATION (10s CLIPS AUTO-STITCHED)",
                    style = MaterialTheme.typography.labelMedium,
                    color = ClaudeStone
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(StoryDurationPreset.entries) { preset ->
                        val active = preset == selectedDuration
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("duration_option_${preset.shortLabel}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) ClaudeTerracotta else ClaudeWarmSurface,
                            border = BorderStroke(1.dp, if (active) ClaudeTerracotta else ClaudeHairline),
                            onClick = { onSelectDuration(preset) }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (active) ClaudePureWhite else ClaudeInk,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${preset.clipCount} x 10s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) ClaudePureWhite.copy(alpha = 0.9f) else ClaudeStone
                                )
                            }
                        }
                    }
                }

                // Auto-Confirm YouTube Upload toggle
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ClaudeWarmSurface,
                    border = BorderStroke(1.dp, ClaudeHairline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ask to Upload YouTube + Thumbnail",
                                style = MaterialTheme.typography.titleSmall,
                                color = ClaudeInk
                            )
                            Text(
                                text = "Shows full preview & thumbnail for confirmation before upload.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ClaudeStone
                            )
                        }
                        Switch(
                            checked = autoConfirmYouTube,
                            onCheckedChange = onToggleAutoConfirmYouTube,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ClaudePureWhite,
                                checkedTrackColor = ClaudeTerracotta
                            )
                        )
                    }
                }

                // Google Flow Web & Multi-Clip Stitcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassOutlineButton(
                        text = "Google Flow Web",
                        icon = Icons.Default.OpenInNew,
                        onClick = {
                            showComposerOptionsSheet = false
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(GOOGLE_FLOW_URL)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    GlassOutlineButton(
                        text = "Stitch Flow Clips",
                        icon = Icons.Default.VideoFile,
                        onClick = {
                            showComposerOptionsSheet = false
                            clipMultiPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    // Left "=" Studio Navigation Sheet linking all 10 Studio tools cleanly
    if (showStudioDrawerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showStudioDrawerSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ClaudePureWhite,
            contentColor = ClaudeInk
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ClaudeStarburstEmblem(modifier = Modifier.size(26.dp))
                        Column {
                            Text(
                                text = "OM Studio Workspace",
                                style = MaterialTheme.typography.headlineSmall,
                                color = ClaudeInk
                            )
                            Text(
                                text = "All 10 creator modules + Flow Terminal",
                                style = MaterialTheme.typography.bodySmall,
                                color = ClaudeStone
                            )
                        }
                    }
                    if (messages.isNotEmpty()) {
                        Surface(
                            modifier = Modifier.minimumInteractiveComponentSize(),
                            shape = CircleShape,
                            color = ClaudeWarmSurface,
                            onClick = {
                                onClearChat()
                                showStudioDrawerSheet = false
                            }
                        ) {
                            Text(
                                text = "New Chat",
                                style = MaterialTheme.typography.labelLarge,
                                color = ClaudeTerracotta,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = ClaudeHairline)

                StudioNavSheetRow("Studio Dashboard", "Projects, queues & workflows", Icons.Default.Dashboard) {
                    showStudioDrawerSheet = false; onNavigate(StudioRoutes.DASHBOARD)
                }
                StudioNavSheetRow("Flow Terminal </>", "Live logs, commands & Google Flow", Icons.Default.Terminal) {
                    showStudioDrawerSheet = false; onNavigate(StudioRoutes.CLAUDE_TERMINAL)
                }
                StudioNavSheetRow("Upload Video", "Import MP4, MOV, WEBM files", Icons.Default.Upload) {
                    showStudioDrawerSheet = false; onNavigate(StudioRoutes.UPLOAD_VIDEO)
                }
                StudioNavSheetRow("Link Import", "Authorized YouTube & Instagram URLs", Icons.Default.Link) {
                    showStudioDrawerSheet = false; onNavigate(StudioRoutes.LINK_IMPORT)
                }
                StudioNavSheetRow("AI Video Editor", "Zero-watermark cuts, audio & export", Icons.Default.Movie) {
                    showStudioDrawerSheet = false; onNavigate(StudioRoutes.AI_VIDEO_EDITOR)
                }
                StudioNavSheetRow("Thumbnail Studio", "1280x720 YT & 9:16 Reel covers", Icons.Default.Brush) {
                    showStudioDrawerSheet = false; onNavigate(StudioRoutes.THUMBNAIL_STUDIO)
                }
                StudioNavSheetRow("YouTube Manager", "Google-linked channel publishing", Icons.Default.PlayCircle) {
                    showStudioDrawerSheet = false; onNavigate(StudioRoutes.YOUTUBE_MANAGER)
                }
                StudioNavSheetRow("Instagram Manager", "Meta Professional Reels publishing", Icons.Default.PhotoLibrary) {
                    showStudioDrawerSheet = false; onNavigate(StudioRoutes.INSTAGRAM_MANAGER)
                }
                StudioNavSheetRow("Content Calendar", "Scheduled & published releases", Icons.Default.CalendarMonth) {
                    showStudioDrawerSheet = false; onNavigate(StudioRoutes.CONTENT_CALENDAR)
                }
                StudioNavSheetRow("Analytics & Settings", "Channel metrics & preferences", Icons.Default.Analytics) {
                    showStudioDrawerSheet = false; onNavigate(StudioRoutes.ANALYTICS)
                }
                StudioNavSheetRow("Preferences & Account", "Resolution, defaults & sign out", Icons.Default.Settings) {
                    showStudioDrawerSheet = false; onNavigate(StudioRoutes.SETTINGS)
                }
            }
        }
    }

    // Quick Project Search Sheet
    if (showSearchSheet) {
        var query by remember { mutableStateOf("") }
        val filtered = remember(projects, query) {
            if (query.isBlank()) projects else projects.filter {
                it.title.contains(query, ignoreCase = true) || it.ytTitle.contains(query, ignoreCase = true)
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showSearchSheet = false },
            containerColor = ClaudePureWhite,
            contentColor = ClaudeInk
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Search Studio Projects", style = MaterialTheme.typography.headlineSmall, color = ClaudeInk)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Filter by story or video title...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = "No projects yet. Ask OM Flow to generate a story or upload a clip.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ClaudeStone
                    )
                } else {
                    filtered.take(8).forEach { proj ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = ClaudeWarmSurface,
                            border = BorderStroke(1.dp, ClaudeHairline),
                            onClick = {
                                onSelectProject(proj.id)
                                showSearchSheet = false
                                onNavigate(StudioRoutes.AI_VIDEO_EDITOR)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(proj.title, style = MaterialTheme.typography.titleSmall, color = ClaudeInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${proj.durationMs / 1000}s · ${proj.status}", style = MaterialTheme.typography.bodySmall, color = ClaudeStone)
                                }
                                Icon(Icons.Default.PlayArrow, contentDescription = "Open project", tint = ClaudeTerracotta)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ClaudeTerminalScreen(
    terminalLogs: List<FlowTerminalLine>,
    accountsState: StreamUiState<List<ConnectedAccount>>,
    selectedAspect: AspectRatioTarget,
    selectedDuration: StoryDurationPreset,
    activeProject: VideoProject?,
    isRunning: Boolean,
    onRunCommand: (String) -> Unit,
    onSelectAspect: (AspectRatioTarget) -> Unit,
    onSelectDuration: (StoryDurationPreset) -> Unit,
    onConnectYouTube: () -> Unit,
    onStitchFlowClips: (List<Uri>) -> Unit,
    onDownloadActive: (VideoProject) -> Unit,
    onUploadActiveYouTube: (VideoProject) -> Unit
) {
    val context = LocalContext.current
    var commandInput by remember { mutableStateOf("") }
    val scrollState = rememberLazyListState()

    val clipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onStitchFlowClips(uris)
        }
    }

    LaunchedEffect(terminalLogs.size) {
        if (terminalLogs.isNotEmpty()) {
            scrollState.animateScrollToItem(terminalLogs.lastIndex)
        }
    }

    val accounts = (accountsState as? StreamUiState.Success)?.data.orEmpty()
    val ytConnected = accounts.any {
        it.platform == PublishPlatform.YOUTUBE.name && it.connectionState == ConnectionState.CONNECTED.name
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ClaudeCream)
            .imePadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Editorial Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ClaudeStarburstEmblem(modifier = Modifier.size(24.dp))
                Column {
                    Text(
                        text = "Flow Terminal",
                        style = MaterialTheme.typography.headlineSmall,
                        color = ClaudeInk
                    )
                    Text(
                        text = "${selectedAspect.ratioLabel} · ${selectedDuration.label} (${selectedDuration.clipCount}x10s) · ${if (ytConnected) "YouTube Connected" else "YouTube Pending"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ClaudeStone
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("terminal_open_google_flow"),
                shape = CircleShape,
                color = ClaudePureWhite,
                border = BorderStroke(1.dp, ClaudeHairline),
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(GOOGLE_FLOW_URL)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = "Open Google Flow", tint = ClaudeTerracotta, modifier = Modifier.size(15.dp))
                    Text("Google Flow", style = MaterialTheme.typography.labelLarge, color = ClaudeInk)
                }
            }
        }

        // Format & Quick Action Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AspectRatioTarget.entries.forEach { ratio ->
                val active = ratio == selectedAspect
                Surface(
                    modifier = Modifier.minimumInteractiveComponentSize(),
                    shape = CircleShape,
                    color = if (active) ClaudeInk else ClaudePureWhite,
                    border = BorderStroke(1.dp, if (active) ClaudeInk else ClaudeHairline),
                    onClick = { onSelectAspect(ratio) }
                ) {
                    Text(
                        text = ratio.ratioLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) ClaudePureWhite else ClaudeInk,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
            StoryDurationPreset.entries.forEach { dur ->
                val active = dur == selectedDuration
                Surface(
                    modifier = Modifier.minimumInteractiveComponentSize(),
                    shape = CircleShape,
                    color = if (active) ClaudeTerracotta else ClaudePureWhite,
                    border = BorderStroke(1.dp, if (active) ClaudeTerracotta else ClaudeHairline),
                    onClick = { onSelectDuration(dur) }
                ) {
                    Text(
                        text = dur.shortLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) ClaudePureWhite else ClaudeInk,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Dark Monospace Terminal Console
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = ClaudeTerminalBg,
            border = BorderStroke(1.dp, ClaudeTerminalBorder)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Terminal Window Title Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1F1E1B))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(modifier = Modifier.size(9.dp).background(Color(0xFFFF5F56), CircleShape))
                        Box(modifier = Modifier.size(9.dp).background(Color(0xFFFFBD2E), CircleShape))
                        Box(modifier = Modifier.size(9.dp).background(Color(0xFF27C93F), CircleShape))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "om-flow-cli ~ /studio",
                            style = MaterialTheme.typography.labelMedium,
                            color = ClaudeTerminalInk.copy(alpha = 0.75f)
                        )
                    }
                    if (isRunning) {
                        StatusPill(label = "RUNNING", accentColor = ClaudeTerracotta)
                    } else {
                        StatusPill(label = if (ytConnected) "YT-AUTH OK" else "LOCAL", accentColor = if (ytConnected) StatusEmerald else StatusAmber)
                    }
                }

                LazyColumn(
                    state = scrollState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(terminalLogs, key = { it.id }) { line ->
                        TerminalLogRow(line = line)
                    }
                }

                // Terminal Action Pills Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1C1B18))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TerminalQuickPill("Stitch Flow Clips") {
                        clipPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }
                    if (!ytConnected) {
                        TerminalQuickPill("/connect-youtube") { onConnectYouTube() }
                    }
                    if (activeProject != null) {
                        TerminalQuickPill("/download MP4") { onDownloadActive(activeProject) }
                        TerminalQuickPill("/upload YouTube") { onUploadActiveYouTube(activeProject) }
                    }
                    TerminalQuickPill("/help") { onRunCommand("/help") }
                    TerminalQuickPill("/clear") { onRunCommand("/clear") }
                }
            }
        }

        // Terminal Command Input Pill
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = ClaudeTerminalBg,
            border = BorderStroke(1.dp, ClaudeTerminalBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$ ",
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ClaudeTerracotta
                    )
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (commandInput.isEmpty()) {
                        Text(
                            text = "Type story prompt or /flow, /upload youtube, /download...",
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 13.sp,
                                color = ClaudeTerminalInk.copy(alpha = 0.45f)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = commandInput,
                        onValueChange = { commandInput = it },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 13.sp,
                            color = ClaudeTerminalInk
                        ),
                        cursorBrush = SolidColor(ClaudeTerracotta),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (commandInput.isNotBlank()) {
                                    val c = commandInput
                                    commandInput = ""
                                    onRunCommand(c)
                                }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("terminal_command_input")
                    )
                }
                IconButton(
                    onClick = {
                        if (commandInput.isNotBlank()) {
                            val c = commandInput
                            commandInput = ""
                            onRunCommand(c)
                        }
                    },
                    modifier = Modifier.testTag("terminal_run_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Execute terminal command",
                        tint = ClaudeTerracotta
                    )
                }
            }
        }
    }
}

@Composable
private fun FlowMessageCard(
    message: FlowChatMessage,
    projects: List<VideoProject>,
    onDownload: (String, String) -> Unit,
    onUploadYouTube: (VideoProject) -> Unit,
    onOpenEditor: (String) -> Unit
) {
    if (message.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(0.86f),
                shape = RoundedCornerShape(20.dp),
                color = ClaudeElevatedWarm,
                border = BorderStroke(1.dp, ClaudeHairline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!message.badge.isNullOrBlank()) {
                        Text(
                            text = message.badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = ClaudeTerracottaDeep
                        )
                    }
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = ClaudeInk
                    )
                }
            }
        }
        return
    }

    var selectedPreviewPath by remember(message.id, message.fullVideoPath) {
        mutableStateOf(message.fullVideoPath.orEmpty())
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = ClaudePureWhite,
        borderColor = ClaudeHairline
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ClaudeStarburstEmblem(modifier = Modifier.size(18.dp))
            Text(
                text = message.badge ?: "OM Flow Director",
                style = MaterialTheme.typography.labelLarge,
                color = ClaudeTerracottaDeep
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message.text,
            style = MaterialTheme.typography.bodyMedium,
            color = ClaudeInk
        )

        // Character Sheet Preview
        if (!message.characterImagePath.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            val charBitmap = remember(message.characterImagePath) {
                decodeBitmapSafe(message.characterImagePath)
            }
            if (charBitmap != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ClaudeWarmSurface)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        bitmap = charBitmap.asImageBitmap(),
                        contentDescription = "Character reference sheet",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Character: ${message.characterName ?: "Lead"}",
                            style = MaterialTheme.typography.titleSmall,
                            color = ClaudeInk
                        )
                        if (!message.characterSummary.isNullOrBlank()) {
                            Text(
                                text = message.characterSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = ClaudeStone,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Individual 10-second Clips + Full Stitched Video Selector
        if (!message.fullVideoPath.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            if (message.partClipPaths.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        val active = selectedPreviewPath == message.fullVideoPath
                        Surface(
                            modifier = Modifier.minimumInteractiveComponentSize(),
                            shape = CircleShape,
                            color = if (active) ClaudeInk else ClaudeWarmSurface,
                            onClick = { selectedPreviewPath = message.fullVideoPath }
                        ) {
                            Text(
                                text = "Full (${message.durationLabel})",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) ClaudePureWhite else ClaudeInk,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                    items(message.partClipPaths.indices.toList()) { idx ->
                        val clipPath = message.partClipPaths[idx]
                        val active = selectedPreviewPath == clipPath
                        Surface(
                            modifier = Modifier.minimumInteractiveComponentSize(),
                            shape = CircleShape,
                            color = if (active) ClaudeTerracotta else ClaudeWarmSurface,
                            onClick = { selectedPreviewPath = clipPath }
                        ) {
                            Text(
                                text = "Part ${idx + 1} (10s)",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) ClaudePureWhite else ClaudeInk,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            val ratioFloat = when (message.aspectRatio) {
                AspectRatioTarget.YOUTUBE_16_9 -> 16f / 9f
                AspectRatioTarget.REELS_9_16 -> 9f / 16f
                AspectRatioTarget.SQUARE_1_1 -> 1f
            }
            VideoPlayerPreview(
                sourcePathOrUri = selectedPreviewPath.ifBlank { message.fullVideoPath },
                aspectRatio = ratioFloat
            )

            // Thumbnail preview if available
            val thumbBmp = remember(message.thumbnailPath) {
                message.thumbnailPath?.let { decodeBitmapSafe(it) }
            }
            if (thumbBmp != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ClaudeWarmSurface)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        bitmap = thumbBmp.asImageBitmap(),
                        contentDescription = "Generated YouTube thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(96.dp)
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("YouTube Thumbnail Ready", style = MaterialTheme.typography.titleSmall, color = ClaudeInk)
                        Text("1280x720 zero watermark", style = MaterialTheme.typography.bodySmall, color = ClaudeStone)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val linkedProject = projects.firstOrNull { it.id == message.projectId }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassOutlineButton(
                    text = "Download MP4",
                    icon = Icons.Default.Download,
                    onClick = {
                        onDownload(
                            selectedPreviewPath.ifBlank { message.fullVideoPath },
                            linkedProject?.title ?: "OM_Story_Video"
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                if (linkedProject != null) {
                    CyanGlowActionButton(
                        text = "Upload YT",
                        icon = Icons.Default.PlayCircle,
                        onClick = { onUploadYouTube(linkedProject) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (linkedProject != null) {
                Spacer(modifier = Modifier.height(8.dp))
                GlassOutlineButton(
                    text = "Open Full Timeline & SEO Editor",
                    icon = Icons.Default.AutoAwesome,
                    onClick = { onOpenEditor(linkedProject.id) },
                    accentColor = ClaudeInk,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun LivePipelineProgressCard(
    processingStatus: ProcessingStatus,
    latestLogs: List<FlowTerminalLine>,
    onOpenTerminal: () -> Unit
) {
    val active = processingStatus as? ProcessingStatus.Active
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ClaudeTerminalBg,
        border = BorderStroke(1.dp, ClaudeTerminalBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = active?.stage ?: "Running Story Pipeline...",
                    style = MaterialTheme.typography.titleSmall,
                    color = ClaudeTerminalInk,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Terminal ↗",
                    style = MaterialTheme.typography.labelMedium,
                    color = ClaudeTerracotta,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onOpenTerminal)
                )
            }
            LinearProgressIndicator(
                progress = { ((active?.progressPercent ?: 15) / 100f).coerceIn(0.05f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = ClaudeTerracotta,
                trackColor = Color(0xFF2D2C26)
            )
            latestLogs.forEach { line ->
                TerminalLogRow(line = line)
            }
        }
    }
}

@Composable
private fun TerminalLogRow(line: FlowTerminalLine) {
    val color = when (line.level) {
        TerminalLevel.CMD -> ClaudeTerracotta
        TerminalLevel.STEP -> Color(0xFF93C5FD)
        TerminalLevel.SUCCESS -> Color(0xFF86EFAC)
        TerminalLevel.WARN -> Color(0xFFFCD34D)
        TerminalLevel.ERROR -> Color(0xFFFCA5A5)
        TerminalLevel.INFO -> ClaudeTerminalInk.copy(alpha = 0.85f)
    }
    Text(
        text = "[${line.timestamp}] ${line.text}",
        style = TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = color
        )
    )
}

@Composable
private fun TerminalQuickPill(label: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.minimumInteractiveComponentSize(),
        shape = CircleShape,
        color = Color(0xFF2B2A24),
        border = BorderStroke(1.dp, Color(0xFF3E3D35)),
        onClick = onClick
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = ClaudeTerminalInk
            ),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun QuickPromptChip(label: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.minimumInteractiveComponentSize(),
        shape = CircleShape,
        color = ClaudePureWhite,
        border = BorderStroke(1.dp, ClaudeHairline),
        onClick = onClick
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = ClaudeInk,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun StudioNavSheetRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ClaudeWarmSurface,
        border = BorderStroke(1.dp, ClaudeHairline),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = ClaudeTerracotta, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = ClaudeInk)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = ClaudeStone)
            }
        }
    }
}

private fun decodeBitmapSafe(path: String): Bitmap? {
    return try {
        val file = File(path)
        if (!file.exists()) return null
        BitmapFactory.decodeFile(file.absolutePath)
    } catch (_: Exception) {
        null
    }
}
