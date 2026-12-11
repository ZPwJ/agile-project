package io.github.student.agile.config;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.autoconfigure.orm.jpa.AutoConfigureDataJpa;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.boot.autoconfigure.domain.EntityScan;

@SpringBootConfiguration
@EnableJpaRepositories({
        "io.github.student.agile.resource.repository"
})
@ComponentScan(basePackages = {
        "io.github.student.agile.resource",
        "io.github.student.agile.analytics"
})
@AutoConfigureDataJpa
@EntityScan({
        "io.github.student.agile.resource.domain"
})
@EnableJpaAuditing
public class TestConfiguration {
}