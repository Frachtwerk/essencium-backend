/*
 * Copyright (C) 2026 Frachtwerk GmbH, Leopoldstraße 7C, 76133 Karlsruhe.
 *
 * This file is part of essencium-backend.
 *
 * essencium-backend is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * essencium-backend is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with essencium-backend. If not, see <http://www.gnu.org/licenses/>.
 */

package de.frachtwerk.essencium.backend.test.integration.util;

import java.time.Duration;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@Testcontainers
@ActiveProfiles({"test_postgresql"})
public abstract class AbstractEssenciumIntegrationTest {
  public static final DockerImageName POSTGRES_IMAGE = DockerImageName.parse("postgres:18");

  static final PostgreSQLContainer POSTGRES_CONTAINER = new PostgreSQLContainer(POSTGRES_IMAGE);

  public static final DockerImageName MAILPIT_IMAGE =
      DockerImageName.parse("axllent/mailpit:v1.35");

  private static final int MAILPIT_SMTP_PORT = 1025;
  private static final int MAILPIT_HTTP_PORT = 8025;

  static final GenericContainer<?> MAILPIT_CONTAINER =
      new GenericContainer<>(MAILPIT_IMAGE)
          .withExposedPorts(MAILPIT_SMTP_PORT, MAILPIT_HTTP_PORT)
          .withEnv("MP_SMTP_AUTH_ACCEPT_ANY", "true")
          .withEnv("MP_SMTP_AUTH_ALLOW_INSECURE", "true")
          .waitingFor(Wait.forHttp("/readyz").forPort(MAILPIT_HTTP_PORT));

  @DynamicPropertySource
  static void configure(DynamicPropertyRegistry registry) {
    if (!POSTGRES_CONTAINER.isRunning()) {
      POSTGRES_CONTAINER.withMinimumRunningDuration(Duration.ofSeconds(5)).start();
    }
    if (!MAILPIT_CONTAINER.isRunning()) {
      MAILPIT_CONTAINER.start();
    }
    registry.add("spring.datasource.url", POSTGRES_CONTAINER::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES_CONTAINER::getUsername);
    registry.add("spring.datasource.password", POSTGRES_CONTAINER::getPassword);
    registry.add("mail.host", MAILPIT_CONTAINER::getHost);
    registry.add("mail.port", () -> MAILPIT_CONTAINER.getMappedPort(MAILPIT_SMTP_PORT));
  }

  /** Access to the mails sent by the application under test. */
  protected static MailpitClient mailpit() {
    return new MailpitClient(
        "http://%s:%d"
            .formatted(
                MAILPIT_CONTAINER.getHost(), MAILPIT_CONTAINER.getMappedPort(MAILPIT_HTTP_PORT)));
  }
}
