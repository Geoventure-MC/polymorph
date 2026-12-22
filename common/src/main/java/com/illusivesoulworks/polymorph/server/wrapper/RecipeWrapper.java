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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SmithingRecipe;

public class RecipeWrapper {

  private final RecipeHolder<?> recipe;
  private final List<IngredientWrapper> ingredients;

  public RecipeWrapper(RecipeHolder<?> pRecipe) {
    this.recipe = pRecipe;
    this.ingredients = new ArrayList<>();

    for (Optional<Ingredient> ingredient : getIngredients(pRecipe.value())) {
      this.ingredients.add(new IngredientWrapper(ingredient));
    }
  }

  private static List<Optional<Ingredient>> getIngredients(Recipe<?> recipe) {

    if (recipe instanceof ShapedRecipe shaped) {
      return shaped.getIngredients();
    } else if (recipe instanceof SmithingRecipe smithing) {
      return List.of(smithing.templateIngredient(), Optional.of(smithing.baseIngredient()),
          smithing.additionIngredient());
    }
    return recipe.placementInfo().ingredients().stream().map(Optional::of).toList();
  }

  public Recipe<?> getRecipe() {
    return this.recipe.value();
  }

  public Identifier getId() {
    return this.recipe.id().identifier();
  }

  public List<IngredientWrapper> getIngredients() {
    return this.ingredients;
  }

  public boolean conflicts(RecipeWrapper pOther) {

    if (pOther == null) {
      return false;
    } else if (this.getId().equals(pOther.getId())) {
      return true;
    } else if (this.ingredients.isEmpty() ||
        this.ingredients.size() != pOther.getIngredients().size()) {
      return false;
    }

    for (int i = 0; i < this.ingredients.size(); i++) {

      if (!this.ingredients.get(i).matches(pOther.getIngredients().get(i))) {
        return false;
      }
    }
    return true;
  }
}
