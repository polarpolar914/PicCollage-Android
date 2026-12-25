// Modified in 2026 by polarpolar914 for My Collage, a fork of PicCollage for Android. See NOTICE.
package com.tailgunnerx.piccollage

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

const val GITHUB_URL = "https://github.com/polarpolar914/PicCollage-Android"
const val ORIGINAL_GITHUB_URL = "https://github.com/tailgunnerx/PicCollage-Android"

data class ChangelogEntry(val version: String, val date: String, val notes: String)

val CHANGELOG = listOf(
    ChangelogEntry(
        version = "1.7",
        date = "2026-12-25",
        notes = "• Hold the line between two cells and drag it to resize them, in every layout\n" +
            "• Added Vertical line and Horizontal line: tap a cell to split it and make your own layout\n" +
            "• Added the Free layout, which keeps the cells you made, with Undo"
    ),
    ChangelogEntry(
        version = "1.6",
        date = "2026-12-24",
        notes = "• Hold a photo and drag it onto another cell to swap them\n" +
            "• Added a Reset button that starts a new collage"
    ),
    ChangelogEntry(
        version = "1.5",
        date = "2026-12-24",
        notes = "• First release of My Collage, a fork of PicCollage for Android by tailgunnerx. Versions 1.0 to 1.4 below are the original project's releases\n" +
            "• Added Add photos: pick up to 25 photos at once and get a matching layout\n" +
            "• Added Auto layout: rows that fit any number of photos with little or no cropping\n" +
            "• New editor: the collage always stays in view, tools sit at the bottom, and tapping a photo shows its actions\n" +
            "• Added Swap and Replace for photos\n" +
            "• Added Korean\n" +
            "• Removed the photo library permission. The system photo picker does not need it"
    ),
    ChangelogEntry(
        version = "1.4",
        date = "2026-12-12",
        notes = "• Added Title & Banner studio popout with live multi-line preview (up to 3 lines), 8 3D banner styles (3D Pill, 3D Ribbon, 3D Block, 3D Glass, 3D Ticket, 3D Neon, 3D Bar, 3D Text), 4 fonts, 3 sizes, custom solid HSV colors, 50 gradient presets & a custom 2-color gradient builder (#6)\n" +
            "• Added inline Stickers & Emoji picker right below the preview with offline vector stickers, system-supported emojis (+ custom input), smooth full-canvas drag (including over the title strip), 1-finger resize/rotate handle, layering, and session-only privacy (#6)"
    ),
    ChangelogEntry(
        version = "1.3",
        date = "2026-12-05",
        notes = "• Added independent Outer border, Horizontal spacing (columns), and Vertical spacing (rows) sliders with a Split / Link All toggle (#5)\n" +
            "• Auto Aspect Ratio now accounts for outer and inner spacing so panoramic and multi-photo stacks stay accurate (#5)"
    ),
    ChangelogEntry(
        version = "1.2",
        date = "2026-11-23",
        notes = "• Added Fit Image mode (Fill vs Fit) so full uncropped photos fit cleanly inside any cell, via Settings, the quick pill below the preview, or per-photo cell buttons (#3)\n" +
            "• Added Auto (Match Photos) canvas aspect ratio & proportional stack sizing so photo grids automatically adapt to your images' dimensions (#3)"
    ),
    ChangelogEntry(
        version = "1.1",
        date = "2026-11-23",
        notes = "• Added Settings popup with canvas aspect ratios: Portrait, Landscape, Story, Wide & Custom W:H (#1)\n" +
            "• Added Grid 3×3 preset and Custom grid builder with draggable row & column lines (#2)\n" +
            "• Added Photo Corners slider (0 = square corners) rendered identically in preview & saved image (#1)\n" +
            "• Added Export Resolution selector (Standard 1080p, High 1440p, Ultra 2160p)\n" +
            "• Added Show Emojis toggle for a clean text-only interface (#1)\n" +
            "• Expanded Gradient Borders library to 50 presets (added luxury metallics, pastels, botanicals & conical sweeps)\n" +
            "• Added Themed Borders drawer with 24 procedural vector designs (Spooky skulls & cobwebs, Beach Vibes, Camping, Baby Blue & Pink, Pets, Celestial & seasonal classics)\n" +
            "• Unified fractional layout engine & smart photo downsampling for 9+ photo grids\n" +
            "• Added in-app Changelog & GitHub Repository link"
    ),
    ChangelogEntry(
        version = "1.0",
        date = "2026-05-05",
        notes = "• Initial release"
    )
)

// ─── Settings model ──────────────────────────────────────────────────────────

enum class AspectRatioOption(val label: String, val ratioLabel: String, val w: Int, val h: Int) {
    AUTO("Match Photos", "Auto", 0, 0),
    SQUARE("Square", "1:1", 1, 1),
    PORTRAIT_4_5("Portrait", "4:5", 4, 5),
    PORTRAIT_3_4("Portrait", "3:4", 3, 4),
    PORTRAIT_2_3("Portrait", "2:3", 2, 3),
    STORY_9_16("Story", "9:16", 9, 16),
    LANDSCAPE_5_4("Landscape", "5:4", 5, 4),
    LANDSCAPE_4_3("Landscape", "4:3", 4, 3),
    LANDSCAPE_3_2("Landscape", "3:2", 3, 2),
    WIDE_16_9("Wide", "16:9", 16, 9),
    CUSTOM("Custom", "W:H", 0, 0)
}

enum class ExportQuality(val label: String, val shortSide: Int) {
    STANDARD("Standard", 1080),
    HIGH("High", 1440),
    ULTRA("Ultra", 2160)
}

data class AppSettings(
    val aspect: AspectRatioOption = AspectRatioOption.SQUARE,
    val customW: Int = 3,
    val customH: Int = 2,
    val scaleMode: PhotoScaleMode = PhotoScaleMode.FILL,
    /** Photo corner radius in preview dp. 0 = square corners. */
    val cornerRadius: Float = 0f,
    val quality: ExportQuality = ExportQuality.STANDARD
) {
    /** width / height, clamped to a sane range. */
    fun effectiveRatio(autoRatio: Float = 1f): Float {
        val r = when (aspect) {
            AspectRatioOption.AUTO -> autoRatio
            AspectRatioOption.CUSTOM -> customW.toFloat() / customH
            else -> aspect.w.toFloat() / aspect.h
        }
        return r.coerceIn(0.25f, 4f)
    }

    fun outputSize(q: ExportQuality = quality, autoRatio: Float = 1f): IntSize {
        val r = effectiveRatio(autoRatio)
        val short = q.shortSide
        // ensure even pixel dimensions for crisp JPEG chroma subsampling
        val rawW = if (r >= 1f) (short * r).roundToInt() else short
        val rawH = if (r >= 1f) short else (short / r).roundToInt()
        return IntSize((rawW + 1) and -2, (rawH + 1) and -2)
    }

    companion object {
        const val CUSTOM_MAX = 20
        const val CORNER_MAX = 40f
    }
}

object SettingsStore {
    private const val PREFS = "piccollage_settings"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context): AppSettings {
        val p = prefs(context)
        val d = AppSettings()
        return AppSettings(
            aspect = enumOrDefault(p.getString("aspect", null), d.aspect),
            customW = p.getInt("customW", d.customW).coerceIn(1, AppSettings.CUSTOM_MAX),
            customH = p.getInt("customH", d.customH).coerceIn(1, AppSettings.CUSTOM_MAX),
            scaleMode = enumOrDefault(p.getString("scaleMode", null), d.scaleMode),
            cornerRadius = p.getFloat("cornerRadius", d.cornerRadius).coerceIn(0f, AppSettings.CORNER_MAX),
            quality = enumOrDefault(p.getString("quality", null), d.quality)
        )
    }

    fun save(context: Context, s: AppSettings) {
        prefs(context).edit()
            .putString("aspect", s.aspect.name)
            .putInt("customW", s.customW)
            .putInt("customH", s.customH)
            .putString("scaleMode", s.scaleMode.name)
            .putFloat("cornerRadius", s.cornerRadius)
            .putString("quality", s.quality.name)
            .apply()
    }

    fun loadCustomGrid(context: Context): CustomGridState {
        val p = prefs(context)
        val grid = CustomGridState(p.getInt("gridCols", 3), p.getInt("gridRows", 3))
        grid.restoreStops(parseStops(p.getString("gridColStops", null)), parseStops(p.getString("gridRowStops", null)))
        return grid
    }

    fun saveCustomGrid(context: Context, grid: CustomGridState) {
        prefs(context).edit()
            .putInt("gridCols", grid.cols)
            .putInt("gridRows", grid.rows)
            .putString("gridColStops", grid.colStops.joinToString(","))
            .putString("gridRowStops", grid.rowStops.joinToString(","))
            .apply()
    }

    private fun parseStops(s: String?): List<Float> =
        s?.split(',')?.mapNotNull { it.trim().toFloatOrNull() } ?: emptyList()

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default
}

// ─── Settings window ─────────────────────────────────────────────────────────

@Composable
fun SettingsDialog(
    settings: AppSettings,
    autoRatio: Float,
    onChange: (AppSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showChangelog by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    val versionName = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull() ?: CHANGELOG.first().version
    }

    if (showChangelog) {
        ChangelogDialog(onBack = { showChangelog = false })
    }
    if (showLicenses) {
        LicensesDialog(onBack = { showLicenses = false })
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Dark800)
                .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(22.dp))
        ) {
            // Title bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.settings), color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(34.dp)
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
                    .padding(horizontal = 20.dp)
            ) {
                // ── Photo scaling (Fill vs Fit) ──────────────────────────────
                SectionTitle(stringResource(R.string.scaling), stringResource(R.string.scaling_note))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PhotoScaleMode.entries.forEach { mode ->
                        OptionCard(
                            title = stringResource(if (mode == PhotoScaleMode.FILL) R.string.scaling_fill else R.string.scaling_fit),
                            subtitle = stringResource(if (mode == PhotoScaleMode.FILL) R.string.scaling_fill_note else R.string.scaling_fit_note),
                            selected = settings.scaleMode == mode,
                            onClick = { onChange(settings.copy(scaleMode = mode)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // ── Export ───────────────────────────────────────────────────
                SectionTitle(stringResource(R.string.export_size), stringResource(R.string.export_note))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ExportQuality.entries.forEach { q ->
                        val sz = settings.outputSize(q, autoRatio)
                        OptionCard(
                            title = stringResource(q.labelRes),
                            subtitle = "${sz.width}×${sz.height}",
                            selected = settings.quality == q,
                            onClick = { onChange(settings.copy(quality = q)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // ── About ────────────────────────────────────────────────────
                SectionTitle(stringResource(R.string.about), null)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Dark700)
                ) {
                    AboutRow(
                        title = stringResource(R.string.changelog),
                        subtitle = stringResource(R.string.version, versionName),
                        onClick = { showChangelog = true }
                    ) {
                        Text(stringResource(R.string.view), color = AccentLight, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    HorizontalDivider(color = Color(0x22FFFFFF), modifier = Modifier.padding(horizontal = 14.dp))
                    AboutRow(
                        title = stringResource(R.string.source_code),
                        subtitle = GITHUB_URL.removePrefix("https://"),
                        subtitleColor = AccentLight,
                        onClick = {
                            onDismiss()
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL)))
                        }
                    ) {
                        Icon(
                            imageVector = OpenInNewIcon,
                            contentDescription = null,
                            tint = AccentLight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    HorizontalDivider(color = Color(0x22FFFFFF), modifier = Modifier.padding(horizontal = 14.dp))
                    AboutRow(
                        title = stringResource(R.string.based_on),
                        subtitle = ORIGINAL_GITHUB_URL.removePrefix("https://"),
                        subtitleColor = AccentLight,
                        onClick = {
                            onDismiss()
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ORIGINAL_GITHUB_URL)))
                        }
                    ) {
                        Icon(
                            imageVector = OpenInNewIcon,
                            contentDescription = null,
                            tint = AccentLight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    HorizontalDivider(color = Color(0x22FFFFFF), modifier = Modifier.padding(horizontal = 14.dp))
                    AboutRow(
                        title = stringResource(R.string.licenses),
                        subtitle = stringResource(R.string.licenses_note),
                        onClick = { showLicenses = true }
                    ) {
                        Text(stringResource(R.string.view), color = AccentLight, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            // Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { onChange(AppSettings()) }) {
                    Text(stringResource(R.string.reset), color = Subtle, fontSize = 13.sp)
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Accent)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 28.dp, vertical = 12.dp)
                ) { Text(stringResource(R.string.done), color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String?) {
    Spacer(Modifier.height(18.dp))
    Text(title, color = White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    if (subtitle != null) Text(subtitle, color = Subtle, fontSize = 12.sp)
    Spacer(Modifier.height(10.dp))
}

@Composable
fun AspectChip(label: String, ratioLabel: String, ratio: Float, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(76.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Accent else Dark700)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(Modifier.size(30.dp)) {
            val maxSide = size.minDimension
            val w = if (ratio >= 1f) maxSide else maxSide * ratio
            val h = if (ratio >= 1f) maxSide / ratio else maxSide
            drawRoundRect(
                color = if (selected) White else Subtle.copy(alpha = 0.55f),
                topLeft = Offset((size.width - w) / 2f, (size.height - h) / 2f),
                size = Size(w, h),
                cornerRadius = CornerRadius(3.dp.toPx())
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(ratioLabel, color = White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(label, color = if (selected) White else Subtle, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1)
    }
}

@Composable
private fun OptionCard(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Accent else Dark700)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = if (selected) White else Subtle, fontSize = 12.sp)
    }
}

@Composable
private fun AboutRow(
    title: String,
    subtitle: String,
    subtitleColor: Color = Subtle,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, color = White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = subtitleColor, fontSize = 12.sp)
        }
        trailing()
    }
}

@Composable
fun ChangelogDialog(onBack: () -> Unit) {
    AlertDialog(
        onDismissRequest = onBack,
        containerColor = Dark800,
        titleContentColor = White,
        textContentColor = Subtle,
        title = {
            Text(stringResource(R.string.changelog), style = MaterialTheme.typography.titleLarge, color = White)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CHANGELOG.forEachIndexed { index, entry ->
                    if (index > 0) {
                        HorizontalDivider(color = Color(0x22FFFFFF))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "v${entry.version}",
                                style = MaterialTheme.typography.titleMedium,
                                color = White
                            )
                            Text(
                                text = entry.date,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (index == 0) AccentLight else Subtle
                            )
                        }
                        Text(
                            text = entry.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = Subtle
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onBack) {
                Text(stringResource(R.string.back), color = AccentLight)
            }
        }
    )
}

/** Shows the NOTICE and LICENSE files that ship inside the app. */
@Composable
fun LicensesDialog(onBack: () -> Unit) {
    val context = LocalContext.current
    val text = remember {
        listOf("NOTICE", "LICENSE").joinToString("\n\n") { name ->
            context.assets.open(name).bufferedReader().use { it.readText().trim('\n') }
        }
    }
    AlertDialog(
        onDismissRequest = onBack,
        containerColor = Dark800,
        titleContentColor = White,
        textContentColor = Subtle,
        title = { Text(stringResource(R.string.licenses), style = MaterialTheme.typography.titleLarge, color = White) },
        text = {
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = Subtle,
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        },
        confirmButton = {
            TextButton(onClick = onBack) { Text(stringResource(R.string.back), color = AccentLight) }
        }
    )
}

// ─── Shared small controls ───────────────────────────────────────────────────

@Composable
fun Stepper(
    label: String,
    value: Int,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    minusEnabled: Boolean,
    plusEnabled: Boolean
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Subtle, fontSize = 12.sp)
        Spacer(Modifier.width(8.dp))
        StepButton("−", stringResource(R.string.decrease, label), minusEnabled, onMinus)
        Text(
            "$value",
            color = White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 28.dp)
        )
        StepButton("+", stringResource(R.string.increase, label), plusEnabled, onPlus)
    }
}

@Composable
private fun StepButton(symbol: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (enabled) Surface else Dark700)
            .semantics { contentDescription = description }
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, color = if (enabled) White else Subtle, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}
