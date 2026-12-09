package com.placementhub;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Boots the whole application against MySQL: proves Flyway migrations run and that
 * Hibernate's schema validation (ddl-auto=validate) matches the entities.
 * Skipped automatically when Docker is not available.
 */
@Testcontainers(disabledWithoutDocker = true)
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class PlacementHubApplicationTests {

    @Test
    void contextLoads() {
    }
}
