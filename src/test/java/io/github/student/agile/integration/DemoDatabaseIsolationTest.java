package io.github.student.agile.integration;

import io.github.student.agile.AgileServerApplication;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.builder.SpringApplicationBuilder;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DemoDatabaseIsolationTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "app_test | The demo profile requires database 'agiledb_demo', but connected to 'app_test'",
            "agiledb_demo | The demo profile requires PostgreSQL"
    })
    void demoRejectsTheConnectedDatabaseBeforeChangingItsSchemaOrData(String database, String message)
            throws SQLException {
        String url = "jdbc:h2:mem:" + database + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE";
        try (var connection = DriverManager.getConnection(url, "sa", "");
             var statement = connection.createStatement()) {
            statement.execute("create table existing_data (value_text varchar(50))");
            statement.execute("insert into existing_data values ('keep me')");

            assertThatThrownBy(() -> {
                try (var ignored = new SpringApplicationBuilder(AgileServerApplication.class)
                        .profiles("demo")
                        .run("--server.port=0",
                                "--spring.datasource.url=" + url,
                                "--spring.datasource.driver-class-name=org.h2.Driver",
                                "--spring.datasource.username=sa",
                                "--spring.datasource.password=",
                                "--spring.jpa.hibernate.ddl-auto=update",
                                "--spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
                                "--jwt.auth.converter.resource-id=agile-project-server")) {
                    // Close the context if the application starts unexpectedly.
                }
            }).hasRootCauseMessage(message);

            List<String> tables = new ArrayList<>();
            try (var result = statement.executeQuery("""
                    select table_name from information_schema.tables where table_schema = 'public'
                    """)) {
                while (result.next()) {
                    tables.add(result.getString(1));
                }
            }
            assertThat(tables).containsExactly("existing_data");
            try (var result = statement.executeQuery("select value_text from existing_data")) {
                assertThat(result.next()).isTrue();
                assertThat(result.getString(1)).isEqualTo("keep me");
                assertThat(result.next()).isFalse();
            }
        }
    }
}
