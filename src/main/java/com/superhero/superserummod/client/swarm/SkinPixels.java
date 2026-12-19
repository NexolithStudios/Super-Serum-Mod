package com.superhero.superserummod.client.swarm;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Cached ARGB pixels of skin textures (render thread only) */
final class SkinPixels {
  private static final Map<ResourceLocation, SkinPixels> CACHE =
    new HashMap<>();

  final int width;
  final int height;
  private final int[] argb;

  private SkinPixels(int width, int height, int[] argb) {
    this.width = width;
    this.height = height;
    this.argb = argb;
  }

  int at(int px, int py) {
    if (px < 0 || py < 0 || px >= width || py >= height) {
      return 0;
    }
    return argb[py * width + px];
  }

  static SkinPixels of(ResourceLocation skin) {
    SkinPixels cached = CACHE.get(skin);
    if (cached != null) {
      return cached;
    }
    AbstractTexture texture = Minecraft.getInstance()
      .getTextureManager()
      .getTexture(skin);
    RenderSystem.bindTexture(texture.getId());
    int width = GlStateManager._getTexLevelParameter(
      GL11.GL_TEXTURE_2D,
      0,
      GL11.GL_TEXTURE_WIDTH
    );
    int height = GlStateManager._getTexLevelParameter(
      GL11.GL_TEXTURE_2D,
      0,
      GL11.GL_TEXTURE_HEIGHT
    );
    if (width <= 0 || height <= 0) {
      return null;
    }
    int[] argb = new int[width * height];
    try (NativeImage image = new NativeImage(width, height, false)) {
      image.downloadTexture(0, false);
      for (int py = 0; py < height; py++) {
        for (int px = 0; px < width; px++) {
          int abgr = image.getPixelRGBA(px, py);
          argb[py * width + px] =
            (abgr & 0xFF00FF00) | ((abgr & 0xFF) << 16) | ((abgr >> 16) & 0xFF);
        }
      }
    }
    SkinPixels pixels = new SkinPixels(width, height, argb);
    CACHE.put(skin, pixels);
    return pixels;
  }

  static void clear() {
    CACHE.clear();
  }
}
