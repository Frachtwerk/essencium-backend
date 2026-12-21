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

package de.frachtwerk.essencium.backend.controller.access;

import de.frachtwerk.essencium.backend.model.dto.EssenciumUserDetails;
import de.frachtwerk.essencium.backend.model.exception.InvalidInputException;
import java.io.Serializable;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.AllArgsConstructor;
import net.kaczmarzyk.spring.data.jpa.web.Utils.Resolvers;
import net.kaczmarzyk.spring.data.jpa.web.WebRequestProcessingContext;
import net.kaczmarzyk.spring.data.jpa.web.annotation.Join;
import net.kaczmarzyk.spring.data.jpa.web.annotation.MissingPathVarPolicy;
import net.kaczmarzyk.spring.data.jpa.web.annotation.OnTypeMismatch;
import net.kaczmarzyk.spring.data.jpa.web.annotation.Spec;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.EmbeddedValueResolver;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.expression.ParseException;

@AllArgsConstructor
public class SimpleSpecFactory<AUTHUSER extends EssenciumUserDetails<ID>, ID extends Serializable> {
  private final Resolvers resolvers;
  private final List<Specification<Object>> specs;
  private final WebRequestProcessingContext context;
  private final AUTHUSER AUTHUSER;
  private final EmbeddedValueResolver embeddedValueResolver;

  public Spec getSimpleAccessSpec(final OwnershipSpec ownershipSpec)
      throws NoSuchFieldException, IllegalAccessException {
    addJoins(ownershipSpec.joins());

    @Nullable String value =
        getValue(
            ownershipSpec.constVal(),
            ownershipSpec.userAttribute(),
            AUTHUSER,
            ownershipSpec.valueInSpEL());
    return createSpecAnnotation(ownershipSpec.spec(), value, ownershipSpec.path());
  }

  private void addJoins(final Join[] joins) {
    Stream.of(joins)
        .map(j -> resolvers.resolve(j, context))
        .flatMap(Optional::stream)
        .forEach(specs::add);
  }

  private @Nullable String getValue(
      final String[] constVal, final String userAttribute, AUTHUSER AUTHUSER, boolean valueInSpEL)
      throws NoSuchFieldException, IllegalAccessException {
    if (constVal.length == 0) {
      // get specified user attribute
      final Field field = getField(AUTHUSER, userAttribute);
      field.setAccessible(true);
      return field.get(AUTHUSER).toString();
    } else if (valueInSpEL) {
      return evaluateRawSpELValue(constVal[0]);
    } else {
      return constVal[0];
    }
  }

  private @Nullable String evaluateRawSpELValue(String rawSpELValue) {
    try {
      return embeddedValueResolver.resolveStringValue(rawSpELValue);
    } catch (BeansException | ParseException e) {
      throw new InvalidInputException("Invalid SpEL expression: '" + rawSpELValue + "'");
    }
  }

  private static Field getField(final Object obj, String fieldName) throws NoSuchFieldException {
    // Mapping von "username" auf "email"
    if ("email".equals(fieldName)) {
      fieldName = "username";
    }
    Class<?> cls = obj.getClass();
    while (cls != null) {
      try {
        return cls.getDeclaredField(fieldName);
      } catch (NoSuchFieldException e) {
        cls = cls.getSuperclass();
      }
    }
    throw new NoSuchFieldException(fieldName);
  }

  @SuppressWarnings("rawtypes")
  private static Spec createSpecAnnotation(
      final Class<? extends Specification> spec, @Nullable String value, String path) {
    return new Spec() {
      @Override
      public Class<? extends Annotation> annotationType() {
        return Spec.class;
      }

      @Override
      public String[] params() {
        return new String[] {};
      }

      @Override
      public char paramSeparator() {
        return 0;
      }

      @Override
      public String[] pathVars() {
        return new String[] {};
      }

      @Override
      public String[] headers() {
        return new String[] {};
      }

      @Override
      public String[] jsonPaths() {
        return new String[] {};
      }

      @Override
      public String[] config() {
        return new String[] {};
      }

      @Override
      @SuppressWarnings("NullAway") // a SpEL expression may evaluate to null
      public String[] constVal() {
        return new String[] {value};
      }

      @Override
      public String[] defaultVal() {
        return new String[] {};
      }

      @Override
      public boolean valueInSpEL() {
        return false;
      }

      @Override
      public boolean paramsInSpEL() {
        return false;
      }

      @Override
      public OnTypeMismatch onTypeMismatch() {
        return OnTypeMismatch.EMPTY_RESULT;
      }

      @Override
      public String path() {
        return path;
      }

      @Override
      public MissingPathVarPolicy missingPathVarPolicy() {
        return MissingPathVarPolicy.EXCEPTION;
      }

      @Override
      public Class<? extends Specification> spec() {
        return spec;
      }

      @Override
      public String description() {
        return "";
      }
    };
  }
}
