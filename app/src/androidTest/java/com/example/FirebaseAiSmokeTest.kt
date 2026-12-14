package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.createAndroidComposeRule
import androidx.compose.ui.test.fetchSemanticsNodes
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FirebaseAiSmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun sendsHaloAndReceivesFirebaseAiReply() {
        composeRule.waitUntil(timeoutMillis = 30_000) {
            hasNode("chat_prompt_input") || hasNode("continue_guest_button")
        }

        if (hasNode("continue_guest_button")) {
            composeRule.onNodeWithTag("continue_guest_button").performClick()
        }

        composeRule.waitUntil(timeoutMillis = 30_000) {
            hasNode("chat_prompt_input")
        }
        composeRule.onNodeWithTag("chat_prompt_input")
            .assertIsDisplayed()
            .performTextInput("halo")
        composeRule.onNodeWithTag("send_message_button").performClick()

        composeRule.waitUntil(timeoutMillis = 90_000) {
            hasNode("ai_error_message") || hasNode("assistant_reply_message")
        }

        val appCheckRejected = composeRule.onAllNodesWithText(
            text = "Firebase menolak token App Check",
            substring = true,
            useUnmergedTree = true
        ).fetchSemanticsNodes().isNotEmpty()
        assertTrue(
            "Firebase AI rejected the App Check token.",
            !appCheckRejected && hasNode("assistant_reply_message")
        )
    }

    private fun hasNode(tag: String): Boolean =
        composeRule.onAllNodesWithTag(tag, useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty()
}
