package app.trademonitoring.core.designsystem

import app.trademonitoring.core.designsystem.glass.GlassMode
import app.trademonitoring.core.designsystem.glass.glassModeFor
import kotlin.test.Test
import kotlin.test.assertEquals

class GlassModeTest {
    @Test
    fun `api 28 to 30 use the translucent fill`() {
        listOf(28, 29, 30).forEach { assertEquals(GlassMode.Fallback, glassModeFor(it, lessEffects = false), "API $it") }
    }

    @Test
    fun `api 31 and above show the backdrop`() {
        listOf(31, 34, 37).forEach { assertEquals(GlassMode.Backdrop, glassModeFor(it, lessEffects = false), "API $it") }
    }

    @Test
    fun `less effects forces the fallback on every api`() {
        listOf(28, 31, 37).forEach { assertEquals(GlassMode.Fallback, glassModeFor(it, lessEffects = true), "API $it") }
    }
}
