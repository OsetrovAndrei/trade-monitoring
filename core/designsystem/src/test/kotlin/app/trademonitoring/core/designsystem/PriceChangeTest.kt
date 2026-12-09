package app.trademonitoring.core.designsystem

import app.trademonitoring.core.designsystem.components.formatChangePercent
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class PriceChangeTest {
    private val ru = Locale.forLanguageTag("ru")
    private val en = Locale.US

    @Test
    fun `the sign is part of the text`() {
        assertEquals("+1,23%", formatChangePercent(1.234, ru))
        assertEquals("−1,23%", formatChangePercent(-1.234, ru))
        assertEquals("+1.23%", formatChangePercent(1.234, en))
        assertEquals("−0.50%", formatChangePercent(-0.5, en))
    }

    @Test
    fun `a change that rounds to zero has no sign`() {
        assertEquals("0.00%", formatChangePercent(0.0, en))
        assertEquals("0.00%", formatChangePercent(0.004, en))
        assertEquals("0.00%", formatChangePercent(-0.004, en))
    }
}
