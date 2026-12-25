// Copyright 2026 polarpolar914
// SPDX-License-Identifier: Apache-2.0
package com.tailgunnerx.piccollage

import kotlin.math.abs

/** Edges closer than this, as a fraction of the canvas, are the same line. */
private const val SAME_LINE = 0.0005f

/** A moved line jumps onto another line this close, so lines can be aligned again. */
private const val SNAP = 0.012f

/**
 * A straight line between cells. [before] are the cells left of (or above) it and [after] the cells
 * right of (or below) it. [start] and [end] are where the line begins and stops.
 */
data class CellLine(
    val vertical: Boolean,
    val position: Float,
    val start: Float,
    val end: Float,
    val before: List<Int>,
    val after: List<Int>
)

private fun CellRect.near(vertical: Boolean) = if (vertical) left else top
private fun CellRect.far(vertical: Boolean) = if (vertical) right else bottom
private fun CellRect.size(vertical: Boolean) = far(vertical) - near(vertical)

/**
 * Finds every line that can move without leaving gaps or overlaps between [cells].
 *
 * With [wholeLines], pieces that meet end to end form one line, so the cross in a 2 × 2 grid is two
 * lines. Without it, each piece that can move by itself is separate, so the same cross is four.
 */
fun linesBetween(cells: List<CellRect>, wholeLines: Boolean): List<CellLine> =
    listOf(true, false).flatMap { vertical ->
        val positions = cells.map { it.far(vertical) }.filter { it < 1f - SAME_LINE }.sorted()
            .fold(emptyList<Float>()) { found, p -> if (found.isNotEmpty() && p - found.last() < SAME_LINE) found else found + p }
        positions.flatMap { position -> linesAt(cells, vertical, position, wholeLines) }
    }

private fun linesAt(cells: List<CellRect>, vertical: Boolean, position: Float, wholeLines: Boolean): List<CellLine> {
    val across = !vertical
    val touching = cells.indices
        .filter { abs(cells[it].far(vertical) - position) < SAME_LINE || abs(cells[it].near(vertical) - position) < SAME_LINE }
        .sortedBy { cells[it].near(across) }

    val groups = mutableListOf<MutableList<Int>>()
    var end = 0f
    for (i in touching) {
        val gap = cells[i].near(across) - end
        val joins = if (wholeLines) gap < SAME_LINE else gap < -SAME_LINE
        if (groups.isEmpty() || !joins) {
            groups.add(mutableListOf(i))
            end = cells[i].far(across)
        } else {
            groups.last().add(i)
            end = maxOf(end, cells[i].far(across))
        }
    }
    return groups.map { group ->
        val (before, after) = group.partition { abs(cells[it].far(vertical) - position) < SAME_LINE }
        CellLine(
            vertical = vertical,
            position = position,
            start = group.minOf { cells[it].near(across) },
            end = group.maxOf { cells[it].far(across) },
            before = before,
            after = after
        )
    }
}

/**
 * Moves [line] of [cells] towards [target]. The cells beside it keep a usable size, and the line
 * snaps onto other lines in the same direction.
 */
fun moveLine(cells: List<CellRect>, line: CellLine, target: Float): List<CellRect> {
    val vertical = line.vertical
    val beside = line.before + line.after
    // Some layouts start with cells below the usual minimum. Those may not shrink further.
    val minSize = minOf(CustomGridState.MIN_CELL, beside.minOf { cells[it].size(vertical) })
    val low = line.before.maxOf { cells[it].near(vertical) } + minSize
    val high = line.after.minOf { cells[it].far(vertical) } - minSize
    if (low > high) return cells

    val wanted = target.coerceIn(low, high)
    val position = cells.indices
        .flatMap { i ->
            listOfNotNull(
                cells[i].near(vertical).takeIf { i !in line.after },
                cells[i].far(vertical).takeIf { i !in line.before }
            )
        }
        .filter { it in low..high && abs(it - wanted) <= SNAP }
        .minByOrNull { abs(it - wanted) }
        ?: wanted

    return cells.mapIndexed { i, cell ->
        when (i) {
            in line.before -> if (vertical) cell.copy(right = position) else cell.copy(bottom = position)
            in line.after -> if (vertical) cell.copy(left = position) else cell.copy(top = position)
            else -> cell
        }
    }
}

/**
 * Cuts the cell at [index] in half with a [vertical] or horizontal line. The new cell comes right
 * after it in the list. Returns null when the halves would be too small or there are too many cells.
 */
fun splitCell(cells: List<CellRect>, index: Int, vertical: Boolean): List<CellRect>? {
    val cell = cells.getOrNull(index) ?: return null
    if (cells.size >= MAX_PHOTOS || cell.size(vertical) < 2 * CustomGridState.MIN_CELL) return null
    val middle = (cell.near(vertical) + cell.far(vertical)) / 2f
    val halves = if (vertical) {
        listOf(cell.copy(right = middle), cell.copy(left = middle))
    } else {
        listOf(cell.copy(bottom = middle), cell.copy(top = middle))
    }
    return cells.take(index) + halves + cells.drop(index + 1)
}

/**
 * The line of [lines] under the point ([x], [y]), or null. [bounds] is where the cells are drawn.
 * Lines react within [reach] pixels, but less beside narrow cells so their photos can still be touched.
 */
fun lineAt(
    cells: List<CellRect>,
    lines: List<CellLine>,
    bounds: PxRect,
    spacing: BorderSpacing,
    reach: Float,
    x: Float,
    y: Float
): CellLine? {
    val fx = (x - bounds.left) / bounds.width
    val fy = (y - bounds.top) / bounds.height
    fun distance(line: CellLine) =
        if (line.vertical) abs(fx - line.position) * bounds.width else abs(fy - line.position) * bounds.height

    return lines.filter { line ->
        val length = if (line.vertical) bounds.width else bounds.height
        val narrowest = (line.before + line.after).minOf { cells[it].size(line.vertical) } * length
        val halfGap = (if (line.vertical) spacing.horizontal else spacing.vertical) / 2f
        (if (line.vertical) fy else fx) in line.start..line.end &&
            distance(line) <= maxOf(halfGap, minOf(reach, narrowest / 4f))
    }.minByOrNull(::distance)
}

/** Makes room for a new empty cell at [index]. */
fun <T> insertSlot(slots: List<T?>, index: Int): List<T?> =
    if (index >= slots.size) slots else slots.take(index) + null + slots.drop(index)

/** Takes out the slot at [index]. A photo in it moves to the first empty slot, or to the end. */
fun <T> removeSlot(slots: List<T?>, index: Int): List<T?> {
    val item = slots.getOrNull(index)
    val rest = slots.filterIndexed { i, _ -> i != index }
    if (item == null) return rest
    val gap = rest.indexOfFirst { it == null }
    return if (gap < 0) rest + item else rest.mapIndexed { i, other -> if (i == gap) item else other }
}

/** Closes gaps in [slots] when a photo would otherwise be hidden by a layout with [cellCount] cells. */
fun <T> closeGapsFor(slots: List<T?>, cellCount: Int): List<T?> {
    val hidesPhoto = slots.drop(cellCount).any { it != null }
    val hasGap = slots.take(cellCount).any { it == null }
    return if (hidesPhoto && hasGap) slots.filter { it != null } else slots
}
