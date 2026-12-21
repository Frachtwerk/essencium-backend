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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.frachtwerk.essencium.backend.model.dto.ContactRequestDto;
import de.frachtwerk.essencium.backend.test.integration.IntegrationTestApplication;
import de.frachtwerk.essencium.backend.test.integration.app.model.entity.TestUser;
import de.frachtwerk.essencium.backend.test.integration.util.AbstractEssenciumIntegrationTest;
import de.frachtwerk.essencium.backend.test.integration.util.MailpitClient;
import de.frachtwerk.essencium.backend.test.integration.util.TestingUtils;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(
    classes = IntegrationTestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
class ContactControllerIntegrationTest extends AbstractEssenciumIntegrationTest {

  private static final String MESSAGE = "Message of the integration test";

  private final MockMvc mockMvc;
  private final ObjectMapper objectMapper;
  private final TestingUtils testingUtils;

  private String subject;
  private TestUser adminUser;
  private String accessToken;

  @Autowired
  ContactControllerIntegrationTest(
      MockMvc mockMvc, ObjectMapper objectMapper, TestingUtils testingUtils) {
    this.mockMvc = mockMvc;
    this.objectMapper = objectMapper;
    this.testingUtils = testingUtils;
  }

  @BeforeEach
  public void setupSingle() throws Exception {
    subject = "Integration Test " + UUID.randomUUID();
    adminUser = testingUtils.getOrCreateAdminUser();
    accessToken = testingUtils.createAdminAccessToken(mockMvc);
  }

  @Test
  void testSendAsUser() throws Exception {
    final var payload = new ContactRequestDto(null, null, subject, MESSAGE);

    mockMvc
        .perform(
            post("/v1/contact")
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .content(objectMapper.writeValueAsString(payload)))
        .andExpect(status().isOk());

    assertContactMail(
        adminUser.getFirstName() + " " + adminUser.getLastName(), adminUser.getEmail());
  }

  @Test
  void testSendAsUserUnauthorized() throws Exception {
    final var payload = new ContactRequestDto(null, null, subject, MESSAGE);

    mockMvc
        .perform(
            post("/v1/contact")
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken + "-invalid")
                .content(objectMapper.writeValueAsString(payload)))
        .andExpect(status().isUnauthorized());

    assertNoContactMail();
  }

  @Test
  void testSendAnonymously() throws Exception {
    final var payload =
        new ContactRequestDto("Horst Seehofer", "horst@frachtwerk.de", subject, MESSAGE);

    mockMvc
        .perform(
            post("/v1/contact")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
        .andExpect(status().isOk());

    assertContactMail("Horst Seehofer", "horst@frachtwerk.de");
  }

  @Test
  void testSendAnonymouslyMissingSender() throws Exception {
    final var payload = new ContactRequestDto(null, null, subject, MESSAGE);

    mockMvc
        .perform(
            post("/v1/contact")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
        .andExpect(status().isBadRequest());

    assertNoContactMail();
  }

  private void assertContactMail(String senderName, String senderAddress) {
    MailpitClient.Message mail = mailpit().awaitMessage(subjectQuery());

    assertThat(mail.from().address()).isEqualTo("info@frachtwerk.de");
    assertThat(mail.to())
        .extracting(MailpitClient.Address::address)
        .containsExactly("info@frachtwerk.de");
    assertThat(mail.replyTo())
        .extracting(MailpitClient.Address::address)
        .containsExactly(senderAddress);
    assertThat(mail.subject()).isEqualTo("New contact mail: " + subject);
    assertThat(mail.html()).contains(senderName, senderAddress, subject, MESSAGE);
  }

  private void assertNoContactMail() {
    assertThat(mailpit().search(subjectQuery())).isEmpty();
  }

  private String subjectQuery() {
    return "subject:\"%s\"".formatted(subject);
  }
}
