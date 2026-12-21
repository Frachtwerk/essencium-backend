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
import de.frachtwerk.essencium.backend.model.representation.assembler.AbstractRepresentationAssembler;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.lang.Contract;

public interface AssemblingService<M extends AbstractBaseModel, OUT> {

  AbstractRepresentationAssembler<M, OUT> getAssembler();

  default OUT toOutput(M entity) {
    return getAssembler().toModel(entity);
  }

  @Contract("!null -> !null")
  default @Nullable Page<OUT> toOutput(@Nullable Page<M> page) {
    if (page == null) {
      return null;
    }
    return page.map(this::toOutput);
  }
}
