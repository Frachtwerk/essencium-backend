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

package de.frachtwerk.essencium.backend.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import de.frachtwerk.essencium.backend.configuration.properties.MailProperties;
import de.frachtwerk.essencium.backend.model.dto.ContactRequestDto;
import de.frachtwerk.essencium.backend.model.mail.ContactMessageData;
import de.frachtwerk.essencium.backend.model.mail.LoginMessageData;
import de.frachtwerk.essencium.backend.model.representation.TokenRepresentation;
import java.util.Date;
import java.util.Locale;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ui.freemarker.FreeMarkerTemplateUtils;

class FreeMarkerConfigTest {

  private static final String MARKUP = "<a href=\"https://example.com\">%s</a>";
  private static final String ESCAPED =
      "&lt;a href=&quot;https://example.com&quot;&gt;%s&lt;/a&gt;";

  private final freemarker.template.Configuration configuration =
      new FreeMarkerConfig().freemarkerClassLoaderConfig().getConfiguration();

  @ParameterizedTest
  @ValueSource(strings = {"de", "en"})
  void escapesContactRequest(Locale locale) throws Exception {
    var contactRequest =
        new ContactRequestDto(
            MARKUP.formatted("name"),
            MARKUP.formatted("address"),
            MARKUP.formatted("subject"),
            MARKUP.formatted("message"));

    String html =
        render(
            "ContactMessage.ftl",
            locale,
            new ContactMessageData(new MailProperties.Branding(), contactRequest));

    assertThat(html)
        .contains(
            ESCAPED.formatted("name"),
            ESCAPED.formatted("address"),
            ESCAPED.formatted("subject"),
            ESCAPED.formatted("message"))
        .doesNotContain("<a href=\"https://example.com\">");
  }

  @ParameterizedTest
  @ValueSource(strings = {"de", "en"})
  void escapesUserAgent(Locale locale) throws Exception {
    var token =
        TokenRepresentation.builder()
            .issuedAt(new Date())
            .userAgent(MARKUP.formatted("agent"))
            .build();

    String html =
        render(
            "NewLoginMessage.ftl",
            locale,
            new LoginMessageData(new MailProperties.Branding(), "user", "New Login", token));

    assertThat(html)
        .contains(ESCAPED.formatted("agent"))
        .doesNotContain("<a href=\"https://example.com\">");
  }

  private String render(String template, Locale locale, Object data) throws Exception {
    return FreeMarkerTemplateUtils.processTemplateIntoString(
        configuration.getTemplate(template, locale), data);
  }
}
