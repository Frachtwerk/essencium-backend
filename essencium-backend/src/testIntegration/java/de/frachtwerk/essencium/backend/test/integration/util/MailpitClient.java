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

import static org.awaitility.Awaitility.await;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import org.springframework.web.client.RestClient;

/** Reads received mails through the <a href="https://mailpit.axllent.org/">Mailpit</a> HTTP API. */
public class MailpitClient {

  private static final Duration TIMEOUT = Duration.ofSeconds(10);

  private final RestClient restClient;

  MailpitClient(String baseUrl) {
    this.restClient = RestClient.create(baseUrl);
  }

  /**
   * Waits for the only mail matching the query, as most mails are sent asynchronously.
   *
   * @param query a Mailpit <a href="https://mailpit.axllent.org/docs/usage/search-filters/">search
   *     filter</a>, e.g. {@code to:"user@example.com" subject:"Welcome"}
   */
  public Message awaitMessage(String query) {
    String id =
        await("mail matching " + query)
            .atMost(TIMEOUT)
            .until(() -> search(query), messages -> messages.size() == 1)
            .getFirst()
            .id();
    return Objects.requireNonNull(
        restClient.get().uri("/api/v1/message/{id}", id).retrieve().body(Message.class));
  }

  public List<MessageSummary> search(String query) {
    return Objects.requireNonNull(
            restClient
                .get()
                .uri("/api/v1/search?query={query}", query)
                .retrieve()
                .body(SearchResult.class))
        .messages();
  }

  record SearchResult(List<MessageSummary> messages) {}

  public record MessageSummary(@JsonProperty("ID") String id) {}

  public record Address(@JsonProperty("Address") String address) {}

  public record Message(
      @JsonProperty("From") Address from,
      @JsonProperty("To") List<Address> to,
      @JsonProperty("ReplyTo") List<Address> replyTo,
      @JsonProperty("Subject") String subject,
      @JsonProperty("HTML") String html) {}
}
