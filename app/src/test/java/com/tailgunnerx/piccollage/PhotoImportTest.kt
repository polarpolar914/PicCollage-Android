// Copyright 2026 polarpolar914
// SPDX-License-Identifier: Apache-2.0
package com.tailgunnerx.piccollage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoImportTest {

    private fun area(cells: List<CellRect>) =
        cells.sumOf { ((it.right - it.left) * (it.bottom - it.top)).toDouble() }

    @Test
    fun autoRowsHaveOneCellPerPhotoAndCoverTheCanvas() {
        val shapes = listOf(4f / 3f, 3f / 4f, 1f, 16f / 9f, 9f / 16f, 6f, 0.1f)
        for (count in 1..MAX_PHOTOS) for (target in listOf(0.25f, 9f / 16f, 1f, 16f / 9f, 4f)) {
            val cells = autoRowCells(List(count) { shapes[it % shapes.size] }, target)
            assertEquals(count, cells.size)
            assertEquals("count=$count target=$target", 1.0, area(cells), 0.001)
            assertTrue(cells.all { it.right > it.left && it.bottom > it.top })
            assertEquals(1f, cells.last().right, 0f)
            assertEquals(1f, cells.last().bottom, 0f)
        }
    }

    @Test
    fun autoRowsKeepPhotoShapesWhenCanvasMatchesPhotos() {
        val aspects = listOf(1.5f, 0.75f, 1f, 1.33f, 0.66f, 1.5f, 1f)
        val cells = autoRowCells(aspects)
        val ratio = computeAutoCanvasRatio(cells, aspects)
        cells.zip(aspects).forEach { (cell, aspect) ->
            val shown = (cell.right - cell.left) / (cell.bottom - cell.top) * ratio
            assertEquals(aspect, shown, 0.02f)
        }
    }

    @Test
    fun autoRowsFollowTheCanvasShape() {
        fun rowCount(target: Float) = autoRowCells(List(12) { 1f }, target).map { it.top }.distinct().size
        assertTrue(rowCount(9f / 16f) > rowCount(16f / 9f))
    }

    @Test
    fun suggestedPresetsHoldExactlyThatManyPhotos() {
        for (count in 1..MAX_PHOTOS) {
            val cells = cellsFor(suggestLayout(count), CustomGridState(), List(count) { 1f })
            assertEquals(count, cells.size)
        }
    }

    @Test
    fun firstPhotosPickAMatchingLayout() {
        val plan = planAddPhotos(emptyList(), 4, CollageType.GRID_2X2, listOf("a", "b", "c"))
        assertEquals(CollageType.BIG_LEFT, plan.layout)
        assertEquals(listOf("a", "b", "c"), plan.slots)
    }

    @Test
    fun firstPhotosKeepAChosenLayoutTheyFillExactly() {
        val plan = planAddPhotos(emptyList(), 4, CollageType.BIG_TOP, listOf("a", "b", "c", "d"))
        assertEquals(CollageType.BIG_TOP, plan.layout)
    }

    @Test
    fun laterPhotosFillGapsWithoutMovingExistingOnes() {
        val plan = planAddPhotos(listOf("a", null, "c"), 4, CollageType.GRID_2X2, listOf("x"))
        assertEquals(CollageType.GRID_2X2, plan.layout)
        assertEquals(listOf("a", "x", "c", null), plan.slots)
    }

    @Test
    fun tooManyPhotosSwitchLayoutAndLoseNone() {
        val plan = planAddPhotos(listOf("a", "b", null, "c"), 4, CollageType.GRID_2X2, listOf("x", "y", "z", "w"))
        assertEquals(CollageType.AUTO_ROWS, plan.layout)
        assertEquals(listOf("a", "b", "c", "x", "y", "z", "w"), plan.slots)
    }

    @Test
    fun autoLayoutGrowsWithEachAddition() {
        val plan = planAddPhotos(listOf("a", "b"), 2, CollageType.AUTO_ROWS, listOf("x", "y"))
        assertEquals(CollageType.AUTO_ROWS, plan.layout)
        assertEquals(listOf("a", "b", "x", "y"), plan.slots)
    }

    @Test
    fun photoCountIsLimited() {
        val plan = planAddPhotos(List(20) { "old$it" }, 20, CollageType.AUTO_ROWS, List(10) { "new$it" })
        assertEquals(MAX_PHOTOS, plan.slots.size)
        assertEquals("old0", plan.slots.first())
    }

    @Test
    fun addingNothingChangesNothing() {
        val plan = planAddPhotos(listOf("a", null), 4, CollageType.GRID_2X2, emptyList())
        assertEquals(PhotoPlan(listOf("a", null), CollageType.GRID_2X2), plan)
    }

    @Test
    fun swapSlotsExchangesTwoPhotos() {
        assertEquals(listOf("c", "b", "a"), swapSlots(listOf("a", "b", "c"), 0, 2))
        assertEquals(listOf("a", "b"), swapSlots(listOf("a", "b"), 1, 1))
    }

    @Test
    fun swapSlotsMovesPhotoIntoEmptyCell() {
        assertEquals(listOf("a", null, "b"), swapSlots(listOf("a", "b", null), 1, 2))
        // Trailing empty cells are not stored, so the target may be past the end.
        assertEquals(listOf(null, "b", null, "a"), swapSlots(listOf("a", "b"), 0, 3))
    }

    @Test
    fun cellAtFindsTheCellUnderAPoint() {
        val cells = listOf(PxRect(0f, 0f, 100f, 100f), PxRect(110f, 0f, 210f, 100f))
        assertEquals(0, cellAt(cells, 50f, 50f))
        assertEquals(1, cellAt(cells, 110f, 99f))
        assertEquals(null, cellAt(cells, 105f, 50f))
        assertEquals(null, cellAt(cells, 50f, -1f))
    }

    @Test
    fun aFreeLayoutIsKeptWhenItHasRoom() {
        val plan = planAddPhotos(emptyList(), 5, CollageType.FREE, listOf("a", "b", "c"))
        assertEquals(PhotoPlan(listOf("a", "b", "c", null, null), CollageType.FREE), plan)
    }
}
