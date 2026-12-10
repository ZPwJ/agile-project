package io.github.student.agile.config;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.orm.jpa.AutoConfigureDataJpa;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootConfiguration
@EnableJpaRepositories({"io.github.student.agile.analytics", "io.github.student.agile.comment", "io.github.student.agile.commitment",
        "io.github.student.agile.dictionary", "io.github.student.agile.issue", "io.github.student.agile.project",
        "io.github.student.agile.sprint", "io.github.student.agile.user"})
// feature packages only: config/security/common hold beans the tests opt into explicitly
@ComponentScan({"io.github.student.agile.analytics", "io.github.student.agile.comment", "io.github.student.agile.commitment",
        "io.github.student.agile.dictionary", "io.github.student.agile.issue", "io.github.student.agile.project",
        "io.github.student.agile.sprint", "io.github.student.agile.user"})
@AutoConfigureDataJpa
@EntityScan({"io.github.student.agile.analytics", "io.github.student.agile.comment", "io.github.student.agile.commitment",
        "io.github.student.agile.dictionary", "io.github.student.agile.issue", "io.github.student.agile.project",
        "io.github.student.agile.sprint", "io.github.student.agile.user"})
@EnableJpaAuditing
public class TestConfiguration {
}
