package io.github.student.agile.config;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.orm.jpa.AutoConfigureDataJpa;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

@SpringBootConfiguration
@EnableJpaRepositories({"io.github.student.agile.resource.repository"})
@ComponentScan(value = {"io.github.student.agile.resource", "io.github.student.agile.export"})
@AutoConfigureDataJpa
@EntityScan({"io.github.student.agile.resource.domain"})
@EnableJpaAuditing
public class TestConfiguration {

    public static final Instant FIXED_NOW = Instant.parse("2026-01-15T10:00:00Z");

    @Bean
    public Clock clock() {
        return Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
    }
}
