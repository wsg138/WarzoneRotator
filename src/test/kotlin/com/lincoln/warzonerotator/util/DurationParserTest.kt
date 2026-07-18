package com.lincoln.warzonerotator.util

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Duration

class DurationParserTest {
    @Test fun `parses compound human duration`() = assertThat(DurationParser.parse("1h 30m").getOrThrow()).isEqualTo(Duration.ofMinutes(90))

    @Test fun `accepts legacy integer seconds`() = assertThat(DurationParser.parse(90).getOrThrow()).isEqualTo(Duration.ofSeconds(90))

    @Test fun `rejects malformed duration`() = assertThat(DurationParser.parse("tomorrow").isFailure).isTrue()

    @Test fun `formats long durations`() = assertThat(DurationFormatter.words(Duration.ofSeconds(90_061))).isEqualTo("1d 1h 1m 1s")
}
