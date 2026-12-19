package com.superhero.superserummod.client.portal;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.superhero.superserummod.SuperSerumMod;
import java.io.IOException;
import java.io.UncheckedIOException;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

/** The "window" surface of a linked portal: shows the portal view framebuffer in screen space */
public final class PortalRenderTypes {
  private static ShaderInstance viewShader;

  public static final RenderType VIEW = RenderType.create(
    "superserummod_portal_view",
    DefaultVertexFormat.POSITION,
    VertexFormat.Mode.TRIANGLES,
    1536,
    false,
    false,
    RenderType.CompositeState.builder()
      .setShaderState(new RenderStateShard.ShaderStateShard(() -> viewShader))
      .setTextureState(
        new RenderStateShard.EmptyTextureStateShard(
          () -> RenderSystem.setShaderTexture(0, PortalView.textureId()),
          () -> {}
        )
      )
      .createCompositeState(false)
  );

  private PortalRenderTypes() {}

  /** Mod bus */
  public static void registerShaders(RegisterShadersEvent event) {
    try {
      event.registerShader(
        new ShaderInstance(
          event.getResourceProvider(),
          ResourceLocation.fromNamespaceAndPath(
            SuperSerumMod.MODID,
            "portal_view"
          ),
          DefaultVertexFormat.POSITION
        ),
        shader -> viewShader = shader
      );
    } catch (IOException e) {
      throw new UncheckedIOException("Couldn't load the portal view shader", e);
    }
  }
}
