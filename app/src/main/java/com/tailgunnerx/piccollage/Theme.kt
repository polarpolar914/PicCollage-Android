// Copyright 2026 polarpolar914
// SPDX-License-Identifier: Apache-2.0
package com.tailgunnerx.piccollage

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ─── Interface colours ───────────────────────────────────────────────────────
// Neutral greys keep attention on the photos. Colours come from the app icon.

/** Screen background. */
val Dark900 = Color(0xFF15181A)
/** Panels and dialogs. */
val Dark800 = Color(0xFF1E2326)
/** Controls on a panel. */
val Dark700 = Color(0xFF2B3236)
/** Raised or disabled parts of a control. */
val Surface = Color(0xFF3A4348)
val Subtle = Color(0xFFA9B3B7)
val White = Color(0xFFFFFFFF)

/** Selected controls and secondary buttons, with white text on top. */
val Accent = Color(0xFF1B7F75)
/** Accent for text, icons and outlines on dark surfaces. */
val AccentLight = Color(0xFF6CCABC)
/** The one main action on the screen, with [OnPrimaryAction] text on top. */
val PrimaryAction = Color(0xFFFFB74D)
val OnPrimaryAction = Color(0xFF2B1B00)
val Danger = Color(0xFFFF8A80)

@Composable
fun MyCollageTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = AccentLight,
            onPrimary = Dark900,
            secondaryContainer = Surface,
            background = Dark900,
            onBackground = White,
            surface = Dark800,
            onSurface = White,
            surfaceVariant = Dark700,
            onSurfaceVariant = Subtle,
            error = Danger
        ),
        content = content
    )
}
