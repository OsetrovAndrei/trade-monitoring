package app.trademonitoring.core.common

import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

class ResultTest {
    @Test
    fun `resultOf wraps a value and an exception`() {
        assertEquals(3, resultOf { 3 }.getOrNull())
        val failure = resultOf<Int> { error("boom") }
        assertIs<IllegalStateException>(failure.errorOrNull())
        assertNull(failure.getOrNull())
    }

    @Test
    fun `resultOf rethrows cancellation`() {
        assertFailsWith<CancellationException> { resultOf<Unit> { throw CancellationException("stop") } }
    }

    @Test
    fun `map and fold keep failures untouched`() {
        assertEquals(6, Result.Success(3).map { it * 2 }.getOrNull())
        val failed: Result<Int> = Result.Failure(IllegalArgumentException("x"))
        assertEquals("fail", failed.map { it * 2 }.fold({ "ok" }, { "fail" }))
    }
}
