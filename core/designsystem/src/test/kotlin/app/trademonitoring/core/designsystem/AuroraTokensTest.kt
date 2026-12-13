package app.trademonitoring.core.designsystem

import androidx.compose.ui.graphics.Color
import app.trademonitoring.core.designsystem.theme.AuroraTokens
import app.trademonitoring.core.designsystem.theme.TmRadius
import app.trademonitoring.core.designsystem.theme.TmSpacing
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Kotlin tokens must stay equal to `docs/design/aurora-tokens.json`, the machine-readable canvas copy. */
class AuroraTokensTest {
    private val aurora: JsonObject = run {
        // Gradle runs unit tests with the module directory as the working directory.
        val file = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "docs/design/aurora-tokens.json") }
            .first { it.exists() }
        Json.parseToJsonElement(file.readText()).jsonObject["themes"]!!.jsonObject["aurora"]!!.jsonObject
    }

    private fun parse(value: String): Color {
        if (value.startsWith("#")) return Color(0xFF000000L or value.drop(1).toLong(16))
        val parts = value.removePrefix("rgba(").removeSuffix(")").split(",").map { it.trim() }
        return Color(parts[0].toInt(), parts[1].toInt(), parts[2].toInt(), (parts[3].toFloat() * 255).roundToInt())
    }

    private fun JsonElement.color(vararg path: String): Color =
        parse(path.fold(this) { node, key -> node.jsonObject[key]!! }.jsonPrimitive.content)

    @Test
    fun `every color of the token file is in the Kotlin tokens and equal`() {
        val c = AuroraTokens.colors
        val expected = mapOf(
            "background" to c.background,
            "text.primary" to c.text.primary, "text.secondary" to c.text.secondary,
            "text.tertiary" to c.text.tertiary, "text.onAccent" to c.text.onAccent,
            "accent.base" to c.accent.base, "accent.text" to c.accent.text, "accent.container" to c.accent.container,
            "accent.containerStrong" to c.accent.containerStrong, "accent.switchOn" to c.accent.switchOn,
            "accent.focusRing" to c.accent.focusRing,
            "market.up" to c.market.up, "market.down" to c.market.down, "market.neutral" to c.market.neutral,
            "market.upFill" to c.market.upFill, "market.downFill" to c.market.downFill,
            "chart.line" to c.chart.line, "chart.areaTop" to c.chart.areaTop,
            "chart.areaBottom" to c.chart.areaBottom, "chart.grid" to c.chart.grid,
            "chart.ma" to c.chart.ma, "chart.ema" to c.chart.ema, "chart.rsi" to c.chart.rsi,
            "chart.rsiBand" to c.chart.rsiBand, "chart.macd" to c.chart.macd,
            "chart.macdSignal" to c.chart.macdSignal, "chart.level" to c.chart.level,
            "surface.hover" to c.surface.hover, "surface.selected" to c.surface.selected,
            "surface.selectedRow" to c.surface.selectedRow, "surface.subtle" to c.surface.subtle,
            "surface.card" to c.surface.card, "surface.cardBorder" to c.surface.cardBorder,
            "surface.inset" to c.surface.inset, "surface.input" to c.surface.input,
            "surface.inputBorder" to c.surface.inputBorder, "surface.divider" to c.surface.divider,
            "surface.switchOff" to c.surface.switchOff, "surface.switchKnob" to c.surface.switchKnob,
            "surface.scrim" to c.surface.scrim, "surface.sheet" to c.surface.sheet,
            "surface.dialog" to c.surface.dialog, "surface.grabber" to c.surface.grabber,
        )
        val file = mutableMapOf<String, Color>()
        fun walk(prefix: String, node: JsonElement) {
            when (node) {
                is JsonObject -> node.forEach { (key, child) -> walk(if (prefix.isEmpty()) key else "$prefix.$key", child) }
                is JsonPrimitive -> if (node.contentOrNull != null) file[prefix] = parse(node.content)
                else -> Unit
            }
        }
        val colors = aurora["color"]!!.jsonObject
        colors.filterKeys { it != "glow" && it != "glowAlpha" }.forEach { (key, node) -> walk(key, node) }
        assertEquals(file.keys, expected.keys, "token paths differ")
        file.forEach { (path, color) -> assertEquals(color, expected[path], path) }
    }

    @Test
    fun `glows match`() {
        val glow = aurora["color"]!!.jsonObject["glow"]!!
        val alpha = aurora["color"]!!.jsonObject["glowAlpha"]!!.jsonObject
        val names = listOf("teal", "blue", "coral")
        assertEquals(names.size, AuroraTokens.colors.glows.size)
        names.forEachIndexed { i, name ->
            assertEquals(glow.color(name), AuroraTokens.colors.glows[i].color, name)
            assertEquals(alpha[name]!!.jsonPrimitive.float, AuroraTokens.colors.glows[i].alpha, name)
        }
    }

    @Test
    fun `glass matches`() {
        val glass = aurora["glass"]!!.jsonObject
        val g = AuroraTokens.glass
        assertEquals(parse(glass["border"]!!.jsonPrimitive.content), g.border)
        assertEquals(parse(glass["highlightTop"]!!.jsonPrimitive.content), g.highlightTop)
        assertEquals(parse(glass["highlightBottom"]!!.jsonPrimitive.content), g.highlightBottom)
        assertEquals(parse(glass["shadow"]!!.jsonObject["color"]!!.jsonPrimitive.content), g.shadowColor)
        assertEquals(glass["blurRadius"]!!.jsonPrimitive.float, g.blurRadius.value)
        assertEquals(glass["saturation"]!!.jsonPrimitive.float, g.saturation)
        fun stops(node: JsonObject) = node["fillGradient"]!!.jsonObject["stops"]!!.jsonArray.map {
            it.jsonObject["at"]!!.jsonPrimitive.float to parse(it.jsonObject["color"]!!.jsonPrimitive.content)
        }
        assertEquals(stops(glass), g.fill.stops.map { it.at to it.color })
        assertEquals(stops(glass["fallback"]!!.jsonObject), g.fallbackFill.stops.map { it.at to it.color })
        assertEquals(160f, g.fill.angleDeg)
        assertEquals(160f, g.fallbackFill.angleDeg)
    }

    @Test
    fun `spacing and radii match`() {
        val root = Json.parseToJsonElement(
            generateSequence(File("").absoluteFile) { it.parentFile }
                .map { File(it, "docs/design/aurora-tokens.json") }.first { it.exists() }.readText(),
        ).jsonObject
        val spacing = root["spacing"]!!.jsonObject.mapValues { it.value.jsonPrimitive.float }
        val ours = mapOf(
            "xxs" to TmSpacing.xxs, "xs" to TmSpacing.xs, "sm" to TmSpacing.sm, "md" to TmSpacing.md,
            "lg" to TmSpacing.lg, "xl" to TmSpacing.xl, "xxl" to TmSpacing.xxl,
        ).mapValues { it.value.value }
        assertEquals(spacing, ours)
        val radius = root["radius"]!!.jsonObject.mapValues { it.value.jsonPrimitive.float }
        val radii = mapOf(
            "tag" to TmRadius.tag, "control" to TmRadius.control, "segment" to TmRadius.segment, "input" to TmRadius.input,
            "card" to TmRadius.card, "panel" to TmRadius.panel, "dialog" to TmRadius.dialog, "navBar" to TmRadius.navBar,
            "sheetTop" to TmRadius.sheetTop, "round" to TmRadius.round,
        ).mapValues { it.value.value }
        assertEquals(radius, radii)
        assertTrue(radius.isNotEmpty())
    }
}
