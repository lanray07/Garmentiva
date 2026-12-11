package com.garmentiva.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeTestRule

/** Compose idleness alone does not await Room's asynchronous initial/updated Flow value. */
internal fun ComposeTestRule.awaitListItem(matcher: SemanticsMatcher) {
    waitUntil(10000) {
        try {
            onNode(hasScrollToIndexAction()).performScrollToNode(matcher)
            true
        } catch (_: AssertionError) { false }
    }
}
