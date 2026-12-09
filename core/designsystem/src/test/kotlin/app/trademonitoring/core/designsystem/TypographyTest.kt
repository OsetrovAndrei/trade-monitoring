package app.trademonitoring.core.designsystem

import app.trademonitoring.core.designsystem.theme.InterFamily
import app.trademonitoring.core.designsystem.theme.SpaceGroteskFamily
import app.trademonitoring.core.designsystem.theme.needsCyrillicFallback
import app.trademonitoring.core.designsystem.theme.tmTypography
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TypographyTest {
    @Test
    fun `russian and ukrainian titles cannot use Space Grotesk`() {
        listOf("ru", "uk", "ru-RU", "uk_UA", "RU").forEach { assertTrue(needsCyrillicFallback(it), it) }
        listOf("en", "en-US", "de", "").forEach { assertFalse(needsCyrillicFallback(it), it) }
    }

    @Test
    fun `titles fall back to Inter only for Cyrillic languages`() {
        assertEquals(InterFamily, tmTypography(cyrillicFallback = true).screenTitle.fontFamily)
        assertEquals(SpaceGroteskFamily, tmTypography(cyrillicFallback = false).screenTitle.fontFamily)
        assertEquals(InterFamily, tmTypography(cyrillicFallback = false).body.fontFamily)
    }

    @Test
    fun `prices and symbols use tabular figures`() {
        val typography = tmTypography(cyrillicFallback = false)
        assertEquals("tnum", typography.price.fontFeatureSettings)
        assertEquals("tnum", typography.symbol.fontFeatureSettings)
    }

    @Test
    fun `the scale follows the token file`() {
        val t = tmTypography(cyrillicFallback = false)
        assertEquals(19f, t.screenTitle.fontSize.value)
        assertEquals(14f, t.body.fontSize.value)
        assertEquals(14f * 1.4f, t.body.lineHeight.value)
        assertEquals(11f, t.micro.fontSize.value)
    }
}
