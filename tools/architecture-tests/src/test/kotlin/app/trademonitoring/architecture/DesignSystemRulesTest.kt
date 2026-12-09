package app.trademonitoring.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import kotlin.test.Test

class DesignSystemRulesTest {
    // Color(0xFF...), Color(r, g, b, ...), Color.White, Color.Red ... Color.Transparent is fine: it is no design decision.
    private val literal = Regex("""\bColor\s*\(\s*(0x|[0-9])|\bColor\.(?!Transparent\b|Unspecified\b)[A-Z][A-Za-z]+|Color\.parseColor|\bColor\.(rgb|argb|valueOf)\b""")

    @Test
    fun `color literals live only in core designsystem`() {
        val own = "app.trademonitoring.core.designsystem"
        Konsist.scopeFromProduction()
            .files
            .filter { f -> f.packagee?.name?.let { it != own && !it.startsWith("$own.") } == true }
            .assertFalse { file -> literal.containsMatchIn(file.text) }
    }
}
