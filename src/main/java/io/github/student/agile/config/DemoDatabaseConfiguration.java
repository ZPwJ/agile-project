package io.github.student.agile.config;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import javax.sql.DataSource;
import java.sql.SQLException;

@Configuration(proxyBeanMethods = false)
@Profile("demo")
public class DemoDatabaseConfiguration {

    private static final String DEMO_DATABASE = "agiledb_demo";

    @Bean
    static BeanPostProcessor demoDatabaseGuard() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                // The DataSource must be validated before Hibernate or the SQL initializer can use it.
                if (bean instanceof DataSource dataSource) {
                    try {
                        validateDatabase(dataSource);
                    } catch (IllegalStateException failure) {
                        // Spring has not yet registered this bean for destruction.
                        if (dataSource instanceof AutoCloseable closeable) {
                            try {
                                closeable.close();
                            } catch (Exception cleanupFailure) {
                                failure.addSuppressed(cleanupFailure);
                            }
                        }
                        throw failure;
                    }
                }
                return bean;
            }
        };
    }

    private static void validateDatabase(DataSource dataSource) {
        try (var connection = dataSource.getConnection();
             var statement = connection.createStatement();
             var result = statement.executeQuery("select current_database()")) {
            String database = result.next() ? result.getString(1) : null;
            if (!DEMO_DATABASE.equals(database)) {
                throw new IllegalStateException(
                        "The demo profile requires database '" + DEMO_DATABASE + "', but connected to '" + database + "'");
            }
            if (!"PostgreSQL".equals(connection.getMetaData().getDatabaseProductName())) {
                throw new IllegalStateException("The demo profile requires PostgreSQL");
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not verify the database for the demo profile", e);
        }
    }
}
