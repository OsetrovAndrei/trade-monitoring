package app.trademonitoring.core.common

import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertSame

class DispatchersTest {
    @Test
    fun `single dispatchers use one dispatcher for every role`() {
        val d = SingleAppDispatchers(Dispatchers.Unconfined)
        assertSame(Dispatchers.Unconfined, d.main)
        assertSame(Dispatchers.Unconfined, d.io)
        assertSame(Dispatchers.Unconfined, d.default)
    }
}
