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

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletPath;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EssenciumEndpointAccessConfig {

  @Bean
  public EssenciumEndpointAccess essenciumEndpointAccess(
      ObjectProvider<EndpointAccessCustomizer> customizers,
      ObjectProvider<DispatcherServletPath> dispatcherServletPath) {
    EssenciumEndpointAccess.Builder builder = EssenciumEndpointAccess.builder().withDefaults();
    // the rules are relative to the servlet path, like the controller mappings
    DispatcherServletPath servletPath = dispatcherServletPath.getIfAvailable();
    if (servletPath != null) {
      builder.servletPath(servletPath.getPrefix());
    }
    customizers.orderedStream().forEach(customizer -> customizer.customize(builder));
    return builder.build();
  }
}
