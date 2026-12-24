// Copyright 2026 polarpolar914
// SPDX-License-Identifier: Apache-2.0
package com.tailgunnerx.piccollage

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ResetInstrumentedTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun text(id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    @Test
    fun resetAsksFirstAndThenClearsTheCollage() {
        rule.onNodeWithText(text(R.string.tool_title)).performClick()
        rule.onNode(hasSetTextAction()).performTextInput("Trip")
        rule.onNodeWithText(text(R.string.title_apply)).performClick()
        val banner = text(R.string.title_banner_desc, "Trip")
        rule.onNodeWithContentDescription(banner).assertIsDisplayed()

        // Cancelling keeps the work.
        rule.onNodeWithText(text(R.string.reset_collage)).performClick()
        rule.onNodeWithText(text(R.string.reset_question)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.cancel)).performClick()
        rule.onNodeWithContentDescription(banner).assertIsDisplayed()

        rule.onNodeWithText(text(R.string.reset_collage)).performClick()
        rule.onAllNodesWithText(text(R.string.reset_collage)).onLast().performClick()
        rule.onNodeWithText(text(R.string.reset_question)).assertDoesNotExist()
        rule.onNodeWithContentDescription(banner).assertDoesNotExist()
    }
}
