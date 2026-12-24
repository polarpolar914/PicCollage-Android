// Copyright 2026 polarpolar914
// SPDX-License-Identifier: Apache-2.0
package com.tailgunnerx.piccollage

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SwapByDraggingInstrumentedTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val a = photo()
    private val b = photo()
    private val c = photo()

    /** A 2 x 2 collage whose last cell is empty. */
    private val photos = mutableStateListOf<PhotoState?>(a, b, c, null)
    private val taps = mutableListOf<Int>()

    private fun photo() = PhotoState(Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888))

    private fun showCollage() = rule.setContent {
        Box(Modifier.size(300.dp)) {
            CollagePreview(
                cells = cellsFor(CollageType.GRID_2X2, CustomGridState(3, 3)),
                photos = photos.toList(),
                defaultScaleMode = PhotoScaleMode.FILL,
                spacing = BorderSpacing(),
                cornerRadius = 0f,
                borderStyle = GradientPatterns.first(),
                decorations = CollageDecorations(),
                selectedPhoto = null,
                onTapCell = { taps.add(it) },
                onDragStart = {},
                onSwapCells = { from, to ->
                    val swapped = swapSlots(photos.toList(), from, to)
                    photos.clear()
                    photos.addAll(swapped)
                },
                onEditTitle = {},
                customGrid = null
            )
        }
    }

    private fun touchFirstPhoto(block: TouchInjectionScope.() -> Unit) {
        val label = rule.activity.getString(R.string.photo_cell, 1)
        rule.onNodeWithContentDescription(label).performTouchInput(block)
        rule.waitForIdle()
    }

    private fun TouchInjectionScope.holdThenDrag(by: Offset) {
        down(center)
        advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
        repeat(10) { moveBy(by / 10f) }
        up()
    }

    @Test
    fun holdingAndDraggingSwapsPhotosWithoutPanningThem() {
        showCollage()
        touchFirstPhoto { holdThenDrag(Offset(width * 1.05f, 0f)) }
        assertEquals(listOf(b, a, c, null), photos.toList())
        assertEquals(0f, a.panX, 0f)
        assertEquals(emptyList<Int>(), taps)
    }

    @Test
    fun aPhotoCanMoveToAnEmptyCell() {
        showCollage()
        touchFirstPhoto { holdThenDrag(Offset(width * 1.05f, height * 1.05f)) }
        assertEquals(listOf(null, b, c, a), photos.toList())
    }

    @Test
    fun lettingGoOutsideTheCollageChangesNothing() {
        showCollage()
        touchFirstPhoto { holdThenDrag(Offset(-width * 2f, 0f)) }
        assertEquals(listOf(a, b, c, null), photos.toList())
        assertEquals(emptyList<Int>(), taps)
    }

    @Test
    fun draggingRightAwayStillPansThePhoto() {
        showCollage()
        touchFirstPhoto {
            down(center)
            repeat(10) { moveBy(Offset(width * 0.1f, 0f)) }
            up()
        }
        assertEquals(listOf(a, b, c, null), photos.toList())
        assertTrue("panX=${a.panX}", a.panX > 0f)
    }

    @Test
    fun pinchingStillZoomsThePhoto() {
        showCollage()
        touchFirstPhoto {
            pinch(center - Offset(20f, 0f), center - Offset(120f, 0f), center + Offset(20f, 0f), center + Offset(120f, 0f))
        }
        assertEquals(listOf(a, b, c, null), photos.toList())
        assertTrue("zoom=${a.zoom}", a.zoom > 1f)
    }

    @Test
    fun tappingAndHoldingInPlaceBothSelect() {
        showCollage()
        touchFirstPhoto { down(center); up() }
        touchFirstPhoto { holdThenDrag(Offset.Zero) }
        assertEquals(listOf(0, 0), taps)
        assertEquals(listOf(a, b, c, null), photos.toList())
    }
}
