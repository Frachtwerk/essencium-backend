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

package de.frachtwerk.essencium.backend.security;

import static org.assertj.core.api.Assertions.assertThat;

import de.frachtwerk.essencium.backend.model.dto.EssenciumUserDetails;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import java.util.List;
import org.junit.jupiter.api.Test;

class JwtAuthenticationTokenTest {

  @Test
  void missingRolesAndRightsClaimsAreEmpty() {
    Claims claims = Jwts.claims().subject("user").build();

    var token = new JwtAuthenticationToken<Long>(claims, List.of(), List.of());

    var principal = (EssenciumUserDetails<?>) token.getPrincipal();
    assertThat(principal.getRoles()).isEmpty();
    assertThat(principal.getRights()).isEmpty();
  }
}
