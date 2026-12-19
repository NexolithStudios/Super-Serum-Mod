package com.superhero.superserummod.datagen;

import com.superhero.superserummod.SuperSerumMod;
import com.superhero.superserummod.item.SerumItem;
import com.superhero.superserummod.power.Power;
import com.superhero.superserummod.recipe.CentrifugingRecipe;
import com.superhero.superserummod.recipe.CrystallizingRecipe;
import com.superhero.superserummod.recipe.MixingRecipe;
import com.superhero.superserummod.recipe.PressingRecipe;
import com.superhero.superserummod.registry.ModBlocks;
import com.superhero.superserummod.registry.ModFluids;
import com.superhero.superserummod.registry.ModItems;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

public class ModRecipeProvider extends RecipeProvider {
  public ModRecipeProvider(
    PackOutput output,
    CompletableFuture<HolderLookup.Provider> registries
  ) {
    super(output, registries);
  }

  @Override
  protected void buildRecipes(RecipeOutput output) {
    // cook(output, ModItems.RAW_SUPERIUM, ModItems.SUPERIUM_INGOT);
    // cook(output, ModBlocks.SUPERIUM_ORE, ModItems.SUPERIUM_INGOT);
    // cook(output, ModBlocks.DEEPSLATE_SUPERIUM_ORE, ModItems.SUPERIUM_INGOT);

    // ---- components ----
    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.IRON_GEAR)
      .pattern(" I ")
      .pattern("INI")
      .pattern(" I ")
      .define('I', Items.IRON_INGOT)
      .define('N', Items.IRON_NUGGET)
      .unlockedBy(getHasName(Items.IRON_INGOT), has(Items.IRON_INGOT))
      .save(output);

    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.COPPER_COIL)
      .pattern(" C ")
      .pattern("CSC")
      .pattern(" C ")
      .define('C', Items.COPPER_INGOT)
      .define('S', Items.STICK)
      .unlockedBy(getHasName(Items.COPPER_INGOT), has(Items.COPPER_INGOT))
      .save(output);

    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.HEATING_ELEMENT)
      .pattern(" B ")
      .pattern("CRC")
      .pattern(" B ")
      .define('B', Items.BLAZE_POWDER)
      .define('C', ModItems.COPPER_COIL)
      .define('R', Items.REDSTONE)
      .unlockedBy(getHasName(ModItems.COPPER_COIL), has(ModItems.COPPER_COIL))
      .save(output);

    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.PRESSURE_PISTON)
      .pattern(" I ")
      .pattern("IPI")
      .pattern(" B ")
      .define('I', Items.IRON_INGOT)
      .define('P', Items.PISTON)
      .define('B', Items.BUCKET)
      .unlockedBy(getHasName(Items.PISTON), has(Items.PISTON))
      .save(output);

    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.MACHINE_CASING)
      .pattern("IGI")
      .pattern("IRI")
      .pattern("IGI")
      .define('I', Items.IRON_INGOT)
      .define('G', ModItems.IRON_GEAR)
      .define('R', Items.REDSTONE)
      .unlockedBy(getHasName(ModItems.IRON_GEAR), has(ModItems.IRON_GEAR))
      .save(output);

    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.SUPERIUM_CIRCUIT)
      .pattern("RGR")
      .pattern("CSC")
      .pattern("RGR")
      .define('R', Items.REDSTONE)
      .define('G', Items.GOLD_INGOT)
      .define('C', ModItems.COPPER_COIL)
      .define('S', ModItems.REFINED_SUPERIUM)
      .unlockedBy(
        getHasName(ModItems.REFINED_SUPERIUM),
        has(ModItems.REFINED_SUPERIUM)
      )
      .save(output);

    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.GLASS_VIAL, 3)
      .pattern("P P")
      .pattern(" P ")
      .define('P', Items.GLASS_PANE)
      .unlockedBy(getHasName(Items.GLASS_PANE), has(Items.GLASS_PANE))
      .save(output);

    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.INJECTOR)
      .pattern("  N")
      .pattern(" V ")
      .pattern("I  ")
      .define('N', Items.IRON_NUGGET)
      .define('V', ModItems.GLASS_VIAL)
      .define('I', Items.IRON_INGOT)
      .unlockedBy(getHasName(ModItems.GLASS_VIAL), has(ModItems.GLASS_VIAL))
      .save(output);

    // ---- items ----
    ShapelessRecipeBuilder.shapeless(
      RecipeCategory.MISC,
      ModItems.SUPERIUM_CODEX
    )
      .requires(Items.BOOK)
      .requires(ModItems.SUPERIUM_POWDER)
      .unlockedBy(
        getHasName(ModItems.SUPERIUM_POWDER),
        has(ModItems.SUPERIUM_POWDER)
      )
      .save(output);

    ShapelessRecipeBuilder.shapeless(
      RecipeCategory.MISC,
      ModItems.SUPERIUM_CATALYST,
      2
    )
      .requires(Items.AMETHYST_SHARD)
      .requires(Items.REDSTONE, 2)
      .requires(Items.GLOWSTONE_DUST)
      .unlockedBy(
        getHasName(ModItems.SUPERIUM_POWDER),
        has(ModItems.SUPERIUM_POWDER)
      )
      .save(output);

    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.SWARM_CATALYST)
      .pattern("ETE")
      .pattern("ENE")
      .pattern("ETE")
      .define('E', Items.ECHO_SHARD)
      .define('T', Items.TOTEM_OF_UNDYING)
      .define('N', Items.NETHER_STAR)
      .unlockedBy(getHasName(Items.NETHER_STAR), has(Items.NETHER_STAR))
      .save(output);

    // ---- machinery ----
    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModBlocks.HYDRAULIC_PRESS)
      .pattern(" P ")
      .pattern("GCG")
      .pattern("SFS")
      .define('P', ModItems.PRESSURE_PISTON)
      .define('G', ModItems.IRON_GEAR)
      .define('C', ModItems.MACHINE_CASING)
      .define('S', Items.SMOOTH_STONE)
      .define('F', Items.FURNACE)
      .unlockedBy(
        getHasName(ModItems.MACHINE_CASING),
        has(ModItems.MACHINE_CASING)
      )
      .save(output);

    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModBlocks.MIXER)
      .pattern("GKG")
      .pattern("OCO")
      .pattern("SHS")
      .define('G', ModItems.IRON_GEAR)
      .define('K', Items.CAULDRON)
      .define('O', ModItems.COPPER_COIL)
      .define('C', ModItems.MACHINE_CASING)
      .define('S', Items.SMOOTH_STONE)
      .define('H', ModItems.HEATING_ELEMENT)
      .unlockedBy(
        getHasName(ModItems.MACHINE_CASING),
        has(ModItems.MACHINE_CASING)
      )
      .save(output);

    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModBlocks.CRYSTALLIZER)
      .pattern("GAG")
      .pattern("OCO")
      .pattern("SHS")
      .define('G', Items.GLASS)
      .define('A', Items.AMETHYST_BLOCK)
      .define('O', ModItems.COPPER_COIL)
      .define('C', ModItems.MACHINE_CASING)
      .define('S', Items.SMOOTH_STONE)
      .define('H', ModItems.HEATING_ELEMENT)
      .unlockedBy(
        getHasName(ModItems.MACHINE_CASING),
        has(ModItems.MACHINE_CASING)
      )
      .save(output);

    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModBlocks.CENTRIFUGE)
      .pattern(" S ")
      .pattern("OCO")
      .pattern("GFG")
      .define('S', ModItems.SUPERIUM_CIRCUIT)
      .define('O', ModItems.COPPER_COIL)
      .define('C', ModItems.MACHINE_CASING)
      .define('G', ModItems.IRON_GEAR)
      .define('F', Items.FURNACE)
      .unlockedBy(
        getHasName(ModItems.SUPERIUM_CIRCUIT),
        has(ModItems.SUPERIUM_CIRCUIT)
      )
      .save(output);

    centrifuging(
      output,
      "flight",
      Items.PHANTOM_MEMBRANE,
      SerumItem.create(Power.FLIGHT),
      0.1f
    );
    centrifuging(
      output,
      "super_speed",
      Items.SUGAR,
      SerumItem.create(Power.SUPER_SPEED),
      0.1f
    );
    centrifuging(
      output,
      "super_strength",
      Items.BLAZE_POWDER,
      SerumItem.create(Power.SUPER_STRENGTH),
      0.1f
    );
    centrifuging(
      output,
      "super_jump",
      Items.RABBIT_FOOT,
      SerumItem.create(Power.SUPER_JUMP),
      0.1f
    );
    centrifuging(
      output,
      "laser_eyes",
      Items.ENDER_EYE,
      SerumItem.create(Power.LASER_EYES),
      0.1f
    );
    centrifuging(
      output,
      "swarm",
      ModItems.SWARM_CATALYST.get(),
      SerumItem.create(Power.SWARM),
      0.25f
    );
    centrifuging(
      output,
      "neutralizer",
      Items.MILK_BUCKET,
      new ItemStack(ModItems.NEUTRALIZER_SERUM.get()),
      0f
    );

    output.accept(
      ResourceLocation.fromNamespaceAndPath(
        SuperSerumMod.MODID,
        "pressing/superium_powder"
      ),
      new PressingRecipe(
        Ingredient.of(ModItems.RAW_SUPERIUM),
        new ItemStack(ModItems.SUPERIUM_POWDER.get(), 2),
        200
      ),
      null
    );

    output.accept(
      ResourceLocation.fromNamespaceAndPath(
        SuperSerumMod.MODID,
        "mixing/superium_solution"
      ),
      new MixingRecipe(
        List.of(
          SizedIngredient.of(ModItems.SUPERIUM_POWDER.get(), 2),
          SizedIngredient.of(ModItems.SUPERIUM_CATALYST.get(), 1)
        ),
        SizedFluidIngredient.of(Fluids.WATER, 250),
        new FluidStack(ModFluids.SUPERIUM_SOLUTION.get(), 250),
        200
      ),
      null
    );

    output.accept(
      ResourceLocation.fromNamespaceAndPath(
        SuperSerumMod.MODID,
        "crystallizing/refined_superium"
      ),
      new CrystallizingRecipe(
        SizedFluidIngredient.of(ModFluids.SUPERIUM_SOLUTION.get(), 250),
        new ItemStack(ModItems.REFINED_SUPERIUM.get()),
        200
      ),
      null
    );
  }

  private static void centrifuging(
    RecipeOutput output,
    String name,
    ItemLike modifier,
    ItemStack result,
    float botchChance
  ) {
    output.accept(
      ResourceLocation.fromNamespaceAndPath(
        SuperSerumMod.MODID,
        "centrifuging/" + name
      ),
      new CentrifugingRecipe(
        Ingredient.of(ModItems.REFINED_SUPERIUM),
        Ingredient.of(ModItems.GLASS_VIAL),
        Ingredient.of(modifier),
        result,
        botchChance,
        300
      ),
      null
    );
  }

  /**
   * @deprecated This method is currently unused but may be reintroduced
   *             for future recipe generation.
   */
  @Deprecated(since = "0.0.1", forRemoval = false)
  @SuppressWarnings("unused")
  private static void cook(
    RecipeOutput output,
    ItemLike input,
    ItemLike result
  ) {
    String name =
      SuperSerumMod.MODID +
      ":" +
      getItemName(result) +
      "_from_" +
      getItemName(input);

    SimpleCookingRecipeBuilder.smelting(
      Ingredient.of(input),
      RecipeCategory.MISC,
      result,
      1.0f,
      200
    )
      .unlockedBy(getHasName(input), has(input))
      .save(output, name + "_smelting");

    SimpleCookingRecipeBuilder.blasting(
      Ingredient.of(input),
      RecipeCategory.MISC,
      result,
      1.0f,
      100
    )
      .unlockedBy(getHasName(input), has(input))
      .save(output, name + "_blasting");
  }
}
