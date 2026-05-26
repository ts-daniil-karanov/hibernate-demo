package com.example.hibernatedemo;

import com.example.hibernatedemo.service.LibraryService;
import jakarta.persistence.EntityManagerFactory;
import org.flywaydb.core.Flyway;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import javax.sql.DataSource;

/**
 * Shared base for all Hibernate demo integration tests.
 *
 * <p>Starts a real MariaDB instance via Testcontainers ({@link TestContainerConfig}).
 * {@code @ServiceConnection} in the config class automatically wires the container's
 * URL/user/password into the Spring datasource. Flyway is run manually before each test
 * (clean + migrate) to guarantee a known starting state.
 */
@SpringBootTest(properties = "spring.flyway.enabled=false")
@Import(TestContainerConfig.class)
abstract class AbstractIntegrationTest {

    @Autowired
    protected LibraryService libraryService;

    @Autowired
    protected EntityManagerFactory emf;

    @Autowired
    protected DataSource dataSource;

    protected Statistics stats;

    @BeforeEach
    void resetSchema() {
        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .cleanDisabled(false)
                .load()
                .clean();

        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load()
                .migrate();

        stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
    }
}
