// Copyright 2026 polarpolar914
// SPDX-License-Identifier: Apache-2.0
package com.tailgunnerx.piccollage

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** A 24 × 24 outline icon drawn from SVG path data. */
private fun lineIcon(name: String, pathData: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(
            pathData = PathParser().parsePathString(pathData).toNodes(),
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
        .build()

val AddPhotoIcon = lineIcon("AddPhoto", "M20 13V18A2 2 0 0 1 18 20H6A2 2 0 0 1 4 18V6A2 2 0 0 1 6 4H12M4 16L8.5 11.5L15 18M18 3V9M15 6H21")
val LayoutIcon = lineIcon("Layout", "M6 4H18A2 2 0 0 1 20 6V18A2 2 0 0 1 18 20H6A2 2 0 0 1 4 18V6A2 2 0 0 1 6 4ZM13 4V20M13 12H20")
val RatioIcon = lineIcon("Ratio", "M5 6H19A2 2 0 0 1 21 8V16A2 2 0 0 1 19 18H5A2 2 0 0 1 3 16V8A2 2 0 0 1 5 6ZM7 12V9.5H9.5M17 12V14.5H14.5")
val SpacingIcon = lineIcon("Spacing", "M4 5H9V19H4ZM15 5H20V19H15ZM12 4V20")
val BackgroundIcon = lineIcon("Background", "M12 3.5C12 3.5 6 9.8 6 14A6 6 0 0 0 18 14C18 9.8 12 3.5 12 3.5ZM9.2 14.5A2.8 2.8 0 0 0 12 17.3")
val TitleIcon = lineIcon("Title", "M5 7.5V5H19V7.5M12 5V19M9 19H15")
val StickerIcon = lineIcon("Sticker", "M20 12A8 8 0 1 1 12 4M12 4C12 9 15 12 20 12M12 4L20 12M8.5 14.5C9.5 16.2 12.5 16.6 14.3 15M8.5 10.5V10.6")
val RotateIcon = lineIcon("Rotate", "M19 12A7 7 0 1 1 16.5 6.6M17 3V7H13")
val SwapIcon = lineIcon("Swap", "M4 8H19M15.5 4.5L19 8L15.5 11.5M20 16H5M8.5 12.5L5 16L8.5 19.5")
val ReplaceIcon = lineIcon("Replace", "M6 4H18A2 2 0 0 1 20 6V18A2 2 0 0 1 18 20H6A2 2 0 0 1 4 18V6A2 2 0 0 1 6 4ZM4 16L8.5 11.5L17 20M14 14.5L16 12.5L20 16.5M15.5 8.3V8.4")
val DeleteIcon = lineIcon("Delete", "M4 7H20M9 7V4H15V7M6 7L7 20H17L18 7M10 11V16M14 11V16")
val CloseIcon = lineIcon("Close", "M6 6L18 18M18 6L6 18")
val VerticalLineIcon = lineIcon("VerticalLine", "M6 4H18A2 2 0 0 1 20 6V18A2 2 0 0 1 18 20H6A2 2 0 0 1 4 18V6A2 2 0 0 1 6 4ZM12 4V20")
val HorizontalLineIcon = lineIcon("HorizontalLine", "M6 4H18A2 2 0 0 1 20 6V18A2 2 0 0 1 18 20H6A2 2 0 0 1 4 18V6A2 2 0 0 1 6 4ZM4 12H20")
val UndoIcon = lineIcon("Undo", "M9 14L4 9L9 4M4 9H14A6 6 0 0 1 14 21H11")
val PlusIcon = lineIcon("Plus", "M12 5V19M5 12H19")
