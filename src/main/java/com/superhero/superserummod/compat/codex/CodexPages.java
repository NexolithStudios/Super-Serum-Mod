package com.superhero.superserummod.compat.codex;

import com.klikli_dev.modonomicon.data.BookPageJsonLoader;
import com.klikli_dev.modonomicon.data.LoaderRegistry;
import com.superhero.superserummod.SuperSerumMod;
import com.superhero.superserummod.registry.ModRecipes;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;

/** Our custom codex page types */
public final class CodexPages {
  public static final ResourceLocation PRESSING = id("pressing_recipe");
  public static final ResourceLocation MIXING = id("mixing_recipe");
  public static final ResourceLocation CRYSTALLIZING = id(
    "crystallizing_recipe"
  );
  public static final ResourceLocation CENTRIFUGING = id("centrifuging_recipe");

  private CodexPages() {}

  public static void registerLoaders() {
    loader(PRESSING, () -> ModRecipes.PRESSING_TYPE.get());
    loader(MIXING, () -> ModRecipes.MIXING_TYPE.get());
    loader(CRYSTALLIZING, () -> ModRecipes.CRYSTALLIZING_TYPE.get());
    loader(CENTRIFUGING, () -> ModRecipes.CENTRIFUGING_TYPE.get());
  }

  private static void loader(
    ResourceLocation pageType,
    Supplier<RecipeType<? extends Recipe<?>>> recipeType
  ) {
    LoaderRegistry.registerPageLoader(
      pageType,
      (BookPageJsonLoader<MachineRecipePage>) (entryId, json, provider) ->
        MachineRecipePage.fromJson(
          pageType,
          recipeType.get(),
          entryId,
          json,
          provider
        ),
      buffer ->
        MachineRecipePage.fromNetwork(pageType, recipeType.get(), buffer)
    );
  }

  private static ResourceLocation id(String path) {
    return ResourceLocation.fromNamespaceAndPath(SuperSerumMod.MODID, path);
  }
}
