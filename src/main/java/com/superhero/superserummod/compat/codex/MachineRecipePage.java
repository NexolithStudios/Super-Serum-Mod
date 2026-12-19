package com.superhero.superserummod.compat.codex;

import com.google.gson.JsonObject;
import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.book.conditions.BookNoneCondition;
import com.klikli_dev.modonomicon.book.page.BookRecipePage;
import com.superhero.superserummod.recipe.MixingRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/** A codex page showing one or two of our machine recipes (any of the four machines) */
public class MachineRecipePage extends BookRecipePage<Recipe<?>> {
  private final ResourceLocation pageType;

  public MachineRecipePage(
    ResourceLocation pageType,
    RecipeType<? extends Recipe<?>> recipeType,
    BookTextHolder title1,
    ResourceLocation recipeId1,
    BookTextHolder title2,
    ResourceLocation recipeId2,
    BookTextHolder text,
    String anchor,
    BookCondition condition
  ) {
    super(
      recipeType,
      title1,
      recipeId1,
      title2,
      recipeId2,
      text,
      anchor,
      condition
    );
    this.pageType = pageType;
  }

  public static MachineRecipePage fromJson(
    ResourceLocation pageType,
    RecipeType<? extends Recipe<?>> recipeType,
    ResourceLocation entryId,
    JsonObject json,
    HolderLookup.Provider provider
  ) {
    var common = BookRecipePage.commonFromJson(json, provider);
    var anchor = GsonHelper.getAsString(json, "anchor", "");
    var condition = json.has("condition")
      ? BookCondition.fromJson(
          entryId,
          json.getAsJsonObject("condition"),
          provider
        )
      : new BookNoneCondition();
    return new MachineRecipePage(
      pageType,
      recipeType,
      common.title1(),
      common.recipeId1(),
      common.title2(),
      common.recipeId2(),
      common.text(),
      anchor,
      condition
    );
  }

  public static MachineRecipePage fromNetwork(
    ResourceLocation pageType,
    RecipeType<? extends Recipe<?>> recipeType,
    RegistryFriendlyByteBuf buffer
  ) {
    var common = BookRecipePage.commonFromNetwork(buffer);
    var anchor = buffer.readUtf();
    var condition = BookCondition.fromNetwork(buffer);
    return new MachineRecipePage(
      pageType,
      recipeType,
      common.title1(),
      common.recipeId1(),
      common.title2(),
      common.recipeId2(),
      common.text(),
      anchor,
      condition
    );
  }

  @Override
  protected ItemStack getRecipeOutput(
    Level level,
    RecipeHolder<Recipe<?>> recipe
  ) {
    if (recipe == null) {
      return ItemStack.EMPTY;
    }
    if (recipe.value() instanceof MixingRecipe mixing) {
      return new ItemStack(mixing.result().getFluid().getBucket()); // fluid result: show its bucket
    }
    return recipe.value().getResultItem(level.registryAccess());
  }

  @Override
  public ResourceLocation getType() {
    return pageType;
  }
}
