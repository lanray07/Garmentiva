package com.garmentiva.app

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkflowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun dismissOnboarding() {
        compose.waitForIdle()
        if (compose.onAllNodesWithText("Start caring").fetchSemanticsNodes().isNotEmpty()) compose.onNodeWithText("Start caring").performClick()
    }
    @Test fun manualCareEntryRequiresConfirmationAndPersists() {
        val garmentName = "QA manual ${System.nanoTime()}"
        dismissOnboarding()
        compose.onNodeWithText("Review a care label").performClick()
        compose.onNodeWithText("Automatic recognition is unavailable. Read the original label and enter its instructions below. Photos are not interpreted by AI.").assertExists()
        compose.onNode(hasSetTextAction() and hasText("Garment name")).performScrollTo().performTextInput(garmentName)
        compose.onNodeWithText("Save confirmed record").assertIsNotEnabled()
        compose.onNodeWithText("I checked the original label and entered its restrictions. Missing information remains unknown.").performScrollTo().performClick()
        compose.waitForIdle(); captureQa("en-tablet-manual-confirmation-before-save.png")
        compose.onNodeWithText("Save confirmed record").assertIsEnabled().performClick()
        // Do not send a navigation tap through a still-open modal while Room saves.
        compose.waitUntil(10000) {
            compose.onAllNodes(hasText("Save confirmed record") and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText("Garments").performClick()
        compose.awaitListItem(hasText(garmentName))
        compose.onNodeWithText(garmentName).assertExists()
        compose.onNodeWithText("Laundry").performClick()
        compose.onNodeWithText(garmentName).performScrollTo().performClick()
        compose.onNodeWithText("Save planned load").performScrollTo().assertIsNotEnabled()
    }
    @Test fun touchNavigationWorksWithoutVoiceOrCamera() {
        dismissOnboarding()
        compose.onNodeWithText("More").performClick()
        compose.onNodeWithText("Private by design").performScrollTo().assertExists()
        compose.onNodeWithText("Premium — coming after validation").performScrollTo().assertExists()
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText("A little care. A longer story.").assertExists()
        compose.waitForIdle(); captureQa("en-tablet-home.png")
    }
}
