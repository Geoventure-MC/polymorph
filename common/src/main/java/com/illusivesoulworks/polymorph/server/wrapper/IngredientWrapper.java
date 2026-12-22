/*
 * Copyright (C) 2020-2022 Illusive Soulworks
 *
 * Polymorph is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * any later version.
 *
 * Polymorph is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with Polymorph.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.illusivesoulworks.polymorph.server.wrapper;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;

public class IngredientWrapper {

  private final Set<Item> items;

  public IngredientWrapper(Optional<Ingredient> ingredient) {
    this.items = ingredient.map(value -> value.items().map(Holder::value)
        .collect(Collectors.toUnmodifiableSet())).orElse(Set.of());
  }

  public boolean isEmpty() {
    return this.items.isEmpty();
  }

  public boolean matches(IngredientWrapper other) {

    if (other == null) {
      return false;
    } else if (this.isEmpty() || other.isEmpty()) {
      return this.isEmpty() && other.isEmpty();
    }
    boolean smaller = this.items.size() <= other.items.size();
    Set<Item> large = smaller ? other.items : this.items;

    for (Item item : smaller ? this.items : other.items) {

      if (large.contains(item)) {
        return true;
      }
    }
    return false;
  }
}
