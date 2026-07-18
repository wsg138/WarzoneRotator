package com.lincoln.warzonerotator.cobweb

import com.lincoln.warzonerotator.rotation.BlockPosition
import com.lincoln.warzonerotator.rotation.TemporaryCobweb
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class CobwebExpiryIndexTest {
    private val position = BlockPosition("world", 1, 2, 3)

    @Test fun `replacement invalidates older expiry`() {
        val index = CobwebExpiryIndex()
        index.track(TemporaryCobweb(position, 100))
        index.track(TemporaryCobweb(position, 200))
        assertThat(index.expired(100)).isEmpty()
        assertThat(index.expired(200)).extracting<Long> { it.expiresAtMillis }.containsExactly(200)
    }

    @Test fun `manual break forgets record`() {
        val index = CobwebExpiryIndex(listOf(TemporaryCobweb(position, 100)))
        assertThat(index.forget(position)).isTrue()
        assertThat(index.expired(100)).isEmpty()
    }

    @Test fun `restored records retain absolute expiry`() {
        val web = TemporaryCobweb(position, 123_456)
        val index = CobwebExpiryIndex(listOf(web))
        assertThat(index.expired(123_455)).isEmpty()
        assertThat(index.expired(123_456)).containsExactly(web)
    }
}
