package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.GeminiStudioService
import com.example.data.model.PublishPlatform
import com.example.data.model.PublishPrivacy
import com.example.data.repository.StudioRepository
import com.example.firebase.configureAppCheck
import com.example.firebase.findActivity
import com.example.firebase.signOut
import com.example.media.Media3VideoEngine
import com.example.social.InstagramPublisher
import com.example.social.OAuthTokenStore
import com.example.social.YouTubePublisher
import com.example.ui.components.CyberAtmosphereBackground
import com.example.ui.navigation.StudioRoutes
import com.example.ui.screens.AiVideoEditorScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.ApprovalReviewDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ClaudeChatFlowScreen
import com.example.ui.screens.ClaudeTerminalScreen
import com.example.ui.screens.ContentCalendarScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InstagramManagerScreen
import com.example.ui.screens.LinkImportScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ThumbnailStudioScreen
import com.example.ui.screens.UploadVideoScreen
import com.example.ui.screens.YouTubeManagerScreen
import com.example.ui.theme.ClaudeCream
import com.example.ui.theme.ClaudeInk
import com.example.ui.theme.ClaudePureWhite
import com.example.ui.theme.ClaudeStone
import com.example.ui.theme.ClaudeWarmSurface
import com.example.ui.theme.OmVideoManagerTheme
import com.example.viewmodel.CreatorWorkflowMode
import com.example.viewmodel.StreamUiState
import com.example.viewmodel.StudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

private data class PrimaryNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private val primaryTabs = listOf(
    PrimaryNavTab(StudioRoutes.CLAUDE_CHAT, "Flow", Icons.Default.ChatBubble, "nav_tab_flow"),
    PrimaryNavTab(StudioRoutes.DASHBOARD, "Studio", Icons.Default.Dashboard, "nav_tab_dashboard"),
    PrimaryNavTab(StudioRoutes.CLAUDE_TERMINAL, "Terminal", Icons.Default.Code, "nav_tab_terminal"),
    PrimaryNavTab(StudioRoutes.THUMBNAIL_STUDIO, "Covers", Icons.Default.Style, "nav_tab_thumbnails")
)

class MainActivity : ComponentActivity() {
    private val oauthRedirectState = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        configureAppCheck(this, intent)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        captureOAuthIntent(intent)

        setContent {
            OmVideoManagerTheme {
                val pendingOAuthUri by oauthRedirectState
                OmUniversalRoot(
                    pendingOAuthUri = pendingOAuthUri,
                    onConsumeOAuthUri = { oauthRedirectState.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureOAuthIntent(intent)
    }

    private fun captureOAuthIntent(intent: Intent?) {
        val data = intent?.data
        if (data?.scheme == "omvideomanager") {
            oauthRedirectState.value = data
        }
    }
}

@Composable
private fun rememberAuthUser(): FirebaseUser? {
    var user by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            user = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }
    return user
}

@Composable
private fun OmUniversalRoot(
    pendingOAuthUri: Uri?,
    onConsumeOAuthUri: () -> Unit
) {
    val currentUser = rememberAuthUser()

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(currentUser.uid) {
            AuthenticatedStudioShell(
                currentUser = currentUser,
                pendingOAuthUri = pendingOAuthUri,
                onConsumeOAuthUri = onConsumeOAuthUri
            )
        }
    }
}

@Composable
private fun AuthenticatedStudioShell(
    currentUser: FirebaseUser,
    pendingOAuthUri: Uri?,
    onConsumeOAuthUri: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val studioViewModel: StudioViewModel = viewModel(
        key = "studio_vm_${currentUser.uid}",
        factory = viewModelFactory {
            initializer {
                val tokenStore = OAuthTokenStore(appContext)
                StudioViewModel(
                    repository = StudioRepository(appContext),
                    geminiService = GeminiStudioService(),
                    mediaEngine = Media3VideoEngine(appContext),
                    tokenStore = tokenStore,
                    youtubePublisher = YouTubePublisher(appContext, tokenStore),
                    instagramPublisher = InstagramPublisher(appContext, tokenStore),
                    currentUserId = currentUser.uid
                )
            }
        }
    )

    LaunchedEffect(pendingOAuthUri) {
        if (pendingOAuthUri != null) {
            studioViewModel.handleOAuthCallbackUri(pendingOAuthUri)
            onConsumeOAuthUri()
        }
    }

    val projectsState by studioViewModel.projectsState.collectAsStateWithLifecycle()
    val schedulesState by studioViewModel.schedulesState.collectAsStateWithLifecycle()
    val accountsState by studioViewModel.accountsState.collectAsStateWithLifecycle()
    val preferencesState by studioViewModel.preferencesState.collectAsStateWithLifecycle()
    val oauthTokens by studioViewModel.oauthTokens.collectAsStateWithLifecycle()
    val selectedProjectId by studioViewModel.selectedProjectId.collectAsStateWithLifecycle()
    val processingStatus by studioViewModel.processingStatus.collectAsStateWithLifecycle()
    val uploadStatus by studioViewModel.uploadStatus.collectAsStateWithLifecycle()
    val coverStudioState by studioViewModel.coverStudioState.collectAsStateWithLifecycle()
    val linkInspection by studioViewModel.linkInspection.collectAsStateWithLifecycle()
    val linkError by studioViewModel.linkError.collectAsStateWithLifecycle()
    val pendingApproval by studioViewModel.pendingApproval.collectAsStateWithLifecycle()
    val toastBanner by studioViewModel.toastBanner.collectAsStateWithLifecycle()
    val selectedAspect by studioViewModel.selectedAspectRatio.collectAsStateWithLifecycle()
    val selectedDuration by studioViewModel.selectedDurationPreset.collectAsStateWithLifecycle()
    val autoConfirmYouTube by studioViewModel.autoConfirmYouTube.collectAsStateWithLifecycle()
    val flowMessages by studioViewModel.flowMessages.collectAsStateWithLifecycle()
    val terminalLogs by studioViewModel.terminalLogs.collectAsStateWithLifecycle()
    val isStoryPipelineRunning by studioViewModel.isStoryPipelineRunning.collectAsStateWithLifecycle()

    val youtubeConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val activity = context.findActivity()
        if (activity != null) {
            studioViewModel.handleYouTubeConsentResult(activity, result.data)
        }
    }

    val launchYouTubeGoogleAuth: (Boolean) -> Unit = { isAuto ->
        studioViewModel.connectYouTubeWithGoogleAccount(
            activity = context.findActivity(),
            onNeedsConsent = { intentSender ->
                youtubeConsentLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            },
            isAutoOnLogin = isAuto
        )
    }

    LaunchedEffect(currentUser.uid, accountsState) {
        val loadedAccounts = (accountsState as? StreamUiState.Success)?.data ?: return@LaunchedEffect
        if (studioViewModel.shouldAutoConnectYouTube(loadedAccounts, oauthTokens)) {
            launchYouTubeGoogleAuth(true)
        }
    }

    val projects = (projectsState as? StreamUiState.Success)?.data.orEmpty()
    val activeProject = remember(projects, selectedProjectId) {
        projects.firstOrNull { it.id == selectedProjectId } ?: projects.firstOrNull()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastBanner) {
        val msg = toastBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            studioViewModel.clearBanner()
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: StudioRoutes.CLAUDE_CHAT

    val navigateTopLevel: (String) -> Unit = { route ->
        if (route in StudioRoutes.bottomTabRoutes) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route) {
                launchSingleTop = true
            }
        }
    }

    CyberAtmosphereBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail && currentRoute in StudioRoutes.bottomTabRoutes) {
                        NavigationBar(
                            containerColor = ClaudeCream,
                            contentColor = ClaudeInk,
                            tonalElevation = 0.dp
                        ) {
                            primaryTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = null,
                                    alwaysShowLabel = false,
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = ClaudeInk,
                                        selectedTextColor = ClaudeInk,
                                        indicatorColor = ClaudeWarmSurface,
                                        unselectedIconColor = ClaudeStone,
                                        unselectedTextColor = ClaudeStone
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = ClaudePureWhite,
                            contentColor = ClaudeInk,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(modifier = Modifier.weight(0.2f))
                            primaryTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(tab.route) },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label, maxLines = 1) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = ClaudeInk,
                                        selectedTextColor = ClaudeInk,
                                        indicatorColor = ClaudeWarmSurface,
                                        unselectedIconColor = ClaudeStone,
                                        unselectedTextColor = ClaudeStone
                                    ),
                                    modifier = Modifier.testTag("${tab.testTag}_rail")
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = StudioRoutes.CLAUDE_CHAT,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 860.dp)
                        ) {
                            composable(StudioRoutes.CLAUDE_CHAT) {
                                ClaudeChatFlowScreen(
                                    userDisplayName = currentUser.displayName.orEmpty(),
                                    messages = flowMessages,
                                    terminalLogs = terminalLogs,
                                    projects = projects,
                                    accountsState = accountsState,
                                    selectedAspect = selectedAspect,
                                    selectedDuration = selectedDuration,
                                    autoConfirmYouTube = autoConfirmYouTube,
                                    processingStatus = processingStatus,
                                    isRunning = isStoryPipelineRunning,
                                    onSendPrompt = { prompt ->
                                        studioViewModel.runAiStoryFlowPipeline(context, prompt)
                                    },
                                    onSelectAspect = { studioViewModel.setComposerAspectRatio(it) },
                                    onSelectDuration = { studioViewModel.setComposerDuration(it) },
                                    onToggleAutoConfirmYouTube = { studioViewModel.setAutoConfirmYouTube(it) },
                                    onConnectYouTube = { launchYouTubeGoogleAuth(false) },
                                    onStitchFlowClips = { uris ->
                                        studioViewModel.stitchGoogleFlowClips(context, uris)
                                    },
                                    onDownloadVideo = { path, title ->
                                        studioViewModel.downloadVideoToGallery(context, path, title)
                                    },
                                    onRequestYouTubeUpload = { project ->
                                        studioViewModel.requestPublishApproval(
                                            project = project,
                                            platform = PublishPlatform.YOUTUBE,
                                            privacy = PublishPrivacy.PUBLIC,
                                            scheduledForEpochMs = null
                                        )
                                    },
                                    onSelectProject = { studioViewModel.selectProject(it) },
                                    onClearChat = { studioViewModel.clearFlowChat() },
                                    onNavigate = { navigateTopLevel(it) }
                                )
                            }

                            composable(StudioRoutes.CLAUDE_TERMINAL) {
                                ClaudeTerminalScreen(
                                    terminalLogs = terminalLogs,
                                    accountsState = accountsState,
                                    selectedAspect = selectedAspect,
                                    selectedDuration = selectedDuration,
                                    activeProject = activeProject,
                                    isRunning = isStoryPipelineRunning,
                                    onRunCommand = { cmd ->
                                        studioViewModel.executeTerminalCommand(
                                            context = context,
                                            rawCommand = cmd,
                                            onNeedsYouTubeAuth = { launchYouTubeGoogleAuth(false) },
                                            onNavigate = { navigateTopLevel(it) }
                                        )
                                    },
                                    onSelectAspect = { studioViewModel.setComposerAspectRatio(it) },
                                    onSelectDuration = { studioViewModel.setComposerDuration(it) },
                                    onConnectYouTube = { launchYouTubeGoogleAuth(false) },
                                    onStitchFlowClips = { uris ->
                                        studioViewModel.stitchGoogleFlowClips(context, uris)
                                    },
                                    onDownloadActive = { proj ->
                                        val path = proj.export9x16Path
                                            .ifBlank { proj.export16x9Path.ifBlank { proj.export1x1Path } }
                                        studioViewModel.downloadVideoToGallery(context, path, proj.title)
                                    },
                                    onUploadActiveYouTube = { proj ->
                                        studioViewModel.requestPublishApproval(
                                            project = proj,
                                            platform = PublishPlatform.YOUTUBE,
                                            privacy = PublishPrivacy.PUBLIC,
                                            scheduledForEpochMs = null
                                        )
                                    }
                                )
                            }

                            composable(StudioRoutes.DASHBOARD) {
                                DashboardScreen(
                                    projectsState = projectsState,
                                    schedulesState = schedulesState,
                                    activeProject = activeProject,
                                    processingStatus = processingStatus,
                                    onSelectProject = { studioViewModel.selectProject(it) },
                                    onDeleteProject = { studioViewModel.deleteProject(it) },
                                    onRunWorkflow = { project, mode ->
                                        studioViewModel.runOneClickWorkflow(
                                            context = context,
                                            project = project,
                                            mode = mode,
                                            onReadyForReview = {
                                                when (mode) {
                                                    CreatorWorkflowMode.EDIT_VIDEO -> navigateTopLevel(StudioRoutes.AI_VIDEO_EDITOR)
                                                    CreatorWorkflowMode.PREPARE_YOUTUBE,
                                                    CreatorWorkflowMode.EDIT_AND_PUBLISH_EVERYWHERE -> navigateTopLevel(StudioRoutes.YOUTUBE_MANAGER)
                                                    CreatorWorkflowMode.PREPARE_INSTAGRAM -> navigateTopLevel(StudioRoutes.INSTAGRAM_MANAGER)
                                                }
                                            }
                                        )
                                    },
                                    onNavigate = { navigateTopLevel(it) },
                                    onClearProcessing = { studioViewModel.clearProcessingStatus() }
                                )
                            }

                            composable(StudioRoutes.UPLOAD_VIDEO) {
                                UploadVideoScreen(
                                    processingStatus = processingStatus,
                                    onVideoUriSelected = { uri ->
                                        studioViewModel.importLocalVideo(context, uri) {
                                            navigateTopLevel(StudioRoutes.AI_VIDEO_EDITOR)
                                        }
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(StudioRoutes.LINK_IMPORT) {
                                LinkImportScreen(
                                    inspection = linkInspection,
                                    linkError = linkError,
                                    onInspectUrl = { studioViewModel.inspectLink(it) },
                                    onCreateFromLink = { info ->
                                        studioViewModel.createProjectFromLink(info) {
                                            navigateTopLevel(StudioRoutes.AI_VIDEO_EDITOR)
                                        }
                                    },
                                    onAttachLocalFile = { uri ->
                                        studioViewModel.importLocalVideo(context, uri) {
                                            navigateTopLevel(StudioRoutes.AI_VIDEO_EDITOR)
                                        }
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(StudioRoutes.AI_VIDEO_EDITOR) {
                                AiVideoEditorScreen(
                                    project = activeProject,
                                    processingStatus = processingStatus,
                                    onAttachLocalFile = { projId, uri ->
                                        studioViewModel.attachLocalSourceToProject(context, projId, uri)
                                    },
                                    onRunAiEdit = { project, mode ->
                                        studioViewModel.runOneClickWorkflow(context, project, mode)
                                    },
                                    onExportAspect = { project, aspect ->
                                        studioViewModel.exportSpecificAspectRatio(context, project, aspect)
                                    },
                                    onUpdateProjectSettings = { projId, updates ->
                                        studioViewModel.updateProjectSettings(projId, updates)
                                    },
                                    onSaveAndShare = { path, title, caption, platform ->
                                        studioViewModel.exportToGalleryAndShare(context, path, title, caption, platform)
                                    },
                                    onNavigateUpload = { navigateTopLevel(StudioRoutes.UPLOAD_VIDEO) }
                                )
                            }

                            composable(StudioRoutes.THUMBNAIL_STUDIO) {
                                ThumbnailStudioScreen(
                                    project = activeProject,
                                    coverState = coverStudioState,
                                    onGenerateCover = { project, aspect, prompt ->
                                        studioViewModel.generateCoverVariations(project, aspect, prompt)
                                    },
                                    onSelectVariation = { idx ->
                                        studioViewModel.selectCoverVariation(idx)
                                    },
                                    onBakeAndSave = { project, aspect, design, saveToGallery ->
                                        studioViewModel.bakeAndSaveCover(context, project, aspect, design, saveToGallery)
                                    }
                                )
                            }

                            composable(StudioRoutes.YOUTUBE_MANAGER) {
                                YouTubeManagerScreen(
                                    activeProject = activeProject,
                                    accountsState = accountsState,
                                    oauthTokens = oauthTokens,
                                    isOAuthConfigured = studioViewModel.isYouTubeOAuthConfigured(),
                                    uploadStatus = uploadStatus,
                                    onConnectOAuth = { launchYouTubeGoogleAuth(false) },
                                    onDisconnectOAuth = {
                                        studioViewModel.disconnectPlatform(
                                            PublishPlatform.YOUTUBE,
                                            context.findActivity()
                                        )
                                    },
                                    onSaveMetadata = { projId, updates ->
                                        studioViewModel.updateProjectSettings(projId, updates)
                                    },
                                    onRequestApproval = { project, privacy, scheduledEpoch ->
                                        studioViewModel.requestPublishApproval(
                                            project = project,
                                            platform = PublishPlatform.YOUTUBE,
                                            privacy = privacy,
                                            scheduledForEpochMs = scheduledEpoch
                                        )
                                    },
                                    onExportShareFallback = { path, title, caption ->
                                        studioViewModel.exportToGalleryAndShare(context, path, title, caption, "YouTube")
                                    },
                                    onOpenInstagramManager = { navigateTopLevel(StudioRoutes.INSTAGRAM_MANAGER) },
                                    onOpenEditor = { navigateTopLevel(StudioRoutes.AI_VIDEO_EDITOR) },
                                    onClearUploadStatus = { studioViewModel.clearUploadStatus() }
                                )
                            }

                            composable(StudioRoutes.INSTAGRAM_MANAGER) {
                                InstagramManagerScreen(
                                    activeProject = activeProject,
                                    accountsState = accountsState,
                                    oauthTokens = oauthTokens,
                                    isOAuthConfigured = studioViewModel.isMetaOAuthConfigured(),
                                    uploadStatus = uploadStatus,
                                    onConnectOAuth = { studioViewModel.connectInstagramOAuth() },
                                    onDisconnectOAuth = { studioViewModel.disconnectPlatform(PublishPlatform.INSTAGRAM) },
                                    onSaveMetadata = { projId, updates ->
                                        studioViewModel.updateProjectSettings(projId, updates)
                                    },
                                    onRequestApproval = { project, privacy ->
                                        studioViewModel.requestPublishApproval(
                                            project = project,
                                            platform = PublishPlatform.INSTAGRAM,
                                            privacy = privacy,
                                            scheduledForEpochMs = null
                                        )
                                    },
                                    onExportShareFallback = { path, title, caption ->
                                        studioViewModel.exportToGalleryAndShare(context, path, title, caption, "Instagram Reels")
                                    },
                                    onOpenEditor = { navigateTopLevel(StudioRoutes.AI_VIDEO_EDITOR) },
                                    onClearUploadStatus = { studioViewModel.clearUploadStatus() },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(StudioRoutes.CONTENT_CALENDAR) {
                                ContentCalendarScreen(
                                    schedulesState = schedulesState,
                                    onOpenYouTubeManager = { navigateTopLevel(StudioRoutes.YOUTUBE_MANAGER) },
                                    onOpenInstagramManager = { navigateTopLevel(StudioRoutes.INSTAGRAM_MANAGER) }
                                )
                            }

                            composable(StudioRoutes.ANALYTICS) {
                                AnalyticsScreen(
                                    projectsState = projectsState,
                                    schedulesState = schedulesState,
                                    accountsState = accountsState,
                                    onConnectYouTube = { launchYouTubeGoogleAuth(false) },
                                    onConnectInstagram = { studioViewModel.connectInstagramOAuth() },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(StudioRoutes.SETTINGS) {
                                SettingsScreen(
                                    userDisplayName = currentUser.displayName.orEmpty(),
                                    userEmail = currentUser.email.orEmpty(),
                                    preferences = preferencesState,
                                    isYouTubeOAuthConfigured = studioViewModel.isYouTubeOAuthConfigured(),
                                    isMetaOAuthConfigured = studioViewModel.isMetaOAuthConfigured(),
                                    onSavePreferences = { studioViewModel.savePreferences(it) },
                                    onSignOut = {
                                        studioViewModel.clearTokensOnSignOut()
                                        signOut(credentialManager = credentialManager, scope = scope)
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }

            val approval = pendingApproval
            if (approval != null) {
                ApprovalReviewDialog(
                    approvalPackage = approval,
                    onDismiss = { studioViewModel.dismissApproval() },
                    onConfirmPublish = { pkg ->
                        studioViewModel.approveAndPublish(context, pkg)
                    }
                )
            }
        }
    }
}
