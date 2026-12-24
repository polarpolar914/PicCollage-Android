// Modified in 2026 by polarpolar914 for My Collage, a fork of PicCollage for Android. See NOTICE.
package com.tailgunnerx.piccollage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Roomy Title & Banner popout studio with a large live banner stage at the top,
 * visual style preview cards, font & size selectors, and full HSV custom color pickers.
 */
@Composable
fun TitleEditorDialog(
    initialTitle: TitleDecoration,
    borderStyle: BorderStyle,
    onApply: (TitleDecoration) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(initialTitle) { mutableStateOf(initialTitle) }
    var overflow by remember { mutableStateOf(false) }
    var emptyTitleError by remember { mutableStateOf(false) }
    var colorPickerTarget by remember { mutableStateOf<Int?>(null) } // 0 = banner, 1 = text
    var showCustomGradientPicker by remember { mutableStateOf(false) }
    val titleFocusRequester = remember { FocusRequester() }

    if (colorPickerTarget != null) {
        val isBanner = colorPickerTarget == 0
        val initColor = if (isBanner) draft.bannerColor else draft.textColor
        Dialog(
            onDismissRequest = { colorPickerTarget = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 640.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Dark800)
                    .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(22.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(if (isBanner) R.string.title_pick_color else R.string.title_pick_text_color),
                        color = White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Dark700)
                            .clickable { colorPickerTarget = null },
                        contentAlignment = Alignment.Center
                    ) { Icon(CloseIcon, stringResource(R.string.close), tint = White, modifier = Modifier.size(16.dp)) }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(initColor)
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                )
                ColorSpectrumPicker(
                    initialColor = initColor,
                    onColorChanged = { picked ->
                        draft = if (isBanner) draft.copy(bannerColor = picked, bannerGradient = null) else draft.copy(textColor = picked)
                    }
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.End)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Accent)
                        .clickable { colorPickerTarget = null }
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                ) { Text(stringResource(R.string.done), color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }

    if (showCustomGradientPicker) {
        var gradC1 by remember {
            mutableStateOf(draft.bannerGradient?.colors?.firstOrNull() ?: draft.bannerColor)
        }
        var gradC2 by remember {
            mutableStateOf(draft.bannerGradient?.colors?.lastOrNull() ?: Purple600)
        }
        var gradDir by remember {
            mutableStateOf(draft.bannerGradient?.dir ?: GradientDir.DIAGONAL)
        }
        var activeStop by remember { mutableStateOf(0) } // 0 = start color, 1 = end color
        val customGrad = BorderStyle.GradientPattern(listOf(gradC1, gradC2), "Custom", gradDir)
        val dirOptions = listOf(
            GradientDir.DIAGONAL to stringResource(R.string.gradient_diagonal),
            GradientDir.LEFT_RIGHT to stringResource(R.string.gradient_lr),
            GradientDir.TOP_BOTTOM to stringResource(R.string.gradient_tb),
            GradientDir.RADIAL_CENTER to stringResource(R.string.gradient_radial)
        )

        LaunchedEffect(gradC1, gradC2, gradDir) {
            draft = draft.copy(bannerGradient = BorderStyle.GradientPattern(listOf(gradC1, gradC2), "Custom", gradDir))
        }

        Dialog(
            onDismissRequest = { showCustomGradientPicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 680.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Dark800)
                    .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(22.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.title_custom_gradient),
                        color = White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Dark700)
                            .clickable { showCustomGradientPicker = false },
                        contentAlignment = Alignment.Center
                    ) { Icon(CloseIcon, stringResource(R.string.close), tint = White, modifier = Modifier.size(16.dp)) }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(customGrad.toBrush(radialCornerRadius = 600f))
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(0 to Pair(stringResource(R.string.gradient_color, 1), gradC1), 1 to Pair(stringResource(R.string.gradient_color, 2), gradC2)).forEach { (idx, info) ->
                            val sel = activeStop == idx
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (sel) Accent.copy(alpha = 0.35f) else Dark700)
                                    .border(1.5.dp, if (sel) AccentLight else Color(0x28FFFFFF), RoundedCornerShape(10.dp))
                                    .clickable { activeStop = idx }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(info.second)
                                        .border(1.dp, White, CircleShape)
                                )
                                Text(
                                    info.first,
                                    color = White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        dirOptions.chunked(2).forEach { rowItems ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                rowItems.forEach { (dirVal, label) ->
                                    val sel = gradDir == dirVal
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (sel) Accent else Dark700)
                                            .border(1.dp, if (sel) Accent else Color(0x28FFFFFF), RoundedCornerShape(10.dp))
                                            .clickable { gradDir = dirVal }
                                            .padding(horizontal = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            label,
                                            color = White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                    key(activeStop) {
                        ColorSpectrumPicker(
                            initialColor = if (activeStop == 0) gradC1 else gradC2,
                            onColorChanged = { picked ->
                                if (activeStop == 0) gradC1 = picked else gradC2 = picked
                            }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.End)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Accent)
                        .clickable { showCustomGradientPicker = false }
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                ) { Text(stringResource(R.string.done), color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .imePadding()
                .heightIn(max = 760.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Dark800)
                .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(24.dp))
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 14.dp, top = 16.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.title_editor), color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Dark700)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) { Icon(CloseIcon, stringResource(R.string.close), tint = White, modifier = Modifier.size(18.dp)) }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Large live banner preview stage over the actual collage border background
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(16.dp))
                        .clipToBounds()
                ) {
                    when (borderStyle) {
                        is BorderStyle.SolidColor -> Spacer(Modifier.fillMaxSize().background(borderStyle.color))
                        is BorderStyle.GradientPattern -> Spacer(Modifier.fillMaxSize().background(borderStyle.toBrush(radialCornerRadius = 600f)))
                        is BorderStyle.ThemedPattern -> Canvas(Modifier.fillMaxSize()) {
                            drawIntoCanvas { c ->
                                drawThemedBackground(c.nativeCanvas, size.width, size.height, borderStyle.theme, patternScale = 2.0f)
                            }
                        }
                    }

                    val previewTitle = if (draft.isActive) draft else draft.copy(text = stringResource(R.string.title_sample))
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val density = LocalDensity.current
                        val wPx = constraints.maxWidth.toFloat()
                        val hPx = constraints.maxHeight.toFloat()
                        val pad = with(density) { 14.dp.toPx() }
                        val heightFraction = (draft.effectiveStripFraction / 0.27f).coerceAtLeast(0.58f)
                        val targetH = (hPx - pad * 2f) * heightFraction
                        val vPad = ((hPx - targetH) / 2f).coerceAtLeast(pad)
                        val rect = PxRect(pad, vPad, maxOf(wPx - pad, pad + 1f), maxOf(hPx - vPad, vPad + 1f))
                        LaunchedEffect(draft) {
                            overflow = draft.isActive && doesTitleOverflow(rect, draft)
                        }
                        Canvas(Modifier.fillMaxSize()) {
                            drawIntoCanvas { c ->
                                drawTitleBanner(c.nativeCanvas, rect, previewTitle)
                            }
                        }
                    }

                    if (!draft.isActive) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x990D0D14))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(stringResource(R.string.title_sample_badge), color = Subtle, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                // Title input
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = draft.text,
                        onValueChange = { raw ->
                            val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
                            val capped = normalized.split('\n').take(3).joinToString("\n").take(80)
                            draft = draft.copy(text = capped)
                            if (capped.isNotBlank()) emptyTitleError = false
                        },
                        singleLine = false,
                        minLines = 1,
                        maxLines = 3,
                        isError = emptyTitleError,
                        label = { Text(stringResource(R.string.title_text), fontSize = 12.sp) },
                        placeholder = { Text(stringResource(R.string.title_placeholder), color = Subtle, fontSize = 14.sp) },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 6.dp)) {
                                Text("${draft.text.length}/80", color = Subtle, fontSize = 10.sp)
                                if (draft.text.isNotEmpty()) {
                                    TextButton(
                                        onClick = { draft = draft.copy(text = "") },
                                        contentPadding = PaddingValues(horizontal = 6.dp)
                                    ) {
                                        Text("✕", color = Subtle, fontSize = 14.sp)
                                    }
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = White,
                            unfocusedTextColor = White,
                            focusedLabelColor = AccentLight,
                            unfocusedLabelColor = Subtle,
                            errorLabelColor = Danger,
                            focusedBorderColor = AccentLight,
                            unfocusedBorderColor = Surface,
                            errorBorderColor = Danger,
                            cursorColor = AccentLight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(titleFocusRequester)
                    )

                    if (emptyTitleError) {
                        Text(
                            stringResource(R.string.title_empty),
                            color = Danger,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    } else if (overflow) {
                        Text(
                            stringResource(R.string.title_overflow),
                            color = PrimaryAction,
                            fontSize = 12.sp
                        )
                    }
                }

                // Visual Banner Style gallery
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.title_style), color = Subtle, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(BannerStyle.entries) { style ->
                            val sel = draft.style == style
                            Column(
                                modifier = Modifier
                                    .width(94.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (sel) Accent.copy(alpha = 0.35f) else Dark700)
                                    .border(2.dp, if (sel) AccentLight else Color(0x22FFFFFF), RoundedCornerShape(14.dp))
                                    .clickable { draft = draft.copy(style = style) }
                                    .padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Dark900)
                                ) {
                                    val padX = 6.dp.toPx()
                                    val padY = 8.dp.toPx()
                                    val thumbRect = PxRect(padX, padY, maxOf(size.width - padX, padX + 1f), maxOf(size.height - padY, padY + 1f))
                                    val sample = draft.copy(text = "ABC", style = style, size = TitleSize.MEDIUM)
                                    drawIntoCanvas { c ->
                                        drawTitleBanner(c.nativeCanvas, thumbRect, sample)
                                    }
                                }
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    stringResource(style.labelRes),
                                    color = if (sel) White else Subtle,
                                    fontSize = 12.sp,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Font & Size
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.title_font), color = Subtle, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        TitleFont.entries.forEach { f ->
                            val sel = draft.font == f
                            val ff = when (f) {
                                TitleFont.MODERN -> FontFamily.SansSerif
                                TitleFont.STORYBOOK -> FontFamily.Serif
                                TitleFont.PLAYFUL -> FontFamily.SansSerif
                                TitleFont.STAMP -> FontFamily.Monospace
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (sel) Accent else Dark700)
                                    .clickable { draft = draft.copy(font = f) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    stringResource(f.labelRes),
                                    color = White,
                                    fontSize = 12.sp,
                                    fontFamily = ff,
                                    fontStyle = if (f == TitleFont.PLAYFUL) FontStyle.Italic else FontStyle.Normal,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        TitleSize.entries.forEach { sz ->
                            val sel = draft.size == sz
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (sel) Accent else Dark700)
                                    .clickable { draft = draft.copy(size = sz) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(stringResource(sz.labelRes), color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Banner Color & Banner Gradient
                if (draft.style != BannerStyle.PLAIN) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.title_color), color = Subtle, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            val isCustomBanner = draft.bannerGradient == null && !BannerPalette.contains(draft.bannerColor)
                            item {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                                        .border(2.5.dp, if (isCustomBanner) White else Color(0x44FFFFFF), CircleShape)
                                        .clickable { colorPickerTarget = 0 }
                                )
                            }
                            items(BannerPalette) { col ->
                                val sel = draft.bannerGradient == null && draft.bannerColor == col
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(col)
                                        .border(2.5.dp, if (sel) White else Color(0x44FFFFFF), CircleShape)
                                        .clickable { draft = draft.copy(bannerColor = col, bannerGradient = null) }
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.title_gradient), color = Subtle, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            val isCustomGradient = draft.bannerGradient != null && !GradientPatterns.contains(draft.bannerGradient)
                            item {
                                val customLabel = stringResource(R.string.title_custom_gradient)
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                                        .border(2.5.dp, if (isCustomGradient) White else Color(0x44FFFFFF), CircleShape)
                                        .semantics { contentDescription = customLabel }
                                        .clickable { showCustomGradientPicker = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("＋", color = White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                            items(GradientPatterns) { gp ->
                                val sel = draft.bannerGradient == gp
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(gp.toBrush(radialCornerRadius = 100f))
                                        .border(2.5.dp, if (sel) White else Color(0x44FFFFFF), CircleShape)
                                        .clickable { draft = draft.copy(bannerGradient = gp) }
                                )
                            }
                        }
                    }
                }

                // Text Color
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.title_text_color), color = Subtle, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val isCustomText = !TitleTextPalette.contains(draft.textColor)
                        item {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                                    .border(2.5.dp, if (isCustomText) AccentLight else Color(0x44FFFFFF), CircleShape)
                                    .clickable { colorPickerTarget = 1 }
                            )
                        }
                        items(TitleTextPalette) { col ->
                            val sel = draft.textColor == col
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .border(2.5.dp, if (sel) AccentLight else Color(0x44FFFFFF), CircleShape)
                                    .clickable { draft = draft.copy(textColor = col) }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }

            // Footer actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (initialTitle.isActive) {
                    TextButton(onClick = { onApply(draft.copy(text = "")) }) {
                        Text(stringResource(R.string.remove), color = Danger, fontSize = 13.sp)
                    }
                } else {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel), color = Subtle, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (initialTitle.isActive) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel), color = Subtle, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Accent)
                        .clickable {
                            if (draft.isActive || initialTitle.isActive) {
                                onApply(draft)
                            } else {
                                emptyTitleError = true
                                runCatching { titleFocusRequester.requestFocus() }
                            }
                        }
                        .padding(horizontal = 26.dp, vertical = 12.dp)
                ) { Text(stringResource(R.string.title_apply), color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

/** Sticker & emoji picker shown in the panel under the collage. */
@Composable
fun InlineStickerBar(
    stickers: List<StickerItem>,
    onAddSticker: (StickerContent) -> Unit,
    onClearStickers: () -> Unit
) {
    var showCustomEmojiDialog by remember { mutableStateOf(false) }
    var customEmojiText by remember { mutableStateOf("") }
    val supportedEmojis = remember { supportedEmojiStickers() }

    if (showCustomEmojiDialog) {
        AlertDialog(
            onDismissRequest = { showCustomEmojiDialog = false },
            containerColor = Dark800,
            title = { Text(stringResource(R.string.sticker_custom), color = White, fontSize = 18.sp) },
            text = {
                OutlinedTextField(
                    value = customEmojiText,
                    onValueChange = { if (it.length <= 8) customEmojiText = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.sticker_custom_hint), color = Subtle) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = White,
                        unfocusedTextColor = White,
                        focusedBorderColor = AccentLight,
                        unfocusedBorderColor = Surface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = customEmojiText.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddSticker(StickerContent.Emoji(trimmed))
                            customEmojiText = ""
                            showCustomEmojiDialog = false
                        }
                    }
                ) { Text(stringResource(R.string.add), color = AccentLight) }
            },
            dismissButton = {
                TextButton(onClick = { showCustomEmojiDialog = false }) {
                    Text(stringResource(R.string.cancel), color = Subtle)
                }
            }
        )
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(32.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.sticker_hint), color = Subtle, fontSize = 13.sp, modifier = Modifier.weight(1f))
            if (stickers.isNotEmpty()) {
                Text(
                    stringResource(R.string.sticker_clear),
                    color = Danger,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onClearStickers)
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                )
            }
        }

        // Local vector stickers
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(LocalVectorStickers) { art ->
                val label = stringResource(art.labelRes)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Dark700)
                        .semantics { contentDescription = label }
                        .clickable { onAddSticker(art) },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(Modifier.size(32.dp)) {
                        drawIntoCanvas { c ->
                            c.nativeCanvas.save()
                            c.nativeCanvas.translate(size.width / 2f, size.height / 2f)
                            drawVectorSticker(c.nativeCanvas, art.key, size.minDimension * 0.44f)
                            c.nativeCanvas.restore()
                        }
                    }
                }
            }
        }

        // System-supported emoji stickers + Custom
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                val label = stringResource(R.string.sticker_custom)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Surface)
                        .semantics { contentDescription = label }
                        .clickable { showCustomEmojiDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(PlusIcon, contentDescription = null, tint = White, modifier = Modifier.size(22.dp))
                }
            }
            items(supportedEmojis) { glyph ->
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Dark700)
                        .clickable { onAddSticker(StickerContent.Emoji(glyph)) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(glyph, fontSize = 24.sp)
                }
            }
        }
    }
}

/**
 * Interactive sticker overlay covering the full collage canvas (so stickers can move freely above
 * [photoRect] into/toward the title bar too), while keeping coordinates normalized to [photoRect]
 * for layout-independent consistency with [CollageRenderer].
 */
@Composable
fun StickerCanvasOverlay(
    photoRect: PxRect,
    canvasWidth: Float = photoRect.right,
    canvasHeight: Float = photoRect.bottom,
    stickers: List<StickerItem>,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
    onUpdateSticker: (Long, (StickerItem) -> StickerItem) -> Unit,
    onBringToFront: (Long) -> Unit,
    onDelete: (Long) -> Unit
) {
    val density = LocalDensity.current
    val pw = photoRect.width.coerceAtLeast(1f)
    val ph = photoRect.height.coerceAtLeast(1f)
    val cw = canvasWidth.coerceAtLeast(pw)
    val ch = canvasHeight.coerceAtLeast(ph)
    val baseSide = minOf(pw, ph)

    val currentStickers by rememberUpdatedState(stickers)
    val currentSelectedId by rememberUpdatedState(selectedId)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnUpdate by rememberUpdatedState(onUpdateSticker)

    fun boxSizeFor(s: StickerItem): Float =
        maxOf(with(density) { 48.dp.toPx() }, s.sizeFraction * baseSide * 1.12f)

    Box(
        modifier = Modifier
            .size(with(density) { cw.toDp() }, with(density) { ch.toDp() })
            .clipToBounds()
            .pointerInput(pw, ph, photoRect.left, photoRect.top, cw, ch) {
                val slop = viewConfiguration.touchSlop
                val handleRadius = 26.dp.toPx()
                val minStickerTouch = 30.dp.toPx()
                val edgePadX = minOf(cw * 0.02f, 10.dp.toPx())
                val edgePadY = minOf(ch * 0.02f, 10.dp.toPx())

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val list = currentStickers
                    val sel = list.firstOrNull { it.id == currentSelectedId }

                    // 1) Check bottom-right 1-finger Resize & Rotate handle on selected sticker
                    if (sel != null) {
                        val bSize = boxSizeFor(sel)
                        val cx = photoRect.left + sel.x * pw
                        val cy = photoRect.top + sel.y * ph
                        val hx = cx + bSize / 2f
                        val hy = cy + bSize / 2f
                        if (hypot(down.position.x - hx, down.position.y - hy) <= handleRadius) {
                            down.consume()
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val chPtr = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull { it.pressed }
                                        ?: break
                                    if (!chPtr.pressed) break
                                    if (chPtr.positionChanged()) {
                                        val prevX = chPtr.previousPosition.x - cx
                                        val prevY = chPtr.previousPosition.y - cy
                                        val curX = chPtr.position.x - cx
                                        val curY = chPtr.position.y - cy
                                        val prevDist = hypot(prevX, prevY).coerceAtLeast(10f)
                                        val curDist = hypot(curX, curY).coerceAtLeast(10f)
                                        var angleDelta = ((atan2(curY.toDouble(), curX.toDouble()) -
                                            atan2(prevY.toDouble(), prevX.toDouble())) * 180.0 / PI).toFloat()
                                        if (angleDelta > 180f) angleDelta -= 360f
                                        if (angleDelta < -180f) angleDelta += 360f
                                        currentOnUpdate(sel.id) { s ->
                                            s.copy(
                                                sizeFraction = (s.sizeFraction * (curDist / prevDist)).coerceIn(0.06f, 0.55f),
                                                rotationDeg = (s.rotationDeg + angleDelta) % 360f
                                            )
                                        }
                                        chPtr.consume()
                                    }
                                    if (event.changes.none { it.pressed }) break
                                }
                            return@awaitEachGesture
                        }
                    }

                    // 2) Hit-test topmost sticker under pointer
                    val hit = list.asReversed().firstOrNull { s ->
                        val cx = photoRect.left + s.x * pw
                        val cy = photoRect.top + s.y * ph
                        val half = maxOf(minStickerTouch, s.sizeFraction * baseSide * 0.65f)
                        hypot(down.position.x - cx, down.position.y - cy) <= half
                    }

                    if (hit != null) {
                        var pastSlop = false
                        var totalMove = 0f
                            while (true) {
                                val event = awaitPointerEvent()
                                val anyPressed = event.changes.any { it.pressed }
                                val pan = event.calculatePan()
                                val zoom = event.calculateZoom()
                                val rot = event.calculateRotation()
                                totalMove += hypot(pan.x, pan.y)

                                if (!pastSlop && (totalMove > slop || kotlin.math.abs(zoom - 1f) > 0.02f || kotlin.math.abs(rot) > 1f)) {
                                    pastSlop = true
                                    if (currentSelectedId != hit.id) currentOnSelect(hit.id)
                                }

                                if (pastSlop && (pan != Offset.Zero || zoom != 1f || rot != 0f)) {
                                    currentOnUpdate(hit.id) { s ->
                                        val nextCx = (photoRect.left + s.x * pw + pan.x).coerceIn(edgePadX, cw - edgePadX)
                                        val nextCy = (photoRect.top + s.y * ph + pan.y).coerceIn(edgePadY, ch - edgePadY)
                                        s.copy(
                                            x = (nextCx - photoRect.left) / pw,
                                            y = (nextCy - photoRect.top) / ph,
                                            sizeFraction = (s.sizeFraction * zoom).coerceIn(0.06f, 0.55f),
                                            rotationDeg = (s.rotationDeg + rot) % 360f
                                        )
                                    }
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                } else if (!anyPressed) {
                                    // Tap without drag: only select sticker if no badge button consumed the tap
                                    if (event.changes.none { it.isConsumed }) {
                                        currentOnSelect(hit.id)
                                    }
                                    break
                                }
                                if (!anyPressed) break
                            }
                    } else {
                        // 3) Empty space tap: deselect
                        var totalMove = 0f
                        while (true) {
                            val event = awaitPointerEvent()
                            val chPtr = event.changes.firstOrNull { it.id == down.id }
                            if (chPtr != null) {
                                totalMove += hypot(chPtr.position.x - chPtr.previousPosition.x, chPtr.position.y - chPtr.previousPosition.y)
                            }
                            if (event.changes.none { it.pressed }) {
                                if (totalMove <= slop && event.changes.none { it.isConsumed }) {
                                    currentOnSelect(null)
                                }
                                break
                            }
                        }
                    }
                }
            }
    ) {
        val selected = stickers.firstOrNull { it.id == selectedId }
        if (selected != null) {
            val boxPx = boxSizeFor(selected)
            val cx = photoRect.left + selected.x * pw
            val cy = photoRect.top + selected.y * ph
            val left = cx - boxPx / 2f
            val top = cy - boxPx / 2f

            Canvas(Modifier.fillMaxSize()) {
                drawRect(
                    color = Color.White,
                    topLeft = Offset(left, top),
                    size = androidx.compose.ui.geometry.Size(boxPx, boxPx),
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                    )
                )
            }

            val badgePx = with(density) { 26.dp.toPx() }
            val handlePx = with(density) { 28.dp.toPx() }
            val maxX = (cw - badgePx).roundToInt().coerceAtLeast(0)
            val maxY = (ch - badgePx).roundToInt().coerceAtLeast(0)

            // Top-left: Bring to front ↑ (when multiple stickers exist)
            if (stickers.size > 1) {
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (left - badgePx / 2f).roundToInt().coerceIn(0, maxX),
                                (top - badgePx / 2f).roundToInt().coerceIn(0, maxY)
                            )
                        }
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Dark900.copy(alpha = 0.9f))
                        .border(1.5.dp, White, CircleShape)
                        .clickable { onBringToFront(selected.id) },
                    contentAlignment = Alignment.Center
                ) { Text("↑", color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }

            // Top-right: Delete ✕
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (left + boxPx - badgePx / 2f).roundToInt().coerceIn(0, maxX),
                            (top - badgePx / 2f).roundToInt().coerceIn(0, maxY)
                        )
                    }
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFC62828))
                    .border(1.5.dp, White, CircleShape)
                    .clickable { onDelete(selected.id) },
                contentAlignment = Alignment.Center
            ) { Text("✕", color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }

            // Bottom-right: 1-finger Resize & Rotate handle ⤡ (handled by parent pointerInput)
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (left + boxPx - handlePx / 2f).roundToInt().coerceIn(0, (cw - handlePx).roundToInt().coerceAtLeast(0)),
                            (top + boxPx - handlePx / 2f).roundToInt().coerceIn(0, (ch - handlePx).roundToInt().coerceAtLeast(0))
                        )
                    }
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Accent)
                    .border(1.5.dp, White, CircleShape),
                contentAlignment = Alignment.Center
            ) { Text("⤡", color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        }
    }
}
