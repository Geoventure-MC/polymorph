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

import com.illusivesoulworks.polymorph.platform.Services;
import java.util.Arrays;
import java.util.List;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;

public class CraftingRecipeWrapper extends RecipeWrapper {

  private final boolean shaped;

  public CraftingRecipeWrapper(RecipeHolder<?> recipe) {
    super(recipe);
    this.shaped = Services.PLATFORM.isShaped(recipe.value());
  }

  public boolean isShaped() {
    return this.shaped;
  }

  @Override
  public boolean conflicts(RecipeWrapper pOther) {
    CraftingRecipeWrapper other = (CraftingRecipeWrapper) pOther;

    if (this.shaped && other.isShaped()) {
      return Services.PLATFORM.isSameShape(this.getRecipe(), other.getRecipe()) &&
          (super.conflicts(other) || this.conflictsMirrored(other));
    }
    // At least one of them has no shape: the order of the ingredients does not matter
    List<IngredientWrapper> mine =
        this.getIngredients().stream().filter(ingredient -> !ingredient.isEmpty()).toList();
    List<IngredientWrapper> theirs =
        other.getIngredients().stream().filter(ingredient -> !ingredient.isEmpty()).toList();

    if (mine.isEmpty() || mine.size() != theirs.size()) {
      return false;
    }
    int[] taken = new int[theirs.size()];
    Arrays.fill(taken, -1);

    for (int i = 0; i < mine.size(); i++) {

      if (!assign(i, mine, theirs, taken, new boolean[theirs.size()])) {
        return false;
      }
    }
    return true;
  }

  private boolean conflictsMirrored(CraftingRecipeWrapper other) {
    int width = ((ShapedRecipe) this.getRecipe()).getWidth();

    for (int i = 0; i < this.getIngredients().size(); i++) {
      int mirrored = i - i % width + (width - 1 - i % width);

      if (!this.getIngredients().get(i).matches(other.getIngredients().get(mirrored))) {
        return false;
      }
    }
    return true;
  }

  private static boolean assign(int index, List<IngredientWrapper> mine,
                                List<IngredientWrapper> theirs, int[] taken, boolean[] seen) {

    for (int j = 0; j < theirs.size(); j++) {

      if (!seen[j] && mine.get(index).matches(theirs.get(j))) {
        seen[j] = true;

        if (taken[j] < 0 || assign(taken[j], mine, theirs, taken, seen)) {
          taken[j] = index;
          return true;
        }
      }
    }
    return false;
  }
}
