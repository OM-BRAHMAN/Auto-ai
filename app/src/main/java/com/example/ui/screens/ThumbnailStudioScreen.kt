package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.AspectRatioTarget
import com.example.data.model.VideoProject
import com.example.media.CoverOverlayDesign
import com.example.media.CoverTextPalette
import com.example.ui.components.CyanGlowActionButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassOutlineButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PlasmaSky
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.CoverStudioState
import java.io.File

@Composable
fun ThumbnailStudioScreen(
    project: VideoProject?,
    coverState: CoverStudioState,
    onGenerateCover: (VideoProject, AspectRatioTarget, String) -> Unit,
    onSelectVariation: (Int) -> Unit,
    onBakeAndSave: (VideoProject, AspectRatioTarget, CoverOverlayDesign, Boolean) -> Unit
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
                    title = "AI Thumbnail & Cover Studio",
                    subtitle = "Select or upload a project on the Dashboard first."
                )
            }
        }
        return
    }

    var targetAspect by remember(project.id) { mutableStateOf(AspectRatioTarget.YOUTUBE_16_9) }
    var promptText by remember(project.id) {
        mutableStateOf("Futuristic high-contrast creator thumbnail for ${project.title}")
    }
    var headlineText by remember(project.id) {
        mutableStateOf(project.ytTitle.ifBlank { project.title }.take(34))
    }
    var badgeText by remember(project.id) { mutableStateOf(project.igCoverText.take(18)) }
    var selectedPalette by remember { mutableStateOf(CoverTextPalette.ELECTRIC_CYAN) }
    var verticalBias by remember { mutableFloatStateOf(0.68f) }
    var fontScale by remember { mutableFloatStateOf(1.0f) }

    val savedFilePath = if (targetAspect == AspectRatioTarget.REELS_9_16) {
        project.reelCoverPath
    } else {
        project.thumbnailPath
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "AI Thumbnail Studio",
                subtitle = "1280×720 YouTube & 1080×1920 Reel Covers",
                trailing = {
                    StatusPill(label = "NANO BANANA", accentColor = PlasmaSky)
                }
            )
        }

        // Format Selector
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = targetAspect == AspectRatioTarget.YOUTUBE_16_9,
                    onClick = { targetAspect = AspectRatioTarget.YOUTUBE_16_9 },
                    label = { Text("YouTube 1280×720") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = targetAspect == AspectRatioTarget.REELS_9_16,
                    onClick = { targetAspect = AspectRatioTarget.REELS_9_16 },
                    label = { Text("Instagram Reel 9:16") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Live Composite Preview Canvas
        item {
            val previewRatio = if (targetAspect == AspectRatioTarget.REELS_9_16) 9f / 16f else 16f / 9f
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(previewRatio)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianSurface),
                    contentAlignment = Alignment.Center
                ) {
                    when (coverState) {
                        is CoverStudioState.Loading -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = ElectricCyan)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Synthesizing cover art (30–60s)...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElectricCyan
                                )
                            }
                        }
                        is CoverStudioState.Ready -> {
                            val bmp = coverState.variations.getOrNull(coverState.selectedIndex)
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Generated cover variation",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                        else -> {
                            if (savedFilePath.isNotBlank() && File(savedFilePath).exists()) {
                                AsyncImage(
                                    model = File(savedFilePath),
                                    contentDescription = "Saved cover preview",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(
                                    text = "Generate AI background artwork below",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Live Scrim + Manual Text Overlay Preview
                    if (coverState !is CoverStudioState.Loading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            VoidBlack.copy(alpha = 0.7f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = if (verticalBias < 0.4f) Arrangement.Top
                            else if (verticalBias > 0.6f) Arrangement.Bottom
                            else Arrangement.Center
                        ) {
                            if (badgeText.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(selectedPalette.badgeColor),
                                    border = BorderStroke(1.dp, Color(selectedPalette.textColor))
                                ) {
                                    Text(
                                        text = badgeText,
                                        color = Color(selectedPalette.textColor),
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            if (headlineText.isNotBlank()) {
                                Text(
                                    text = headlineText,
                                    color = Color(selectedPalette.textColor),
                                    fontSize = (22f * fontScale).sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                if (coverState is CoverStudioState.Error) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = coverState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusCrimson
                    )
                }

                // Variation Strip
                if (coverState is CoverStudioState.Ready && coverState.variations.size > 1) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Variations (${coverState.variations.size})", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(coverState.variations) { idx, bmp ->
                            val selected = idx == coverState.selectedIndex
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) ElectricCyan else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .size(width = 96.dp, height = 58.dp)
                                    .clickable { onSelectVariation(idx) }
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Variation ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }

        // AI Variation Generator
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Generate Design Variation", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    label = { Text("Visual Art Prompt") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                CyanGlowActionButton(
                    text = if (coverState is CoverStudioState.Ready) "Generate Another Variation" else "Generate AI Cover",
                    icon = Icons.Default.AutoAwesome,
                    enabled = coverState !is CoverStudioState.Loading,
                    onClick = { onGenerateCover(project, targetAspect, promptText) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generate_thumbnail_button")
                )
            }
        }

        // Manual Overlay Editor
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Brush, null, tint = ElectricCyan)
                    Text("Manual Overlay Editor", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = headlineText,
                    onValueChange = { headlineText = it },
                    label = { Text("Headline Text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = badgeText,
                    onValueChange = { badgeText = it },
                    label = { Text("Optional Top Badge (e.g. 2026 GUIDE)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CoverTextPalette.entries.forEach { pal ->
                        FilterChip(
                            selected = selectedPalette == pal,
                            onClick = { selectedPalette = pal },
                            label = { Text(pal.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text("Text Position", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                Slider(
                    value = verticalBias,
                    onValueChange = { verticalBias = it },
                    valueRange = 0.2f..0.82f,
                    colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                )
                Text("Text Scale", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                Slider(
                    value = fontScale,
                    onValueChange = { fontScale = it },
                    valueRange = 0.7f..1.4f,
                    colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                )

                Spacer(modifier = Modifier.height(10.dp))
                val design = CoverOverlayDesign(
                    headlineText = headlineText,
                    badgeText = badgeText,
                    palette = selectedPalette,
                    verticalBias = verticalBias,
                    fontScale = fontScale
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassOutlineButton(
                        text = "Attach to Project",
                        icon = Icons.Default.Save,
                        onClick = { onBakeAndSave(project, targetAspect, design, false) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("attach_cover_button")
                    )
                    GlassOutlineButton(
                        text = "Export PNG",
                        icon = Icons.Default.Save,
                        accentColor = StatusEmerald,
                        onClick = { onBakeAndSave(project, targetAspect, design, true) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_cover_png_button")
                    )
                }
            }
        }
    }
}
