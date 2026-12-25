// Copyright 2026 polarpolar914
// SPDX-License-Identifier: Apache-2.0
package com.tailgunnerx.piccollage

import kotlin.math.abs
import kotlin.math.ln

/** Most photos one collage can hold (matches the largest custom grid, 5 × 5). */
const val MAX_PHOTOS = 25

/** Photo shapes shown by the Auto layout before any photo has been added. */
private val PLACEHOLDER_ASPECTS = List(4) { 1f }

/**
 * Splits [count] photos over [rows] rows as evenly as possible.
 * Shorter rows come first, so their photos are shown larger at the top.
 */
internal fun rowSizes(count: Int, rows: Int): List<Int> {
    val base = count / rows
    val extra = count % rows
    return List(rows) { if (it < rows - extra) base else base + 1 }
}

/**
 * Lays out any number of photos in full rows with no empty cells.
 *
 * Every photo in a row has the same height and a width proportional to its aspect ratio, so
 * photos are barely cropped. The number of rows is the one whose natural canvas shape is
 * closest to [targetRatio] (width / height).
 */
fun autoRowCells(photoAspects: List<Float>, targetRatio: Float = 1f): List<CellRect> {
    // Extreme panoramas are limited so they cannot squeeze their neighbours to slivers.
    val aspects = photoAspects.ifEmpty { PLACEHOLDER_ASPECTS }.map { it.coerceIn(0.4f, 2.5f) }

    fun split(rows: Int): List<List<Float>> {
        var start = 0
        return rowSizes(aspects.size, rows).map { size ->
            aspects.subList(start, start + size).also { start += size }
        }
    }

    // On a canvas of width 1, a full row of photos is 1 / sum(aspects) high.
    fun heightOf(rows: List<List<Float>>) = rows.sumOf { 1.0 / it.sum() }

    val target = ln(targetRatio.coerceIn(0.25f, 4f).toDouble())
    val rows = (1..aspects.size).map(::split).minBy { abs(ln(1.0 / heightOf(it)) - target) }
    val totalHeight = heightOf(rows).toFloat()

    var top = 0f
    return rows.flatMapIndexed { r, row ->
        val bottom = if (r == rows.lastIndex) 1f else top + 1f / row.sum() / totalHeight
        var left = 0f
        val cells = row.mapIndexed { c, aspect ->
            val right = if (c == row.lastIndex) 1f else left + aspect / row.sum()
            CellRect(left, top, right, bottom).also { left = right }
        }
        top = bottom
        cells
    }
}

/** The preset that holds exactly [count] photos, or Auto when there is none. */
fun suggestLayout(count: Int): CollageType = when (count) {
    2 -> CollageType.SPLIT_VERTICAL
    3 -> CollageType.BIG_LEFT
    4 -> CollageType.GRID_2X2
    5 -> CollageType.GRID_ASYMMETRIC
    6 -> CollageType.GRID_2X3
    9 -> CollageType.GRID_3X3
    else -> CollageType.AUTO_ROWS
}

/** Photo slots and layout after adding photos. */
data class PhotoPlan<T : Any>(val slots: List<T?>, val layout: CollageType)

/**
 * Decides where newly [added] photos go.
 *
 * - They fill the empty cells of the [current] layout when the collage already has photos and
 *   there is room for all of them, or when they fill an empty layout exactly. A Free layout was
 *   made by the user, so having enough room is always enough to keep it.
 * - Otherwise the layout changes to one that fits every photo.
 *
 * Photos in [current] beyond [cellCount] are not visible in the current layout. They stay at the
 * end of the list, up to [MAX_PHOTOS], except when switching to Auto, which shows every slot.
 */
fun <T : Any> planAddPhotos(
    current: List<T?>,
    cellCount: Int,
    layout: CollageType,
    added: List<T>
): PhotoPlan<T> {
    if (added.isEmpty()) return PhotoPlan(current, layout)

    val slots = List(cellCount) { current.getOrNull(it) }
    val visible = slots.filterNotNull()
    val hidden = current.drop(cellCount).filterNotNull()
    val emptyCells = cellCount - visible.size

    val fits = layout != CollageType.AUTO_ROWS &&
        if (visible.isEmpty() && layout != CollageType.FREE) added.size == cellCount else added.size <= emptyCells
    if (fits) {
        val next = added.iterator()
        val filled = slots.map { it ?: if (next.hasNext()) next.next() else null }
        return PhotoPlan((filled + hidden).take(MAX_PHOTOS), layout)
    }

    val all = (visible + added).take(MAX_PHOTOS)
    val newLayout = if (layout == CollageType.AUTO_ROWS) layout else suggestLayout(all.size)
    val kept = if (newLayout == CollageType.AUTO_ROWS) emptyList() else hidden
    return PhotoPlan((all + kept).take(MAX_PHOTOS), newLayout)
}

/**
 * Longest side to decode a photo at when the collage holds [photoCount] photos.
 * More photos mean smaller cells, so each one needs fewer pixels.
 */
fun decodeSizeFor(photoCount: Int): Int = when {
    photoCount <= 4 -> 2400
    photoCount <= 9 -> 1600
    else -> 1200
}

/** Swaps the contents of slots [a] and [b]. Slots past the end count as empty. */
fun <T> swapSlots(slots: List<T?>, a: Int, b: Int): List<T?> {
    val result = slots + List((maxOf(a, b) + 1 - slots.size).coerceAtLeast(0)) { null }
    return result.mapIndexed { i, item ->
        when (i) {
            a -> result[b]
            b -> result[a]
            else -> item
        }
    }
}

/** Index of the cell at ([x], [y]), or null between cells and outside the collage. */
fun cellAt(cells: List<PxRect>, x: Float, y: Float): Int? =
    cells.indexOfFirst { x >= it.left && x < it.right && y >= it.top && y < it.bottom }.takeIf { it >= 0 }
