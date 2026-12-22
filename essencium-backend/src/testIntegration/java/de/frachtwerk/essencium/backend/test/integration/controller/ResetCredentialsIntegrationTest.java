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

package de.frachtwerk.essencium.backend.test.integration.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.frachtwerk.essencium.backend.test.integration.IntegrationTestApplication;
import de.frachtwerk.essencium.backend.test.integration.app.repository.TestBaseUserRepository;
import de.frachtwerk.essencium.backend.test.integration.util.AbstractEssenciumIntegrationTest;
import de.frachtwerk.essencium.backend.test.integration.util.MailpitClient;
import de.frachtwerk.essencium.backend.test.integration.util.TestingUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

@SpringBootTest(
    classes = IntegrationTestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
class ResetCredentialsIntegrationTest extends AbstractEssenciumIntegrationTest {

  private final MockMvc mockMvc;
  private final TestingUtils testingUtils;
  private final TestBaseUserRepository userRepository;

  @Autowired
  ResetCredentialsIntegrationTest(
      MockMvc mockMvc, TestingUtils testingUtils, TestBaseUserRepository userRepository) {
    this.mockMvc = mockMvc;
    this.testingUtils = testingUtils;
    this.userRepository = userRepository;
  }

  @BeforeEach
  public void setup() {
    testingUtils.clearUsers();
    testingUtils.clearRoles();
    testingUtils.clearRights();
  }

  @Test
  void testResetCredentials() throws Exception {
    final var testUserInput = testingUtils.getRandomUser();
    final var testUser = testingUtils.createUser(testUserInput);

    RequestBuilder requestBuilder =
        MockMvcRequestBuilders.post("/v1/reset-credentials")
            .content(testUser.getEmail())
            .contentType(MediaType.TEXT_PLAIN);

    mockMvc.perform(requestBuilder).andExpect(status().isNoContent());

    String token = userRepository.findById(testUser.getId()).orElseThrow().getPasswordResetToken();
    assertThat(token).isNotBlank();
    MailpitClient.Message mail =
        mailpit()
            .awaitMessage("to:\"%s\" subject:\"Passwort setzen\"".formatted(testUser.getEmail()));
    assertThat(mail.html()).contains("http://localhost:8098/set-password?token=" + token);
  }

  @Test
  void testResetCredentialsFailForNonLocalUser() throws Exception {
    final var testUserInput = testingUtils.getRandomUser();
    testUserInput.setSource("ldap");

    final var testUser = testingUtils.createUser(testUserInput);

    RequestBuilder requestBuilder =
        MockMvcRequestBuilders.post("/v1/reset-credentials")
            .content(testUser.getEmail())
            .contentType(MediaType.TEXT_PLAIN);

    mockMvc.perform(requestBuilder).andExpect(status().isForbidden());
  }
}
