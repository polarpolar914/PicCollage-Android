// Copyright 2026 polarpolar914
// SPDX-License-Identifier: Apache-2.0
package com.tailgunnerx.piccollage

import androidx.annotation.StringRes

/** Translated names for the options shown in the interface. */

@get:StringRes
val CollageType.labelRes: Int
    get() = when (this) {
        CollageType.AUTO_ROWS -> R.string.layout_auto
        CollageType.FREE -> R.string.layout_free
        CollageType.SPLIT_VERTICAL -> R.string.layout_split_v
        CollageType.SPLIT_HORIZONTAL -> R.string.layout_split_h
        CollageType.BIG_LEFT -> R.string.layout_big_left
        CollageType.BIG_RIGHT -> R.string.layout_big_right
        CollageType.GRID_2X2 -> R.string.layout_2x2
        CollageType.BIG_TOP -> R.string.layout_big_top
        CollageType.BIG_BOTTOM -> R.string.layout_big_bottom
        CollageType.GRID_ASYMMETRIC -> R.string.layout_five
        CollageType.GRID_2X3 -> R.string.layout_2x3
        CollageType.GRID_3X3 -> R.string.layout_3x3
        CollageType.CUSTOM -> R.string.layout_custom
    }

@get:StringRes
val AspectRatioOption.labelRes: Int
    get() = when (this) {
        AspectRatioOption.AUTO -> R.string.ratio_match
        AspectRatioOption.SQUARE -> R.string.ratio_square
        AspectRatioOption.PORTRAIT_4_5, AspectRatioOption.PORTRAIT_3_4, AspectRatioOption.PORTRAIT_2_3 -> R.string.ratio_portrait
        AspectRatioOption.STORY_9_16 -> R.string.ratio_story
        AspectRatioOption.LANDSCAPE_5_4, AspectRatioOption.LANDSCAPE_4_3, AspectRatioOption.LANDSCAPE_3_2 -> R.string.ratio_landscape
        AspectRatioOption.WIDE_16_9 -> R.string.ratio_wide
        AspectRatioOption.CUSTOM -> R.string.ratio_custom
    }

@get:StringRes
val ExportQuality.labelRes: Int
    get() = when (this) {
        ExportQuality.STANDARD -> R.string.quality_standard
        ExportQuality.HIGH -> R.string.quality_high
        ExportQuality.ULTRA -> R.string.quality_ultra
    }

@get:StringRes
val BannerStyle.labelRes: Int
    get() = when (this) {
        BannerStyle.ROUNDED -> R.string.banner_rounded
        BannerStyle.RIBBON -> R.string.banner_ribbon
        BannerStyle.EXTRUDED -> R.string.banner_extruded
        BannerStyle.GLASS -> R.string.banner_glass
        BannerStyle.PLAQUE -> R.string.banner_plaque
        BannerStyle.OUTLINE -> R.string.banner_outline
        BannerStyle.FULL_BAR -> R.string.banner_bar
        BannerStyle.PLAIN -> R.string.banner_plain
    }

@get:StringRes
val TitleFont.labelRes: Int
    get() = when (this) {
        TitleFont.MODERN -> R.string.font_modern
        TitleFont.STORYBOOK -> R.string.font_serif
        TitleFont.PLAYFUL -> R.string.font_playful
        TitleFont.STAMP -> R.string.font_mono
    }

@get:StringRes
val TitleSize.labelRes: Int
    get() = when (this) {
        TitleSize.SMALL -> R.string.size_small
        TitleSize.MEDIUM -> R.string.size_medium
        TitleSize.LARGE -> R.string.size_large
    }

@get:StringRes
val StickerContent.VectorArt.labelRes: Int
    get() = when (key) {
        "sun" -> R.string.sticker_sun
        "rainbow" -> R.string.sticker_rainbow
        "star" -> R.string.sticker_star
        "heart" -> R.string.sticker_heart
        "flower" -> R.string.sticker_flower
        "crown" -> R.string.sticker_crown
        "balloon" -> R.string.sticker_balloon
        else -> R.string.sticker_sparkles
    }
