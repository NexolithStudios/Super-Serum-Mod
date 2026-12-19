package com.superhero.superserummod.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the portal view point the world renderer at its own framebuffer for one pass */
@Mixin(Minecraft.class)
public interface MinecraftAccessor {
  @Mutable
  @Accessor("mainRenderTarget")
  void superserummod$setMainRenderTarget(RenderTarget target);
}
