package com.hundun.server.android.browser

enum class BackAction {
    CLOSE_DRAWER,
    RETURN_TO_MAIN,
    NAVIGATE_MAIN_BACK,
    NAVIGATE_MAIN_ROOT,
    PROMPT_EXIT,
    EXIT,
}

class BackController(
    private val exitWindowMs: Long = 2_000L,
) {
    private var lastExitPromptAt: Long? = null

    fun decide(
        nowMs: Long,
        drawerOpen: Boolean,
        externalActive: Boolean,
        mainCanGoBack: Boolean,
        mainAtRoot: Boolean,
    ): BackAction {
        if (drawerOpen) {
            lastExitPromptAt = null
            return BackAction.CLOSE_DRAWER
        }
        if (externalActive) {
            lastExitPromptAt = null
            return BackAction.RETURN_TO_MAIN
        }
        if (mainCanGoBack) {
            lastExitPromptAt = null
            return BackAction.NAVIGATE_MAIN_BACK
        }
        if (!mainAtRoot) {
            lastExitPromptAt = null
            return BackAction.NAVIGATE_MAIN_ROOT
        }
        val previous = lastExitPromptAt
        if (previous != null && nowMs >= previous && nowMs - previous <= exitWindowMs) {
            lastExitPromptAt = null
            return BackAction.EXIT
        }
        lastExitPromptAt = nowMs
        return BackAction.PROMPT_EXIT
    }

    fun reset() {
        lastExitPromptAt = null
    }
}
