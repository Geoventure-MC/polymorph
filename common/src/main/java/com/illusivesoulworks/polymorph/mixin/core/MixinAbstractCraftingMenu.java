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

package com.illusivesoulworks.polymorph.mixin.core;

import com.illusivesoulworks.polymorph.api.PolymorphApi;
import com.illusivesoulworks.polymorph.api.common.capability.IPlayerRecipeData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A recipe picked in the vanilla recipe book is the one that the player wants.
 */
@Mixin(AbstractCraftingMenu.class)
public abstract class MixinAbstractCraftingMenu {

  @Shadow
  @Final
  protected CraftingContainer craftSlots;

  @Shadow
  protected abstract Player owner();

  @Inject(at = @At("RETURN"), method = "handlePlacement")
  private void polymorph$selectPlacedRecipe(boolean useMaxItems, boolean allowDroppingItemsToClear,
                                            RecipeHolder<?> recipe, ServerLevel level,
                                            Inventory inventory,
                                            CallbackInfoReturnable<RecipeBookMenu.PostPlaceAction> cir) {
    IPlayerRecipeData data = PolymorphApi.getInstance().getPlayerRecipeData(this.owner());

    if (data != null && data.getRecipesList().stream()
        .anyMatch(pair -> pair.getResourceLocation().equals(recipe.id().identifier()))) {
      data.selectRecipe(recipe);
      ((AbstractCraftingMenu) (Object) this).slotsChanged(this.craftSlots);
    }
  }
}
