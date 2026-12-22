package com.example.viewmodel

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.firebase.findActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiFullStudioPlan
import com.example.ai.AiStoryProductionPlan
import com.example.ai.GeminiStudioService
import com.example.ai.StoryDurationPreset
import com.example.data.model.AccountType
import com.example.data.model.AspectRatioTarget
import com.example.data.model.ColorPreset
import com.example.data.model.ConnectedAccount
import com.example.data.model.ConnectionState
import com.example.data.model.CreatorPreferences
import com.example.data.model.MusicMood
import com.example.data.model.ProjectStatus
import com.example.data.model.PublishPlatform
import com.example.data.model.PublishPrivacy
import com.example.data.model.PublishStatus
import com.example.data.model.ScheduledPost
import com.example.data.model.SourceType
import com.example.data.model.SubtitleCue
import com.example.data.model.VideoProject
import com.example.data.model.encodeSubtitlesJson
import com.example.data.model.encodeTrimSegmentsJson
import com.example.data.repository.StudioRepository
import com.example.media.CoverOverlayDesign
import com.example.media.Media3RenderResult
import com.example.media.Media3VideoEngine
import com.example.media.MediaStoreExporter
import com.example.media.StoryPartSpec
import com.example.media.StoryRenderResult
import com.example.media.ThumbnailCanvasCompositor
import com.example.media.VideoEditConfig
import com.example.media.VideoInspectorHelper
import com.example.social.InstagramPublisher
import com.example.social.LinkInspectionResult
import com.example.social.LocalOAuthTokens
import com.example.social.OAuthTokenStore
import com.example.social.SocialLinkAnalyzer
import com.example.social.YouTubeAuthStepResult
import com.example.social.YouTubeChannelInfo
import com.example.social.YouTubePublisher
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class CreatorWorkflowMode {
    EDIT_VIDEO,
    PREPARE_YOUTUBE,
    PREPARE_INSTAGRAM,
    EDIT_AND_PUBLISH_EVERYWHERE
}

sealed interface StreamUiState<out T> {
    data object Loading : StreamUiState<Nothing>
    data class Success<T>(val data: T) : StreamUiState<T>
    data class Error(val message: String) : StreamUiState<Nothing>
}

sealed interface ProcessingStatus {
    data object Idle : ProcessingStatus
    data class Active(val stage: String, val progressPercent: Int) : ProcessingStatus
    data class Completed(val message: String) : ProcessingStatus
    data class Error(val message: String) : ProcessingStatus
}

sealed interface CoverStudioState {
    data object Idle : CoverStudioState
    data object Loading : CoverStudioState
    data class Ready(val variations: List<Bitmap>, val selectedIndex: Int) : CoverStudioState
    data class Error(val message: String) : CoverStudioState
}

data class PendingApprovalPackage(
    val project: VideoProject,
    val platform: PublishPlatform,
    val videoFilePath: String,
    val coverFilePath: String,
    val title: String,
    val descriptionOrCaption: String,
    val hashtags: List<String>,
    val tags: List<String>,
    val targetAccountLabel: String,
    val privacy: PublishPrivacy,
    val scheduledForEpochMs: Long?
)

enum class TerminalLevel { INFO, STEP, SUCCESS, WARN, ERROR, CMD }

data class FlowTerminalLine(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: String,
    val level: TerminalLevel,
    val text: String
)

data class FlowChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val badge: String? = null,
    val characterName: String? = null,
    val characterSummary: String? = null,
    val characterImagePath: String? = null,
    val partClipPaths: List<String> = emptyList(),
    val fullVideoPath: String? = null,
    val thumbnailPath: String? = null,
    val aspectRatio: AspectRatioTarget = AspectRatioTarget.REELS_9_16,
    val durationLabel: String = "",
    val projectId: String? = null
)

class StudioViewModel(
    private val repository: StudioRepository,
    private val geminiService: GeminiStudioService,
    private val mediaEngine: Media3VideoEngine,
    private val tokenStore: OAuthTokenStore,
    private val youtubePublisher: YouTubePublisher,
    private val instagramPublisher: InstagramPublisher,
    val currentUserId: String
) : ViewModel() {

    companion object {
        private const val TAG = "StudioViewModel"
        private const val STOP_TIMEOUT_MS = 5000L
    }

    val projectsState: StateFlow<StreamUiState<List<VideoProject>>> =
        repository.observeProjects(currentUserId)
            .map<List<VideoProject>, StreamUiState<List<VideoProject>>> { StreamUiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing projects", root)
                emit(StreamUiState.Error(root.message ?: "Failed to load projects"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StreamUiState.Loading)

    val schedulesState: StateFlow<StreamUiState<List<ScheduledPost>>> =
        repository.observeSchedules(currentUserId)
            .map<List<ScheduledPost>, StreamUiState<List<ScheduledPost>>> { StreamUiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(StreamUiState.Error((fsError ?: error).message ?: "Failed to load schedules"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StreamUiState.Loading)

    val accountsState: StateFlow<StreamUiState<List<ConnectedAccount>>> =
        repository.observeAccounts(currentUserId)
            .map<List<ConnectedAccount>, StreamUiState<List<ConnectedAccount>>> { StreamUiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(StreamUiState.Error((fsError ?: error).message ?: "Failed to load accounts"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StreamUiState.Loading)

    val preferencesState: StateFlow<CreatorPreferences> =
        repository.observePreferences(currentUserId)
            .map { it ?: CreatorPreferences(userId = currentUserId) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(CreatorPreferences(userId = currentUserId))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CreatorPreferences(userId = currentUserId))

    val oauthTokens: StateFlow<LocalOAuthTokens> = tokenStore.tokensFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LocalOAuthTokens())

    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()

    private val _processingStatus = MutableStateFlow<ProcessingStatus>(ProcessingStatus.Idle)
    val processingStatus: StateFlow<ProcessingStatus> = _processingStatus.asStateFlow()

    private val _uploadStatus = MutableStateFlow<ProcessingStatus>(ProcessingStatus.Idle)
    val uploadStatus: StateFlow<ProcessingStatus> = _uploadStatus.asStateFlow()

    private val _coverStudioState = MutableStateFlow<CoverStudioState>(CoverStudioState.Idle)
    val coverStudioState: StateFlow<CoverStudioState> = _coverStudioState.asStateFlow()

    private val _linkInspection = MutableStateFlow<LinkInspectionResult?>(null)
    val linkInspection: StateFlow<LinkInspectionResult?> = _linkInspection.asStateFlow()

    private val _linkError = MutableStateFlow<String?>(null)
    val linkError: StateFlow<String?> = _linkError.asStateFlow()

    private val _pendingApproval = MutableStateFlow<PendingApprovalPackage?>(null)
    val pendingApproval: StateFlow<PendingApprovalPackage?> = _pendingApproval.asStateFlow()

    private val _toastBanner = MutableStateFlow<String?>(null)
    val toastBanner: StateFlow<String?> = _toastBanner.asStateFlow()

    private val _selectedAspectRatio = MutableStateFlow(AspectRatioTarget.REELS_9_16)
    val selectedAspectRatio: StateFlow<AspectRatioTarget> = _selectedAspectRatio.asStateFlow()

    private val _selectedDurationPreset = MutableStateFlow(StoryDurationPreset.MIN_1)
    val selectedDurationPreset: StateFlow<StoryDurationPreset> = _selectedDurationPreset.asStateFlow()

    private val _autoConfirmYouTube = MutableStateFlow(true)
    val autoConfirmYouTube: StateFlow<Boolean> = _autoConfirmYouTube.asStateFlow()

    private val _flowMessages = MutableStateFlow<List<FlowChatMessage>>(emptyList())
    val flowMessages: StateFlow<List<FlowChatMessage>> = _flowMessages.asStateFlow()

    private val _terminalLogs = MutableStateFlow(
        listOf(
            FlowTerminalLine(timestamp = nowTime(), level = TerminalLevel.INFO, text = "OM Flow Terminal ready · Gemini + Nano Banana + Media3"),
            FlowTerminalLine(timestamp = nowTime(), level = TerminalLevel.INFO, text = "Mode: 10s-part character-anchored story stitching (10s to 10m max)"),
            FlowTerminalLine(timestamp = nowTime(), level = TerminalLevel.INFO, text = "Type a story prompt or /help for terminal commands.")
        )
    )
    val terminalLogs: StateFlow<List<FlowTerminalLine>> = _terminalLogs.asStateFlow()

    private val _isStoryPipelineRunning = MutableStateFlow(false)
    val isStoryPipelineRunning: StateFlow<Boolean> = _isStoryPipelineRunning.asStateFlow()

    // In-memory frame cache per projectId for fast AI analysis & timeline display
    private val frameCache = mutableMapOf<String, List<Pair<Long, Bitmap>>>()

    private var autoYouTubeAttempted = false

    private fun nowTime(): String =
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

    fun setComposerAspectRatio(aspect: AspectRatioTarget) {
        _selectedAspectRatio.value = aspect
        appendTerminalLog(TerminalLevel.INFO, "Format set -> ${aspect.ratioLabel} (${aspect.width}x${aspect.height})")
    }

    fun setComposerDuration(duration: StoryDurationPreset) {
        _selectedDurationPreset.value = duration
        appendTerminalLog(TerminalLevel.INFO, "Duration set -> ${duration.label} (${duration.clipCount} x 10s clips)")
    }

    fun setAutoConfirmYouTube(enabled: Boolean) {
        _autoConfirmYouTube.value = enabled
        appendTerminalLog(TerminalLevel.INFO, "Auto-confirm YouTube upload: ${if (enabled) "ON" else "OFF"}")
    }

    fun clearFlowChat() {
        _flowMessages.value = emptyList()
        appendTerminalLog(TerminalLevel.INFO, "Cleared Flow workspace conversation.")
    }

    fun appendTerminalLog(level: TerminalLevel, text: String) {
        val line = FlowTerminalLine(timestamp = nowTime(), level = level, text = text)
        _terminalLogs.value = (_terminalLogs.value + line).takeLast(140)
    }

    fun selectProject(projectId: String) {
        _selectedProjectId.value = projectId
    }

    fun clearBanner() {
        _toastBanner.value = null
    }

    fun clearProcessingStatus() {
        _processingStatus.value = ProcessingStatus.Idle
    }

    fun clearUploadStatus() {
        _uploadStatus.value = ProcessingStatus.Idle
    }

    fun isYouTubeOAuthConfigured(): Boolean = youtubePublisher.isOAuthConfigured()
    fun isMetaOAuthConfigured(): Boolean = instagramPublisher.isOAuthConfigured()

    fun currentProjectsList(): List<VideoProject> =
        (projectsState.value as? StreamUiState.Success)?.data.orEmpty()

    fun resolveActiveProject(): VideoProject? {
        val list = currentProjectsList()
        val selected = _selectedProjectId.value
        return list.firstOrNull { it.id == selected } ?: list.firstOrNull()
    }

    fun importLocalVideo(context: Context, uri: Uri, onImported: (String) -> Unit = {}) {
        viewModelScope.launch {
            _processingStatus.value = ProcessingStatus.Active("Inspecting video & sampling keyframes...", 15)
            try {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {
                    // Photo Picker URIs may not need or allow persistable permissions; safe to proceed
                }

                val summary = VideoInspectorHelper.inspectVideo(context, uri, frameSampleCount = 6)
                val res = repository.createProject(
                    userId = currentUserId,
                    title = summary.displayName.substringBeforeLast('.').ifBlank { "Creator Video" },
                    sourceType = SourceType.UPLOAD,
                    sourceUriOrUrl = uri.toString(),
                    durationMs = summary.durationMs,
                    sourceWidth = summary.width,
                    sourceHeight = summary.height
                )
                res.onSuccess { projectId ->
                    frameCache[projectId] = summary.sampledFrames
                    _selectedProjectId.value = projectId
                    _processingStatus.value = ProcessingStatus.Completed("Video imported (${summary.width}x${summary.height}).")
                    onImported(projectId)
                }.onFailure { err ->
                    _processingStatus.value = ProcessingStatus.Error(err.localizedMessage ?: "Failed to save project.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _processingStatus.value = ProcessingStatus.Error(e.localizedMessage ?: "Failed to inspect video.")
            }
        }
    }

    fun inspectLink(rawUrl: String) {
        viewModelScope.launch {
            _linkError.value = null
            _linkInspection.value = null
            val res = SocialLinkAnalyzer.inspectAuthorizedLink(rawUrl)
            res.onSuccess { info ->
                _linkInspection.value = info
            }.onFailure { err ->
                _linkError.value = err.localizedMessage ?: "Invalid link."
            }
        }
    }

    fun createProjectFromLink(inspection: LinkInspectionResult, onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.createProject(
                userId = currentUserId,
                title = inspection.detectedTitle,
                sourceType = inspection.sourceType,
                sourceUriOrUrl = inspection.normalizedUrl,
                durationMs = 0L,
                sourceWidth = 1920L,
                sourceHeight = 1080L
            )
            res.onSuccess { projectId ->
                _selectedProjectId.value = projectId
                _toastBanner.value = "Link metadata saved. Attach your original file to render clean MP4 exports."
                onCreated(projectId)
            }.onFailure { err ->
                _linkError.value = err.localizedMessage ?: "Failed to save link project."
            }
        }
    }

    fun attachLocalSourceToProject(context: Context, projectId: String, uri: Uri) {
        viewModelScope.launch {
            _processingStatus.value = ProcessingStatus.Active("Binding original video source...", 20)
            val summary = VideoInspectorHelper.inspectVideo(context, uri, frameSampleCount = 6)
            frameCache[projectId] = summary.sampledFrames
            repository.updateProjectFields(
                currentUserId,
                projectId,
                mapOf(
                    "sourceUriOrUrl" to uri.toString(),
                    "durationMs" to summary.durationMs,
                    "sourceWidth" to summary.width,
                    "sourceHeight" to summary.height,
                    "status" to ProjectStatus.IMPORTED.name
                )
            ).onSuccess {
                _processingStatus.value = ProcessingStatus.Completed("Original source attached (${summary.width}x${summary.height}).")
            }.onFailure { err ->
                _processingStatus.value = ProcessingStatus.Error(err.localizedMessage ?: "Failed to attach source.")
            }
        }
    }

    fun runOneClickWorkflow(
        context: Context,
        project: VideoProject,
        mode: CreatorWorkflowMode,
        creatorGoalNote: String = "",
        onReadyForReview: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val localUri = parseRenderableLocalUri(project.sourceUriOrUrl)
            if (localUri == null) {
                _processingStatus.value = ProcessingStatus.Error(
                    "This project only has a web link. Upload your original video file first (DRM/login bypass is disabled)."
                )
                return@launch
            }

            try {
                // Step 1: Ensure sampled keyframes exist
                _processingStatus.value = ProcessingStatus.Active("Sampling video frames & audio metadata...", 10)
                val frames = frameCache[project.id] ?: VideoInspectorHelper.inspectVideo(context, localUri, 6)
                    .also { frameCache[project.id] = it.sampledFrames }
                    .sampledFrames

                // Step 2: Gemini multimodal analysis + SEO copy + subtitles
                _processingStatus.value = ProcessingStatus.Active("Gemini AI analyzing scenes, cuts & SEO copy...", 28)
                repository.updateProjectFields(
                    currentUserId,
                    project.id,
                    mapOf("status" to ProjectStatus.ANALYZING.name)
                )

                val aiResult = geminiService.analyzeVideoAndGeneratePlan(
                    projectTitle = project.title,
                    sourceTypeLabel = project.sourceType,
                    durationMs = project.durationMs.coerceAtLeast(5000L),
                    width = project.sourceWidth,
                    height = project.sourceHeight,
                    sampledFrames = frames,
                    creatorGoalNote = creatorGoalNote
                )

                val plan: AiFullStudioPlan = aiResult.getOrElse { err ->
                    repository.updateProjectFields(
                        currentUserId,
                        project.id,
                        mapOf("status" to ProjectStatus.FAILED.name)
                    )
                    _processingStatus.value = ProcessingStatus.Error(
                        err.localizedMessage ?: "Gemini AI analysis failed."
                    )
                    return@launch
                }

                // Persist AI analysis to Firestore
                val updatedSubtitlesJson = encodeSubtitlesJson(plan.subtitles)
                val updatedTrimJson = encodeTrimSegmentsJson(plan.trimSegments)
                repository.updateProjectFields(
                    currentUserId,
                    project.id,
                    mapOf(
                        "editSummary" to plan.editSummary,
                        "colorPreset" to plan.colorPreset.name,
                        "musicMood" to plan.musicMood.name,
                        "introTitle" to plan.introTitle,
                        "outroCallToAction" to plan.outroCallToAction,
                        "subtitlesJson" to updatedSubtitlesJson,
                        "trimSegmentsJson" to updatedTrimJson,
                        "ytTitle" to plan.ytTitle,
                        "ytDescription" to plan.ytDescription,
                        "ytTags" to plan.ytTags,
                        "ytHashtags" to plan.ytHashtags,
                        "ytChapters" to plan.ytChapters,
                        "ytPinnedComment" to plan.ytPinnedComment,
                        "igCaption" to plan.igCaption,
                        "igHashtags" to plan.igHashtags,
                        "igShortDesc" to plan.igShortDesc,
                        "igCoverText" to plan.igCoverText,
                        "igEngagementCaption" to plan.igEngagementCaption
                    )
                )

                // Step 3: Render clean zero-watermark MP4(s) via Media3 Transformer
                val prefs = preferencesState.value
                val targets = when (mode) {
                    CreatorWorkflowMode.EDIT_VIDEO -> listOf(AspectRatioTarget.YOUTUBE_16_9)
                    CreatorWorkflowMode.PREPARE_YOUTUBE -> listOf(AspectRatioTarget.YOUTUBE_16_9)
                    CreatorWorkflowMode.PREPARE_INSTAGRAM -> listOf(AspectRatioTarget.REELS_9_16)
                    CreatorWorkflowMode.EDIT_AND_PUBLISH_EVERYWHERE -> listOf(
                        AspectRatioTarget.YOUTUBE_16_9,
                        AspectRatioTarget.REELS_9_16
                    )
                }

                val pathUpdates = mutableMapOf<String, Any>()
                for ((idx, aspect) in targets.withIndex()) {
                    val basePct = 42 + (idx * 24)
                    val renderRes = mediaEngine.exportCleanVideo(
                        config = VideoEditConfig(
                            projectId = project.id,
                            sourceUri = localUri,
                            targetAspect = aspect,
                            resolutionLabel = prefs.defaultExportResolution,
                            colorPreset = plan.colorPreset,
                            musicMood = plan.musicMood,
                            removePauses = project.removePauses,
                            enableSubtitles = project.enableSubtitles,
                            enableIntroOutro = project.enableIntroOutro,
                            enableAudioBoost = project.enableAudioBoost,
                            introTitle = plan.introTitle,
                            outroCta = plan.outroCallToAction,
                            trimSegments = plan.trimSegments,
                            subtitles = plan.subtitles
                        ),
                        onProgress = { pct ->
                            val scaled = basePct + ((pct * 22) / 100)
                            _processingStatus.value = ProcessingStatus.Active(
                                "Media3 rendering ${aspect.ratioLabel} (zero watermark)...",
                                scaled.coerceIn(42, 92)
                            )
                        }
                    )
                    when (renderRes) {
                        is Media3RenderResult.Success -> {
                            when (aspect) {
                                AspectRatioTarget.YOUTUBE_16_9 -> pathUpdates["export16x9Path"] = renderRes.outputFile.absolutePath
                                AspectRatioTarget.REELS_9_16 -> pathUpdates["export9x16Path"] = renderRes.outputFile.absolutePath
                                AspectRatioTarget.SQUARE_1_1 -> pathUpdates["export1x1Path"] = renderRes.outputFile.absolutePath
                            }
                        }
                        is Media3RenderResult.Failure -> {
                            repository.updateProjectFields(
                                currentUserId,
                                project.id,
                                mapOf("status" to ProjectStatus.FAILED.name)
                            )
                            _processingStatus.value = ProcessingStatus.Error(renderRes.message)
                            return@launch
                        }
                    }
                }

                // Step 4: Optional auto-thumbnail generation via Nano Banana when enabled
                if (prefs.autoGenerateThumbnails && mode != CreatorWorkflowMode.EDIT_VIDEO) {
                    _processingStatus.value = ProcessingStatus.Active("Synthesizing cover art with Nano Banana...", 94)
                    val thumbTarget = if (mode == CreatorWorkflowMode.PREPARE_INSTAGRAM) {
                        AspectRatioTarget.REELS_9_16
                    } else {
                        AspectRatioTarget.YOUTUBE_16_9
                    }
                    val coverRes = geminiService.generateCoverArtwork(
                        prompt = "Creator cover art for: ${plan.ytTitle}",
                        targetAspect = thumbTarget,
                        referenceFrame = frames.firstOrNull()?.second
                    )
                    coverRes.onSuccess { bmp ->
                        val baked = ThumbnailCanvasCompositor.renderFinalCoverToFile(
                            context = context,
                            backgroundBitmap = bmp,
                            design = CoverOverlayDesign(
                                headlineText = if (thumbTarget == AspectRatioTarget.REELS_9_16) plan.igCoverText else plan.ytTitle.take(36),
                                badgeText = ""
                            ),
                            targetWidth = if (thumbTarget == AspectRatioTarget.REELS_9_16) 1080 else 1280,
                            targetHeight = if (thumbTarget == AspectRatioTarget.REELS_9_16) 1920 else 720,
                            outputFileName = "${project.id}_${thumbTarget.name.lowercase()}_cover"
                        )
                        if (thumbTarget == AspectRatioTarget.REELS_9_16) {
                            pathUpdates["reelCoverPath"] = baked.absolutePath
                        } else {
                            pathUpdates["thumbnailPath"] = baked.absolutePath
                        }
                    }
                }

                pathUpdates["status"] = if (mode == CreatorWorkflowMode.EDIT_VIDEO) {
                    ProjectStatus.EDITED.name
                } else {
                    ProjectStatus.READY_TO_PUBLISH.name
                }
                repository.updateProjectFields(currentUserId, project.id, pathUpdates)

                _processingStatus.value = ProcessingStatus.Completed(
                    "Clean watermark-free export & AI package ready!"
                )
                onReadyForReview()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Workflow execution failed", e)
                _processingStatus.value = ProcessingStatus.Error(
                    e.localizedMessage ?: "Workflow failed."
                )
            }
        }
    }

    fun exportSpecificAspectRatio(
        context: Context,
        project: VideoProject,
        aspect: AspectRatioTarget
    ) {
        viewModelScope.launch {
            val localUri = parseRenderableLocalUri(project.sourceUriOrUrl) ?: run {
                _processingStatus.value = ProcessingStatus.Error("Attach a local video file first.")
                return@launch
            }
            _processingStatus.value = ProcessingStatus.Active("Rendering ${aspect.ratioLabel} watermark-free MP4...", 5)
            val result = mediaEngine.exportCleanVideo(
                config = VideoEditConfig(
                    projectId = project.id,
                    sourceUri = localUri,
                    targetAspect = aspect,
                    resolutionLabel = preferencesState.value.defaultExportResolution,
                    colorPreset = ColorPreset.fromRaw(project.colorPreset),
                    musicMood = MusicMood.fromRaw(project.musicMood),
                    removePauses = project.removePauses,
                    enableSubtitles = project.enableSubtitles,
                    enableIntroOutro = project.enableIntroOutro,
                    enableAudioBoost = project.enableAudioBoost,
                    introTitle = project.introTitle,
                    outroCta = project.outroCallToAction,
                    trimSegments = project.parsedTrimSegments(),
                    subtitles = project.parsedSubtitles()
                ),
                onProgress = { pct ->
                    _processingStatus.value = ProcessingStatus.Active("Rendering ${aspect.ratioLabel}...", pct)
                }
            )
            when (result) {
                is Media3RenderResult.Success -> {
                    val field = when (aspect) {
                        AspectRatioTarget.YOUTUBE_16_9 -> "export16x9Path"
                        AspectRatioTarget.REELS_9_16 -> "export9x16Path"
                        AspectRatioTarget.SQUARE_1_1 -> "export1x1Path"
                    }
                    repository.updateProjectFields(
                        currentUserId,
                        project.id,
                        mapOf(
                            field to result.outputFile.absolutePath,
                            "status" to ProjectStatus.EDITED.name
                        )
                    )
                    _processingStatus.value = ProcessingStatus.Completed(
                        "${aspect.ratioLabel} exported cleanly (${result.fileSizeBytes / 1024} KB)."
                    )
                }
                is Media3RenderResult.Failure -> {
                    _processingStatus.value = ProcessingStatus.Error(result.message)
                }
            }
        }
    }

    fun updateProjectSettings(projectId: String, updates: Map<String, Any>) {
        viewModelScope.launch {
            repository.updateProjectFields(currentUserId, projectId, updates)
                .onFailure { err -> _toastBanner.value = err.localizedMessage ?: "Failed to save edits." }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(currentUserId, projectId)
                .onSuccess { _toastBanner.value = "Project removed." }
                .onFailure { err -> _toastBanner.value = err.localizedMessage ?: "Failed to delete project." }
        }
    }

    fun generateCoverVariations(
        project: VideoProject,
        aspect: AspectRatioTarget,
        customPrompt: String
    ) {
        viewModelScope.launch {
            _coverStudioState.value = CoverStudioState.Loading
            val frames = frameCache[project.id].orEmpty()
            val prompt = customPrompt.ifBlank {
                "Dynamic creator thumbnail for ${project.ytTitle.ifBlank { project.title }}"
            }
            val result = geminiService.generateCoverArtwork(
                prompt = prompt,
                targetAspect = aspect,
                referenceFrame = frames.firstOrNull()?.second
            )
            result.onSuccess { bmp ->
                val existing = (_coverStudioState.value as? CoverStudioState.Ready)?.variations.orEmpty()
                val updated = existing + bmp
                _coverStudioState.value = CoverStudioState.Ready(
                    variations = updated,
                    selectedIndex = updated.lastIndex
                )
            }.onFailure { err ->
                _coverStudioState.value = CoverStudioState.Error(
                    err.localizedMessage ?: "Cover generation failed."
                )
            }
        }
    }

    fun selectCoverVariation(index: Int) {
        val current = _coverStudioState.value as? CoverStudioState.Ready ?: return
        if (index in current.variations.indices) {
            _coverStudioState.value = current.copy(selectedIndex = index)
        }
    }

    fun bakeAndSaveCover(
        context: Context,
        project: VideoProject,
        aspect: AspectRatioTarget,
        design: CoverOverlayDesign,
        saveToGallery: Boolean
    ) {
        val ready = _coverStudioState.value as? CoverStudioState.Ready
        val baseBitmap = ready?.variations?.getOrNull(ready.selectedIndex) ?: run {
            // If no AI variation yet, try existing saved cover file or first video frame
            val existingPath = if (aspect == AspectRatioTarget.REELS_9_16) project.reelCoverPath else project.thumbnailPath
            if (existingPath.isNotBlank() && File(existingPath).exists()) {
                BitmapFactory.decodeFile(existingPath)
            } else {
                frameCache[project.id]?.firstOrNull()?.second
            }
        }

        if (baseBitmap == null) {
            _toastBanner.value = "Generate a cover variation or import a video frame first."
            return
        }

        viewModelScope.launch {
            val targetW = if (aspect == AspectRatioTarget.REELS_9_16) 1080 else 1280
            val targetH = if (aspect == AspectRatioTarget.REELS_9_16) 1920 else 720
            val outFile = ThumbnailCanvasCompositor.renderFinalCoverToFile(
                context = context,
                backgroundBitmap = baseBitmap,
                design = design,
                targetWidth = targetW,
                targetHeight = targetH,
                outputFileName = "${project.id}_${aspect.name.lowercase()}_${System.currentTimeMillis()}"
            )
            val field = if (aspect == AspectRatioTarget.REELS_9_16) "reelCoverPath" else "thumbnailPath"
            repository.updateProjectFields(currentUserId, project.id, mapOf(field to outFile.absolutePath))
            if (saveToGallery) {
                MediaStoreExporter.saveImageToGallery(context, outFile, project.title)
                    .onSuccess { _toastBanner.value = "Saved ${targetW}x${targetH} cover to Pictures/OMVideoManager." }
                    .onFailure { err -> _toastBanner.value = err.localizedMessage ?: "Gallery save failed." }
            } else {
                _toastBanner.value = "Cover baked and attached to project."
            }
        }
    }

    fun requestPublishApproval(
        project: VideoProject,
        platform: PublishPlatform,
        privacy: PublishPrivacy,
        scheduledForEpochMs: Long?
    ) {
        val accounts = (accountsState.value as? StreamUiState.Success)?.data.orEmpty()
        val matchedAccount = accounts.firstOrNull { it.platform == platform.name }
        val videoPath = when (platform) {
            PublishPlatform.YOUTUBE -> project.export16x9Path.ifBlank { project.export9x16Path }
            PublishPlatform.INSTAGRAM -> project.export9x16Path.ifBlank { project.export1x1Path }
        }
        val coverPath = when (platform) {
            PublishPlatform.YOUTUBE -> project.thumbnailPath
            PublishPlatform.INSTAGRAM -> project.reelCoverPath.ifBlank { project.thumbnailPath }
        }
        val accountLabel = matchedAccount?.let { "${it.handle} (${it.connectionState})" }
            ?: if (platform == PublishPlatform.YOUTUBE) "Google YouTube (OAuth check)" else "Instagram Professional (OAuth check)"

        _pendingApproval.value = PendingApprovalPackage(
            project = project,
            platform = platform,
            videoFilePath = videoPath,
            coverFilePath = coverPath,
            title = if (platform == PublishPlatform.YOUTUBE) project.ytTitle.ifBlank { project.title } else project.igCoverText.ifBlank { project.title },
            descriptionOrCaption = if (platform == PublishPlatform.YOUTUBE) {
                buildString {
                    append(project.ytDescription)
                    if (project.ytChapters.isNotBlank()) {
                        append("\n\nChapters:\n").append(project.ytChapters)
                    }
                }
            } else {
                project.igCaption
            },
            hashtags = if (platform == PublishPlatform.YOUTUBE) project.ytHashtags else project.igHashtags,
            tags = if (platform == PublishPlatform.YOUTUBE) project.ytTags else emptyList(),
            targetAccountLabel = accountLabel,
            privacy = privacy,
            scheduledForEpochMs = scheduledForEpochMs
        )
    }

    fun dismissApproval() {
        _pendingApproval.value = null
    }

    fun approveAndPublish(context: Context, pkg: PendingApprovalPackage) {
        viewModelScope.launch {
            _pendingApproval.value = null
            val videoFile = File(pkg.videoFilePath)
            if (!videoFile.exists()) {
                _uploadStatus.value = ProcessingStatus.Error(
                    "No rendered MP4 found for ${pkg.platform.name}. Run the AI Editor export first."
                )
                return@launch
            }

            _uploadStatus.value = ProcessingStatus.Active("Creating approved release record...", 10)
            val schedIdRes = repository.createSchedule(
                currentUserId,
                ScheduledPost(
                    userId = currentUserId,
                    projectId = pkg.project.id,
                    projectTitle = pkg.title.take(140),
                    platform = pkg.platform.name,
                    privacyStatus = pkg.privacy.name,
                    scheduledForEpochMs = pkg.scheduledForEpochMs ?: System.currentTimeMillis(),
                    publishStatus = PublishStatus.APPROVED.name,
                    statusDetail = "Approved by creator",
                    approvedByCreator = true
                )
            )
            val schedId = schedIdRes.getOrNull().orEmpty()

            if (pkg.platform == PublishPlatform.YOUTUBE) {
                val activity = context.findActivity()
                val tokenResult = youtubePublisher.ensureFreshAccessToken(activity)
                if (tokenResult.isSuccess) {
                    _uploadStatus.value = ProcessingStatus.Active("Uploading to YouTube Data API v3...", 20)
                    val thumbFile = pkg.coverFilePath.takeIf { it.isNotBlank() }?.let { File(it) }
                    val fullDesc = buildString {
                        append(pkg.descriptionOrCaption)
                        if (pkg.hashtags.isNotEmpty()) {
                            append("\n\n").append(pkg.hashtags.joinToString(" "))
                        }
                    }
                    val uploadRes = youtubePublisher.uploadVideo(
                        videoFile = videoFile,
                        thumbnailFile = thumbFile,
                        title = pkg.title,
                        description = fullDesc,
                        tags = pkg.tags,
                        privacy = pkg.privacy,
                        scheduledEpochMs = pkg.scheduledForEpochMs,
                        onProgress = { pct ->
                            _uploadStatus.value = ProcessingStatus.Active("Uploading to YouTube...", pct)
                        }
                    )
                    uploadRes.onSuccess { res ->
                        if (schedId.isNotBlank()) {
                            repository.updateSchedule(
                                currentUserId,
                                schedId,
                                mapOf(
                                    "publishStatus" to PublishStatus.PUBLISHED.name,
                                    "remoteMediaId" to res.videoId,
                                    "remoteUrl" to res.watchUrl,
                                    "statusDetail" to if (res.thumbnailUploaded) "Published with custom thumbnail" else "Published to YouTube"
                                )
                            )
                        }
                        repository.updateProjectFields(
                            currentUserId,
                            pkg.project.id,
                            mapOf("status" to ProjectStatus.PUBLISHED.name)
                        )
                        _uploadStatus.value = ProcessingStatus.Completed("Published to YouTube: ${res.watchUrl}")
                    }.onFailure { err ->
                        if (schedId.isNotBlank()) {
                            repository.updateSchedule(
                                currentUserId,
                                schedId,
                                mapOf(
                                    "publishStatus" to PublishStatus.FAILED.name,
                                    "statusDetail" to (err.localizedMessage ?: "Upload failed").take(500)
                                )
                            )
                        }
                        _uploadStatus.value = ProcessingStatus.Error(err.localizedMessage ?: "YouTube API upload failed.")
                    }
                } else {
                    // Explicit limitation notice + clean Gallery + System Share fallback
                    val note = tokenResult.exceptionOrNull()?.localizedMessage?.let {
                        "$it Exported clean MP4 & launched System Share."
                    } ?: "YouTube channel not authorized yet. Exported clean MP4 & launched System Share."
                    MediaStoreExporter.saveVideoToGallery(context, videoFile, pkg.title)
                    if (schedId.isNotBlank()) {
                        repository.updateSchedule(
                            currentUserId,
                            schedId,
                            mapOf(
                                "publishStatus" to PublishStatus.EXPORTED_FALLBACK.name,
                                "statusDetail" to note.take(500)
                            )
                        )
                    }
                    _uploadStatus.value = ProcessingStatus.Completed(note)
                    MediaStoreExporter.launchSystemShareSheet(
                        context = context,
                        videoFile = videoFile,
                        captionText = "${pkg.title}\n\n${pkg.descriptionOrCaption}\n${pkg.hashtags.joinToString(" ")}",
                        targetPlatformName = "YouTube"
                    )
                }
            } else {
                // INSTAGRAM
                val tokens = oauthTokens.value
                if (tokens.instagramAccessToken.isNotBlank() &&
                    tokens.instagramUserId.isNotBlank() &&
                    instagramPublisher.isOAuthConfigured()
                ) {
                    _uploadStatus.value = ProcessingStatus.Active("Publishing Reel via Instagram Graph API...", 15)
                    val fullCaption = buildString {
                        append(pkg.descriptionOrCaption)
                        if (pkg.hashtags.isNotEmpty()) {
                            append("\n\n").append(pkg.hashtags.joinToString(" "))
                        }
                    }
                    val igRes = instagramPublisher.publishReel(
                        videoFile = videoFile,
                        caption = fullCaption,
                        onProgress = { pct ->
                            _uploadStatus.value = ProcessingStatus.Active("Instagram Reels processing...", pct)
                        }
                    )
                    igRes.onSuccess { res ->
                        if (schedId.isNotBlank()) {
                            repository.updateSchedule(
                                currentUserId,
                                schedId,
                                mapOf(
                                    "publishStatus" to PublishStatus.PUBLISHED.name,
                                    "remoteMediaId" to res.mediaId,
                                    "statusDetail" to "Published Reel (${res.statusCode})"
                                )
                            )
                        }
                        repository.updateProjectFields(
                            currentUserId,
                            pkg.project.id,
                            mapOf("status" to ProjectStatus.PUBLISHED.name)
                        )
                        _uploadStatus.value = ProcessingStatus.Completed("Published Instagram Reel (ID: ${res.mediaId}).")
                    }.onFailure { err ->
                        if (schedId.isNotBlank()) {
                            repository.updateSchedule(
                                currentUserId,
                                schedId,
                                mapOf(
                                    "publishStatus" to PublishStatus.FAILED.name,
                                    "statusDetail" to (err.localizedMessage ?: "Reel publish failed").take(500)
                                )
                            )
                        }
                        _uploadStatus.value = ProcessingStatus.Error(err.localizedMessage ?: "Instagram Graph API failed.")
                    }
                } else {
                    val note = when {
                        !instagramPublisher.isOAuthConfigured() ->
                            "META_APP_ID is not configured in AI Studio Secrets. Saved clean 9:16 MP4 & opened System Share."
                        tokens.instagramAccessToken.isNotBlank() && tokens.instagramUserId.isBlank() ->
                            "Instagram Graph API only supports Professional (Business/Creator) accounts linked to a Facebook Page. Saved clean MP4 & opened Share Sheet."
                        else ->
                            "Connect a Professional Instagram account via Meta OAuth, or post directly via System Share."
                    }
                    MediaStoreExporter.saveVideoToGallery(context, videoFile, pkg.title)
                    if (schedId.isNotBlank()) {
                        repository.updateSchedule(
                            currentUserId,
                            schedId,
                            mapOf(
                                "publishStatus" to PublishStatus.EXPORTED_FALLBACK.name,
                                "statusDetail" to note.take(500)
                            )
                        )
                    }
                    _uploadStatus.value = ProcessingStatus.Completed(note)
                    MediaStoreExporter.launchSystemShareSheet(
                        context = context,
                        videoFile = videoFile,
                        captionText = "${pkg.descriptionOrCaption}\n\n${pkg.hashtags.joinToString(" ")}",
                        targetPlatformName = "Instagram Reels"
                    )
                }
            }
        }
    }

    fun exportToGalleryAndShare(context: Context, filePath: String, title: String, caption: String, platformLabel: String) {
        viewModelScope.launch {
            val file = File(filePath)
            if (!file.exists()) {
                _toastBanner.value = "Exported file not found. Render the video first."
                return@launch
            }
            MediaStoreExporter.saveVideoToGallery(context, file, title)
                .onSuccess { _toastBanner.value = "Saved clean MP4 to Movies/OMVideoManager." }
                .onFailure { _toastBanner.value = "Opening Share Sheet..." }
            MediaStoreExporter.launchSystemShareSheet(context, file, caption, platformLabel)
        }
    }

    fun shouldAutoConnectYouTube(accounts: List<ConnectedAccount>, tokens: LocalOAuthTokens): Boolean {
        if (autoYouTubeAttempted) return false
        val ytAccount = accounts.firstOrNull { it.platform == PublishPlatform.YOUTUBE.name }
        if (ytAccount?.connectionState == ConnectionState.DISCONNECTED.name) return false
        val tokenValid = tokens.youtubeAccessToken.isNotBlank() &&
            System.currentTimeMillis() < (tokens.youtubeExpiresAtMs - 60_000L)
        return ytAccount?.connectionState != ConnectionState.CONNECTED.name || !tokenValid
    }

    fun connectYouTubeWithGoogleAccount(
        activity: Activity?,
        onNeedsConsent: (IntentSender) -> Unit,
        isAutoOnLogin: Boolean = false
    ) {
        autoYouTubeAttempted = true
        viewModelScope.launch {
            if (activity != null && youtubePublisher.isGoogleAccountAuthAvailable()) {
                when (val step = youtubePublisher.authorizeWithGoogleAccount(activity)) {
                    is YouTubeAuthStepResult.Connected -> {
                        saveConnectedYouTubeChannel(step.channel)
                        if (!isAutoOnLogin) {
                            _toastBanner.value = "Connected YouTube channel: ${step.channel.title}"
                        }
                    }
                    is YouTubeAuthStepResult.NeedsUserConsent -> {
                        onNeedsConsent(step.intentSender)
                    }
                    is YouTubeAuthStepResult.Error -> {
                        if (!step.cancelled) {
                            repository.upsertAccount(
                                currentUserId,
                                "youtube_primary",
                                ConnectedAccount(
                                    userId = currentUserId,
                                    platform = PublishPlatform.YOUTUBE.name,
                                    handle = "YouTube Channel",
                                    accountType = AccountType.YOUTUBE_CHANNEL.name,
                                    connectionState = ConnectionState.OAUTH_UNCONFIGURED.name,
                                    capabilityNote = step.message
                                )
                            )
                            if (!isAutoOnLogin) {
                                _toastBanner.value = step.message
                            }
                        }
                    }
                }
                return@launch
            }

            // Fallback to custom web client PKCE flow only if configured
            youtubePublisher.launchOAuthFlow().onFailure { err ->
                repository.upsertAccount(
                    currentUserId,
                    "youtube_primary",
                    ConnectedAccount(
                        userId = currentUserId,
                        platform = PublishPlatform.YOUTUBE.name,
                        handle = "YouTube Setup Needed",
                        accountType = AccountType.YOUTUBE_CHANNEL.name,
                        connectionState = ConnectionState.OAUTH_UNCONFIGURED.name,
                        capabilityNote = err.localizedMessage ?: "Sign in with a Google account to connect YouTube."
                    )
                )
                if (!isAutoOnLogin) {
                    _toastBanner.value = err.localizedMessage
                }
            }
        }
    }

    fun handleYouTubeConsentResult(activity: Activity, data: Intent?) {
        viewModelScope.launch {
            when (val step = youtubePublisher.handleGoogleAuthorizationResult(activity, data)) {
                is YouTubeAuthStepResult.Connected -> {
                    saveConnectedYouTubeChannel(step.channel)
                    _toastBanner.value = "YouTube channel connected: ${step.channel.title}"
                }
                is YouTubeAuthStepResult.NeedsUserConsent -> Unit
                is YouTubeAuthStepResult.Error -> {
                    if (!step.cancelled) {
                        repository.upsertAccount(
                            currentUserId,
                            "youtube_primary",
                            ConnectedAccount(
                                userId = currentUserId,
                                platform = PublishPlatform.YOUTUBE.name,
                                handle = "YouTube Channel",
                                accountType = AccountType.YOUTUBE_CHANNEL.name,
                                connectionState = ConnectionState.OAUTH_UNCONFIGURED.name,
                                capabilityNote = step.message
                            )
                        )
                        _toastBanner.value = step.message
                    }
                }
            }
        }
    }

    private suspend fun saveConnectedYouTubeChannel(info: YouTubeChannelInfo) {
        repository.upsertAccount(
            currentUserId,
            "youtube_primary",
            ConnectedAccount(
                userId = currentUserId,
                platform = PublishPlatform.YOUTUBE.name,
                handle = info.customHandle.ifBlank { info.title },
                accountType = AccountType.YOUTUBE_CHANNEL.name,
                connectionState = ConnectionState.CONNECTED.name,
                capabilityNote = "Connected via Google Account (${info.videoCount} videos).",
                subscribersOrFollowers = info.subscriberCount,
                totalViews = info.viewCount
            )
        )
    }

    fun connectInstagramOAuth() {
        viewModelScope.launch {
            instagramPublisher.launchMetaOAuthFlow().onFailure { err ->
                repository.upsertAccount(
                    currentUserId,
                    "instagram_primary",
                    ConnectedAccount(
                        userId = currentUserId,
                        platform = PublishPlatform.INSTAGRAM.name,
                        handle = "Instagram OAuth Setup Needed",
                        accountType = AccountType.IG_BUSINESS.name,
                        connectionState = ConnectionState.OAUTH_UNCONFIGURED.name,
                        capabilityNote = err.localizedMessage ?: "Configure META_APP_ID in Secrets."
                    )
                )
                _toastBanner.value = err.localizedMessage
            }
        }
    }

    fun handleOAuthCallbackUri(uri: Uri) {
        val state = uri.getQueryParameter("state").orEmpty()
        val code = uri.getQueryParameter("code").orEmpty()
        val fragment = uri.fragment.orEmpty()
        val accessTokenFromFragment = Regex("access_token=([^&]+)").find(fragment)?.groupValues?.getOrNull(1).orEmpty()

        viewModelScope.launch {
            if (state == "yt_oauth" && code.isNotBlank()) {
                youtubePublisher.handleAuthRedirect(code)
                    .onSuccess { info ->
                        repository.upsertAccount(
                            currentUserId,
                            "youtube_primary",
                            ConnectedAccount(
                                userId = currentUserId,
                                platform = PublishPlatform.YOUTUBE.name,
                                handle = info.customHandle.ifBlank { info.title },
                                accountType = AccountType.YOUTUBE_CHANNEL.name,
                                connectionState = ConnectionState.CONNECTED.name,
                                capabilityNote = "YouTube Data API v3 OAuth connected (${info.videoCount} videos).",
                                subscribersOrFollowers = info.subscriberCount,
                                totalViews = info.viewCount
                            )
                        )
                        _toastBanner.value = "Connected YouTube channel: ${info.title}"
                    }
                    .onFailure { err ->
                        _toastBanner.value = err.localizedMessage ?: "YouTube OAuth failed."
                    }
            } else if ((state == "ig_oauth" || accessTokenFromFragment.isNotBlank()) && accessTokenFromFragment.isNotBlank()) {
                instagramPublisher.handleAccessTokenRedirect(accessTokenFromFragment)
                    .onSuccess { info ->
                        repository.upsertAccount(
                            currentUserId,
                            "instagram_primary",
                            ConnectedAccount(
                                userId = currentUserId,
                                platform = PublishPlatform.INSTAGRAM.name,
                                handle = info.username,
                                accountType = info.accountType,
                                connectionState = if (info.isPublishingSupported) {
                                    ConnectionState.CONNECTED.name
                                } else {
                                    ConnectionState.UNSUPPORTED_ACCOUNT.name
                                },
                                capabilityNote = info.limitationReason,
                                subscribersOrFollowers = info.followersCount,
                                totalViews = info.mediaCount
                            )
                        )
                        _toastBanner.value = info.limitationReason
                    }
                    .onFailure { err ->
                        _toastBanner.value = err.localizedMessage ?: "Instagram OAuth failed."
                    }
            }
        }
    }

    fun disconnectPlatform(platform: PublishPlatform, activity: Activity? = null) {
        viewModelScope.launch {
            if (platform == PublishPlatform.YOUTUBE) {
                youtubePublisher.revokeGoogleYouTubeAccess(activity)
                repository.upsertAccount(
                    currentUserId,
                    "youtube_primary",
                    ConnectedAccount(
                        userId = currentUserId,
                        platform = PublishPlatform.YOUTUBE.name,
                        handle = "Disconnected",
                        accountType = AccountType.YOUTUBE_CHANNEL.name,
                        connectionState = ConnectionState.DISCONNECTED.name,
                        capabilityNote = "Disconnected by creator."
                    )
                )
            } else {
                tokenStore.clearInstagram()
                repository.upsertAccount(
                    currentUserId,
                    "instagram_primary",
                    ConnectedAccount(
                        userId = currentUserId,
                        platform = PublishPlatform.INSTAGRAM.name,
                        handle = "Disconnected",
                        accountType = AccountType.IG_BUSINESS.name,
                        connectionState = ConnectionState.DISCONNECTED.name,
                        capabilityNote = "Disconnected by creator."
                    )
                )
            }
        }
    }

    fun clearTokensOnSignOut() {
        viewModelScope.launch {
            tokenStore.clearYouTube()
            tokenStore.clearInstagram()
        }
    }

    fun runAiStoryFlowPipeline(
        context: Context,
        prompt: String,
        duration: StoryDurationPreset = _selectedDurationPreset.value,
        aspect: AspectRatioTarget = _selectedAspectRatio.value,
        confirmYouTubeUpload: Boolean = _autoConfirmYouTube.value
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) return
        if (_isStoryPipelineRunning.value) {
            _toastBanner.value = "A story render is already running. Check live terminal progress."
            return
        }

        val lowerPrompt = cleanPrompt.lowercase()
        val wantsYouTube = confirmYouTubeUpload ||
            listOf("youtube", "yt", "upload", "daal", "post", "publish", "thumbnail", "channel")
                .any { it in lowerPrompt }

        _flowMessages.value = _flowMessages.value + FlowChatMessage(
            isUser = true,
            text = cleanPrompt,
            badge = "${aspect.ratioLabel} · ${duration.label} (${duration.clipCount}x10s)",
            aspectRatio = aspect,
            durationLabel = duration.label
        )
        appendTerminalLog(TerminalLevel.CMD, "flow --ratio ${aspect.ratioLabel} --duration ${duration.shortLabel} --parts ${duration.clipCount} \"$cleanPrompt\"")

        viewModelScope.launch {
            _isStoryPipelineRunning.value = true
            try {
                // Step 1: Character & Storyboard plan
                _processingStatus.value = ProcessingStatus.Active(
                    "Creating character & ${duration.clipCount} x 10s storyboard...",
                    8
                )
                appendTerminalLog(TerminalLevel.STEP, "[1/5] Designing protagonist & ${duration.clipCount} x 10s beats...")

                val planRes = geminiService.generateStoryProductionPlan(
                    userPrompt = cleanPrompt,
                    duration = duration,
                    aspectRatio = aspect
                )
                val plan: AiStoryProductionPlan = planRes.getOrElse { err ->
                    val msg = err.localizedMessage ?: "Failed to generate story script."
                    appendTerminalLog(TerminalLevel.ERROR, "[ERR] Story plan failed: $msg")
                    _processingStatus.value = ProcessingStatus.Error(msg)
                    _flowMessages.value = _flowMessages.value + FlowChatMessage(
                        isUser = false,
                        text = "Could not build story plan: $msg",
                        badge = "Error"
                    )
                    return@launch
                }

                appendTerminalLog(
                    TerminalLevel.SUCCESS,
                    "[CHAR] Protagonist '${plan.characterName}' · ${plan.scenes.size} x 10s scenes ready."
                )

                // Step 2: Generate Character Reference Sheet
                _processingStatus.value = ProcessingStatus.Active(
                    "Generating character sheet for ${plan.characterName}...",
                    18
                )
                appendTerminalLog(TerminalLevel.STEP, "[2/5] Rendering character reference sheet (${aspect.ratioLabel})...")
                val charBmpRes = geminiService.generateCharacterSheet(plan.characterSheetPrompt, aspect)
                val charBitmap = charBmpRes.getOrNull()
                val charFile = if (charBitmap != null) {
                    saveBitmapToAppFiles(context, "story_frames", "char_${System.currentTimeMillis()}", charBitmap)
                } else {
                    null
                }
                if (charFile != null) {
                    appendTerminalLog(TerminalLevel.SUCCESS, "[CHAR] Saved character sheet -> ${charFile.name}")
                } else {
                    appendTerminalLog(TerminalLevel.WARN, "[CHAR] Character image skipped; continuing with scene frames.")
                }

                _flowMessages.value = _flowMessages.value + FlowChatMessage(
                    isUser = false,
                    text = "Character & Storyboard locked: ${plan.title}",
                    badge = "${plan.scenes.size} x 10s Parts",
                    characterName = plan.characterName,
                    characterSummary = plan.characterSummary.ifBlank { plan.characterSheetPrompt.take(140) },
                    characterImagePath = charFile?.absolutePath,
                    aspectRatio = aspect,
                    durationLabel = duration.label
                )

                // Step 3: Character-anchored scene keyframes
                val totalScenes = plan.scenes.size.coerceAtLeast(1)
                val distinctKeyframes = if (totalScenes <= 6) totalScenes else 10
                val generatedFrames = mutableListOf<File>()
                val batchStamp = System.currentTimeMillis()

                for (k in 0 until distinctKeyframes) {
                    val mappedIdx = ((k * totalScenes) / distinctKeyframes).coerceIn(0, totalScenes - 1)
                    val scene = plan.scenes[mappedIdx]
                    val pct = 22 + ((k * 20) / distinctKeyframes.coerceAtLeast(1))
                    _processingStatus.value = ProcessingStatus.Active(
                        "Generating scene artwork ${k + 1}/$distinctKeyframes...",
                        pct
                    )
                    appendTerminalLog(
                        TerminalLevel.STEP,
                        "[3/5] Frame ${k + 1}/$distinctKeyframes (Part ${scene.partIndex}): ${scene.narrationSubtitle.take(42)}"
                    )
                    val frameRes = geminiService.generateSceneKeyframe(
                        scenePrompt = scene.visualPrompt,
                        characterReference = charBitmap,
                        aspect = aspect
                    )
                    val bmp = frameRes.getOrNull() ?: charBitmap
                    if (bmp != null) {
                        val saved = saveBitmapToAppFiles(
                            context,
                            "story_frames",
                            "scene_${batchStamp}_${k + 1}",
                            bmp
                        )
                        generatedFrames.add(saved)
                    }
                }

                if (generatedFrames.isEmpty()) {
                    val fallbackBmp = ThumbnailCanvasCompositor.let {
                        Bitmap.createBitmap(aspect.width / 2, aspect.height / 2, Bitmap.Config.ARGB_8888).apply {
                            eraseColor(android.graphics.Color.rgb(26, 25, 21))
                        }
                    }
                    generatedFrames.add(saveBitmapToAppFiles(context, "story_frames", "fallback_$batchStamp", fallbackBmp))
                }

                val partSpecs = plan.scenes.mapIndexed { idx, scene ->
                    val frameIdx = ((idx * generatedFrames.size) / totalScenes).coerceIn(0, generatedFrames.lastIndex)
                    StoryPartSpec(
                        partIndex = scene.partIndex,
                        imageFile = generatedFrames[frameIdx],
                        durationMs = 10_000L,
                        subtitleText = scene.narrationSubtitle,
                        cameraMotion = scene.cameraMotion
                    )
                }

                // Step 4: Render 10s parts & stitch into 1 clean zero-watermark MP4
                val tempProjectKey = "flow_${batchStamp}"
                appendTerminalLog(TerminalLevel.STEP, "[4/5] Media3 rendering 10s clips & stitching ${duration.totalSeconds}s master MP4...")
                val renderRes = mediaEngine.renderStoryClipsAndStitch(
                    projectId = tempProjectKey,
                    parts = partSpecs,
                    targetAspect = aspect,
                    resolutionLabel = preferencesState.value.defaultExportResolution,
                    colorPreset = plan.colorPreset,
                    musicMood = plan.musicMood,
                    onPartCompleted = { partNum, file ->
                        appendTerminalLog(
                            TerminalLevel.SUCCESS,
                            "[CLIP] Part $partNum (10s) rendered (${file.length() / 1024} KB)"
                        )
                    },
                    onProgress = { stage, pct ->
                        _processingStatus.value = ProcessingStatus.Active(stage, pct.coerceIn(42, 92))
                    }
                )

                val stitchedSuccess = when (renderRes) {
                    is StoryRenderResult.Success -> renderRes
                    is StoryRenderResult.Failure -> {
                        appendTerminalLog(TerminalLevel.ERROR, "[MEDIA3] Failed: ${renderRes.message}")
                        _processingStatus.value = ProcessingStatus.Error(renderRes.message)
                        _flowMessages.value = _flowMessages.value + FlowChatMessage(
                            isUser = false,
                            text = "Video stitching failed: ${renderRes.message}",
                            badge = "Render Error"
                        )
                        return@launch
                    }
                }

                appendTerminalLog(
                    TerminalLevel.SUCCESS,
                    "[STITCH] Full ${stitchedSuccess.totalDurationMs / 1000}s clean MP4 ready (${stitchedSuccess.fullVideoFile.length() / 1024} KB, zero watermark)."
                )

                // Step 5: Generate Thumbnail (1280x720 for YouTube & 1080x1920 when 9:16)
                _processingStatus.value = ProcessingStatus.Active("Crafting YouTube thumbnail & cover art...", 95)
                appendTerminalLog(TerminalLevel.STEP, "[5/5] Generating thumbnail & SEO metadata...")

                val ytThumbAspect = AspectRatioTarget.YOUTUBE_16_9
                val thumbArtRes = geminiService.generateCoverArtwork(
                    prompt = plan.thumbnailPrompt,
                    targetAspect = ytThumbAspect,
                    referenceFrame = charBitmap
                )
                val ytThumbBmp = thumbArtRes.getOrNull() ?: charBitmap ?: Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(android.graphics.Color.rgb(28, 24, 22))
                }
                val bakedYtThumb = ThumbnailCanvasCompositor.renderFinalCoverToFile(
                    context = context,
                    backgroundBitmap = ytThumbBmp,
                    design = CoverOverlayDesign(
                        headlineText = plan.thumbnailHeadline.ifBlank { plan.title.take(28) },
                        badgeText = ""
                    ),
                    targetWidth = 1280,
                    targetHeight = 720,
                    outputFileName = "${tempProjectKey}_yt_thumb"
                )
                val bakedReelCoverPath = if (aspect == AspectRatioTarget.REELS_9_16) {
                    val igBmp = geminiService.generateCoverArtwork(
                        prompt = plan.thumbnailPrompt,
                        targetAspect = AspectRatioTarget.REELS_9_16,
                        referenceFrame = charBitmap
                    ).getOrNull() ?: ytThumbBmp
                    ThumbnailCanvasCompositor.renderFinalCoverToFile(
                        context = context,
                        backgroundBitmap = igBmp,
                        design = CoverOverlayDesign(
                            headlineText = plan.thumbnailHeadline.ifBlank { plan.title.take(22) },
                            badgeText = ""
                        ),
                        targetWidth = 1080,
                        targetHeight = 1920,
                        outputFileName = "${tempProjectKey}_reel_cover"
                    ).absolutePath
                } else {
                    ""
                }

                // Step 6: Save VideoProject in Firestore
                val subtitleCues = plan.scenes.mapIndexed { idx, scene ->
                    val startMs = idx * 10_000L + 300L
                    SubtitleCue(startMs = startMs, endMs = startMs + 9_400L, text = scene.narrationSubtitle)
                }
                val createRes = repository.createProject(
                    userId = currentUserId,
                    title = plan.title,
                    sourceType = SourceType.UPLOAD,
                    sourceUriOrUrl = Uri.fromFile(stitchedSuccess.fullVideoFile).toString(),
                    durationMs = stitchedSuccess.totalDurationMs,
                    sourceWidth = aspect.width.toLong(),
                    sourceHeight = aspect.height.toLong()
                )
                val projectId = createRes.getOrElse { err ->
                    appendTerminalLog(TerminalLevel.ERROR, "[FIRESTORE] Failed saving project: ${err.localizedMessage}")
                    _processingStatus.value = ProcessingStatus.Error(err.localizedMessage ?: "Failed to save story project.")
                    return@launch
                }

                val pathField = when (aspect) {
                    AspectRatioTarget.YOUTUBE_16_9 -> "export16x9Path"
                    AspectRatioTarget.REELS_9_16 -> "export9x16Path"
                    AspectRatioTarget.SQUARE_1_1 -> "export1x1Path"
                }
                val updates = mutableMapOf<String, Any>(
                    pathField to stitchedSuccess.fullVideoFile.absolutePath,
                    "thumbnailPath" to bakedYtThumb.absolutePath,
                    "reelCoverPath" to bakedReelCoverPath,
                    "editSummary" to "AI Story Flow (${duration.clipCount} x 10s parts) · Character: ${plan.characterName}",
                    "colorPreset" to plan.colorPreset.name,
                    "musicMood" to plan.musicMood.name,
                    "ytTitle" to plan.ytTitle,
                    "ytDescription" to plan.ytDescription,
                    "ytTags" to plan.ytTags,
                    "ytHashtags" to plan.ytHashtags,
                    "ytChapters" to plan.ytChapters,
                    "igCaption" to plan.igCaption,
                    "igHashtags" to plan.igHashtags,
                    "igCoverText" to plan.thumbnailHeadline,
                    "subtitlesJson" to encodeSubtitlesJson(subtitleCues),
                    "status" to ProjectStatus.READY_TO_PUBLISH.name
                )
                repository.updateProjectFields(currentUserId, projectId, updates)
                _selectedProjectId.value = projectId

                val savedProject = VideoProject(
                    id = projectId,
                    userId = currentUserId,
                    title = plan.title,
                    sourceType = SourceType.UPLOAD.name,
                    sourceUriOrUrl = Uri.fromFile(stitchedSuccess.fullVideoFile).toString(),
                    durationMs = stitchedSuccess.totalDurationMs,
                    sourceWidth = aspect.width.toLong(),
                    sourceHeight = aspect.height.toLong(),
                    status = ProjectStatus.READY_TO_PUBLISH.name,
                    editSummary = updates["editSummary"] as String,
                    colorPreset = plan.colorPreset.name,
                    musicMood = plan.musicMood.name,
                    export16x9Path = if (aspect == AspectRatioTarget.YOUTUBE_16_9) stitchedSuccess.fullVideoFile.absolutePath else "",
                    export9x16Path = if (aspect == AspectRatioTarget.REELS_9_16) stitchedSuccess.fullVideoFile.absolutePath else "",
                    export1x1Path = if (aspect == AspectRatioTarget.SQUARE_1_1) stitchedSuccess.fullVideoFile.absolutePath else "",
                    thumbnailPath = bakedYtThumb.absolutePath,
                    reelCoverPath = bakedReelCoverPath,
                    ytTitle = plan.ytTitle,
                    ytDescription = plan.ytDescription,
                    ytTags = plan.ytTags,
                    ytHashtags = plan.ytHashtags,
                    ytChapters = plan.ytChapters,
                    igCaption = plan.igCaption,
                    igHashtags = plan.igHashtags,
                    igCoverText = plan.thumbnailHeadline,
                    subtitlesJson = encodeSubtitlesJson(subtitleCues)
                )

                _flowMessages.value = _flowMessages.value + FlowChatMessage(
                    isUser = false,
                    text = "${plan.ytTitle}\n\n${plan.scenes.size} x 10-sec clips stitched into 1 clean ${duration.totalSeconds}s video (zero watermark) with YouTube thumbnail & SEO ready.",
                    badge = "Ready · ${aspect.ratioLabel} · ${duration.label}",
                    characterName = plan.characterName,
                    partClipPaths = stitchedSuccess.partClipFiles.map { it.absolutePath },
                    fullVideoPath = stitchedSuccess.fullVideoFile.absolutePath,
                    thumbnailPath = bakedYtThumb.absolutePath,
                    aspectRatio = aspect,
                    durationLabel = duration.label,
                    projectId = projectId
                )

                appendTerminalLog(TerminalLevel.SUCCESS, "[DONE] Video, ${stitchedSuccess.partClipFiles.size} sample 10s clips & thumbnail saved.")
                _processingStatus.value = ProcessingStatus.Completed("Full ${duration.label} video & thumbnail ready!")

                if (wantsYouTube) {
                    appendTerminalLog(TerminalLevel.STEP, "[YT] Opening upload confirmation dialog for creator review...")
                    requestPublishApproval(
                        project = savedProject,
                        platform = PublishPlatform.YOUTUBE,
                        privacy = PublishPrivacy.PUBLIC,
                        scheduledForEpochMs = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Story pipeline failed."
                appendTerminalLog(TerminalLevel.ERROR, "[ERR] $msg")
                _processingStatus.value = ProcessingStatus.Error(msg)
            } finally {
                _isStoryPipelineRunning.value = false
            }
        }
    }

    fun stitchGoogleFlowClips(context: Context, clipUris: List<Uri>) {
        if (clipUris.isEmpty()) return
        val aspect = _selectedAspectRatio.value
        appendTerminalLog(TerminalLevel.CMD, "stitch-flow-clips --count ${clipUris.size} --ratio ${aspect.ratioLabel}")
        viewModelScope.launch {
            _isStoryPipelineRunning.value = true
            _processingStatus.value = ProcessingStatus.Active("Stitching ${clipUris.size} Google Flow clips...", 15)
            try {
                val id = "flow_import_${System.currentTimeMillis()}"
                val res = mediaEngine.stitchVideoClips(
                    projectId = id,
                    clipUris = clipUris,
                    targetAspect = aspect,
                    resolutionLabel = preferencesState.value.defaultExportResolution
                ) { pct ->
                    _processingStatus.value = ProcessingStatus.Active("Joining Google Flow clips (zero watermark)...", pct)
                }
                when (res) {
                    is Media3RenderResult.Success -> {
                        val createRes = repository.createProject(
                            userId = currentUserId,
                            title = "Flow Stitched (${clipUris.size} Clips)",
                            sourceType = SourceType.UPLOAD,
                            sourceUriOrUrl = Uri.fromFile(res.outputFile).toString(),
                            durationMs = clipUris.size * 10_000L,
                            sourceWidth = aspect.width.toLong(),
                            sourceHeight = aspect.height.toLong()
                        )
                        val projectId = createRes.getOrNull().orEmpty()
                        if (projectId.isNotBlank()) {
                            val field = when (aspect) {
                                AspectRatioTarget.YOUTUBE_16_9 -> "export16x9Path"
                                AspectRatioTarget.REELS_9_16 -> "export9x16Path"
                                AspectRatioTarget.SQUARE_1_1 -> "export1x1Path"
                            }
                            repository.updateProjectFields(
                                currentUserId,
                                projectId,
                                mapOf(
                                    field to res.outputFile.absolutePath,
                                    "status" to ProjectStatus.EDITED.name
                                )
                            )
                            _selectedProjectId.value = projectId
                        }
                        appendTerminalLog(TerminalLevel.SUCCESS, "[STITCH] Combined ${clipUris.size} clips -> ${res.outputFile.name}")
                        _flowMessages.value = _flowMessages.value + FlowChatMessage(
                            isUser = false,
                            text = "Stitched ${clipUris.size} Google Flow clips into one clean ${aspect.ratioLabel} MP4 ready for download or YouTube upload.",
                            badge = "Stitched · ${aspect.ratioLabel}",
                            fullVideoPath = res.outputFile.absolutePath,
                            aspectRatio = aspect,
                            durationLabel = "${clipUris.size * 10}s",
                            projectId = projectId.ifBlank { null }
                        )
                        _processingStatus.value = ProcessingStatus.Completed("Stitched ${clipUris.size} clips cleanly!")
                    }
                    is Media3RenderResult.Failure -> {
                        appendTerminalLog(TerminalLevel.ERROR, "[STITCH] ${res.message}")
                        _processingStatus.value = ProcessingStatus.Error(res.message)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Failed stitching clips."
                appendTerminalLog(TerminalLevel.ERROR, "[STITCH] $msg")
                _processingStatus.value = ProcessingStatus.Error(msg)
            } finally {
                _isStoryPipelineRunning.value = false
            }
        }
    }

    fun downloadVideoToGallery(context: Context, filePath: String, title: String) {
        viewModelScope.launch {
            val file = File(filePath)
            if (!file.exists()) {
                _toastBanner.value = "Video file not found yet."
                appendTerminalLog(TerminalLevel.ERROR, "[DL] File missing: $filePath")
                return@launch
            }
            MediaStoreExporter.saveVideoToGallery(context, file, title)
                .onSuccess {
                    _toastBanner.value = "Downloaded MP4 to Movies/OMVideoManager."
                    appendTerminalLog(TerminalLevel.SUCCESS, "[DL] Saved to Gallery: Movies/OMVideoManager/${file.name}")
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Download failed."
                    _toastBanner.value = msg
                    appendTerminalLog(TerminalLevel.ERROR, "[DL] $msg")
                }
        }
    }

    fun executeTerminalCommand(
        context: Context,
        rawCommand: String,
        onNeedsYouTubeAuth: () -> Unit,
        onNavigate: (String) -> Unit
    ) {
        val cmd = rawCommand.trim()
        if (cmd.isBlank()) return
        appendTerminalLog(TerminalLevel.CMD, "$ $cmd")
        val lower = cmd.lowercase()

        when {
            lower == "/help" || lower == "help" -> {
                appendTerminalLog(TerminalLevel.INFO, "Commands: /flow <prompt> | /ratio 9:16|16:9|1:1 | /duration 10s|1m|2m|5m|10m")
                appendTerminalLog(TerminalLevel.INFO, "Publish : /connect-youtube | /upload youtube | /download | /studio | /clear")
            }
            lower == "/clear" || lower == "clear" -> {
                _terminalLogs.value = listOf(
                    FlowTerminalLine(timestamp = nowTime(), level = TerminalLevel.INFO, text = "Terminal cleared.")
                )
            }
            lower == "/studio" -> {
                appendTerminalLog(TerminalLevel.INFO, "Navigating to Studio Hub...")
                onNavigate("dashboard")
            }
            lower == "/connect-youtube" || lower == "connect youtube" -> {
                appendTerminalLog(TerminalLevel.STEP, "Requesting Google Account YouTube Data API v3 authorization...")
                onNeedsYouTubeAuth()
            }
            lower.startsWith("/ratio") -> {
                val arg = lower.removePrefix("/ratio").trim()
                val target = when {
                    "16:9" in arg -> AspectRatioTarget.YOUTUBE_16_9
                    "1:1" in arg -> AspectRatioTarget.SQUARE_1_1
                    else -> AspectRatioTarget.REELS_9_16
                }
                setComposerAspectRatio(target)
            }
            lower.startsWith("/duration") -> {
                val arg = lower.removePrefix("/duration").trim()
                val dur = when {
                    "10s" in arg -> StoryDurationPreset.SEC_10
                    "2m" in arg -> StoryDurationPreset.MIN_2
                    "5m" in arg -> StoryDurationPreset.MIN_5
                    "10m" in arg -> StoryDurationPreset.MIN_10
                    else -> StoryDurationPreset.MIN_1
                }
                setComposerDuration(dur)
            }
            lower == "/download" -> {
                val proj = resolveActiveProject()
                val path = proj?.export9x16Path?.ifBlank { proj.export16x9Path.ifBlank { proj.export1x1Path } }.orEmpty()
                if (proj != null && path.isNotBlank()) {
                    downloadVideoToGallery(context, path, proj.title)
                } else {
                    appendTerminalLog(TerminalLevel.WARN, "No active rendered MP4 yet. Run /flow <story prompt> first.")
                }
            }
            lower == "/upload youtube" || lower == "/upload" -> {
                val proj = resolveActiveProject()
                if (proj != null) {
                    appendTerminalLog(TerminalLevel.STEP, "Preparing YouTube confirmation modal for '${proj.title}'...")
                    requestPublishApproval(proj, PublishPlatform.YOUTUBE, PublishPrivacy.PUBLIC, null)
                } else {
                    appendTerminalLog(TerminalLevel.WARN, "No active project to upload. Generate a video first.")
                }
            }
            lower.startsWith("/flow ") -> {
                val storyPrompt = cmd.substringAfter(" ").trim()
                runAiStoryFlowPipeline(context, storyPrompt)
            }
            else -> {
                // Treat natural text in terminal directly as an AI Flow story command
                runAiStoryFlowPipeline(context, cmd)
            }
        }
    }

    private suspend fun saveBitmapToAppFiles(
        context: Context,
        dirName: String,
        fileName: String,
        bitmap: Bitmap
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, dirName).apply { mkdirs() }
        val file = File(dir, "$fileName.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 94, out)
        }
        file
    }

    fun savePreferences(prefs: CreatorPreferences) {
        viewModelScope.launch {
            repository.savePreferences(currentUserId, prefs)
                .onSuccess { _toastBanner.value = "Studio preferences saved." }
                .onFailure { err -> _toastBanner.value = err.localizedMessage ?: "Failed to save preferences." }
        }
    }

    private fun parseRenderableLocalUri(raw: String): Uri? {
        if (raw.isBlank()) return null
        val uri = Uri.parse(raw)
        val scheme = uri.scheme?.lowercase()
        return if (scheme == "content" || scheme == "file") uri else null
    }
}
