// Copyright 2026 polarpolar914
// SPDX-License-Identifier: Apache-2.0
package com.tailgunnerx.piccollage

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LineEditingInstrumentedTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val start = gridCells(2, 2)
    private var cells by mutableStateOf(start)
    private var wholeLines by mutableStateOf(true)

    /** The last cell is empty. */
    private val photos = List(3) { PhotoState(Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888)) } + null
    private val taps = mutableListOf<Int>()
    private var swaps = 0
    private var edits = 0

    private fun showCollage() = rule.setContent {
        Box(Modifier.size(300.dp).testTag("collage")) {
            CollagePreview(
                cells = cells,
                photos = photos,
                defaultScaleMode = PhotoScaleMode.FILL,
                spacing = BorderSpacing(),
                cornerRadius = 0f,
                borderStyle = GradientPatterns.first(),
                decorations = CollageDecorations(),
                selectedPhoto = null,
                onTapCell = { taps.add(it) },
                onDragStart = {},
                onSwapCells = { _, _ -> swaps++ },
                onEditTitle = {},
                customGrid = null,
                wholeLines = wholeLines,
                onMoveLine = { next, isNewEdit ->
                    cells = next
                    if (isNewEdit) edits++
                }
            )
        }
    }

    private fun touch(block: TouchInjectionScope.() -> Unit) {
        rule.onNodeWithTag("collage").performTouchInput(block)
        rule.waitForIdle()
    }

    private fun TouchInjectionScope.holdThenDrag(from: Offset, by: Offset) {
        down(from)
        advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
        repeat(10) { moveBy(by / 10f) }
        up()
    }

    @Test
    fun holdingALineMovesItAndNothingElse() {
        showCollage()
        // Slightly beside the line, on the photo itself.
        touch { holdThenDrag(Offset(width * 0.47f, height * 0.25f), Offset(-width * 0.2f, 0f)) }
        assertEquals(listOf(0.3f, 1f, 0.3f, 1f), cells.map { Math.round(it.right * 100) / 100f })
        assertEquals(1, edits)
        assertEquals(0, swaps)
        assertEquals(emptyList<Int>(), taps)
        assertEquals(0f, photos[0]!!.panX, 0f)
    }

    @Test
    fun aHorizontalLineMovesOverAnEmptyCellToo() {
        showCollage()
        touch { holdThenDrag(Offset(width * 0.75f, height * 0.52f), Offset(0f, height * 0.2f)) }
        assertEquals(listOf(0.7f, 0.7f, 1f, 1f), cells.map { Math.round(it.bottom * 100) / 100f })
        assertEquals(emptyList<Int>(), taps)
    }

    @Test
    fun onePieceMovesByItself() {
        wholeLines = false
        showCollage()
        touch { holdThenDrag(Offset(width * 0.5f, height * 0.25f), Offset(-width * 0.2f, 0f)) }
        assertEquals(listOf(0.3f, 1f, 0.5f, 1f), cells.map { Math.round(it.right * 100) / 100f })
    }

    @Test
    fun aLineCanBeMovedAgain() {
        showCollage()
        touch { holdThenDrag(Offset(width * 0.5f, height * 0.25f), Offset(-width * 0.2f, 0f)) }
        touch { holdThenDrag(Offset(width * 0.3f, height * 0.75f), Offset(width * 0.4f, 0f)) }
        assertEquals(0.7f, cells[0].right, 0.01f)
        assertEquals(2, edits)
    }

    @Test
    fun withoutHoldingTapsAndPansNearALineStillReachThePhoto() {
        showCollage()
        touch { down(Offset(width * 0.47f, height * 0.25f)); up() }
        touch {
            down(Offset(width * 0.47f, height * 0.25f))
            repeat(10) { moveBy(Offset(-width * 0.03f, 0f)) }
            up()
        }
        assertEquals(listOf(0), taps)
        assertTrue("panX=${photos[0]!!.panX}", photos[0]!!.panX < 0f)
        assertEquals(start, cells)
    }

    @Test
    fun holdingALineWithoutMovingChangesNothing() {
        showCollage()
        touch { holdThenDrag(Offset(width * 0.5f, height * 0.25f), Offset.Zero) }
        assertEquals(start, cells)
        assertEquals(0, edits)
        assertEquals(emptyList<Int>(), taps)
    }
}
