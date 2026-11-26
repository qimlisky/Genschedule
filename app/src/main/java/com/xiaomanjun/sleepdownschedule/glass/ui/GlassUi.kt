package com.xiaomanjun.sleepdownschedule.glass.ui
import com.xiaomanjun.sleepdownschedule.glass.insetShapeFor
import androidx.compose.ui.graphics.drawscope.inset

import com.xiaomanjun.sleepdownschedule.*
import com.xiaomanjun.sleepdownschedule.app.ui.*
import com.xiaomanjun.sleepdownschedule.feature.home.*
import com.xiaomanjun.sleepdownschedule.feature.home.day.*

import com.xiaomanjun.sleepdownschedule.core.performance.LocalGlassQuality

import android.os.Build
import android.view.animation.AlphaAnimation
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import com.kyant.shapes.RoundedRectangle
import com.kyant.shapes.Capsule
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
//import androidx.compose.ui.graphics.drawscope.drawOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.xiaomanjun.sleepdownschedule.glass.GlassBackdropDomain
import com.xiaomanjun.sleepdownschedule.glass.GlassEffectFrame
import com.xiaomanjun.sleepdownschedule.glass.GlassHighlightFrame
import com.xiaomanjun.sleepdownschedule.glass.GlassHighlightStyle
import com.xiaomanjun.sleepdownschedule.glass.GlassInnerShadowFrame
import com.xiaomanjun.sleepdownschedule.glass.GlassMaterialRole
import com.xiaomanjun.sleepdownschedule.glass.GlassMaterialSpec
import com.xiaomanjun.sleepdownschedule.glass.CourseGlassOcclusionPhase
import com.xiaomanjun.sleepdownschedule.glass.LocalCourseGlassMaterialRevealProgress
import com.xiaomanjun.sleepdownschedule.glass.LocalCourseGlassOcclusionPhase
import com.xiaomanjun.sleepdownschedule.glass.courseGlassFlatFallbackAlpha
import com.xiaomanjun.sleepdownschedule.glass.decorationOnly
import com.xiaomanjun.sleepdownschedule.glass.referenceLensSampleScale
import com.xiaomanjun.sleepdownschedule.glass.rememberGlassSurfaceDescriptor
import com.xiaomanjun.sleepdownschedule.glass.sampledBackdropOnly
import com.xiaomanjun.sleepdownschedule.glass.sleepDownGlassSurface
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

const val MulticolorCourseCardArgb = 0x00000000L

val DefaultCourseCardPalette = listOf(
    0xFF64B5F6L,
    0xFFF48FB1L,
    0xFF81C784L,
    0xFFFFD166L,
    0xFFB39DDBL,
    0xFF4DD0E1L
)

/**
 * 写死的「彩色」课程卡片色表 —— **你要改的就是这里**。
 *
 * 改这个 list 就是改彩色模式下卡片的背景色：`0xAARRGGBB` 的 16 进制 Long，一行一个。
 * 加减行数都可以，改完直接重新编译即可，不需要动别的代码。
 *
 * 行为约定：
 * - 色值**原样上屏**，不做饱和度/明度柔化，也不会因为撞色被挪色相；
 * - **先把色表用满，再开始重复**：按课程创建顺序发放，色表里每个颜色都会被用到之后，
 *   才会出现第二个课程用同一个颜色；
 * - 发放时优先保证**同一天上下相邻的卡不同色**（颜色不够时这一点会让位给上面两条）；
 * - **新增课程不会改变已有课程的颜色**——新课程排在最后，只能拿还没被用过的颜色；
 *   删掉课程则会释放它的颜色，创建时间比它晚的卡片可能换色；
 * - **填几个就是几个**：色表长度由这个 list 本身决定，代码里任何地方都不写死个数，也不受
 *   [encodeCourseCardPalette] 的 8 个上限约束（那个上限只作用于存进数据库的 courseCardPalette 字符串）；
 * - 重复的色值会被去重（等价于少写一个）；
 * - 色表个数少于「同一天上下相邻的卡数」时，必然有相邻卡同色（抽屉原理，不是 bug）。建议 ≥ 你单日最多课程数；
 * - **只作用于「彩色 + 无壁纸」**：设了壁纸时仍走壁纸取色，纯色/渐变不受影响。
 */
val PersonalCourseCardPalette = listOf(
    0xFF49A078L,//深绿色
    0xFF7E8287L,//灰色
    0xFFFBB7C0L,//浅粉色
    0xFFD17D66L,//陶土色
    0xFFC1A9F4L,//浅紫色
    0xFFE6B475L,//杏色
    0xFFED7C98L,//粉红色
    0xFFE98C75L,//珊瑚橘
    0xFF67CBCCL,//青绿色
//0xFFBEA9F8L,//浅紫色
    0xFFA5C882L,//浅绿色
    0xFF86ADFAL,//浅蓝色
)

val LocalCourseCardPalette = compositionLocalOf { DefaultCourseCardPalette }
val LocalCourseCardColorAssignments = compositionLocalOf<Map<String, Long>> { emptyMap() }

/**
 * 无壁纸时课程表页面的底色。待办页复用同一个值，让两个 tab 的背景是同一种颜色。
 */
fun homeNoWallpaperBackgroundColor(dark: Boolean): Color =
    if (dark) Color(0xFF1B1B1F) else Color(0xFFD4DDEB)

/** 用户自定义的无壁纸底色；null 表示仍用内置默认色（浅色/深色各一套）。 */
val LocalCustomNoWallpaperBackground = compositionLocalOf<Color?> { null }

/**
 * 无壁纸时页面实际使用的底色：用户设置过就用他挑的颜色，否则回到默认。
 * 首页、待办页和状态栏那条窗口底色都走这里，避免三处各算一套。
 */
@Composable
fun noWallpaperPageBackgroundColor(dark: Boolean): Color =
    LocalCustomNoWallpaperBackground.current ?: homeNoWallpaperBackgroundColor(dark)

/**
 * 窗口兜底底色（历史值）：只出现在内容区画不到的那一条（状态栏下、导航手势条处）。
 * 页面会自己把真正常用的底色推给窗口，这个值别跟着 [homeNoWallpaperBackgroundColor] 一起调。
 */
fun appThemeWindowBackgroundColor(dark: Boolean): Color =
    if (dark) Color.Black else Color(0xFFCDD7E9)

/**
 * Palette the per-course colour pickers offer, i.e. exactly the colours the cards can take.
 *
 * Sourced from [LocalCourseCardPalette] so a picker never offers a swatch the schedule will not
 * actually use.
 */
@Composable
internal fun courseCardPickerPalette(): List<Long> =
    LocalCourseCardPalette.current.ifEmpty { DefaultCourseCardPalette }

fun encodeCourseCardPalette(colors: List<Long>): String = colors.asSequence()
    .map { it and 0xFFFFFFFFL }
    .filter { it ushr 24 != 0L }
    .distinct()
    .take(8)
    .joinToString(",") { it.toString(16).uppercase().padStart(8, '0') }

fun decodeCourseCardPalette(value: String): List<Long> = value
    .split(',')
    .asSequence()
    .mapNotNull { token ->
        token.trim().removePrefix("#").takeIf { it.length in 6..8 }
            ?.toLongOrNull(16)
            ?.let { parsed -> if (token.trim().removePrefix("#").length == 6) parsed or 0xFF000000L else parsed }
    }
    .map { it and 0xFFFFFFFFL }
    .filter { it ushr 24 != 0L }
    .distinct()
    .take(8)
    .toList()

fun courseCardUsesAssignments(config: ScheduleConfigEntity): Boolean =
    config.courseCardColorMode != CourseCardColorMode.SOLID || !config.hasAnyWallpaper()

fun courseCardAllowsCustomOverrides(config: ScheduleConfigEntity): Boolean =
    config.courseCardColorMode == CourseCardColorMode.COLORFUL

/**
 * True when card colours should come from [PersonalCourseCardPalette] verbatim.
 *
 * Deliberately narrow, matching the agreed scope: COLORFUL only, and only without a wallpaper —
 * cards over wallpaper are translucent glass sampled from busy imagery, where the written-in
 * palette would fight the backdrop. SOLID keeps its single/preset colour, GRADIENT keeps its one
 * light-to-dark family, and an explicit wallpaper path keeps sampling the wallpaper.
 *
 * Cheap enough to be read once per config change rather than once per card.
 */
fun courseCardUsesPersonalPalette(config: ScheduleConfigEntity): Boolean =
    config.courseCardColorMode == CourseCardColorMode.COLORFUL && !config.hasAnyWallpaper()

fun resolvedCourseCardPalette(
    config: ScheduleConfigEntity,
    wallpaperColors: List<Long>
): List<Long> = when (config.courseCardColorMode) {
    CourseCardColorMode.SOLID,
    CourseCardColorMode.GRADIENT -> if (config.hasAnyWallpaper()) {
        listOf(
            config.cardColorArgb.takeUnless { it == MulticolorCourseCardArgb } ?: 0xFFD6E9FFL
        )
    } else {
        // 无壁纸纯色卡片：默认使用多彩预制色而非单一浅蓝
        DefaultCourseCardPalette
    }
    // The written-in palette wins over everything else in COLORFUL without a wallpaper, including
    // an explicit palette saved from the colour picker: otherwise a single tap in that dialog would
    // silently take the hardcoded colours out of play.
    CourseCardColorMode.COLORFUL -> if (courseCardUsesPersonalPalette(config)) {
        PersonalCourseCardPalette
    } else {
        decodeCourseCardPalette(config.courseCardPalette)
            .ifEmpty {
                if (config.hasAnyWallpaper()) wallpaperColors else DefaultCourseCardPalette
            }
            .ifEmpty { DefaultCourseCardPalette }
    }
}

fun courseCardColorKey(course: CourseEntity): String =
    course.name.trim().lowercase().ifBlank { "course:${course.id}" }


private fun courseCardHueDistance(first: Float, second: Float): Float {
    val raw = kotlin.math.abs(first - second) % 360f
    return minOf(raw, 360f - raw)
}

/** Oklab protects overall separation; this also rewards saturation/value contrast. */
internal fun courseCardAppearanceDistance(first: Long, second: Long): Double {
    val a = courseCardHsv(first)
    val b = courseCardHsv(second)
    val hue = courseCardHueDistance(a.hue, b.hue) / 180f
    val saturation = kotlin.math.abs(a.saturation - b.saturation)
    val value = kotlin.math.abs(a.value - b.value)
    return kotlin.math.sqrt(
        (hue * 0.72f) * (hue * 0.72f) +
            (saturation * 0.92f) * (saturation * 0.92f) +
            (value * 1.15f) * (value * 1.15f)
    ).toDouble()
}
internal data class CourseCardHsv(val hue: Float, val saturation: Float, val value: Float)

internal fun courseCardHsv(argb: Long): CourseCardHsv {
    val red = ((argb shr 16) and 0xFF).toFloat() / 255f
    val green = ((argb shr 8) and 0xFF).toFloat() / 255f
    val blue = (argb and 0xFF).toFloat() / 255f
    val max = maxOf(red, green, blue)
    val min = minOf(red, green, blue)
    val delta = max - min
    val hue = when {
        delta == 0f -> 0f
        max == red -> 60f * (((green - blue) / delta) % 6f)
        max == green -> 60f * ((blue - red) / delta + 2f)
        else -> 60f * ((red - green) / delta + 4f)
    }.let { if (it < 0f) it + 360f else it }
    return CourseCardHsv(hue, if (max == 0f) 0f else delta / max, max)
}

private fun courseCardArgb(hsv: CourseCardHsv): Long {
    val hue = ((hsv.hue % 360f) + 360f) % 360f
    val saturation = hsv.saturation.coerceIn(0f, 1f)
    val value = hsv.value.coerceIn(0f, 1f)
    val chroma = value * saturation
    val x = chroma * (1f - kotlin.math.abs((hue / 60f) % 2f - 1f))
    val m = value - chroma
    val (r1, g1, b1) = when (hue) {
        in 0f..<60f -> Triple(chroma, x, 0f)
        in 60f..<120f -> Triple(x, chroma, 0f)
        in 120f..<180f -> Triple(0f, chroma, x)
        in 180f..<240f -> Triple(0f, x, chroma)
        in 240f..<300f -> Triple(x, 0f, chroma)
        else -> Triple(chroma, 0f, x)
    }
    fun channel(value: Float) = ((value + m) * 255f).roundToInt().coerceIn(0, 255)
    return (0xFF000000L or (channel(r1).toLong() shl 16) or
        (channel(g1).toLong() shl 8) or channel(b1).toLong())
}

/** Oklab distance is stable for both muted wallpaper colors and highly saturated fallbacks. */
internal fun courseCardPerceptualDistance(first: Long, second: Long): Double {
    fun linear(channel: Long): Double {
        val value = channel.toDouble() / 255.0
        return if (value <= 0.04045) value / 12.92 else Math.pow((value + 0.055) / 1.055, 2.4)
    }
    fun lab(color: Long): DoubleArray {
        val red = linear((color shr 16) and 0xFF)
        val green = linear((color shr 8) and 0xFF)
        val blue = linear(color and 0xFF)
        val l = Math.cbrt(0.4122214708 * red + 0.5363325363 * green + 0.0514459929 * blue)
        val m = Math.cbrt(0.2119034982 * red + 0.6806995451 * green + 0.1073969566 * blue)
        val s = Math.cbrt(0.0883024619 * red + 0.2817188376 * green + 0.6299787005 * blue)
        return doubleArrayOf(
            0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
            1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
            0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        )
    }
    val a = lab(first)
    val b = lab(second)
    return kotlin.math.sqrt(
        (a[0] - b[0]) * (a[0] - b[0]) +
            (a[1] - b[1]) * (a[1] - b[1]) +
            (a[2] - b[2]) * (a[2] - b[2])
    )
}

/** Appearance distance two vertically adjacent cards must keep; matches the existing test bar. */
private const val AdjacentCardCollisionDistance = 0.20

/**
 * Hands out colours from a fixed written-in palette, using only the palette's own entries.
 *
 * Allocation walks the courses in **creation order** and prefers an entry that has not been handed
 * out yet, so the palette is used up in full before any colour repeats. Only once every entry is in
 * play does a card accept a repeat, and even then it still refuses to sit next to a card wearing a
 * colour it cannot be told apart from.
 *
 * Creation order is what makes that safe to do. A newly added course has the newest id, so it is
 * always allocated last and can never take an entry out from under a card that is already on screen:
 * **adding a course never recolours anything**, unconditionally, not merely for courses that happen
 * to be far apart.
 *
 * Removing a course is the exception. It frees an entry, and because the palette is walked in order,
 * every card created after it may shift onto a different entry outright rather than settling back by
 * a few degrees. That reshuffle is the accepted cost of "one written-in palette, distributed
 * automatically"; the per-course identity colour scheme this replaces could bound the shift only
 * because it derived each colour from the name alone.
 */
private fun buildExactPaletteAssignments(
    keys: List<String>,
    adjacentKeys: Map<String, Set<String>>,
    orderKeys: List<String>,
    bases: List<Long>
): Map<String, Long> {
    val remaining = bases.toMutableList()
    val assigned = HashMap<String, Long>(keys.size)
    orderKeys.forEach { key ->
        val placedNeighbours = adjacentKeys[key].orEmpty().mapNotNull(assigned::get)
        fun distinguishable(candidate: Long) = placedNeighbours.none {
            courseCardAppearanceDistance(it, candidate) < AdjacentCardCollisionDistance
        }
        // 先发没出现过的颜色，色表用满之后才开始复用；两者都优先保证相邻不同色。
        val color = remaining.firstOrNull { distinguishable(it) }
            ?: bases.firstOrNull { distinguishable(it) }
            ?: bases.first()
        remaining.remove(color)
        assigned[key] = color
    }
    return keys.associateWith { assigned.getValue(it) }
}

fun buildCourseCardColorAssignments(
    courses: List<CourseEntity>,
    representativeColors: List<Long>,
    tonalFamily: Boolean = representativeColors.size == 1,
    exactPalette: Boolean = false
): Map<String, Long> {
    val keys = courses.map(::courseCardColorKey).distinct().sorted()
    val coursesByKey = courses.groupBy(::courseCardColorKey)
    fun areCardsLikelyAdjacent(firstKey: String, secondKey: String): Boolean {
        return coursesByKey[firstKey].orEmpty().any { first ->
            coursesByKey[secondKey].orEmpty().any { second ->
                val firstStart = first.periods.minOrNull() ?: return@any false
                val firstEnd = first.periods.maxOrNull() ?: return@any false
                val secondStart = second.periods.minOrNull() ?: return@any false
                val secondEnd = second.periods.maxOrNull() ?: return@any false
                val periodGap = maxOf(firstStart, secondStart) - minOf(firstEnd, secondEnd) - 1
                when (kotlin.math.abs(first.weekday - second.weekday)) {
                    0 -> periodGap <= 1
                    1 -> periodGap <= 0
                    else -> false
                }
            }
        }
    }
    val adjacentKeys = keys.associateWith { key ->
        keys.asSequence().filter { it != key && areCardsLikelyAdjacent(key, it) }.toSet()
    }
    if (keys.isEmpty()) return emptyMap()
    // 写死色表：原样使用，跳过下面的柔化，也跳过整个候选生成器。
    if (exactPalette) {
        val writtenIn = representativeColors.ifEmpty { PersonalCourseCardPalette }
            .distinct()
            .ifEmpty { DefaultCourseCardPalette }
        // 按课程创建顺序发放（同名的课程取最早的那个 id），这样新加的课程永远排在最后，
        // 不会抢走已经在屏幕上的课程的颜色。
        val orderKeys = keys.sortedWith(
            compareBy<String> {
                coursesByKey[it].orEmpty().minOfOrNull { course -> course.id } ?: Long.MAX_VALUE
            }.thenBy { it }
        )
        return buildExactPaletteAssignments(keys, adjacentKeys, orderKeys, writtenIn)
    }
    val bases = representativeColors.ifEmpty { DefaultCourseCardPalette }
        .map { color ->
            val hsv = courseCardHsv(color)
            courseCardArgb(
                hsv.copy(
                    saturation = if (tonalFamily) {
                        hsv.saturation.coerceIn(0.36f, 0.74f)
                    } else {
                        hsv.saturation.coerceIn(0.34f, 0.70f)
                    },
                    value = if (tonalFamily) {
                        hsv.value.coerceIn(0.74f, 0.92f)
                    } else {
                        hsv.value.coerceIn(0.82f, 0.95f)
                    }
                )
            )
        }
        .distinct()
        .ifEmpty { DefaultCourseCardPalette }

    val requiredCandidates = maxOf(36, keys.size * 4)
    val candidates = ArrayList<Long>(requiredCandidates)
    var generation = 0
    val hueOffsets = if (tonalFamily) {
        // Tonal mode must remain recognisably inside one colour family. The tiny offsets only
        // prevent large schedules from exhausting otherwise-identical candidates.
        floatArrayOf(0f, -1f, 1f, -2f, 2f)
    } else {
        floatArrayOf(0f, -9f, 9f, -18f, 18f, -28f, 28f)
    }
    val saturationSteps = if (tonalFamily) {
        floatArrayOf(0f, -0.18f, 0.16f, -0.28f, 0.24f)
    } else {
        floatArrayOf(0f, -0.10f, 0.08f, -0.17f, 0.14f)
    }
    val valueSteps = if (tonalFamily) {
        // Tonal mode should read as an actual light-to-dark family even through translucent
        // glass.  Value is deliberately the fastest-changing axis so a normal six-course week
        // does not need dozens of generated candidates before any visible contrast appears.
        floatArrayOf(0f, 0.16f, -0.16f, 0.25f, -0.28f, 0.08f, -0.36f)
    } else {
        floatArrayOf(0f, 0.07f, -0.05f, 0.11f, -0.09f)
    }
    fun generatedCandidate(generation: Int): Long {
        val baseIndex = generation % bases.size
        val cycle = generation / bases.size
        val baseHsv = courseCardHsv(bases[baseIndex])
        if (cycle == 0) return bases[baseIndex]

        val hueIndex: Int
        val saturationIndex: Int
        val valueIndex: Int
        if (tonalFamily) {
            valueIndex = cycle % valueSteps.size
            saturationIndex = (cycle / valueSteps.size) % saturationSteps.size
            hueIndex = (cycle / (valueSteps.size * saturationSteps.size)) % hueOffsets.size
        } else {
            hueIndex = cycle % hueOffsets.size
            saturationIndex = (cycle / hueOffsets.size) % saturationSteps.size
            valueIndex =
                (cycle / (hueOffsets.size * saturationSteps.size)) % valueSteps.size
        }
        return courseCardArgb(
            baseHsv.copy(
                // Keep generated courses recognisably inside the wallpaper's colour family.
                // The old golden-angle rotation could turn a blue wallpaper green or purple.
                hue = (baseHsv.hue + hueOffsets[hueIndex] + 360f) % 360f,
                saturation = if (tonalFamily && valueSteps[valueIndex] < 0f) {
                    // A deep member is a richer form of the seed hue, never a low-value grey
                    // that reads as black through the glass tint.
                    (baseHsv.saturation + kotlin.math.abs(valueSteps[valueIndex]) * 0.42f)
                        .coerceIn(0.52f, 0.88f)
                } else {
                    (baseHsv.saturation + saturationSteps[saturationIndex])
                        .coerceIn(if (tonalFamily) 0.28f else 0.30f, if (tonalFamily) 0.86f else 0.74f)
                },
                value = (baseHsv.value + valueSteps[valueIndex])
                    .coerceIn(if (tonalFamily) 0.62f else 0.80f, if (tonalFamily) 0.99f else 0.97f)
            )
        )
    }
    while (candidates.size < requiredCandidates && generation < requiredCandidates * 16) {
        val candidate = generatedCandidate(generation)
        if (candidates.none { courseCardPerceptualDistance(it, candidate) < 0.022 }) {
            candidates += candidate
        }
        generation++
    }
    if (representativeColors.isEmpty()) {
        DefaultCourseCardPalette.forEach { fallback ->
            if (candidates.size < requiredCandidates && candidates.none {
                    courseCardPerceptualDistance(it, fallback) < 0.022
                }
            ) {
                candidates += fallback
            }
        }
    }

    // Keep the strict perceptual threshold for the normal case, but never let it make an
    // assignment map incomplete.  A very saturated or very pale seed can collapse many tonal
    // variants onto the same Oklab bucket; the old `getValue` below then crashed every startup
    // after that gradient preference had been persisted.
    if (candidates.size < keys.size) {
        val relaxedCandidateLimit = maxOf(
            keys.size * 32,
            bases.size * (1 + hueOffsets.size * saturationSteps.size * valueSteps.size)
        )
        var relaxedGeneration = 0
        while (candidates.size < keys.size && relaxedGeneration < relaxedCandidateLimit) {
            val candidate = generatedCandidate(relaxedGeneration++)
            if (candidates.none { it == candidate }) {
                candidates += candidate
            }
        }
    }

    // The relaxed generator above covers all normal palettes.  This last lattice is deliberately
    // bounded to the same hue family and only exists as a data-safety guard for malformed or
    // future palette inputs, so a saved appearance preference can never boot-loop the app.
    var emergencyGeneration = 0
    while (candidates.size < keys.size && emergencyGeneration < keys.size * 128) {
        val base = courseCardHsv(bases[emergencyGeneration % bases.size])
        val rung = emergencyGeneration / bases.size
        val hueBand = (rung % 17 - 8).toFloat() * if (tonalFamily) 1.5f else 7f
        val saturationBand = (rung / 17 % 17).toFloat() / 16f
        val valueBand = (rung / (17 * 17) % 17).toFloat() / 16f
        val candidate = courseCardArgb(
            base.copy(
                hue = (base.hue + hueBand + 360f) % 360f,
                saturation = (if (tonalFamily) 0.38f + saturationBand * 0.48f else 0.30f + saturationBand * 0.44f)
                    .coerceIn(0f, 1f),
                value = (if (tonalFamily) 0.62f + valueBand * 0.37f else 0.80f + valueBand * 0.17f)
                    .coerceIn(0f, 1f)
            )
        )
        if (candidates.none { it == candidate }) {
            candidates += candidate
        }
        emergencyGeneration++
    }

    // Assignment must be total even if a malformed seed palette cannot yield enough distinct
    // candidates.  Reusing a safe family member is preferable to losing a persisted course key
    // and crashing the whole schedule while Compose is measuring the first frame.
    val lastResortCandidates = candidates.ifEmpty { bases }
    val available = candidates.toMutableList()
    val assignedByKey = linkedMapOf<String, Long>()
    // 分配顺序固定为"课程创建顺序"（同名的课程取最早的那个 id），不能按邻接数量排序：
    // 后者会因为新加的一节课改变了已有课程的邻接关系而把整张课表的颜色重洗一遍。
    // 新课程的 id 最大、永远排在最后，所以它只能拿剩下的颜色，动不了已经在屏幕上的卡。
    val allocationOrder = keys.sortedWith(
        compareBy<String> {
            coursesByKey[it].orEmpty().minOfOrNull { course -> course.id } ?: Long.MAX_VALUE
        }.thenBy { it }
    )
    allocationOrder.forEachIndexed { index, key ->
        if (available.isEmpty()) {
            assignedByKey[key] =
                lastResortCandidates[(key.hashCode() and Int.MAX_VALUE) % lastResortCandidates.size]
            return@forEachIndexed
        }
        val selectedIndex = if (assignedByKey.isEmpty()) {
            // 第一张卡固定拿候选表的头一个：起点确定，后面所有选择才可复现。
            0
        } else {
            available.indices.maxByOrNull { candidateIndex ->
                val candidate = available[candidateIndex]
                val separation = assignedByKey.values.minOf { courseCardPerceptualDistance(it, candidate) }
                val adjacentAssigned = adjacentKeys[key].orEmpty().mapNotNull(assignedByKey::get)
                val adjacentAppearance = adjacentAssigned.minOfOrNull { courseCardAppearanceDistance(it, candidate) } ?: 1.0
                val sameFamilyPenalty = adjacentAssigned.count { neighbor ->
                    val a = courseCardHsv(neighbor)
                    val b = courseCardHsv(candidate)
                    courseCardHueDistance(a.hue, b.hue) < 42f &&
                        kotlin.math.abs(a.saturation - b.saturation) < 0.14f &&
                        kotlin.math.abs(a.value - b.value) < 0.12f
                }
                // 这里刻意不含任何与候选表长度相关的项：候选表会随课程数量变长，
                // 一旦参与打分，新增课程就会把前面已分配的颜色挤走。
                separation + adjacentAppearance * 0.18 - sameFamilyPenalty * 0.20 -
                    index * 0.0000001
            } ?: 0
        }
        assignedByKey[key] = available.removeAt(selectedIndex)
    }
    return keys.associateWith { key ->
        assignedByKey[key]
            ?: lastResortCandidates[(key.hashCode() and Int.MAX_VALUE) % lastResortCandidates.size]
    }
}
@Composable
fun courseCardBaseColor(config: ScheduleConfigEntity, course: CourseEntity? = null): Color {
    if (!courseCardUsesAssignments(config)) {
        return Color(
            config.cardColorArgb.takeUnless { it == MulticolorCourseCardArgb }
                ?.toInt()
                ?: 0xFFD6E9FF.toInt()
        )
    }
    courseCardColorOverrideForMode(config, course)?.let { return Color(it.toInt()) }
    val palette = LocalCourseCardPalette.current.ifEmpty { DefaultCourseCardPalette }
    val stableKey = course?.let(::courseCardColorKey) ?: "default"
    LocalCourseCardColorAssignments.current[stableKey]?.let { return Color(it.toInt()) }
    return Color(palette[(stableKey.hashCode() and Int.MAX_VALUE) % palette.size].toInt())
}

internal fun courseCardColorOverrideForMode(
    config: ScheduleConfigEntity,
    course: CourseEntity?
): Long? = course?.customColorArgb?.takeIf {
    courseCardAllowsCustomOverrides(config)
}

fun courseCardTonalPreview(seed: Long): List<Long> {
    val base = courseCardHsv(seed)
    return listOf(
        courseCardArgb(base.copy(
            saturation = (base.saturation - 0.22f).coerceIn(0.18f, 0.56f),
            value = (base.value + 0.22f).coerceIn(0.90f, 0.99f)
        )),
        courseCardArgb(base.copy(
            saturation = base.saturation.coerceIn(0.36f, 0.74f),
            value = base.value.coerceIn(0.74f, 0.92f)
        )),
        courseCardArgb(base.copy(
            saturation = (base.saturation + 0.24f).coerceIn(0.56f, 0.88f),
            value = (base.value - 0.30f).coerceIn(0.62f, 0.70f)
        ))
    )
}

internal fun courseGlassTintAlpha(cardAlpha: Float, quality: Float, hasWallpaper: Boolean): Float {
    val maximum = if (hasWallpaper) 0.68f else 0.16f
    return (cardAlpha.coerceIn(0f, 1f) * maximum * quality)
        .coerceIn(0f, maximum)
}

internal fun courseSimpleBlurTintAlpha(cardAlpha: Float, quality: Float, hasWallpaper: Boolean): Float {
    if (hasWallpaper) {
        return (cardAlpha.coerceIn(0f, 1f) * 0.72f * quality)
            .coerceIn(0.28f, 0.78f)
    }
    return (cardAlpha.coerceIn(0f, 1f) * 0.18f * quality)
        .coerceIn(0f, 0.18f)
}

/**
 * 壁纸降亮度时课程卡片的跟随衰减系数。卡片也随壁纸变暗一点，但幅度小于壁纸；
 * 开启质感轮廓光时降得比关闭时更多（轮廓光更依赖亮度氛围）。
 */
internal fun courseCardBrightnessAttenuation(brightness: Float, outlineLightEnabled: Boolean): Float {
    val dim = (1f - brightness.coerceIn(0.35f, 1f)).coerceIn(0f, 0.65f)
    val strength = if (outlineLightEnabled) 0.55f else 0.18f
    return (1f - dim * strength).coerceIn(0.2f, 1f)
}

typealias GlassTokens = GlassMaterialSpec

@Composable
fun appUsesDarkTheme(config: ScheduleConfigEntity): Boolean {
    val systemDark = isSystemInDarkTheme()
    return if (config.followSystemDarkMode) systemDark else config.darkMode
}

@Composable
//没有壁纸时,深色->false,浅色->true
fun glassUsesLightStyle(config: ScheduleConfigEntity): Boolean {
    if (config.wallpaperUri.isNullOrBlank()) return !appUsesDarkTheme(config)
    return when {
        config.wallpaperBrightness < 0.72f -> false
        config.homeTextLight -> false
        else -> true
    }
}

@Composable
fun GlassSurface(
    backdrop: Backdrop?,
    config: ScheduleConfigEntity,
    modifier: Modifier = Modifier,
    shape: Shape = Capsule(),
    tokens: GlassTokens = GlassTokens.pill(),
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    baseSurfaceColorOverride: Color? = null,
    domain: GlassBackdropDomain = GlassBackdropDomain.ChromeCombined,
    debugLabel: String = "GlassSurface",
    bottomLitTint: Boolean = false,
    bottomLitTintFloor: Float = 0.20f,
    content: @Composable () -> Unit
) {
    val glassBackdrop = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) backdrop else null
    val useGlass = glassBackdrop != null
    val quality = LocalGlassQuality.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressProgress by animateFloatAsState(if (pressed) 1f else 0f, label = "glass-press")
    val lightGlass = glassUsesLightStyle(config)
    val hasWallpaper = config.hasAnyWallpaper()
    val base = baseSurfaceColorOverride ?: if (lightGlass) Color.White else Color(0xFF050505)
    val selectedColor = if (useGlass) {
        if (lightGlass) Color.Black.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.08f)
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val clearAlpha = tokens.surfaceAlpha * quality
    val surfaceColor = if (selected) selectedColor else base.copy(alpha = clearAlpha)
    val restHighlightAlpha = if (hasWallpaper) 0f else tokens.highlightAlpha * 0.72f
    val highlightAlpha = if (selected) {
        tokens.highlightAlpha + 0.10f * pressProgress
    } else {
        restHighlightAlpha + tokens.highlightAlpha * 0.65f * pressProgress
    }
    val descriptor = rememberGlassSurfaceDescriptor(
        debugLabel = debugLabel,
        domain = domain,
        materialRole = tokens.role
    )
    val effectFrame = GlassEffectFrame(
        blur = tokens.blur * quality,
        lensHeight = tokens.lensHeight * quality * (0.7f + 0.3f * pressProgress),
        lensAmount = tokens.lensAmount * quality * (0.85f + 0.35f * pressProgress),
        useVibrancy = tokens.useVibrancy,
        depthEffect = tokens.depthEffect,
        chromaticAberration = tokens.chromaticAberration,
        highlight = GlassHighlightFrame(
            style = if (highlightAlpha <= 0.001f) {
                GlassHighlightStyle.Plain
            } else {
                GlassHighlightStyle.Default
            },
            alpha = highlightAlpha
        ),
        shadowAlpha = if (selected) {
            tokens.shadowAlpha + 0.12f * pressProgress
        } else {
            tokens.shadowAlpha * pressProgress
        },
        innerShadow = GlassInnerShadowFrame(
            radius = if (selected) 6.dp else 3.dp * pressProgress,
            alpha = if (selected) {
                tokens.innerShadowAlpha + 0.10f * pressProgress
            } else {
                tokens.innerShadowAlpha * pressProgress
            }
        ),
        layerScale = 1f + 0.055f * pressProgress
    )
    val contentModifier = if (useGlass) {
        modifier.sleepDownGlassSurface(
            backdrop = glassBackdrop,
            descriptor = descriptor,
            material = tokens,
            shape = { shape },
            effectFrame = effectFrame,
            onDrawSurface = {
                if (bottomLitTint) {
                    drawBottomLitGlassTint(surfaceColor, topTintFloor = bottomLitTintFloor)
                } else {
                    drawRect(surfaceColor)
                }
                if (lightGlass) {
                    drawRect(Color.White.copy(alpha = 0.014f + 0.018f * pressProgress), blendMode = BlendMode.Screen)
                } else {
                    drawRect(Color.Black.copy(alpha = 0.014f + 0.018f * pressProgress))
                    drawRect(Color.White.copy(alpha = 0.006f + 0.010f * pressProgress), blendMode = BlendMode.Screen)
                }
            }
        )
    } else {
        modifier
            .clip(shape)
            .background(surfaceColor.copy(alpha = surfaceColor.alpha.coerceAtLeast(0.86f)))
            .graphicsLayer {
                val scale = 1f + 0.04f * pressProgress
                scaleX = scale
                scaleY = scale
            }
    }
        .then(
            if (onClick == null) Modifier else Modifier.clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
        )

    Box(modifier = contentModifier) {
        content()
    }
}

@Composable
fun GlassPill(
    backdrop: Backdrop?,
    config: ScheduleConfigEntity,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    GlassSurface(
        backdrop = backdrop,
        config = config,
        modifier = modifier,
        shape = Capsule(),
        tokens = GlassTokens.pill(),
        selected = selected,
        onClick = onClick,
        debugLabel = "GlassPill",
        content = content
    )
}

@Composable
fun GlassLens(
    backdrop: Backdrop?,
    config: ScheduleConfigEntity,
    modifier: Modifier = Modifier,
    pressProgress: Float = 1f,
    content: @Composable () -> Unit = {}
) {
    val glassBackdrop = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) backdrop else null
    val useGlass = glassBackdrop != null
    val quality = LocalGlassQuality.current
    val lightGlass = glassUsesLightStyle(config)
    val surfaceColor = if (lightGlass) Color.Black.copy(alpha = 0.07f * quality) else Color.White.copy(alpha = 0.08f * quality)
    val shape = Capsule()
    val material = remember { GlassMaterialSpec.lens() }
    val descriptor = rememberGlassSurfaceDescriptor(
        debugLabel = "GlassLens",
        domain = GlassBackdropDomain.ChromeCombined,
        materialRole = GlassMaterialRole.Lens
    )
    val effectFrame = GlassEffectFrame(
        blur = 3.dp * quality,
        lensHeight = 8.dp * quality + 16.dp * quality * pressProgress,
        lensAmount = 14.dp * quality + 20.dp * quality * pressProgress,
        useVibrancy = true,
        chromaticAberration = false,
        highlight = GlassHighlightFrame(
            style = GlassHighlightStyle.Default,
            alpha = 0.08f + 0.10f * pressProgress
        ),
        shadowAlpha = 0.18f + 0.16f * pressProgress,
        innerShadow = GlassInnerShadowFrame(
            radius = 6.dp,
            alpha = 0.18f + 0.16f * pressProgress
        ),
        layerScale = 1f + 0.04f * pressProgress
    )
    val contentModifier = if (useGlass) {
        modifier.sleepDownGlassSurface(
            backdrop = glassBackdrop,
            descriptor = descriptor,
            material = material,
            shape = { shape },
            effectFrame = effectFrame,
            onDrawSurface = {
                drawRect(surfaceColor)
                if (lightGlass) {
                    drawRect(Color.White.copy(alpha = 0.014f), blendMode = BlendMode.Screen)
                } else {
                    drawRect(Color.Black.copy(alpha = 0.014f))
                    drawRect(Color.White.copy(alpha = 0.006f), blendMode = BlendMode.Screen)
                }
            }
        )
    } else {
        modifier.clip(shape).background(MaterialTheme.colorScheme.primaryContainer)
    }
    Box(modifier = contentModifier) {
        content()
    }
}

@Composable
fun GlassDialogSurface(
    backdrop: Backdrop?,
    config: ScheduleConfigEntity,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedRectangle(26.dp),
    content: @Composable () -> Unit
) {
    GlassSurface(
        backdrop = backdrop,
        config = config,
        modifier = modifier,
        shape = shape,
        tokens = GlassTokens.dialog(),
        domain = GlassBackdropDomain.DialogBridge,
        debugLabel = "GlassDialogSurface",
        content = content
    )
}

internal fun courseCardGlassEffectFrame(
    tokens: GlassMaterialSpec,
    liveBlur: Float,
    quality: Float,
    hasWallpaper: Boolean,
    refractionStrength: Float = 0.5f
): GlassEffectFrame {
    val refraction = refractionStrength.coerceIn(0f, 1f)
    // 以滑块三个点 0 / 默认 0.5 / 1 重新映射：乘子在 0.5~1.5 间线性变化，
    // 中点 f(0.5)=1.0 与原基准值一致，两端调节范围明显放大。
    val lensShapeFactor = 0.5f + refraction
    return GlassEffectFrame(
    blur = liveBlur.coerceIn(0f, LiquidCourseCardBlurMax).dp * quality,
    lensHeight = if (refraction <= 0f) {
        0.dp
    } else {
        tokens.lensHeight * quality * (if (hasWallpaper) 1f else 0.78f) * lensShapeFactor
    },
    lensAmount = if (refraction <= 0f) {
        0.dp
    } else {
        tokens.lensAmount * quality * (if (hasWallpaper) 1f else 1.35f) *
            lensShapeFactor
    },
    // Match Nexio's blur -> lens base; SleepDown tint, outline light and shadows follow it.
    useVibrancy = false,
    depthEffect = false,
    chromaticAberration = tokens.chromaticAberration,
    highlight = GlassHighlightFrame(
        style = GlassHighlightStyle.Default,
        alpha = if (hasWallpaper) {
            tokens.highlightAlpha
        } else {
            maxOf(tokens.highlightAlpha, 0.10f)
        }
    ),
    shadowAlpha = tokens.shadowAlpha,
    innerShadow = GlassInnerShadowFrame(
        radius = 5.dp,
        alpha = tokens.innerShadowAlpha
    )
    )
}

private fun DrawScope.drawBottomLitGlassTint(
    color: Color,
    topTintFloor: Float = 0.20f,
    expanded: Boolean = false
) {
    val top = topTintFloor.coerceIn(0f, 0.72f)
    val firstLiftY = if (expanded) 0.68f else 0.82f
    val brightBandY = if (expanded) 0.82f else 0.90f
    val rimY = if (expanded) 0.92f else 0.96f
    drawRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0f to color.copy(alpha = color.alpha * top),
                (if (expanded) 0.48f else 0.62f) to color.copy(alpha = color.alpha * top),
                firstLiftY to color.copy(alpha = color.alpha * maxOf(top, 0.48f)),
                brightBandY to color.copy(alpha = color.alpha * maxOf(top, 0.84f)),
                rimY to color.copy(alpha = color.alpha * maxOf(top, 0.88f)),
                1f to color
            ),
            endY = size.height
        )
    )
}

internal fun Modifier.verticalGlassAccent(
    accentColor: Color,
    shape: Shape,
    lightGlass: Boolean,
    intensity: Float = 1f,
    expanded: Boolean = false,
    borderEnabled: Boolean = true,
    morphAllocation: com.xiaomanjun.sleepdownschedule.glass.GlassMorphAllocation? = null
): Modifier {
    val bounds = morphAllocation?.localBounds()
    val clipShape = morphAllocation?.let { it.envelope.insetShapeFor(it.geometry()) } ?: shape
    // 白边是轮廓光里独立的一层：日视图只要那道竖向柔光，不要卡片外圈发白，所以这里可关。
    val borderModifier = if (borderEnabled) {
        Modifier.border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to Color.White.copy(alpha = if (lightGlass) 0.28f else 0.16f),
                    0.28f to Color.Transparent,
                    (if (expanded) 0.80f else 0.94f) to Color.Transparent,
                    1f to Color.White.copy(
                        alpha = 0.20f * sqrt(intensity.coerceIn(0f, 1f))
                    )
                ),
                startY = bounds?.top ?: 0f,
                endY = bounds?.bottom ?: Float.POSITIVE_INFINITY
            ),
            shape = clipShape
        )
    } else {
        Modifier
    }
    return this
            .clip(clipShape)
            .drawBehind {
                if (bounds == null) {
                    drawVerticalGlassAccent(accentColor, lightGlass, intensity, expanded)
                } else {
                    inset(bounds.left, bounds.top, size.width - bounds.right, size.height - bounds.bottom) {
                        drawVerticalGlassAccent(accentColor, lightGlass, intensity, expanded)
                    }
                }
            }
            .then(borderModifier)
}

@Composable
internal fun VerticalGlassAccentOverlay(
    accentColor: Color,
    shape: Shape,
    lightGlass: Boolean,
    intensity: Float = 1f,
    expanded: Boolean = false,
    borderEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    morphAllocation: com.xiaomanjun.sleepdownschedule.glass.GlassMorphAllocation? = null
) {
    Box(
        modifier.verticalGlassAccent(
            accentColor = accentColor,
            shape = shape,
            lightGlass = lightGlass,
            intensity = intensity,
            expanded = expanded,
            borderEnabled = borderEnabled,
            morphAllocation = morphAllocation
        )
    )
}

private fun DrawScope.drawVerticalGlassAccent(
    accentColor: Color,
    lightGlass: Boolean,
    intensity: Float,
    expanded: Boolean
) {
    // Perceptual response keeps the middle of the slider useful without allowing the
    // sampled wallpaper brightness to dictate the light-source strength.
    val lightStrength = sqrt(intensity.coerceIn(0f, 1f))
    val colorStartY = if (expanded) 0.66f else 0.86f
    val colorLiftY = if (expanded) 0.80f else 0.92f
    val colorRimY = if (expanded) 0.92f else 0.97f
    val whiteStartY = if (expanded) 0.72f else 0.89f
    val whiteLiftY = if (expanded) 0.88f else 0.96f
    drawRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0f to Color.Black.copy(alpha = if (lightGlass) 0.014f else 0.022f),
                0.18f to Color.Black.copy(alpha = if (lightGlass) 0.010f else 0.016f),
                0.32f to Color.Black.copy(alpha = if (lightGlass) 0.006f else 0.009f),
                0.46f to Color.Transparent,
                1f to Color.Transparent
            ),
            endY = size.height
        )
    )
    drawRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0f to Color.Transparent,
                colorStartY to Color.Transparent,
                colorLiftY to accentColor.copy(alpha = 0.040f * lightStrength),
                colorRimY to accentColor.copy(
                    alpha = (if (lightGlass) 0.18f else 0.21f) * lightStrength
                ),
                1f to accentColor.copy(
                    alpha = (if (lightGlass) 0.30f else 0.34f) * lightStrength
                )
            ),
            endY = size.height
        ),
        blendMode = BlendMode.Plus
    )
    drawRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0f to Color.Transparent,
                whiteStartY to Color.Transparent,
                whiteLiftY to Color.White.copy(alpha = 0.042f * lightStrength),
                1f to Color.White.copy(alpha = 0.082f * lightStrength)
            ),
            endY = size.height
        )
    )
}

private val StatusCapsuleBlue = Color(0xFF0A84FF)

/** Shared blue status material for the day and week headers. */
@Composable
fun BlueStatusGlassPill(
    backdrop: Backdrop?,
    config: ScheduleConfigEntity,
    modifier: Modifier = Modifier,
    /** 采样模糊半径：小胶囊调小后边缘不再糊成一团。 */
    materialBlur: Dp = 4.dp,
    /** 蓝色底面色厚：越接近 1 越实、轮廓越清晰。 */
    materialSurfaceAlpha: Float = 0.68f,
    /** 底部竖向轮廓光的强度。 */
    accentIntensity: Float = 0.86f,
    /**
     * 纯净底色：先铺一层不透明的品牌蓝，玻璃只负责高光/轮廓光，不再让背景采样把蓝色冲淡。
     */
    pureFill: Boolean = false,
    content: @Composable () -> Unit
) {
    val shape = Capsule()
    Box(modifier = modifier) {
        if (pureFill) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(StatusCapsuleBlue, shape)
            )
        }
        GlassSurface(
            // 纯净底色时关掉背景采样：玻璃会把模糊壁纸画在胶囊里，把纯蓝冲成灰白。
            backdrop = if (pureFill) null else backdrop,
            config = config,
            shape = shape,
            tokens = GlassTokens.pill().copy(
                blur = materialBlur,
                surfaceAlpha = materialSurfaceAlpha,
                highlightAlpha = 0.10f,
                innerShadowAlpha = 0.10f
            ),
            baseSurfaceColorOverride = StatusCapsuleBlue,
            bottomLitTint = true,
            bottomLitTintFloor = 0.44f,
            modifier = Modifier.matchParentSize()
        ) {}
        VerticalGlassAccentOverlay(
            accentColor = StatusCapsuleBlue,
            shape = shape,
            lightGlass = glassUsesLightStyle(config),
            intensity = accentIntensity,
            expanded = true,
            modifier = Modifier.matchParentSize()
        )
        content()
    }
}

@Composable
fun CourseGlassCard(
    backdrop: Backdrop?,
    config: ScheduleConfigEntity,
    modifier: Modifier = Modifier,
    course: CourseEntity? = null,
    shape: Shape = RoundedRectangle(12.dp),
    blurOverride: Float? = null,
    renderSurface: Boolean = true,
    mountMaterial: Boolean = true,
    viewportMaterialVisible: Boolean = true,
    backdropSampleScale: Float = 1f,
    sampledShape: Shape? = null,
    expandedOutlineLight: Boolean = false,
    /**
     * Draws the bright 1dp edge ring that belongs to the outline light. Day-view course cards
     * pass false and keep only the bottom-lit tint, so they carry no white edge; every other
     * surface keeps the ring.
     */
    outlineLightBorder: Boolean = true,
    /**
     * Draws a uniform translucent white hairline just inside the card edge. It is an overlay
     * sibling of the content, so it survives all three material branches (real glass, gaussian
     * blur, flat colour fallback) without any of them having to know about it. Callers opt in
     * per surface; it is not a global restyle.
     */
    cardOutline: Boolean = false,
    morphAllocation: com.xiaomanjun.sleepdownschedule.glass.GlassMorphAllocation? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val occlusionPhase = LocalCourseGlassOcclusionPhase.current
    val materialRevealProgress = LocalCourseGlassMaterialRevealProgress.current
    val occlusionAllowsMaterial =
        mountMaterial && occlusionPhase.mountsMaterialNodes
    val drawMaterialNodes = occlusionAllowsMaterial && viewportMaterialVisible
    val mountMaterialNodes = occlusionAllowsMaterial ||
        com.xiaomanjun.sleepdownschedule.glass.GlassMotionExperiments.retainMaterialNodes
    val materialCrossfadeActive =
        occlusionPhase == CourseGlassOcclusionPhase.PostCloseRestore ||
            occlusionPhase == CourseGlassOcclusionPhase.Revealing
    val renderFlatOcclusionFallback =
        occlusionPhase == CourseGlassOcclusionPhase.Suspended || materialCrossfadeActive
    val previewState = LocalPersonalizationPreview.current
    val glassBackdrop = if (
        config.courseCardGlassEnabled &&
        config.hasAnyWallpaper() &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) backdrop else null
    val simpleBlurBackdrop = if (
        !config.courseCardGlassEnabled &&
        config.courseCardGaussianBlurEnabled &&
        config.hasAnyWallpaper() &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) backdrop else null
    val useGlass = glassBackdrop != null
    val quality = LocalGlassQuality.current
    val clickInteractionSource = remember { MutableInteractionSource() }
    var pressed by remember { mutableStateOf(false) }
    val baseColor = courseCardBaseColor(config, course)
    val hasWallpaper = config.hasAnyWallpaper()
    val tokens = GlassTokens.courseCard(blurOverride ?: config.courseCardBlur)
    val lightGlass = glassUsesLightStyle(config)
    // Reuses the material's own border token instead of inventing a new constant. The light-glass
    // damping matches the desktop widget's white hairline (0.24 dark / 0.18 light).
    val cardOutlineAlpha = tokens.borderAlpha * if (lightGlass) 0.75f else 1f
    val liveLiquidBlur = blurOverride ?: previewState?.cardBlur ?: config.courseCardBlur
    val liveRefractionStrength = previewState?.cardRefractionStrength
        ?: config.courseCardRefractionStrength
    val outlineLightEnabled = config.courseCardGlassEnabled &&
        config.courseCardOutlineLightEnabled &&
        config.hasAnyWallpaper()
    val liquidEffectFrame = courseCardGlassEffectFrame(
        tokens = tokens,
        liveBlur = liveLiquidBlur,
        quality = quality,
        hasWallpaper = hasWallpaper,
        refractionStrength = liveRefractionStrength
    )
    val liquidDescriptor = rememberGlassSurfaceDescriptor(
        debugLabel = "CourseGlassCard",
        domain = GlassBackdropDomain.Content,
        materialRole = GlassMaterialRole.CourseCard,
        sceneKey = "course-card"
    )
    val simpleBlurValue = (blurOverride ?: previewState?.cardBlur ?: config.courseCardBlur)
        .coerceIn(0f, SimpleCourseCardBlurMax) * quality
    val simpleMaterial = GlassMaterialSpec.simpleBlur(simpleBlurValue.dp)
    val simpleDescriptor = rememberGlassSurfaceDescriptor(
        debugLabel = "CourseSimpleBlurCard",
        domain = GlassBackdropDomain.Content,
        materialRole = GlassMaterialRole.SimpleBlur,
        sceneKey = "course-card-simple-blur"
    )
    val activeBackdropSampleScale = referenceLensSampleScale(
        requestedScale = backdropSampleScale,
        hasSupportedSampledShape = sampledShape != null
    )
    val sharedWallpaper = com.xiaomanjun.sleepdownschedule.glass.LocalSharedCourseBackdrop.current
    val requiredBlurPx = with(androidx.compose.ui.platform.LocalDensity.current) { (liquidEffectFrame.blur ?: 0.dp).toPx() }
    val useSharedWallpaper = sharedWallpaper != null && sharedWallpaper.ready &&
        sharedWallpaper.source === glassBackdrop && sharedWallpaper.radiusPx == requiredBlurPx &&
        sharedWallpaper.vibrant == liquidEffectFrame.useVibrancy && morphAllocation == null
    val sampledSource = if (useSharedWallpaper) sharedWallpaper!! else glassBackdrop
    // Course highlights use a fixed cached vector instead of the Kyant directional shader.
    val cardEffects = if (useSharedWallpaper) {
        liquidEffectFrame.copy(blur = null, useVibrancy = false, highlight = null)
    } else liquidEffectFrame.copy(highlight = null)
    val decorationEffectFrame = liquidEffectFrame.decorationOnly().copy(highlight = null)
    val presetHighlight = Modifier.presetCourseCardHighlight(
        shape = shape,
        alpha = liquidEffectFrame.highlight?.alpha ?: 0f,
        enabled = { drawMaterialNodes },
        bounds = { morphAllocation?.localBounds() }
    )
    val liquidSurfaceDraw: DrawScope.() -> Unit = {
        val liveAlpha = previewState?.cardAlpha ?: config.cardAlpha
        val brightnessAttenuation = courseCardBrightnessAttenuation(
            config.wallpaperBrightness,
            outlineLightEnabled
        )
        val tintStrength = if (outlineLightEnabled) 0.75f else liveAlpha
        val tintAlpha = courseGlassTintAlpha(tintStrength, quality, hasWallpaper) *
            brightnessAttenuation
        val tint = baseColor.copy(alpha = tintAlpha)
        if (outlineLightEnabled) {
            drawBottomLitGlassTint(tint, expanded = expandedOutlineLight)
        } else {
            drawRect(tint)
        }
        drawRect(
            Color.White.copy(alpha = if (lightGlass) 0.012f else 0.008f),
            blendMode = BlendMode.Screen
        )
        drawRect(Color.Black.copy(alpha = if (lightGlass) 0.004f else 0.014f))
    }
    val materialAlphaModifier = if (materialCrossfadeActive) {
        Modifier.graphicsLayer {
            alpha = materialRevealProgress().coerceIn(0f, 1f)
        }
    } else {
        Modifier
    }
    val cardModifier = modifier
        .then(
            if (onClick == null) Modifier else Modifier
                .pointerInput(onClick) {
                    awaitEachGesture {
                        awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial
                        )
                        pressed = true
                        try {
                            waitForUpOrCancellation(pass = PointerEventPass.Initial)
                        } finally {
                            pressed = false
                        }
                    }
                }
                .clickable(
                    interactionSource = clickInteractionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                )
        )
    Box(modifier = cardModifier) {
        if (renderFlatOcclusionFallback) {
            // This is intentionally only a clipped color fill: no Backdrop consumer, shader,
            // highlight, inner shadow or offscreen surface. It keeps course identity and text
            // readable while the expensive material graph is absent.
            Box(
                Modifier
                    .matchParentSize()
                    .clip(shape)
                    .drawBehind {
                        val glassProgress = if (
                            occlusionPhase == CourseGlassOcclusionPhase.Revealing
                        ) {
                            materialRevealProgress().coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        val liveAlpha = previewState?.cardAlpha ?: config.cardAlpha
                        val flatAlpha = courseSimpleBlurTintAlpha(
                            cardAlpha = liveAlpha,
                            quality = quality,
                            hasWallpaper = hasWallpaper
                        )
                        // Outline-light cards keep the morph/flat-occlusion sheet colourless so the
                        // bottom-lit material lights up when it re-takes over the crossfade.
                        if (outlineLightEnabled) {
                            drawRect(
                                Color.White.copy(
                                    alpha = courseGlassFlatFallbackAlpha(
                                        flatAlpha * 0.55f,
                                        glassProgress
                                    )
                                )
                            )
                        } else {
                            drawRect(
                                baseColor.copy(
                                    alpha = courseGlassFlatFallbackAlpha(flatAlpha, glassProgress)
                                )
                            )
                        }
                    }
            )
        }
        val separateDecoration = mountMaterialNodes && useGlass && !renderSurface
        val surfaceModifier = if (!mountMaterialNodes || !renderSurface) {
            Modifier
        } else if (useGlass) {
            Modifier
                .matchParentSize()
                .sleepDownGlassSurface(
                        backdrop = requireNotNull(sampledSource),
                        descriptor = liquidDescriptor,
                        material = tokens,
                        shape = { shape },
                        effectFrame = cardEffects,
                        backdropSampleScale = when {
                            morphAllocation != null -> 1f
                            useSharedWallpaper -> com.kyant.backdrop.backdrops.SharedBlurSampleScale
                            else -> activeBackdropSampleScale
                        },
                        cacheDecorations = morphAllocation == null,
                        renderEnabled = { drawMaterialNodes },
                        renderBounds = { morphAllocation?.localBounds() },
                        allocationPaddingPx = morphAllocation?.paddingPx,
                        onDrawSurface = liquidSurfaceDraw
                )
                .then(presetHighlight)
        } else if (simpleBlurBackdrop != null) {
            // Non-liquid mode still samples the content behind the course card, but
            // deliberately omits lens/refraction/vibrancy.  This is a cheap Gaussian
            // material rather than falling all the way back to an opaque rectangle.
            Modifier
                .matchParentSize()
                .sleepDownGlassSurface(
                    backdrop = simpleBlurBackdrop,
                    descriptor = simpleDescriptor,
                    material = simpleMaterial,
                    renderEnabled = { drawMaterialNodes },
                    shape = { shape },
                    effectFrame = GlassEffectFrame(
                        blur = simpleBlurValue.dp,
                        highlight = GlassHighlightFrame(
                            style = GlassHighlightStyle.Default,
                            alpha = 0.10f
                        ),
                        shadowAlpha = 0.12f,
                        innerShadow = GlassInnerShadowFrame(radius = 3.dp, alpha = 0.08f)
                    ),
                    onDrawSurface = {
                        drawRect(
                            baseColor.copy(
                                alpha = courseSimpleBlurTintAlpha(
                                    previewState?.cardAlpha ?: config.cardAlpha,
                                    quality,
                                    hasWallpaper
                                )
                            )
                        )
                    }
                )
        } else {
            Modifier
                .matchParentSize()
                .clip(shape)
                .drawBehind {
                    val liveAlpha = previewState?.cardAlpha ?: config.cardAlpha
                    val alpha = liveAlpha.coerceIn(0f, 1f)
                    drawRect(
                        baseColor.copy(
                            alpha = if (
                                !config.courseCardGlassEnabled &&
                                !config.courseCardGaussianBlurEnabled &&
                                hasWallpaper
                            ) {
                                // 纯纯色卡片：透明度拉满时也不能完全消失，保留可辨识底座
                                alpha.coerceAtLeast(0.35f)
                            } else if (
                                !config.courseCardGlassEnabled &&
                                !config.courseCardGaussianBlurEnabled
                            ) {
                                alpha.coerceAtLeast(0.92f)
                            } else {
                                alpha.coerceAtLeast(0.86f)
                            }
                        )
                    )
                }
        }
        Box(materialAlphaModifier.then(surfaceModifier))
        if (separateDecoration) {
            // Shared/downsampled consumers own only the expensive sampled backdrop. Keep tint,
            // highlight, outer shadow and inner shadow at full resolution and per-card geometry.
            Box(
                Modifier
                    .matchParentSize()
                    .then(materialAlphaModifier)
                    .sleepDownGlassSurface(
                        backdrop = glassBackdrop,
                        descriptor = liquidDescriptor,
                        material = tokens,
                        shape = { shape },
                        effectFrame = decorationEffectFrame,
                        cacheDecorations = true,
                        renderEnabled = { drawMaterialNodes },
                        sampleBackdrop = false,
                        effectsOverride = {},
                        onDrawSurface = liquidSurfaceDraw
                    )
                    .then(presetHighlight)
            )
        }
        // Full-resolution additive inner light, independent of the sampled blur/lens. The base
        // tint fades toward the top while the brighter bottom light spreads with smooth falloff.
        if (outlineLightEnabled) {
            VerticalGlassAccentOverlay(
                accentColor = baseColor,
                shape = shape,
                lightGlass = lightGlass,
                intensity = (previewState?.cardAlpha ?: config.cardAlpha) *
                    courseCardBrightnessAttenuation(
                        config.wallpaperBrightness,
                        outlineLightEnabled = true
                    ),
                expanded = expandedOutlineLight,
                borderEnabled = outlineLightBorder,
                morphAllocation = morphAllocation,
                modifier = Modifier
                    .matchParentSize()
                    .then(materialAlphaModifier)
            )
        }
        content()
        // The hairline strokes the card's real outline and is clipped by the same shape, so only
        // its inner half survives and the visible width stays constant on edges and corners.
        // Shrinking the bounds while keeping the corner radius cannot produce an equidistant
        // inset for continuous (squircle) corners: the arc drifts inward there and leaves a
        // pixel-scale sliver of the card tint outside the white edge, which reads as a coloured
        // rim at the corners in light mode.
        //管理课程卡片的边线
        if (cardOutline) {
            Box(
                Modifier
                    .matchParentSize()
                    .clip(shape)
                    .drawBehind {
                        val w = ceil(2.dp.toPx()).coerceIn(1f, size.minDimension / 2f)
                        if (size.minDimension < w * 2f) return@drawBehind
                        // w 是可见宽度：整宽 2w 的描边以卡片轮廓为中心画，外侧一半被上面的
                        // clip 裁掉，于是直边和圆角都是同样的视觉粗细，也不会露出卡面色边。
                        drawOutline(
                            outline = shape.createOutline(
                                size = size,
                                layoutDirection = layoutDirection,
                                density = this
                            ),
                            color = Color(0xE8FFFFFF),
                            alpha = 0.6f,
                            style = Stroke(width = w * 2f)
                        )
                    }
            )
        }
        if (pressed) {
            Box(
                Modifier
                    .matchParentSize()
                    .clip(shape)
                    .background(Color.Black.copy(alpha = 0.13f))
            )
        }
    }
}
