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

package com.illusivesoulworks.polymorph.common.util;

import com.illusivesoulworks.polymorph.api.common.base.IRecipeContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * Recipes only exist on the server since 1.21.2, clients only receive the outputs to choose from.
 */
public class ServerRecipes {

  public static RecipeManager getManager(Level level) {
    MinecraftServer server = level == null || level.isClientSide() ? null : level.getServer();
    return server == null ? null : server.getRecipeManager();
  }

  public static Optional<RecipeHolder<?>> byId(Level level, Identifier id) {
    RecipeManager manager = getManager(level);
    return manager == null || id == null ? Optional.empty()
        : manager.byKey(ResourceKey.create(Registries.RECIPE, id));
  }

  /**
   * All matching recipes, the first one being the one that the game picks without Polymorph. Some
   * servers (Paper and its forks) pick the last match instead of the first one.
   */
  public static <I extends RecipeInput, T extends Recipe<I>> List<RecipeHolder<T>> getMatching(
      RecipeType<T> type, I input, Level level) {
    RecipeManager manager = getManager(level);

    if (manager == null) {
      return List.of();
    }
    List<RecipeHolder<T>> matching = new ArrayList<>(
        manager.recipeMap().getRecipesFor(type, input, level).toList());

    if (matching.size() > 1) {
      IRecipeContext context = (IRecipeContext) manager;
      Object previous = context.polymorph$getContext();
      context.polymorph$setContext(null);

      try {
        manager.getRecipeFor(type, input, level).ifPresent(vanilla -> {
          if (matching.remove(vanilla)) {
            matching.addFirst(vanilla);
          }
        });
      } finally {
        context.polymorph$setContext(previous);
      }
    }
    return matching;
  }
}
