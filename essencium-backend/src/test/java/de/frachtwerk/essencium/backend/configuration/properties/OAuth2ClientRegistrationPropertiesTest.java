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

package de.frachtwerk.essencium.backend.configuration.properties;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

class OAuth2ClientRegistrationPropertiesTest {

  @Test
  void missingProviderSectionIsEmpty() {
    var properties = bind(Map.of("client.registration.test.client-name", "Test"));

    assertThat(properties.getRegistration()).containsOnlyKeys("test");
    assertThat(properties.getProvider()).isEmpty();
  }

  @Test
  void missingRegistrationSectionIsEmpty() {
    var properties = bind(Map.of("client.provider.test.allow-signup", "true"));

    assertThat(properties.getRegistration()).isEmpty();
    assertThat(properties.getProvider()).containsOnlyKeys("test");
  }

  private static OAuth2ClientRegistrationProperties bind(Map<String, String> source) {
    return new Binder(new MapConfigurationPropertySource(source))
        .bind("client", Bindable.ofInstance(new OAuth2ClientRegistrationProperties()))
        .get();
  }
}
