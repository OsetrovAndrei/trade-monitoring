package app.trademonitoring.core.common

import java.time.ZoneId
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class FormattersTest {
    private val en = Locale.US
    private val uk = Locale.forLanguageTag("uk")

    @Test
    fun `price decimals follow magnitude`() {
        assertEquals("67,123.46", PriceFormatter.format(67123.456, en))
        assertEquals("1.2346", PriceFormatter.format(1.23456, en))
        assertEquals("0.12346", PriceFormatter.format(0.123456, en))
        assertEquals("0.00001234", PriceFormatter.format(0.00001234, en))
        assertEquals("0.00", PriceFormatter.format(0.0, en))
    }

    @Test
    fun `price uses the locale separators`() {
        val formatted = PriceFormatter.format(1234.5, uk)
        assertEquals(',', formatted[formatted.length - 3])
    }

    @Test
    fun `non finite price is a dash`() {
        assertEquals("—", PriceFormatter.format(Double.NaN, en))
        assertEquals("—", PriceFormatter.formatPercent(Double.POSITIVE_INFINITY, en))
    }

    @Test
    fun `percent has an explicit sign`() {
        assertEquals("+1.23%", PriceFormatter.formatPercent(1.234, en))
        assertEquals("−0.50%", PriceFormatter.formatPercent(-0.5, en))
        assertEquals("0.00%", PriceFormatter.formatPercent(0.0, en))
    }

    @Test
    fun `dates are formatted in the given zone`() {
        val ms = 1_700_000_000_000L // 2023-11-14 22:13:20 UTC
        assertEquals("22:13", DateFormatters.time(ms, ZoneId.of("UTC"), en))
        assertEquals("00:13", DateFormatters.time(ms, ZoneId.of("Europe/Kyiv"), en))
        assertEquals("15 Nov", DateFormatters.date(ms, ZoneId.of("Europe/Kyiv"), en))
    }
}
