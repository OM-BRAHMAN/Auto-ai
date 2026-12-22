package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AspectRatioTarget
import com.example.data.model.ColorPreset
import com.example.data.model.MusicMood
import com.example.data.model.VideoProject
import com.example.ui.components.CyanGlowActionButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassOutlineButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.VideoPlayerPreview
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassElevatedSurface
import com.example.ui.theme.NeuralIndigo
import com.example.ui.theme.PlasmaSky
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.CreatorWorkflowMode
import com.example.viewmodel.ProcessingStatus

@Composable
fun AiVideoEditorScreen(
    project: VideoProject?,
    processingStatus: ProcessingStatus,
    onAttachLocalFile: (String, Uri) -> Unit,
    onRunAiEdit: (VideoProject, CreatorWorkflowMode) -> Unit,
    onExportAspect: (VideoProject, AspectRatioTarget) -> Unit,
    onUpdateProjectSettings: (String, Map<String, Any>) -> Unit,
    onSaveAndShare: (String, String, String, String) -> Unit,
    onNavigateUpload: () -> Unit
) {
    if (project == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "AI Video Editor",
                    subtitle = "No active video project selected"
                )
                Spacer(modifier = Modifier.height(14.dp))
                CyanGlowActionButton(
                    text = "Import Video to Edit",
                    icon = Icons.Default.CloudUpload,
                    onClick = onNavigateUpload,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        return
    }

    var selectedAspect by remember(project.id) { mutableStateOf(AspectRatioTarget.YOUTUBE_16_9) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onAttachLocalFile(project.id, uri)
    }

    val activePreviewPath = remember(project, selectedAspect) {
        val exported = when (selectedAspect) {
            AspectRatioTarget.YOUTUBE_16_9 -> project.export16x9Path
            AspectRatioTarget.REELS_9_16 -> project.export9x16Path
            AspectRatioTarget.SQUARE_1_1 -> project.export1x1Path
        }
        exported.ifBlank { project.sourceUriOrUrl }
    }

    val trimSegments = remember(project.trimSegmentsJson) { project.parsedTrimSegments() }
    val subtitleCues = remember(project.subtitlesJson) { project.parsedSubtitles() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "AI Video Editor",
                subtitle = project.title,
                trailing = {
                    StatusPill(label = "ZERO WATERMARK", accentColor = StatusEmerald)
                }
            )
        }

        if (processingStatus !is ProcessingStatus.Idle) {
            item {
                ProcessingStatusBanner(status = processingStatus, onDismiss = {})
            }
        }

        // Video Preview Player
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                val aspectFloat = when (selectedAspect) {
                    AspectRatioTarget.YOUTUBE_16_9 -> 16f / 9f
                    AspectRatioTarget.REELS_9_16 -> 9f / 16f
                    AspectRatioTarget.SQUARE_1_1 -> 1f
                }
                VideoPlayerPreview(
                    sourcePathOrUri = activePreviewPath,
                    aspectRatio = if (activePreviewPath.startsWith("/")) aspectFloat else 16f / 9f
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (!project.sourceUriOrUrl.startsWith("content://") && !project.sourceUriOrUrl.startsWith("file://")) {
                    GlassOutlineButton(
                        text = "Attach Original Video File to Render",
                        icon = Icons.Default.CloudUpload,
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Aspect Ratio Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AspectRatioTarget.entries.forEach { aspect ->
                        val active = selectedAspect == aspect
                        val exported = when (aspect) {
                            AspectRatioTarget.YOUTUBE_16_9 -> project.export16x9Path.isNotBlank()
                            AspectRatioTarget.REELS_9_16 -> project.export9x16Path.isNotBlank()
                            AspectRatioTarget.SQUARE_1_1 -> project.export1x1Path.isNotBlank()
                        }
                        FilterChip(
                            selected = active,
                            onClick = { selectedAspect = aspect },
                            label = {
                                Text(
                                    text = if (exported) "${aspect.ratioLabel} ✓" else aspect.ratioLabel,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanContainer,
                                selectedLabelColor = ElectricCyan
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Visual Editing Timeline
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AI Editing Timeline",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    StatusPill(
                        label = "${trimSegments.size} cuts · ${subtitleCues.size} cues",
                        accentColor = PlasmaSky
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                // Video Highlight Track
                Text("VIDEO TRACK (PAUSES REMOVED)", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                Spacer(modifier = Modifier.height(4.dp))
                if (trimSegments.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(GlassElevatedSurface)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "Run AI Analyze & Edit to auto-detect highlights & remove pauses",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(trimSegments) { seg ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = CyanContainer,
                                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f))
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    Text(seg.label, style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                                    Text(
                                        text = "${seg.startMs / 1000}s–${seg.endMs / 1000}s",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                // Subtitle Track
                Text("SUBTITLE TRACK", style = MaterialTheme.typography.labelSmall, color = NeuralIndigo)
                Spacer(modifier = Modifier.height(4.dp))
                if (subtitleCues.isEmpty()) {
                    Text(
                        text = "No synchronized subtitles generated yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(subtitleCues) { cue ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = GlassElevatedSurface,
                                border = BorderStroke(1.dp, NeuralIndigo.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = "${cue.startMs / 1000}s: ${cue.text}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Autonomous Enhancement Controls
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Tune, null, tint = ElectricCyan)
                    Text("Enhancements & Color Grade", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(10.dp))

                EditorToggleRow("Remove Unnecessary Pauses", project.removePauses) {
                    onUpdateProjectSettings(project.id, mapOf("removePauses" to it))
                }
                EditorToggleRow("Synchronized Subtitles", project.enableSubtitles) {
                    onUpdateProjectSettings(project.id, mapOf("enableSubtitles" to it))
                }
                EditorToggleRow("Opening & Ending Sequences", project.enableIntroOutro) {
                    onUpdateProjectSettings(project.id, mapOf("enableIntroOutro" to it))
                }
                EditorToggleRow("Audio Clarity & Level Boost", project.enableAudioBoost) {
                    onUpdateProjectSettings(project.id, mapOf("enableAudioBoost" to it))
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text("Color Correction", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ColorPreset.entries) { preset ->
                        FilterChip(
                            selected = project.colorPreset == preset.name,
                            onClick = { onUpdateProjectSettings(project.id, mapOf("colorPreset" to preset.name)) },
                            label = { Text(preset.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text("Copyright-Safe Background Music", style = MaterialTheme.typography.labelMedium, color = PlasmaSky)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(MusicMood.entries) { mood ->
                        FilterChip(
                            selected = project.musicMood == mood.name,
                            onClick = { onUpdateProjectSettings(project.id, mapOf("musicMood" to mood.name)) },
                            label = { Text(mood.label) }
                        )
                    }
                }
            }
        }

        // Action Buttons: Run AI Edit + Render Clean Aspect Export + Save/Share
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CyanGlowActionButton(
                    text = "AI Analyze & Auto-Edit Video",
                    icon = Icons.Default.AutoAwesome,
                    onClick = { onRunAiEdit(project, CreatorWorkflowMode.EDIT_VIDEO) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_run_ai_button")
                )

                GlassOutlineButton(
                    text = "Render Clean ${selectedAspect.ratioLabel} MP4 (Media3)",
                    icon = Icons.Default.Movie,
                    onClick = { onExportAspect(project, selectedAspect) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_render_aspect_button")
                )

                val exportedPath = when (selectedAspect) {
                    AspectRatioTarget.YOUTUBE_16_9 -> project.export16x9Path
                    AspectRatioTarget.REELS_9_16 -> project.export9x16Path
                    AspectRatioTarget.SQUARE_1_1 -> project.export1x1Path
                }
                if (exportedPath.isNotBlank()) {
                    GlassOutlineButton(
                        text = "Save to Gallery & Share Clean Video",
                        icon = Icons.Default.Share,
                        accentColor = StatusEmerald,
                        onClick = {
                            onSaveAndShare(
                                exportedPath,
                                project.title,
                                project.ytDescription.ifBlank { project.igCaption },
                                selectedAspect.ratioLabel
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_share_clean_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorToggleRow(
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
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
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
