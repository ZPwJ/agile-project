package io.github.student.agile.resource.service;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
class ReportTimeConfiguration {

    @Bean
    Clock reportClock() {
        return Clock.systemUTC();
    }
}
