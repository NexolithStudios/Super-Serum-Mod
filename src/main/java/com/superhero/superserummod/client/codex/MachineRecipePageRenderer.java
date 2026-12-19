package com.superhero.superserummod.client.codex;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookRecipePageRenderer;
import com.klikli_dev.modonomicon.client.render.page.PageRendererRegistry;
import com.mojang.blaze3d.systems.RenderSystem;
import com.superhero.superserummod.compat.codex.CodexPages;
import com.superhero.superserummod.compat.codex.MachineRecipePage;
import com.superhero.superserummod.recipe.CentrifugingRecipe;
import com.superhero.superserummod.recipe.CrystallizingRecipe;
import com.superhero.superserummod.recipe.MixingRecipe;
import com.superhero.superserummod.recipe.PressingRecipe;
import com.superhero.superserummod.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

/** Draws a machine recipe: inputs in a row, then machine -> output */
public class MachineRecipePageRenderer
  extends BookRecipePageRenderer<Recipe<?>, MachineRecipePage>
{
  private static final int SLOT = 22;

  /** An input slot: an ingredient (with a count) or a fixed stack (a fluid's bucket) */
  private record Input(Ingredient ingredient, int count, ItemStack stack) {}

  public MachineRecipePageRenderer(MachineRecipePage page) {
    super(page);
  }

  /** Call from client setup (enqueueWork) */
  public static void register() {
    for (var type : List.of(
      CodexPages.PRESSING,
      CodexPages.MIXING,
      CodexPages.CRYSTALLIZING,
      CodexPages.CENTRIFUGING
    )) {
      PageRendererRegistry.registerPageRenderer(type, page ->
        new MachineRecipePageRenderer((MachineRecipePage) page)
      );
    }
  }

  @Override
  protected int getRecipeHeight() {
    return 64;
  }

  @Override
  protected void drawRecipe(
    GuiGraphics graphics,
    RecipeHolder<Recipe<?>> holder,
    int recipeX,
    int recipeY,
    int mouseX,
    int mouseY,
    boolean second
  ) {
    recipeY += 10;
    if (!second) {
      if (!page.getTitle1().isEmpty()) {
        renderTitle(
          graphics,
          page.getTitle1(),
          false,
          BookEntryScreen.PAGE_WIDTH / 2,
          0
        );
      }
    } else if (!page.getTitle2().isEmpty()) {
      renderTitle(
        graphics,
        page.getTitle2(),
        false,
        BookEntryScreen.PAGE_WIDTH / 2,
        recipeY - (page.getTitle2().getString().isEmpty() ? 10 : 0) - 10
      );
    }

    List<Input> inputs = new ArrayList<>();
    ItemStack machine;
    ItemStack output;
    String note = null;
    switch (holder.value()) {
      case PressingRecipe pressing -> {
        inputs.add(new Input(pressing.ingredient(), 1, null));
        machine = new ItemStack(ModItems.HYDRAULIC_PRESS.get());
        output = pressing.result();
      }
      case MixingRecipe mixing -> {
        mixing
          .ingredients()
          .forEach(sized ->
            inputs.add(new Input(sized.ingredient(), sized.count(), null))
          );
        inputs.add(new Input(null, 1, bucketOf(mixing.fluid())));
        machine = new ItemStack(ModItems.MIXER.get());
        output = bucketOf(mixing.result().getFluid());
      }
      case CrystallizingRecipe crystallizing -> {
        inputs.add(new Input(null, 1, bucketOf(crystallizing.fluid())));
        machine = new ItemStack(ModItems.CRYSTALLIZER.get());
        output = crystallizing.result();
      }
      case CentrifugingRecipe centrifuging -> {
        inputs.add(new Input(centrifuging.base(), 1, null));
        inputs.add(new Input(centrifuging.container(), 1, null));
        inputs.add(new Input(centrifuging.modifier(), 1, null));
        machine = new ItemStack(ModItems.CENTRIFUGE.get());
        output = centrifuging.result();
        if (centrifuging.botchChance() > 0) {
          note =
            Math.round(centrifuging.botchChance() * 100) + "% botch chance";
        }
      }
      default -> {
        return;
      }
    }

    RenderSystem.enableBlend();
    var texture = page.getBook().getCraftingTexture();

    // row 1: inputs, centred
    int x = recipeX + (98 - inputs.size() * SLOT) / 2;
    for (Input input : inputs) {
      graphics.blit(texture, x, recipeY, 84, 198, SLOT, SLOT, 128, 256);
      if (input.stack() != null) {
        parentScreen.renderItemStack(
          graphics,
          x + 3,
          recipeY + 3,
          mouseX,
          mouseY,
          input.stack()
        );
      } else if (input.count() > 1) {
        parentScreen.renderIngredient(
          graphics,
          x + 3,
          recipeY + 3,
          mouseX,
          mouseY,
          input.ingredient(),
          input.count()
        );
      } else {
        parentScreen.renderIngredient(
          graphics,
          x + 3,
          recipeY + 3,
          mouseX,
          mouseY,
          input.ingredient()
        );
      }
      x += SLOT;
    }

    // row 2: machine -> output
    int rowY = recipeY + 28;
    parentScreen.renderItemStack(
      graphics,
      recipeX + 22,
      rowY + 3,
      mouseX,
      mouseY,
      machine
    );
    graphics.blit(texture, recipeX + 44, rowY + 7, 71, 205, 9, 9, 128, 256);
    graphics.blit(texture, recipeX + 58, rowY, 84, 198, SLOT, SLOT, 128, 256);
    parentScreen.renderItemStack(
      graphics,
      recipeX + 61,
      rowY + 3,
      mouseX,
      mouseY,
      output
    );

    if (note != null) {
      var font = Minecraft.getInstance().font;
      graphics.drawString(
        font,
        note,
        recipeX + 49 - font.width(note) / 2,
        rowY + 25,
        0xFF8A2BA0,
        false
      );
    }
  }

  private static ItemStack bucketOf(SizedFluidIngredient fluid) {
    FluidStack[] fluids = fluid.getFluids();
    return fluids.length > 0 ? bucketOf(fluids[0].getFluid()) : ItemStack.EMPTY;
  }

  private static ItemStack bucketOf(Fluid fluid) {
    return new ItemStack(fluid.getBucket());
  }
}
