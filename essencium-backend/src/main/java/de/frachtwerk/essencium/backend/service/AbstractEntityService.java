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

package de.frachtwerk.essencium.backend.service;

import de.frachtwerk.essencium.backend.model.AbstractBaseModel;
import de.frachtwerk.essencium.backend.model.AbstractBaseModel_;
import de.frachtwerk.essencium.backend.model.Identifiable;
import de.frachtwerk.essencium.backend.model.exception.InvalidInputException;
import de.frachtwerk.essencium.backend.model.exception.ResourceNotFoundException;
import de.frachtwerk.essencium.backend.model.exception.ResourceUpdateException;
import de.frachtwerk.essencium.backend.repository.BaseRepository;
import java.io.Serializable;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

/**
 * Default implementation of an abstract entity service providing basic CRUD functionality
 *
 * @param <OUT> The database entity type
 * @param <IN> The data transfer object passed for creation and update
 */
public abstract class AbstractEntityService<
        OUT extends AbstractBaseModel<ID>, ID extends Serializable, IN>
    extends AbstractCrudService<OUT, ID, IN> {

  // Type converters map for primitive types
  private static final Map<Class<?>, Function<String, ?>> PRIMITIVE_CONVERTERS =
      Map.ofEntries(
          Map.entry(int.class, Integer::parseInt),
          Map.entry(long.class, Long::parseLong),
          Map.entry(double.class, Double::parseDouble),
          Map.entry(float.class, Float::parseFloat),
          Map.entry(short.class, Short::parseShort),
          Map.entry(byte.class, Byte::parseByte),
          Map.entry(boolean.class, Boolean::parseBoolean),
          Map.entry(
              char.class,
              s -> {
                if (s.length() != 1) {
                  throw new InvalidInputException("String must be exactly one character");
                }
                return s.charAt(0);
              }));

  // Type converters map for reference types
  private static final Map<Class<?>, Function<String, ?>> TYPE_CONVERTERS =
      Map.ofEntries(
          // Locale and UUID
          Map.entry(Locale.class, Locale::forLanguageTag),
          Map.entry(UUID.class, UUID::fromString),
          // Date/Time types
          Map.entry(LocalDateTime.class, LocalDateTime::parse),
          Map.entry(LocalDate.class, LocalDate::parse),
          Map.entry(LocalTime.class, LocalTime::parse),
          Map.entry(Instant.class, Instant::parse),
          Map.entry(ZonedDateTime.class, ZonedDateTime::parse),
          Map.entry(OffsetDateTime.class, OffsetDateTime::parse),
          // Number wrapper types
          Map.entry(Integer.class, Integer::parseInt),
          Map.entry(Long.class, Long::parseLong),
          Map.entry(Double.class, Double::parseDouble),
          Map.entry(Float.class, Float::parseFloat),
          Map.entry(Short.class, Short::parseShort),
          Map.entry(Byte.class, Byte::parseByte),
          Map.entry(BigDecimal.class, BigDecimal::new),
          Map.entry(BigInteger.class, BigInteger::new),
          // Boolean
          Map.entry(Boolean.class, Boolean::parseBoolean),
          // Character
          Map.entry(
              Character.class,
              s -> {
                if (s.length() != 1) {
                  throw new InvalidInputException("String must be exactly one character");
                }
                return s.charAt(0);
              }),
          // URL/URI
          Map.entry(
              java.net.URL.class,
              s -> {
                try {
                  return URI.create(s).toURL();
                } catch (Exception e) {
                  throw new InvalidInputException("Invalid URL: " + s, e);
                }
              }),
          Map.entry(URI.class, URI::create));

  protected static final Set<String> PATCH_PROTECTED_FIELDS =
      Set.of(
          Identifiable.ID_FIELD,
          AbstractBaseModel_.CREATED_BY,
          AbstractBaseModel_.CREATED_AT,
          AbstractBaseModel_.UPDATED_AT,
          AbstractBaseModel_.UPDATED_BY);

  protected AbstractEntityService(final BaseRepository<OUT, ID> repository) {
    super(repository);
  }

  public AbstractEntityService<OUT, ID, IN> testAccess(Specification<OUT> spec) {
    if (existsFiltered(spec)) {
      return this;
    } else {
      throw new ResourceNotFoundException();
    }
  }

  @Override
  protected Specification<OUT> specificationPreProcessing(Specification<OUT> spec) {
    return spec;
  }

  @Override
  protected List<OUT> getAllPostProcessing(List<OUT> allEntities) {
    return allEntities.stream().map(this::postProcessing).toList();
  }

  @Override
  protected Pageable getAllPreProcessing(final Pageable pageable) {
    return pageable;
  }

  @Override
  protected Page<OUT> getAllPostProcessing(final Page<OUT> page) {
    return page.map(this::postProcessing);
  }

  @Override
  protected ID getByIdPreProcessing(final ID id) {
    return id;
  }

  @Override
  protected OUT getByIdPostProcessing(final OUT entity) {
    return postProcessing(entity);
  }

  @Override
  protected <E extends IN> OUT createPreProcessing(final E dto) {
    return convertDtoToEntity(dto, Optional.empty());
  }

  @Override
  protected OUT createPostProcessing(final OUT saved) {
    return postProcessing(saved);
  }

  @Override
  protected <E extends IN> OUT updatePreProcessing(final ID id, final E dto) {
    Optional<OUT> currentEntityOpt = repository.findById(id);
    if (currentEntityOpt.isEmpty()) {
      throw new ResourceNotFoundException("Entity to update is not persistent");
    }

    final OUT entityToUpdate = convertDtoToEntity(dto, currentEntityOpt);
    if (!Objects.equals(entityToUpdate.getId(), id)) {
      throw new ResourceUpdateException("ID needs to match entity ID");
    }

    entityToUpdate.setCreatedBy(currentEntityOpt.get().getCreatedBy());
    entityToUpdate.setCreatedAt(currentEntityOpt.get().getCreatedAt());
    return entityToUpdate;
  }

  @Override
  protected OUT updatePostProcessing(final OUT saved) {
    return postProcessing(saved);
  }

  @Override
  protected OUT patchPreProcessing(final ID id, final Map<String, @Nullable Object> fieldUpdates) {
    OUT out = repository.findById(id).orElseThrow(ResourceNotFoundException::new);
    final var toUpdate = (OUT) out.clone();

    final var sanitized = new HashMap<>(fieldUpdates);
    sanitized.keySet().removeAll(getPatchProtectedFieldNames());

    sanitized.forEach((key, value) -> updateField(toUpdate, key, value));
    return toUpdate;
  }

  /**
   * Names of fields that must never be overwritten via PATCH, e.g. because they are managed
   * automatically (audit fields) or identify the entity. Subclasses can extend this set to protect
   * additional fields.
   *
   * @return the unmodifiable set of field names to strip from patch requests before applying them
   * @apiNote The returned set is unmodifiable, so it must not be mutated in place. Subclasses
   *     should either build a static union of {@link #PATCH_PROTECTED_FIELDS} and their own names,
   *     or return {@code new HashSet<>(super.getPatchProtectedFieldNames())} extended by their own
   *     entries.
   */
  protected Set<String> getPatchProtectedFieldNames() {
    return PATCH_PROTECTED_FIELDS;
  }

  @Override
  protected OUT patchPostProcessing(final OUT saved) {
    return postProcessing(saved);
  }

  @Override
  protected void deletePreProcessing(final ID id) {
    if (!repository.existsById(id)) {
      throw new ResourceNotFoundException();
    }
  }

  @Override
  protected void deletePostProcessing(ID id) {}

  protected OUT postProcessing(OUT entity) {
    return entity;
  }

  protected abstract <E extends IN> OUT convertDtoToEntity(
      final E dto, Optional<OUT> currentEntityOpt);

  protected void updateField(
      final OUT toUpdate, final String fieldName, @Nullable final Object fieldValue) {
    try {
      final Field fieldToUpdate = getField(toUpdate, fieldName);
      fieldToUpdate.setAccessible(true);
      Object valueToSet = convertFieldValue(fieldToUpdate.getType(), fieldValue);
      fieldToUpdate.set(toUpdate, valueToSet);
    } catch (NoSuchFieldException e) {
      throw new ResourceUpdateException(
          String.format("Field %s does not exist on this entity!", fieldName), e);
    } catch (IllegalAccessException e) {
      throw new ResourceUpdateException(
          String.format("Field %s can not be updated!", fieldName), e);
    }
  }

  /**
   * Converts the field value from the patch request to the target field type.
   *
   * @param targetType the target field type
   * @param value the value from the patch request
   * @return the converted value
   * @throws ResourceUpdateException if the conversion fails
   */
  @Nullable
  protected Object convertFieldValue(final Class<?> targetType, @Nullable final Object value) {
    if (value == null) {
      return null;
    }

    // If the value is already of the target type, no conversion needed
    if (targetType.isInstance(value)) {
      return value;
    }

    // If the value is not a string, we can't convert it automatically
    if (!(value instanceof String stringValue)) {
      return value;
    }

    try {
      // Handle primitive types
      Function<String, ?> primitiveConverter = PRIMITIVE_CONVERTERS.get(targetType);
      if (primitiveConverter != null) {
        return primitiveConverter.apply(stringValue);
      }

      // Handle enum types
      if (targetType.isEnum()) {
        return Enum.valueOf(targetType.asSubclass(Enum.class), stringValue);
      }

      // Handle reference types using the converter map
      Function<String, ?> converter = TYPE_CONVERTERS.get(targetType);
      if (converter != null) {
        return converter.apply(stringValue);
      }

      // If no conversion matches, return the original value
      return value;

    } catch (Exception e) {
      throw new ResourceUpdateException(
          String.format(
              "Failed to convert value '%s' to type %s", stringValue, targetType.getSimpleName()),
          e);
    }
  }

  private Field getField(final Object obj, String fieldName) throws NoSuchFieldException {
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
}
