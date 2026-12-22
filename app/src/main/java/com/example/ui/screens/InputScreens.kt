package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.social.LinkInspectionResult
import com.example.ui.components.CyanGlowActionButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassOutlineButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.PlasmaSky
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.viewmodel.ProcessingStatus

@Composable
fun UploadVideoScreen(
    processingStatus: ProcessingStatus,
    onVideoUriSelected: (Uri) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onVideoUriSelected(uri)
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onVideoUriSelected(uri)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("upload_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ElectricCyan)
                }
                SectionHeader(
                    title = "Upload Video",
                    subtitle = "Zero-permission MP4, MOV, and WEBM ingestion"
                )
            }
        }

        if (processingStatus !is ProcessingStatus.Idle) {
            item {
                ProcessingStatusBanner(status = processingStatus, onDismiss = {})
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Icon(
                    imageVector = Icons.Default.VideoFile,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(36.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Select Source Footage",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Pick directly from your device Gallery via Android Photo Picker or browse Files (MP4, MOV, WEBM, MKV). Media3 Inspector extracts exact resolution, duration, and keyframes without storing copies on third-party servers.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))

                CyanGlowActionButton(
                    text = "Pick Video from Gallery",
                    icon = Icons.Default.CloudUpload,
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pick_video_gallery_button")
                )

                Spacer(modifier = Modifier.height(10.dp))

                GlassOutlineButton(
                    text = "Browse MP4 / MOV / WEBM Files",
                    icon = Icons.Default.FolderOpen,
                    onClick = {
                        documentPickerLauncher.launch(arrayOf("video/*"))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("browse_video_files_button")
                )
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                StatusPill(label = "ZERO WATERMARK PIPELINE", accentColor = StatusEmerald)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Every imported video is rendered locally with Jetpack Media3 Transformer. No OM logo, no AI badge, and no forced overlays are ever added to your final export.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun LinkImportScreen(
    inspection: LinkInspectionResult?,
    linkError: String?,
    onInspectUrl: (String) -> Unit,
    onCreateFromLink: (LinkInspectionResult) -> Unit,
    onAttachLocalFile: (Uri) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var urlInput by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAttachLocalFile(uri)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("link_import_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ElectricCyan)
                }
                SectionHeader(
                    title = "Authorized Link Import",
                    subtitle = "YouTube & Instagram URL detection"
                )
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Paste YouTube or Instagram Link",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    placeholder = { Text("https://youtube.com/watch?v=... or https://instagram.com/reel/...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedTextColor = MaterialTheme.colorScheme.onBackground,
                        unfocusedTextColor = MaterialTheme.colorScheme.onBackground
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("link_url_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                CyanGlowActionButton(
                    text = "Analyze Link",
                    icon = Icons.Default.Link,
                    onClick = { onInspectUrl(urlInput) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("analyze_link_button")
                )
            }
        }

        if (!linkError.isNullOrBlank()) {
            item {
                GlassCard(borderColor = StatusCrimson.copy(alpha = 0.6f)) {
                    Text(
                        text = linkError,
                        color = StatusCrimson,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        if (inspection != null) {
            item {
                GlassCard(
                    borderColor = ElectricCyan.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(label = inspection.sourceType.name, accentColor = PlasmaSky)
                        StatusPill(label = "ID: ${inspection.mediaId}", accentColor = ElectricCyan)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = inspection.detectedTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (inspection.authorName.isNotBlank()) {
                        Text(
                            text = "Channel / Creator: ${inspection.authorName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricCyan
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    GlassCard(borderColor = StatusAmber.copy(alpha = 0.55f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Policy, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(18.dp))
                            Text(
                                text = inspection.policyNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassOutlineButton(
                            text = "Save Link Project",
                            icon = Icons.Default.Link,
                            onClick = { onCreateFromLink(inspection) },
                            modifier = Modifier.weight(1f)
                        )
                        CyanGlowActionButton(
                            text = "Upload Original File",
                            icon = Icons.Default.CloudUpload,
                            onClick = {
                                picker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("attach_original_file_button")
                        )
                    }
                }
            }
        }
    }
}
