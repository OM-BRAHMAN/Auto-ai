package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.SourceType
import com.example.data.model.SubtitleCue
import com.example.data.model.TrimSegment
import com.example.data.model.encodeSubtitlesJson
import com.example.data.model.encodeTrimSegmentsJson
import com.example.data.model.parseSubtitlesJson
import com.example.data.model.parseTrimSegmentsJson
import com.example.media.CoverOverlayDesign
import com.example.media.ThumbnailCanvasCompositor
import com.example.social.SocialLinkAnalyzer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StudioCoreUnitTest {

    @Test
    fun `subtitle and trim segment serialization roundtrips cleanly`() {
        val cues = listOf(
            SubtitleCue(startMs = 0L, endMs = 2400L, text = "Welcome back creators"),
            SubtitleCue(startMs = 2500L, endMs = 5200L, text = "Clean zero-watermark cut")
        )
        val decodedCues = parseSubtitlesJson(encodeSubtitlesJson(cues))
        assertEquals(cues, decodedCues)

        val trims = listOf(
            TrimSegment(startMs = 1500L, endMs = 14000L, label = "Main Highlight")
        )
        val decodedTrims = parseTrimSegmentsJson(encodeTrimSegmentsJson(trims))
        assertEquals(trims, decodedTrims)
    }

    @Test
    fun `link analyzer identifies instagram reel and enforces no-bypass policy`() = runBlocking {
        val result = SocialLinkAnalyzer.inspectAuthorizedLink("https://www.instagram.com/reel/C8xYz123AbC/")
        assertTrue(result.isSuccess)
        val info = result.getOrThrow()
        assertEquals(SourceType.INSTAGRAM_LINK, info.sourceType)
        assertEquals("C8xYz123AbC", info.mediaId)
        assertFalse(info.directMediaDownloadAllowed)
        assertTrue(info.policyNotice.contains("Prohibited", ignoreCase = true) || info.policyNotice.contains("Meta OAuth", ignoreCase = true))
    }

    @Test
    fun `link analyzer rejects invalid or empty URLs`() = runBlocking {
        assertTrue(SocialLinkAnalyzer.inspectAuthorizedLink("").isFailure)
        assertTrue(SocialLinkAnalyzer.inspectAuthorizedLink("https://example.com/random/video").isFailure)
    }

    @Test
    fun `thumbnail compositor renders exact 1280x720 YouTube and 1080x1920 Reel covers`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceBitmap = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(12, 24, 38))
        }

        val ytFile = ThumbnailCanvasCompositor.renderFinalCoverToFile(
            context = context,
            backgroundBitmap = sourceBitmap,
            design = CoverOverlayDesign(headlineText = "PRO STUDIO", badgeText = "4K CLEAN"),
            targetWidth = 1280,
            targetHeight = 720,
            outputFileName = "test_yt_cover"
        )
        assertTrue(ytFile.exists())
        val ytDecoded = BitmapFactory.decodeFile(ytFile.absolutePath)
        assertEquals(1280, ytDecoded.width)
        assertEquals(720, ytDecoded.height)

        val igFile = ThumbnailCanvasCompositor.renderFinalCoverToFile(
            context = context,
            backgroundBitmap = sourceBitmap,
            design = CoverOverlayDesign(headlineText = "REEL HOOK"),
            targetWidth = 1080,
            targetHeight = 1920,
            outputFileName = "test_ig_cover"
        )
        assertTrue(igFile.exists())
        val igDecoded = BitmapFactory.decodeFile(igFile.absolutePath)
        assertEquals(1080, igDecoded.width)
        assertEquals(1920, igDecoded.height)
    }

    @Test
    fun `story duration presets map cleanly to 10 second clip counts up to 10 min max`() {
        assertEquals(1, com.example.ai.StoryDurationPreset.SEC_10.clipCount)
        assertEquals(10, com.example.ai.StoryDurationPreset.SEC_10.totalSeconds)
        assertEquals(6, com.example.ai.StoryDurationPreset.MIN_1.clipCount)
        assertEquals(60, com.example.ai.StoryDurationPreset.MIN_1.totalSeconds)
        assertEquals(12, com.example.ai.StoryDurationPreset.MIN_2.clipCount)
        assertEquals(120, com.example.ai.StoryDurationPreset.MIN_2.totalSeconds)
        assertEquals(30, com.example.ai.StoryDurationPreset.MIN_5.clipCount)
        assertEquals(300, com.example.ai.StoryDurationPreset.MIN_5.totalSeconds)
        assertEquals(60, com.example.ai.StoryDurationPreset.MIN_10.clipCount)
        assertEquals(600, com.example.ai.StoryDurationPreset.MIN_10.totalSeconds)
    }
}
