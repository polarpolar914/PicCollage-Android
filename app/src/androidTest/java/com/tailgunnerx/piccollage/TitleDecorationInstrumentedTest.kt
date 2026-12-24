// Modified in 2026 by polarpolar914 for My Collage, a fork of PicCollage for Android. See NOTICE.
package com.tailgunnerx.piccollage

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TitleDecorationInstrumentedTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    /** Text in the language the device uses. */
    private fun text(id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    @Test
    fun titleWorkflowCustomGradientBoxesAndRenderInPreview() {
        // Open the title editor
        rule.onNodeWithText(text(R.string.tool_title)).performClick()
        rule.onNodeWithText(text(R.string.title_style)).assertIsDisplayed()

        // Trying to apply blank text keeps dialog open and prompts user
        rule.onNodeWithText(text(R.string.title_apply)).performClick()
        rule.onNodeWithText(text(R.string.title_empty)).assertIsDisplayed()

        // Open Custom Banner Gradient dialog from the far-left '+' button
        rule.onNodeWithContentDescription(text(R.string.title_custom_gradient)).performScrollTo().performClick()
        rule.onNodeWithText(text(R.string.title_custom_gradient)).assertIsDisplayed()

        // All 4 direction boxes should align evenly with matching dimensions (no wrapped tall chips)
        val diagBounds = rule.onNodeWithText(text(R.string.gradient_diagonal)).getUnclippedBoundsInRoot()
        val lrBounds = rule.onNodeWithText(text(R.string.gradient_lr)).getUnclippedBoundsInRoot()
        val tbBounds = rule.onNodeWithText(text(R.string.gradient_tb)).getUnclippedBoundsInRoot()
        val radBounds = rule.onNodeWithText(text(R.string.gradient_radial)).getUnclippedBoundsInRoot()

        val heights = listOf(diagBounds.height.value, lrBounds.height.value, tbBounds.height.value, radBounds.height.value)
        assertTrue("Direction box heights drifted: $heights", (heights.maxOrNull()!! - heights.minOrNull()!!) <= 2f)
        val widths = listOf(diagBounds.width.value, lrBounds.width.value, tbBounds.width.value, radBounds.width.value)
        assertTrue("Direction box widths drifted: $widths", (widths.maxOrNull()!! - widths.minOrNull()!!) <= 16f)

        rule.onNodeWithText(text(R.string.done)).performClick()

        // Pick a 3D banner style, enter title text, and apply to collage preview
        rule.onNodeWithText(text(R.string.banner_ribbon)).performScrollTo().performClick()
        rule.onNode(hasSetTextAction()).performScrollTo().performTextInput("Summer Fun")
        rule.onNodeWithText(text(R.string.title_apply)).performClick()

        // Confirm applied title banner exists in CollagePreview ("the building box")
        rule.onNodeWithContentDescription(text(R.string.title_banner_desc, "Summer Fun")).assertIsDisplayed()
    }

    @Test
    fun allEight3dBannersRenderAndScaleCleanlyOnRealBitmaps() {
        val grad = BorderStyle.GradientPattern(listOf(Pink500, Purple600), "Test", GradientDir.DIAGONAL)
        val dimensions = listOf(1080 to 1080, 1440 to 810, 810 to 1440)
        BannerStyle.entries.forEach { style ->
            dimensions.forEach { (w, h) ->
                val title = TitleDecoration(
                    text = "Daycare Friends",
                    style = style,
                    size = TitleSize.MEDIUM,
                    textColor = Color.White,
                    bannerColor = Pink500,
                    bannerGradient = grad
                )
                val regions = computeCanvasRegions(w.toFloat(), h.toFloat(), hasTitle = true, outerBorder = 24f, stripFraction = title.size.stripFraction)
                val titleRect = regions.titleRect!!
                assertTrue(regions.photoRect.top >= titleRect.bottom)

                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                canvas.drawColor(android.graphics.Color.WHITE)
                drawTitleBanner(canvas, titleRect, title)

                // Verify pixels inside titleRect are non-white (banner & text visibly rendered)
                val cx = ((titleRect.left + titleRect.right) / 2f).toInt()
                val cy = ((titleRect.top + titleRect.bottom) / 2f).toInt()
                var nonWhiteCount = 0
                for (dx in -40..40 step 4) {
                    for (dy in -20..20 step 4) {
                        val px = (cx + dx).coerceIn(0, w - 1)
                        val py = (cy + dy).coerceIn(0, h - 1)
                        if (abs(bmp.getPixel(px, py) - android.graphics.Color.WHITE) != 0) {
                            nonWhiteCount++
                        }
                    }
                }
                assertTrue("Expected visible 3D pixels for $style on ${w}x$h", nonWhiteCount > 10)
                bmp.recycle()
            }
        }
        assertEquals(8, BannerStyle.entries.size)
    }

    @Test
    fun multiLine3dBannersRenderAndAllowStickersOverTitleArea() {
        val w = 1080
        val h = 1080
        BannerStyle.entries.forEach { style ->
            val title = TitleDecoration(
                text = "Daycare\nSummer Fun\n2026",
                style = style,
                size = TitleSize.MEDIUM,
                textColor = Color.White,
                bannerColor = Pink500
            )
            val regions = computeCanvasRegions(w.toFloat(), h.toFloat(), hasTitle = true, outerBorder = 24f, stripFraction = title.effectiveStripFraction)
            val titleRect = regions.titleRect!!
            assertTrue(regions.photoRect.top >= titleRect.bottom)

            // Verify negative sticker y (placed up into title strip) draws visible pixels over title area
            val topStickerY = ((titleRect.top + titleRect.bottom) / 2f - regions.photoRect.top) / regions.photoRect.height
            val topSticker = StickerItem(id = 1L, content = StickerContent.VectorArt("star", "Star"), x = 0.1f, y = topStickerY)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(android.graphics.Color.WHITE)
            drawTitleBanner(canvas, titleRect, title)
            drawStickers(canvas, regions.photoRect, listOf(topSticker))
            val stickerPixel = bmp.getPixel((regions.photoRect.left + 0.1f * regions.photoRect.width).toInt(), ((titleRect.top + titleRect.bottom) / 2f).toInt())
            assertTrue("Expected sticker over title strip on $style", stickerPixel != android.graphics.Color.WHITE)
            bmp.recycle()
        }
    }
}
