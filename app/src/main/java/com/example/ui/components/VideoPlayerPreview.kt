package com.example.ui.components

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianSurface
import java.io.File

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerPreview(
    sourcePathOrUri: String,
    aspectRatio: Float = 16f / 9f,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resolvedUri = remember(sourcePathOrUri) {
        when {
            sourcePathOrUri.isBlank() -> null
            sourcePathOrUri.startsWith("/") -> Uri.fromFile(File(sourcePathOrUri))
            sourcePathOrUri.startsWith("content://") || sourcePathOrUri.startsWith("file://") ->
                Uri.parse(sourcePathOrUri)
            else -> null
        }
    }

    if (resolvedUri == null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio.coerceIn(0.5f, 2f))
                .clip(RoundedCornerShape(16.dp))
                .background(ObsidianSurface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Movie,
                contentDescription = "No local video preview",
                tint = ElectricCyan.copy(alpha = 0.5f)
            )
            Text(
                text = "Attach or render a local video file to preview",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(12.dp)
            )
        }
        return
    }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build()
    }

    LaunchedEffect(resolvedUri) {
        exoPlayer.setMediaItem(MediaItem.fromUri(resolvedUri))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = false
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio.coerceIn(0.5f, 2f))
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianSurface)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = true
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    player = exoPlayer
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
