package com.superhero.superserummod.datagen.codex;

import com.klikli_dev.modonomicon.api.datagen.CategoryProviderBase;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.EntryProvider;
import com.klikli_dev.modonomicon.api.datagen.book.BookEntryModel;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookCraftingRecipePageModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookSpotlightPageModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookTextPageModel;
import com.mojang.datafixers.util.Pair;
import com.superhero.superserummod.SuperSerumMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;

public class CodexEntry extends EntryProvider {
  private final String id;
  private final String name;
  private final String description;
  private final ItemLike icon;
  private final List<Runnable> pages = new ArrayList<>();
  private BookEntryModel after;
  private int pageIndex;

  public CodexEntry(
    CategoryProviderBase parent,
    String id,
    String name,
    String description,
    ItemLike icon
  ) {
    super(parent);
    this.id = id;
    this.name = name;
    this.description = description;
    this.icon = icon;
  }

  /** Draws a line from prev and keeps this entry locked until prev is read. */
  public CodexEntry after(BookEntryModel prev) {
    this.after = prev;
    return this;
  }

  public CodexEntry text(String title, String text) {
    pages.add(() -> {
      page(nextPage(), () ->
        BookTextPageModel.create()
          .withTitle(context().pageTitle())
          .withText(context().pageText())
      );
      pageTitle(title);
      pageText(text);
    });
    return this;
  }

  public CodexEntry spotlight(ItemLike item, String text) {
    pages.add(() -> {
      page(nextPage(), () ->
        BookSpotlightPageModel.create()
          .withItem(item)
          .withText(context().pageText())
      );
      pageText(text);
    });
    return this;
  }

  /** One or two crafting grids on one page. Recipe ids without the namespace. */
  public CodexEntry crafting(String text, String recipe1, String recipe2) {
    pages.add(() -> {
      page(nextPage(), () -> {
        var model = BookCraftingRecipePageModel.create()
          .withRecipeId1(SuperSerumMod.MODID + ":" + recipe1)
          .withText(context().pageText());
        if (recipe2 != null) {
          model.withRecipeId2(SuperSerumMod.MODID + ":" + recipe2);
        }
        return model;
      });
      pageText(text);
    });
    return this;
  }

  public CodexEntry crafting(String text, String recipe) {
    return crafting(text, recipe, null);
  }

  /** One or two machine recipes, drawn the machine's way. Recipe ids without the namespace */
  public CodexEntry machine(
    ResourceLocation pageType,
    String text,
    String recipe1,
    String recipe2
  ) {
    pages.add(() -> {
      page(nextPage(), () -> {
        var model = MachineRecipePageModel.create(pageType)
          .withRecipeId1(SuperSerumMod.MODID + ":" + recipe1)
          .withText(context().pageText());
        if (recipe2 != null) {
          model.withRecipeId2(SuperSerumMod.MODID + ":" + recipe2);
        }
        return model;
      });
      pageText(text);
    });
    return this;
  }

  public CodexEntry machine(
    ResourceLocation pageType,
    String text,
    String recipe
  ) {
    return machine(pageType, text, recipe, null);
  }

  private String nextPage() {
    return "page" + pageIndex++;
  }

  @Override
  protected BookEntryModel additionalSetup(BookEntryModel entry) {
    return after != null ? entry.withParent(after) : entry;
  }

  @Override
  protected void generatePages() {
    pages.forEach(Runnable::run);
  }

  @Override
  protected String entryName() {
    return name;
  }

  @Override
  protected String entryDescription() {
    return description;
  }

  @Override
  protected Pair<Integer, Integer> entryBackground() {
    return EntryBackground.DEFAULT;
  }

  @Override
  protected BookIconModel entryIcon() {
    return BookIconModel.create(icon);
  }

  @Override
  protected String entryId() {
    return id;
  }
}
