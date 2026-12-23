package com.hundun.server.android.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class BackControllerTest {
    @Test
    fun appliesBackPriority() {
        val controller = BackController(exitWindowMs = 2_000L)

        assertEquals(
            BackAction.CLOSE_DRAWER,
            controller.decide(
                nowMs = 0L,
                drawerOpen = true,
                externalActive = true,
                mainCanGoBack = true,
                mainAtRoot = false,
            ),
        )
        assertEquals(
            BackAction.RETURN_TO_MAIN,
            controller.decide(
                nowMs = 10L,
                drawerOpen = false,
                externalActive = true,
                mainCanGoBack = true,
                mainAtRoot = false,
            ),
        )
        assertEquals(
            BackAction.NAVIGATE_MAIN_BACK,
            controller.decide(
                nowMs = 20L,
                drawerOpen = false,
                externalActive = false,
                mainCanGoBack = true,
                mainAtRoot = false,
            ),
        )
        assertEquals(
            BackAction.NAVIGATE_MAIN_ROOT,
            controller.decide(
                nowMs = 30L,
                drawerOpen = false,
                externalActive = false,
                mainCanGoBack = false,
                mainAtRoot = false,
            ),
        )
    }

    @Test
    fun requiresTwoBackPressesWithinExitWindow() {
        val controller = BackController(exitWindowMs = 2_000L)

        assertEquals(BackAction.PROMPT_EXIT, pressRoot(controller, 1_000L))
        assertEquals(BackAction.EXIT, pressRoot(controller, 3_000L))
    }

    @Test
    fun promptsAgainAfterWindowExpires() {
        val controller = BackController(exitWindowMs = 2_000L)

        assertEquals(BackAction.PROMPT_EXIT, pressRoot(controller, 1_000L))
        assertEquals(BackAction.PROMPT_EXIT, pressRoot(controller, 3_001L))
        assertEquals(BackAction.EXIT, pressRoot(controller, 4_000L))
    }

    @Test
    fun resetsExitPromptWhenAnotherActionIntervenes() {
        val controller = BackController(exitWindowMs = 2_000L)

        assertEquals(BackAction.PROMPT_EXIT, pressRoot(controller, 0L))
        assertEquals(
            BackAction.NAVIGATE_MAIN_BACK,
            controller.decide(
                nowMs = 500L,
                drawerOpen = false,
                externalActive = false,
                mainCanGoBack = true,
                mainAtRoot = false,
            ),
        )
        assertEquals(BackAction.PROMPT_EXIT, pressRoot(controller, 1_000L))
        assertEquals(BackAction.EXIT, pressRoot(controller, 2_500L))
    }

    @Test
    fun resetClearsPendingPrompt() {
        val controller = BackController(exitWindowMs = 2_000L)

        assertEquals(BackAction.PROMPT_EXIT, pressRoot(controller, 0L))
        controller.reset()
        assertEquals(BackAction.PROMPT_EXIT, pressRoot(controller, 100L))
    }

    private fun pressRoot(controller: BackController, now: Long): BackAction {
        return controller.decide(
            nowMs = now,
            drawerOpen = false,
            externalActive = false,
            mainCanGoBack = false,
            mainAtRoot = true,
        )
    }
}
