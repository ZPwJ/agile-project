package io.github.student.agile.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class ClockConfigurationTest {

    @Test
    @DisplayName("given application clock configuration, when creating the clock, then it uses UTC regardless of the machine time zone")
    void shouldUseUtcWhenApplicationClockIsCreated() {
        ClockConfiguration configuration = new ClockConfiguration();

        Clock clock = configuration.clock();

        assertThat(clock.getZone()).isEqualTo(ZoneOffset.UTC);
    }
}
