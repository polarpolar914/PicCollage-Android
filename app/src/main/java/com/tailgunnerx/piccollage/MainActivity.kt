// Modified in 2026 by polarpolar914 for My Collage, a fork of PicCollage for Android. See NOTICE.
package com.tailgunnerx.piccollage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

// ─── Collage colours ────────────────────────────────────────────────────────────────
val Pink500   = Color(0xFFE91E8C)
val Purple600 = Color(0xFF6A1BDB)

enum class GradientDir { DIAGONAL, REVERSE_DIAGONAL, TOP_BOTTOM, LEFT_RIGHT, RADIAL_CENTER, RADIAL_CORNER, SWEEP }

sealed class BorderStyle {
    data class SolidColor(val color: Color) : BorderStyle()
    data class GradientPattern(val colors: List<Color>, val label: String, val dir: GradientDir = GradientDir.DIAGONAL) : BorderStyle()
    data class ThemedPattern(val theme: PatternTheme) : BorderStyle()
}

class PhotoState(initialBitmap: Bitmap) {
    var bitmap by mutableStateOf(initialBitmap)
    var panX by mutableStateOf(0f)
    var panY by mutableStateOf(0f)
    var zoom by mutableStateOf(1f)
    var scaleModeOverride by mutableStateOf<PhotoScaleMode?>(null)

    fun effectiveMode(defaultMode: PhotoScaleMode): PhotoScaleMode = scaleModeOverride ?: defaultMode

    fun toPhotoData(defaultMode: PhotoScaleMode) = PhotoData(
        bitmap = bitmap,
        panX = panX,
        panY = panY,
        zoom = zoom,
        scaleMode = effectiveMode(defaultMode)
    )
}

// ─── Activity ────────────────────────────────────────────────────────────────
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val barStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
        setContent {
            MyCollageTheme { EditorScreen() }
        }
    }
}

/**
 * Decodes an image downsampled so its longest side is at most [maxDim].
 * Full-resolution camera photos are ~50 MB each in memory, which would quickly
 * run out of memory with 9+ photo layouts.
 */
fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int = 2400): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxDim) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null

    val orientation = runCatching {
        context.contentResolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
    }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

    val matrix = android.graphics.Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.preScale(-1f, 1f) }
        ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.preScale(-1f, 1f) }
        else -> return raw
    }
    return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
}

fun BorderStyle.GradientPattern.toBrush(radialCornerRadius: Float): Brush = when (dir) {
    GradientDir.TOP_BOTTOM -> Brush.verticalGradient(colors)
    GradientDir.LEFT_RIGHT -> Brush.horizontalGradient(colors)
    GradientDir.REVERSE_DIAGONAL -> Brush.linearGradient(colors, start = Offset(Float.POSITIVE_INFINITY, 0f), end = Offset(0f, Float.POSITIVE_INFINITY))
    GradientDir.RADIAL_CENTER -> Brush.radialGradient(colors)
    GradientDir.RADIAL_CORNER -> Brush.radialGradient(colors, center = Offset(0f, 0f), radius = radialCornerRadius)
    GradientDir.SWEEP -> Brush.sweepGradient(colors)
    else -> Brush.linearGradient(colors)
}

val GradientPatterns = listOf(
        BorderStyle.GradientPattern(listOf(Color(0xFF00FFFF), Color(0xFF7B00FF), Color(0xFFFF00FF), Color(0xFF00FFCC), Color(0xFF0055FF)), "Neon Night", GradientDir.DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFF4B0082), Color(0xFF7B00FF), Color(0xFF00FFD5), Color(0xFF00BFFF), Color(0xFF8A2BE2)), "Cyber Violet", GradientDir.TOP_BOTTOM),
        BorderStyle.GradientPattern(listOf(Color(0xFFFF6600), Color(0xFFFF0066), Color(0xFFFFD700), Color(0xFFFF3300), Color(0xFFFF9900)), "Blaze", GradientDir.LEFT_RIGHT),
        BorderStyle.GradientPattern(listOf(Color(0xFF003366), Color(0xFF00BFFF), Color(0xFF7FFFD4), Color(0xFF00FFFF), Color(0xFF1E90FF)), "Electric Ocean", GradientDir.REVERSE_DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFF39FF14), Color(0xFF00FF7F), Color(0xFF00FFCC), Color(0xFFADFF2F), Color(0xFF39FF14)), "Matrix Green", GradientDir.RADIAL_CENTER),
        BorderStyle.GradientPattern(listOf(Color(0xFFFF007F), Color(0xFFFF4500), Color(0xFFFFD700), Color(0xFFFF69B4), Color(0xFFFF6347)), "Sunset Rave", GradientDir.DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFF00F5D4), Color(0xFF7209B7), Color(0xFFF72585), Color(0xFF4361EE), Color(0xFF4CC9F0)), "Aurora", GradientDir.TOP_BOTTOM),
        BorderStyle.GradientPattern(listOf(Color(0xFFFFB3C6), Color(0xFFCDB4DB), Color(0xFFA2D2FF), Color(0xFFBDE0FE), Color(0xFFFFAFCC)), "Cotton Candy", GradientDir.LEFT_RIGHT),
        BorderStyle.GradientPattern(listOf(Color(0xFFFF0080), Color(0xFF8B00FF), Color(0xFF001AFF), Color(0xFF00BFFF), Color(0xFFFF0080)), "Retrowave", GradientDir.REVERSE_DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFFFF4500), Color(0xFFFF8C00), Color(0xFFFFD700), Color(0xFFFFFFE0), Color(0xFFFF6347)), "Lava Core", GradientDir.RADIAL_CENTER),
        BorderStyle.GradientPattern(listOf(Color(0xFF00FF00), Color(0xFF00FFAA), Color(0xFF0088FF), Color(0xFFAA00FF), Color(0xFFFF0088)), "Tropic Fusion", GradientDir.DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFFFF8C00), Color(0xFFFFB300), Color(0xFFFFD700), Color(0xFFFFEA00), Color(0xFFFF6500)), "Golden Hour", GradientDir.LEFT_RIGHT),
        BorderStyle.GradientPattern(listOf(Color(0xFFE0F7FA), Color(0xFF80DEEA), Color(0xFF00BCD4), Color(0xFF006064), Color(0xFF80CBC4)), "Ice Storm", GradientDir.TOP_BOTTOM),
        BorderStyle.GradientPattern(listOf(Color(0xFFFF0000), Color(0xFFFF7700), Color(0xFFFFFF00), Color(0xFF00FF00), Color(0xFF0000FF), Color(0xFF8B00FF)), "Carnival", GradientDir.REVERSE_DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFFB76E79), Color(0xFFD4A017), Color(0xFFE8C4A0), Color(0xFFC9956C), Color(0xFFB76E79)), "Rose Gold", GradientDir.RADIAL_CORNER),
        BorderStyle.GradientPattern(listOf(Color(0xFF2E0047), Color(0xFF7B2D8B), Color(0xFFE040FB), Color(0xFFFF6E40), Color(0xFFFFD740)), "Deep Galaxy", GradientDir.RADIAL_CENTER),
        // 5 new dynamic entries
        BorderStyle.GradientPattern(listOf(Color(0xFF0FF0FC), Color(0xFF00B4D8), Color(0xFF9B5DE5), Color(0xFFF15BB5), Color(0xFFFEE440), Color(0xFF00F5D4)), "Prism", GradientDir.DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFFFF1744), Color(0xFFFF6D00), Color(0xFFFFEA00), Color(0xFF76FF03), Color(0xFF00E5FF), Color(0xFFD500F9)), "Full Spectrum", GradientDir.LEFT_RIGHT),
        BorderStyle.GradientPattern(listOf(Color(0xFF212121), Color(0xFF37474F), Color(0xFF00E5FF), Color(0xFF1DE9B6), Color(0xFF212121)), "Obsidian Glow", GradientDir.RADIAL_CENTER),
        BorderStyle.GradientPattern(listOf(Color(0xFFAA00FF), Color(0xFFFF6EC7), Color(0xFFFFD700), Color(0xFFFF4081), Color(0xFF40C4FF), Color(0xFFAA00FF)), "Holographic", GradientDir.REVERSE_DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFFFF6B6B), Color(0xFFFF8E53), Color(0xFFFF6B6B), Color(0xFFFF8E53), Color(0xFFFECE00), Color(0xFFFF6B6B)), "Phoenix", GradientDir.RADIAL_CORNER),
        // 5 additional dynamic gradients
        BorderStyle.GradientPattern(listOf(Color(0xFF0B0033), Color(0xFF3700B3), Color(0xFF6200EE), Color(0xFFBB86FC), Color(0xFFFF00FF)), "Starry Nebula", GradientDir.DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFF1A1A1A), Color(0xFF32CD32), Color(0xFF00CED1), Color(0xFF1A1A1A)), "Cyber Lime", GradientDir.LEFT_RIGHT),
        BorderStyle.GradientPattern(listOf(Color(0xFFFF4E50), Color(0xFFFC913A), Color(0xFFF9D423), Color(0xFFEDE574)), "Sunset Silk", GradientDir.TOP_BOTTOM),
        BorderStyle.GradientPattern(listOf(Color(0xFF000428), Color(0xFF004e92), Color(0xFF0083B0), Color(0xFF00B4DB)), "Oceanic Drift", GradientDir.REVERSE_DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFF000000), Color(0xFF4B0000), Color(0xFFB22222), Color(0xFFFF4500), Color(0xFFFFD700)), "Solar Eclipse", GradientDir.RADIAL_CENTER),
        // 24 v1.1 luxury, pastel, botanical, metallic & conical sweep gradients (50 total)
        BorderStyle.GradientPattern(listOf(Color(0xFF062C1E), Color(0xFF0F6B4A), Color(0xFF2ECC71), Color(0xFFD4AF37), Color(0xFFF9E79F)), "Emerald Gold", GradientDir.DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFFFFF0F5), Color(0xFFFFC1CC), Color(0xFFFF8DA1), Color(0xFFE75480), Color(0xFFFFD1DC)), "Sakura Bloom", GradientDir.TOP_BOTTOM),
        BorderStyle.GradientPattern(listOf(Color(0xFF0A0A0F), Color(0xFF1C1C28), Color(0xFF8E6E2F), Color(0xFFD4AF37), Color(0xFFFFF1A8), Color(0xFF1C1C28)), "Midnight Gold", GradientDir.REVERSE_DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFFFFFBF0), Color(0xFFF7E7CE), Color(0xFFEAD2AC), Color(0xFFD4B895), Color(0xFFFFF8E7)), "Champagne Pearl", GradientDir.DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFF2C3E50), Color(0xFF7F8C8D), Color(0xFFECF0F1), Color(0xFFBDC3C7), Color(0xFF34495E), Color(0xFFECF0F1)), "Brushed Silver", GradientDir.LEFT_RIGHT),
        BorderStyle.GradientPattern(listOf(Color(0xFF3E1F0D), Color(0xFFB87333), Color(0xFFE59866), Color(0xFF48C9B0), Color(0xFF1ABC9C)), "Copper Patina", GradientDir.DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFFF4F9E9), Color(0xFFC8E6C9), Color(0xFF81C784), Color(0xFF4CAF50), Color(0xFFE8F5E9)), "Matcha Latte", GradientDir.TOP_BOTTOM),
        BorderStyle.GradientPattern(listOf(Color(0xFFF3E5F5), Color(0xFFE1BEE7), Color(0xFFCE93D8), Color(0xFF9575CD), Color(0xFFD1C4E9)), "Lavender Mist", GradientDir.DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFFFFF3E0), Color(0xFFFFCCBC), Color(0xFFFF8A65), Color(0xFFFF7043), Color(0xFFFFAB91)), "Peach Sorbet", GradientDir.LEFT_RIGHT),
        BorderStyle.GradientPattern(listOf(Color(0xFFFF5252), Color(0xFFD50000), Color(0xFF8E0000), Color(0xFF3B0000), Color(0xFF1A0000)), "Crimson Velvet", GradientDir.RADIAL_CENTER),
        BorderStyle.GradientPattern(listOf(Color(0xFF03045E), Color(0xFF023E8A), Color(0xFF0077B6), Color(0xFF00B4D8), Color(0xFF90E0EF)), "Royal Sapphire", GradientDir.REVERSE_DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFF4A1208), Color(0xFF9B2226), Color(0xFFCA6702), Color(0xFFEE9B00), Color(0xFFE9D8A6)), "Autumn Maple", GradientDir.DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFFF4E1D2), Color(0xFFE07A5F), Color(0xFFC85A32), Color(0xFF81B29A), Color(0xFFF2CC8F)), "Desert Terracotta", GradientDir.TOP_BOTTOM),
        BorderStyle.GradientPattern(listOf(Color(0xFF081C15), Color(0xFF1B4332), Color(0xFF2D6A4F), Color(0xFF52B788), Color(0xFF95D5B2)), "Forest Canopy", GradientDir.TOP_BOTTOM),
        BorderStyle.GradientPattern(listOf(Color(0xFFEDF2F4), Color(0xFFCFD8DC), Color(0xFF90A4AE), Color(0xFF546E7A), Color(0xFF263238)), "Nordic Frost", GradientDir.DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFF1B0F0A), Color(0xFF3E2723), Color(0xFF6D4C41), Color(0xFFA1887F), Color(0xFFD7CCC8)), "Espresso Roast", GradientDir.REVERSE_DIAGONAL),
        BorderStyle.GradientPattern(listOf(Color(0xFFF8E8FF), Color(0xFFD05CE3), Color(0xFF8E24AA), Color(0xFF4A148C), Color(0xFF1A0033)), "Amethyst Crystal", GradientDir.RADIAL_CORNER),
        BorderStyle.GradientPattern(listOf(Color(0xFFFF1E56), Color(0xFFFF6B81), Color(0xFFFFF59D), Color(0xFF2ED573), Color(0xFF00A86B)), "Watermelon Pop", GradientDir.LEFT_RIGHT),
        BorderStyle.GradientPattern(listOf(Color(0xFFFF71CE), Color(0xFF01CDFE), Color(0xFF05FFA1), Color(0xFFB967FF), Color(0xFFFFFB96)), "Vaporwave Mall", GradientDir.TOP_BOTTOM),
        BorderStyle.GradientPattern(listOf(Color(0xFFFF8A65), Color(0xFFE53935), Color(0xFF880E4F), Color(0xFF311B92), Color(0xFF070510)), "Blood Moon", GradientDir.RADIAL_CENTER),
        BorderStyle.GradientPattern(listOf(Color(0xFF80FFDB), Color(0xFF00F5D4), Color(0xFF00BBF9), Color(0xFF0A1128), Color(0xFF000814)), "Bioluminescence", GradientDir.RADIAL_CENTER),
        BorderStyle.GradientPattern(listOf(Color(0xFFFF1744), Color(0xFFFF9100), Color(0xFFFFEA00), Color(0xFF00E676), Color(0xFF00E5FF), Color(0xFF2979FF), Color(0xFFD500F9), Color(0xFFFF1744)), "Color Wheel", GradientDir.SWEEP),
        BorderStyle.GradientPattern(listOf(Color(0xFFFFC8DD), Color(0xFFBDE0FE), Color(0xFFCFFAFE), Color(0xFFD8F3DC), Color(0xFFFEF9C3), Color(0xFFE9D5FF), Color(0xFFFFC8DD)), "Iridescent Pearl", GradientDir.SWEEP),
        BorderStyle.GradientPattern(listOf(Color(0xFF000000), Color(0xFF3A3A3A), Color(0xFFFFFFFF), Color(0xFF555555), Color(0xFF0A0A0A)), "Noir Monochrome", GradientDir.DIAGONAL)
)

// ─── Mini thumbnail showing the grid shape ───────────────────────────────────
@Composable
fun LayoutThumbnail(cells: List<CellRect>, isSelected: Boolean) {
    val cellColor = if (isSelected) White else Subtle.copy(alpha = 0.55f)
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) Accent else Dark700)
    ) {
        Canvas(Modifier.fillMaxSize().padding(7.dp)) {
            val gap = 2.dp.toPx()
            val corner = CornerRadius(2.dp.toPx())
            cells.forEach { c ->
                val r = c.toPx(size.width, size.height, gap)
                drawRoundRect(cellColor, topLeft = Offset(r.left, r.top), size = Size(r.width, r.height), cornerRadius = corner)
            }
        }
    }
}

// ─── Color Spectrum Picker ───────────────────────────────────────────────────
@Composable
fun ColorSpectrumPicker(
    initialColor: Color,
    onColorChanged: (Color) -> Unit
) {
    var hsv by remember { 
        val hsvArr = FloatArray(3)
        android.graphics.Color.colorToHSV(initialColor.toArgb(), hsvArr)
        mutableStateOf(hsvArr) 
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(8.dp))
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.isNotEmpty()) {
                                val pos = event.changes.first().position
                                val sat = (pos.x / size.width).coerceIn(0f, 1f)
                                val value = 1f - (pos.y / size.height).coerceIn(0f, 1f)
                                hsv = floatArrayOf(hsv[0], sat, value)
                                onColorChanged(Color(android.graphics.Color.HSVToColor(hsv)))
                            }
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val hueColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], 1f, 1f)))
                drawRect(brush = Brush.horizontalGradient(colors = listOf(Color.White, hueColor)))
                drawRect(brush = Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Black)))

                val thumbX = hsv[1] * size.width
                val thumbY = (1f - hsv[2]) * size.height
                drawCircle(
                    color = Color.White,
                    radius = 8.dp.toPx(),
                    center = androidx.compose.ui.geometry.Offset(thumbX, thumbY),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .clip(RoundedCornerShape(15.dp))
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.isNotEmpty()) {
                                val pos = event.changes.first().position
                                val hue = (pos.x / size.width).coerceIn(0f, 1f) * 360f
                                hsv = floatArrayOf(hue, hsv[1], hsv[2])
                                onColorChanged(Color(android.graphics.Color.HSVToColor(hsv)))
                            }
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Red, Color.Yellow, Color.Green, Color.Cyan,
                            Color.Blue, Color.Magenta, Color.Red
                        )
                    )
                )
                val thumbX = (hsv[0] / 360f) * size.width
                drawCircle(
                    color = Color.White,
                    radius = 12.dp.toPx(),
                    center = androidx.compose.ui.geometry.Offset(thumbX, size.height / 2f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                )
            }
        }
    }
}

@Composable
fun PhotoCell(
    state: PhotoState,
    scaleMode: PhotoScaleMode,
    cornerRadius: Float,
    modifier: Modifier
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val bmp = state.bitmap
    val shader = remember(bmp) {
        android.graphics.BitmapShader(bmp, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
    }
    val matrix = remember { android.graphics.Matrix() }
    val paint = remember(shader) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG).apply {
            this.shader = shader
        }
    }
    val currentScaleMode by rememberUpdatedState(scaleMode)
    Canvas(
        modifier = modifier
            .clipToBounds()
            .pointerInput(state) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val cw = canvasSize.width.toFloat()
                    val ch = canvasSize.height.toFloat()
                    if (cw > 0f && ch > 0f) {
                        val b = state.bitmap
                        val newZoom = (state.zoom * zoom).coerceIn(1f, 5f)
                        state.zoom = newZoom
                        val p = computePhotoPlacement(
                            bmpW = b.width.toFloat(),
                            bmpH = b.height.toFloat(),
                            cellLeft = 0f,
                            cellTop = 0f,
                            cellWidth = cw,
                            cellHeight = ch,
                            mode = currentScaleMode,
                            zoom = newZoom,
                            panX = state.panX + pan.x / cw,
                            panY = state.panY + pan.y / ch
                        )
                        state.panX = (state.panX + pan.x / cw).coerceIn(-p.maxPanX, p.maxPanX)
                        state.panY = (state.panY + pan.y / ch).coerceIn(-p.maxPanY, p.maxPanY)
                    }
                }
            }
    ) {
        val dstWidth = size.width
        val dstHeight = size.height
        if (dstWidth <= 0f || dstHeight <= 0f) return@Canvas
        canvasSize = IntSize(dstWidth.toInt(), dstHeight.toInt())
        val bmpWidth = bmp.width.toFloat()
        val bmpHeight = bmp.height.toFloat()
        if (bmpWidth <= 0f || bmpHeight <= 0f) return@Canvas

        val placement = computePhotoPlacement(
            bmpW = bmpWidth,
            bmpH = bmpHeight,
            cellLeft = 0f,
            cellTop = 0f,
            cellWidth = dstWidth,
            cellHeight = dstHeight,
            mode = scaleMode,
            zoom = state.zoom,
            panX = state.panX,
            panY = state.panY
        )
        val src = android.graphics.RectF(placement.srcLeft, placement.srcTop, placement.srcRight, placement.srcBottom)
        val dst = android.graphics.RectF(placement.dstLeft, placement.dstTop, placement.dstRight, placement.dstBottom)
        matrix.setRectToRect(src, dst, android.graphics.Matrix.ScaleToFit.FILL)
        shader.setLocalMatrix(matrix)
        val rPx = cornerRadius.dp.toPx()
        drawIntoCanvas { c ->
            if (rPx > 0f) c.nativeCanvas.drawRoundRect(dst, rPx, rPx, paint)
            else c.nativeCanvas.drawRect(dst, paint)
        }
    }
}
