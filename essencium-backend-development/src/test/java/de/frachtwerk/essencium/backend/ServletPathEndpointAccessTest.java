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

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.frachtwerk.essencium.backend.configuration.EndpointAccessCustomizer;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

/**
 * the access rules, including the defaults, are relative to the servlet path; login and token
 * renewal work below a context path and a servlet path
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {"server.servlet.context-path=/ctx", "spring.mvc.servlet.path=/api"})
@Import({
  ServletPathEndpointAccessTest.AccessConfig.class,
  ServletPathEndpointAccessTest.V2Controller.class
})
class ServletPathEndpointAccessTest {

  @TestConfiguration
  static class AccessConfig {
    @Bean
    EndpointAccessCustomizer servletPathAccess() {
      return rules -> rules.protect("/v2/**").permit(HttpMethod.GET, "/v2/status");
    }
  }

  @RestController
  static class V2Controller {
    @GetMapping("/v2/orders")
    String orders() {
      return "orders";
    }

    @GetMapping("/v2/status")
    String status() {
      return "ok";
    }
  }

  @LocalServerPort private int port;

  @Test
  void securityAndDocumentationAgree() throws Exception {
    // default rules
    assertThat(status("/ctx/api/v1/users")).isEqualTo(401);
    assertThat(status("/ctx/api/v1/roles")).isEqualTo(401);
    // the token is evaluated, i.e. the request runs through the filter chain
    String token = login();
    assertThat(status("/ctx/api/v1/users", token)).isEqualTo(200);
    assertThat(status("/ctx/api/v1/users/me", token)).isEqualTo(200);
    assertThat(status("/ctx/api/v1/translations/de")).isEqualTo(200);
    // application rules
    assertThat(status("/ctx/api/v2/orders")).isEqualTo(401);
    assertThat(status("/ctx/api/v2/orders", token)).isEqualTo(200);
    assertThat(status("/ctx/api/v2/status")).isEqualTo(200);

    JsonNode paths =
        new ObjectMapper()
            .readTree(client().get().uri("/ctx/api/v3/api-docs").retrieve().body(String.class))
            .get("paths");

    // the document paths do not contain the servlet path, just like the rules
    assertThat(EndpointAccessCustomizerTest.operation(paths, "/v1/users", "get").has("security"))
        .isFalse();
    assertThat(EndpointAccessCustomizerTest.operation(paths, "/v2/orders", "get").has("security"))
        .isFalse();
    assertThat(
            EndpointAccessCustomizerTest.operation(paths, "/v2/status", "get")
                .get("security")
                .isEmpty())
        .isTrue();
  }

  private int status(String uri) {
    return status(uri, null);
  }

  private int status(String uri, String token) {
    return client()
        .get()
        .uri(uri)
        .headers(headers -> {
          if (token != null) {
            headers.setBearerAuth(token);
          }
        })
        .exchange((request, response) -> response.getStatusCode())
        .value();
  }

  @Test
  void refreshTokenRenewsAccessToken() throws Exception {
    ResponseEntity<String> login = loginResponse();
    String accessToken = new ObjectMapper().readTree(login.getBody()).get("token").asText();
    String setCookie = login.getHeaders().getFirst(HttpHeaders.SET_COOKIE);

    // the browser sends the cookie only to paths below its path
    assertThat(setCookie).contains("Path=/ctx/api/auth/renew");
    String refreshCookie = setCookie.substring(0, setCookie.indexOf(';'));

    ResponseEntity<String> renewed =
        client()
            .post()
            .uri("/ctx/api/auth/renew")
            .header(HttpHeaders.USER_AGENT, "test")
            .header(HttpHeaders.COOKIE, refreshCookie)
            .headers(headers -> headers.setBearerAuth(accessToken))
            .retrieve()
            .toEntity(String.class);

    assertThat(renewed.getStatusCode().value()).isEqualTo(200);
    String renewedToken = new ObjectMapper().readTree(renewed.getBody()).get("token").asText();
    assertThat(status("/ctx/api/v1/users/me", renewedToken)).isEqualTo(200);
  }

  private String login() throws Exception {
    return new ObjectMapper().readTree(loginResponse().getBody()).get("token").asText();
  }

  private ResponseEntity<String> loginResponse() {
    return client()
        .post()
        .uri("/ctx/api/auth/token")
        .contentType(MediaType.APPLICATION_JSON)
        .header(HttpHeaders.USER_AGENT, "test")
        .body(Map.of("username", "devnull@frachtwerk.de", "password", "adminAdminAdmin"))
        .retrieve()
        .toEntity(String.class);
  }

  private RestClient client() {
    return RestClient.create("http://localhost:" + port);
  }
}
