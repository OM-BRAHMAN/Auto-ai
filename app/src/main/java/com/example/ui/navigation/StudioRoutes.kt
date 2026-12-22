package com.example.ui.navigation

object StudioRoutes {
    const val CLAUDE_CHAT = "claude_chat"
    const val CLAUDE_TERMINAL = "claude_terminal"
    const val DASHBOARD = "dashboard"
    const val UPLOAD_VIDEO = "upload_video"
    const val LINK_IMPORT = "link_import"
    const val AI_VIDEO_EDITOR = "ai_video_editor"
    const val THUMBNAIL_STUDIO = "thumbnail_studio"
    const val YOUTUBE_MANAGER = "youtube_manager"
    const val INSTAGRAM_MANAGER = "instagram_manager"
    const val CONTENT_CALENDAR = "content_calendar"
    const val ANALYTICS = "analytics"
    const val SETTINGS = "settings"

    val bottomTabRoutes = setOf(
        CLAUDE_CHAT,
        DASHBOARD,
        CLAUDE_TERMINAL,
        THUMBNAIL_STUDIO
    )
}
