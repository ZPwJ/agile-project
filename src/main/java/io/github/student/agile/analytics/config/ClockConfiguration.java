package io.github.student.agile.analytics.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class ClockConfiguration {

    /**
     * Source of "now" for calculations, replaceable in tests (docs/analytics.md, section 3.2).
     */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
