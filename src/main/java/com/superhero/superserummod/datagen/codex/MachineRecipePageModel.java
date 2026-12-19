package com.superhero.superserummod.datagen.codex;

import com.klikli_dev.modonomicon.api.datagen.book.page.BookRecipePageModel;
import net.minecraft.resources.ResourceLocation;

public class MachineRecipePageModel
  extends BookRecipePageModel<MachineRecipePageModel>
{
  protected MachineRecipePageModel(ResourceLocation type) {
    super(type);
  }

  public static MachineRecipePageModel create(ResourceLocation type) {
    return new MachineRecipePageModel(type);
  }
}
