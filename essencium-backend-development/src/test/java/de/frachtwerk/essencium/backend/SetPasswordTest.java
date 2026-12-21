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

package de.frachtwerk.essencium.backend;

import static org.assertj.core.api.Assertions.assertThat;

import de.frachtwerk.essencium.backend.model.User;
import de.frachtwerk.essencium.backend.repository.UserRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SetPasswordTest {

  private static final String STRONG_PASSWORD = "Xk9!vQ2#LmZ7rTbW";

  @LocalServerPort private int port;

  @Autowired private UserRepository userRepository;

  private User userWithoutToken;
  private User userWithToken;
  private String token;

  @BeforeEach
  void exactlyOneUserWithoutToken() {
    List<User> users = userRepository.findAll();
    assertThat(users).hasSizeGreaterThan(1);
    users.stream()
        .skip(1)
        .forEach(user -> user.setPasswordResetToken(UUID.randomUUID().toString()));
    userRepository.saveAll(users);
    userWithoutToken = users.getFirst();
    userWithToken = users.getLast();
    token = userWithToken.getPasswordResetToken();
  }

  @AfterEach
  void restoreUsers() {
    List<User> users = userRepository.findAll();
    users.forEach(user -> user.setPasswordResetToken(null));
    userWithToken.setPasswordResetToken(null);
    userRepository.saveAll(users);
    userRepository.saveAll(List.of(userWithoutToken, userWithToken));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "{\"password\": \"" + STRONG_PASSWORD + "\"}",
        "{\"password\": \"" + STRONG_PASSWORD + "\", \"verification\": null}",
        "{\"password\": \"" + STRONG_PASSWORD + "\", \"verification\": \"\"}"
      })
  void rejectsMissingToken(String body) {
    assertThat(setPassword(body)).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(passwordOf(userWithoutToken)).isEqualTo(userWithoutToken.getPassword());
  }

  @Test
  void rejectsWeakPassword() {
    assertThat(setPassword("{\"password\": \"abc\", \"verification\": \"" + token + "\"}"))
        .isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(passwordOf(userWithToken)).isEqualTo(userWithToken.getPassword());
  }

  @Test
  void setsPasswordWithValidToken() {
    assertThat(
            setPassword(
                "{\"password\": \"" + STRONG_PASSWORD + "\", \"verification\": \"" + token + "\"}"))
        .isEqualTo(HttpStatus.NO_CONTENT);
    assertThat(passwordOf(userWithToken)).isNotEqualTo(userWithToken.getPassword());
  }

  private String passwordOf(User user) {
    return userRepository.findById(user.getId()).orElseThrow().getPassword();
  }

  private HttpStatusCode setPassword(String body) {
    return RestClient.create("http://localhost:" + port)
        .post()
        .uri("/v1/set-password")
        .contentType(MediaType.APPLICATION_JSON)
        .body(body)
        .exchange((request, response) -> response.getStatusCode());
  }
}
