// Copyright 2026 polarpolar914
// SPDX-License-Identifier: Apache-2.0
package com.tailgunnerx.piccollage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CellEditingTest {

    private val grid = gridCells(2, 2)

    private fun line(cells: List<CellRect>, vertical: Boolean, whole: Boolean = true) =
        linesBetween(cells, whole).first { it.vertical == vertical }

    /** The cells must cover the canvas exactly once. */
    private fun assertNoGapsOrOverlaps(cells: List<CellRect>) {
        assertEquals(1f, cells.sumOf { ((it.right - it.left) * (it.bottom - it.top)).toDouble() }.toFloat(), 0.001f)
        val random = Random(1)
        repeat(200) {
            val x = random.nextFloat()
            val y = random.nextFloat()
            val hits = cells.count { x > it.left && x < it.right && y > it.top && y < it.bottom }
            val onEdge = cells.any { c -> listOf(c.left, c.right).any { it == x } || listOf(c.top, c.bottom).any { it == y } }
            assertTrue("$hits cells at $x, $y", hits == 1 || onEdge)
        }
    }

    @Test
    fun aGridHasTwoWholeLinesOrFourPieces() {
        assertEquals(2, linesBetween(grid, wholeLines = true).size)
        assertEquals(4, linesBetween(grid, wholeLines = false).size)
    }

    @Test
    fun movingAWholeLineChangesBothRows() {
        val moved = moveLine(grid, line(grid, vertical = true), 0.3f)
        assertEquals(listOf(0.3f, 1f, 0.3f, 1f), moved.map { it.right })
        assertNoGapsOrOverlaps(moved)
    }

    @Test
    fun movingOnePieceLeavesTheOtherRowAlone() {
        val moved = moveLine(grid, line(grid, vertical = true, whole = false), 0.3f)
        assertEquals(listOf(0.3f, 1f, 0.5f, 1f), moved.map { it.right })
        assertNoGapsOrOverlaps(moved)
    }

    @Test
    fun aPieceSnapsBackIntoLine() {
        val moved = moveLine(grid, line(grid, vertical = true, whole = false), 0.3f)
        val piece = linesBetween(moved, wholeLines = false).first { it.vertical && it.position == 0.3f }
        assertEquals(grid, moveLine(moved, piece, 0.508f))
    }

    @Test
    fun aLineKeepsTheCellsBesideItUsable() {
        assertEquals(0.08f, moveLine(grid, line(grid, vertical = false), -3f)[0].bottom, 0.0001f)
        assertEquals(0.92f, moveLine(grid, line(grid, vertical = false), 3f)[0].bottom, 0.0001f)
    }

    @Test
    fun splittingPutsTheNewCellAfterTheOldOne() {
        val cells = splitCell(grid, 1, vertical = true)!!
        assertEquals(CellRect(0.5f, 0f, 0.75f, 0.5f), cells[1])
        assertEquals(CellRect(0.75f, 0f, 1f, 0.5f), cells[2])
        assertEquals(grid[2], cells[3])
        assertNoGapsOrOverlaps(cells)
    }

    @Test
    fun splittingStopsAtSmallCellsAndAtTheCellLimit() {
        var cells = listOf(CellRect(0f, 0f, 1f, 1f))
        repeat(3) { cells = splitCell(cells, 0, vertical = true)!! }
        assertNull(splitCell(cells, 0, vertical = true))
        assertNotNull(splitCell(cells, 0, vertical = false))
        assertNull(splitCell(gridCells(5, 5), 0, vertical = true))
    }

    @Test
    fun anyMixOfEditsKeepsTheCanvasCovered() {
        val random = Random(7)
        val starts = CollageType.entries.map { cellsFor(it, CustomGridState(3, 3), List(7) { i -> 0.6f + i * 0.2f }) }
        for (start in starts + listOf(autoRowCells(List(25) { 1f }))) {
            var cells = start
            repeat(60) {
                val lines = linesBetween(cells, wholeLines = random.nextBoolean())
                cells = if (random.nextInt(4) == 0) {
                    splitCell(cells, random.nextInt(cells.size), random.nextBoolean()) ?: cells
                } else {
                    moveLine(cells, lines.random(random), random.nextFloat())
                }
                assertTrue(cells.all { it.right > it.left && it.bottom > it.top })
            }
            assertNoGapsOrOverlaps(cells)
        }
    }

    @Test
    fun touchesNearALineFindItAndOthersDoNot() {
        val bounds = PxRect(0f, 100f, 400f, 500f)
        val lines = linesBetween(grid, wholeLines = true)
        fun at(x: Float, y: Float) = lineAt(grid, lines, bounds, BorderSpacing(), 30f, x, y)
        assertEquals(true, at(215f, 200f)?.vertical)
        assertEquals(false, at(100f, 310f)?.vertical)
        assertNull(at(100f, 200f))
        assertNull(at(200f, 50f))
    }

    @Test
    fun narrowCellsKeepRoomForTheirPhoto() {
        val cells = gridCells(2, 1, colStops = listOf(0.1f))
        val lines = linesBetween(cells, wholeLines = true)
        val bounds = PxRect(0f, 0f, 400f, 400f)
        assertNull(lineAt(cells, lines, bounds, BorderSpacing(), 30f, 20f, 200f))
        assertNotNull(lineAt(cells, lines, bounds, BorderSpacing(), 30f, 35f, 200f))
    }

    @Test
    fun undoingASplitNeverLosesAPhoto() {
        val slots = listOf("a", "b", "c")
        val split = insertSlot(slots, 1)
        assertEquals(listOf("a", null, "b", "c"), split)
        assertEquals(slots, removeSlot(split, 1))
        assertEquals(listOf("a", "b", "c", "new"), removeSlot(listOf("a", "new", "b", "c"), 1))
        assertEquals(listOf("a", "new", "c"), removeSlot(listOf("a", "new", null, "c"), 1))
    }

    @Test
    fun gapsCloseOnlyWhenAPhotoWouldBeHidden() {
        assertEquals(listOf("a", "b"), closeGapsFor(listOf("a", null, "b"), 2))
        assertEquals(listOf("a", null, "b"), closeGapsFor(listOf("a", null, "b"), 3))
        assertEquals(listOf("a", "b", "c"), closeGapsFor(listOf("a", "b", "c"), 2))
    }
}
