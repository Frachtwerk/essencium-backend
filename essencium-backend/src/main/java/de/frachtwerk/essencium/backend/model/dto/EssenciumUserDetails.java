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

package de.frachtwerk.essencium.backend.model.dto;

import java.io.Serializable;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.NonNull;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

@SuperBuilder
@Data
@Getter
@AllArgsConstructor
public class EssenciumUserDetails<ID extends Serializable>
    implements BaseEssenciumUserDetails<ID>, UserDetails {
  private final ID id;
  private final String username;
  private final String firstName;
  private final String lastName;
  private final String locale;
  private final Set<? extends GrantedAuthority> roles;
  private final Set<? extends GrantedAuthority> rights;
  private final Map<String, Object> additionalClaims;

  public static final Locale DEFAULT_LOCALE = Locale.GERMAN;

  @Override
  public @NonNull Collection<? extends GrantedAuthority> getAuthorities() {
    return Stream.concat(
            roles.stream().map(role -> new RoleGrantedAuthority(role.getAuthority())),
            rights.stream().map(right -> new RightGrantedAuthority(right.getAuthority())))
        .collect(Collectors.toSet());
  }

  @Override
  public String getPassword() {
    return "";
  }

  public Locale getLocale() {
    return (Objects.nonNull(locale) && !locale.isEmpty())
        ? Objects.requireNonNullElse(Locale.forLanguageTag(locale), DEFAULT_LOCALE)
        : DEFAULT_LOCALE;
  }

  @SuppressWarnings("unchecked")
  public ID getId() {
    if (Objects.isNull(id)) return null;
    return switch (id) {
      case Long l -> (ID) l;
      case Integer i -> (ID) Long.valueOf(i.longValue());
      case UUID u -> (ID) u;
      case String s -> {
        // Try to parse as Long
        try {
          Long longValue = Long.parseLong(s);
          yield (ID) longValue;
        } catch (NumberFormatException e) {
          // Not a Long, try UUID
          try {
            UUID uuidValue = UUID.fromString(s);
            yield (ID) uuidValue;
          } catch (IllegalArgumentException ex) {
            // Not a UUID, return as String
            yield (ID) s;
          }
        }
      }
      default -> id;
    };
  }
}
