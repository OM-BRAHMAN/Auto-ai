package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ProjectStatus
import com.example.data.model.ScheduledPost
import com.example.data.model.VideoProject
import com.example.ui.components.CyanGlowActionButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassOutlineButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.navigation.StudioRoutes
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.InstagramMagenta
import com.example.ui.theme.NeuralIndigo
import com.example.ui.theme.PlasmaSky
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.YouTubeRed
import com.example.viewmodel.CreatorWorkflowMode
import com.example.viewmodel.ProcessingStatus
import com.example.viewmodel.StreamUiState

@Composable
fun DashboardScreen(
    projectsState: StreamUiState<List<VideoProject>>,
    schedulesState: StreamUiState<List<ScheduledPost>>,
    activeProject: VideoProject?,
    processingStatus: ProcessingStatus,
    onSelectProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onRunWorkflow: (VideoProject, CreatorWorkflowMode) -> Unit,
    onNavigate: (String) -> Unit,
    onClearProcessing: () -> Unit
) {
    val projects = (projectsState as? StreamUiState.Success)?.data.orEmpty()
    val schedules = (schedulesState as? StreamUiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Futuristic Brand Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_hero_1797770295219),
                    contentDescription = "OM Universal AI Video Manager studio header",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFF1A1915).copy(alpha = 0.90f), Color(0xFF1A1915).copy(alpha = 0.40f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(label = "ZERO WATERMARK", accentColor = ElectricCyan)
                        IconButton(
                            onClick = { onNavigate(StudioRoutes.SETTINGS) },
                            modifier = Modifier.testTag("dashboard_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Open Settings",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "OM UNIVERSAL AI VIDEO MANAGER",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "MADE BY OM BRAHMAN • MEDIA3 + GEMINI AI",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                }
            }
        }

        // Live AI / Media3 Processing Banner
        if (processingStatus !is ProcessingStatus.Idle) {
            item {
                ProcessingStatusBanner(
                    status = processingStatus,
                    onDismiss = onClearProcessing
                )
            }
        }

        // Studio Hub: Quick Launch to All Input & Platform Destinations
        item {
            SectionHeader(
                title = "Studio Hub",
                subtitle = "1-tap access to input, platform managers, and insights"
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    HubTile(
                        title = "Upload Video",
                        subtitle = "MP4 · MOV · WEBM",
                        icon = Icons.Default.CloudUpload,
                        accent = ElectricCyan,
                        tag = "hub_upload_video",
                        onClick = { onNavigate(StudioRoutes.UPLOAD_VIDEO) }
                    )
                }
                item {
                    HubTile(
                        title = "Link Import",
                        subtitle = "YouTube & IG URL",
                        icon = Icons.Default.Link,
                        accent = PlasmaSky,
                        tag = "hub_link_import",
                        onClick = { onNavigate(StudioRoutes.LINK_IMPORT) }
                    )
                }
                item {
                    HubTile(
                        title = "YouTube Mgr",
                        subtitle = "OAuth & SEO",
                        icon = Icons.Default.PlayCircle,
                        accent = YouTubeRed,
                        tag = "hub_youtube_manager",
                        onClick = { onNavigate(StudioRoutes.YOUTUBE_MANAGER) }
                    )
                }
                item {
                    HubTile(
                        title = "Instagram Mgr",
                        subtitle = "Reels & Covers",
                        icon = Icons.Default.CameraAlt,
                        accent = InstagramMagenta,
                        tag = "hub_instagram_manager",
                        onClick = { onNavigate(StudioRoutes.INSTAGRAM_MANAGER) }
                    )
                }
                item {
                    HubTile(
                        title = "Analytics",
                        subtitle = "Channel & Output",
                        icon = Icons.Default.Analytics,
                        accent = StatusEmerald,
                        tag = "hub_analytics",
                        onClick = { onNavigate(StudioRoutes.ANALYTICS) }
                    )
                }
            }
        }

        // One-Click Creator Workflows
        item {
            SectionHeader(
                title = "One-Click Creator Workflows",
                subtitle = activeProject?.let { "Active: ${it.title}" }
                    ?: "Import a video first to trigger autonomous editing"
            )
            Spacer(modifier = Modifier.height(10.dp))
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                val targetProject = activeProject
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassOutlineButton(
                        text = "EDIT VIDEO",
                        icon = Icons.Default.AutoFixHigh,
                        onClick = {
                            if (targetProject != null) {
                                onRunWorkflow(targetProject, CreatorWorkflowMode.EDIT_VIDEO)
                            } else {
                                onNavigate(StudioRoutes.UPLOAD_VIDEO)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("workflow_edit_video")
                    )
                    GlassOutlineButton(
                        text = "PREPARE YOUTUBE",
                        icon = Icons.Default.PlayCircle,
                        accentColor = YouTubeRed,
                        onClick = {
                            if (targetProject != null) {
                                onRunWorkflow(targetProject, CreatorWorkflowMode.PREPARE_YOUTUBE)
                            } else {
                                onNavigate(StudioRoutes.UPLOAD_VIDEO)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("workflow_prepare_youtube")
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                GlassOutlineButton(
                    text = "PREPARE FOR INSTAGRAM",
                    icon = Icons.Default.CameraAlt,
                    accentColor = InstagramMagenta,
                    onClick = {
                        if (targetProject != null) {
                            onRunWorkflow(targetProject, CreatorWorkflowMode.PREPARE_INSTAGRAM)
                        } else {
                            onNavigate(StudioRoutes.UPLOAD_VIDEO)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workflow_prepare_instagram")
                )
                Spacer(modifier = Modifier.height(10.dp))
                CyanGlowActionButton(
                    text = "EDIT AND PUBLISH EVERYWHERE",
                    icon = Icons.Default.RocketLaunch,
                    onClick = {
                        if (targetProject != null) {
                            onRunWorkflow(targetProject, CreatorWorkflowMode.EDIT_AND_PUBLISH_EVERYWHERE)
                        } else {
                            onNavigate(StudioRoutes.UPLOAD_VIDEO)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workflow_publish_everywhere")
                )
            }
        }

        // Studio Telemetry Snapshot
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricMiniCard(
                    label = "PROJECTS",
                    value = projects.size.toString(),
                    accent = ElectricCyan,
                    modifier = Modifier.weight(1f)
                )
                MetricMiniCard(
                    label = "READY / EDITED",
                    value = projects.count {
                        it.status == ProjectStatus.EDITED.name ||
                            it.status == ProjectStatus.READY_TO_PUBLISH.name ||
                            it.status == ProjectStatus.PUBLISHED.name
                    }.toString(),
                    accent = StatusEmerald,
                    modifier = Modifier.weight(1f)
                )
                MetricMiniCard(
                    label = "SCHEDULED",
                    value = schedules.size.toString(),
                    accent = NeuralIndigo,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Active Projects List
        item {
            SectionHeader(
                title = "Creator Projects",
                subtitle = "Select a project to inspect, edit, or publish",
                trailing = {
                    StatusPill(label = "${projects.size} total", accentColor = PlasmaSky)
                }
            )
        }

        when (projectsState) {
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
                        Text(
                            text = projectsState.message,
                            color = StatusCrimson,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            is StreamUiState.Success -> {
                if (projects.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VideoLibrary,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No videos imported yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "Upload an MP4/MOV/WEBM file or import an authorized YouTube or Instagram link to start autonomous AI editing.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                CyanGlowActionButton(
                                    text = "Upload First Video",
                                    icon = Icons.Default.CloudUpload,
                                    onClick = { onNavigate(StudioRoutes.UPLOAD_VIDEO) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                } else {
                    items(projects, key = { it.id }) { project ->
                        val isSelected = activeProject?.id == project.id
                        GlassCard(
                            borderColor = if (isSelected) ElectricCyan else MaterialTheme.colorScheme.outlineVariant,
                            onClick = {
                                onSelectProject(project.id)
                                onNavigate(StudioRoutes.AI_VIDEO_EDITOR)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = project.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StatusPill(
                                            label = project.status,
                                            accentColor = when (ProjectStatus.fromRaw(project.status)) {
                                                ProjectStatus.PUBLISHED, ProjectStatus.READY_TO_PUBLISH -> StatusEmerald
                                                ProjectStatus.FAILED -> StatusCrimson
                                                ProjectStatus.ANALYZING -> StatusAmber
                                                else -> ElectricCyan
                                            }
                                        )
                                        StatusPill(
                                            label = "${project.sourceWidth}x${project.sourceHeight}",
                                            accentColor = PlasmaSky
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteProject(project.id) },
                                    modifier = Modifier.testTag("delete_project_${project.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete project",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (project.editSummary.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = project.editSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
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
private fun HubTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    GlassCard(
        borderColor = accent.copy(alpha = 0.45f),
        onClick = onClick,
        modifier = Modifier
            .width(136.dp)
            .testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = accent,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MetricMiniCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(
        borderColor = accent.copy(alpha = 0.35f),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = accent,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ProcessingStatusBanner(
    status: ProcessingStatus,
    onDismiss: () -> Unit
) {
    val border = when (status) {
        is ProcessingStatus.Error -> StatusCrimson.copy(alpha = 0.65f)
        is ProcessingStatus.Completed -> StatusEmerald.copy(alpha = 0.65f)
        else -> ElectricCyan.copy(alpha = 0.65f)
    }
    GlassCard(borderColor = border, modifier = Modifier.fillMaxWidth()) {
        when (status) {
            is ProcessingStatus.Active -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = status.stage,
                        style = MaterialTheme.typography.titleSmall,
                        color = ElectricCyan,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${status.progressPercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (status.progressPercent / 100f).coerceIn(0f, 1f) },
                    color = ElectricCyan,
                    trackColor = VoidBlack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
            is ProcessingStatus.Completed -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, null, tint = StatusEmerald)
                        Text(
                            text = status.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Dismiss", tint = StatusEmerald, modifier = Modifier.size(16.dp))
                    }
                }
            }
            is ProcessingStatus.Error -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.ErrorOutline, null, tint = StatusCrimson)
                    Text(
                        text = status.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusCrimson,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            ProcessingStatus.Idle -> Unit
        }
    }
}
