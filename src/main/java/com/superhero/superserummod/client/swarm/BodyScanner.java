package com.superhero.superserummod.client.swarm;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

/** Captures a player's current pose as voxels, one per visible skin pixel */
public final class BodyScanner {
  private static final int MIN_ALPHA = 32;
  private static boolean scanning;

  private BodyScanner() {}

  /** True while we're drawing a player into the recorder (don't hide them then) */
  public static boolean isScanning() {
    return scanning;
  }

  static VoxelBody scan(AbstractClientPlayer player, float partialTick) {
    ResourceLocation skin = player.getSkin().texture();
    SkinPixels pixels = SkinPixels.of(skin);
    if (pixels == null) {
      return null;
    }
    List<RenderType> skinTypes = List.of(
      RenderType.entityTranslucent(skin),
      RenderType.entityCutoutNoCull(skin),
      RenderType.entityCutout(skin),
      RenderType.entitySolid(skin)
    );
    VoxelBody body = new VoxelBody();
    Recorder recorder = new Recorder(pixels, body, 36); // 6 boxes x 6 faces of the base skin
    MultiBufferSource source = type ->
      skinTypes.contains(type) ? recorder : Ignore.INSTANCE;

    EntityRenderer<? super AbstractClientPlayer> renderer =
      Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
    float yaw = Mth.lerp(partialTick, player.yRotO, player.getYRot());

    scanning = true;
    try {
      renderer.render(
        player,
        yaw,
        partialTick,
        new PoseStack(),
        source,
        LightTexture.FULL_BRIGHT
      );
      recorder.flush();
    } catch (RuntimeException e) {
      return null;
    } finally {
      scanning = false;
    }

    if (body.count == 0) {
      return null;
    }
    // the dispatcher normally lowers a crouching player; we call the renderer directly, so add it here
    Vec3 offset = renderer.getRenderOffset(player, partialTick);
    body.shift((float) offset.x, (float) offset.y, (float) offset.z);
    return body; // keep the base skin under the second layer
  }

  /** The first-person arm as voxels, in the arm's own space */
  static VoxelBody scanArm(AbstractClientPlayer player, HumanoidArm arm) {
    ResourceLocation skin = player.getSkin().texture();
    SkinPixels pixels = SkinPixels.of(skin);
    if (
      pixels == null ||
      !(Minecraft.getInstance()
            .getEntityRenderDispatcher()
            .getRenderer(player) instanceof
          PlayerRenderer renderer)
    ) {
      return null;
    }
    List<RenderType> skinTypes = List.of(
      RenderType.entityTranslucent(skin),
      RenderType.entityCutoutNoCull(skin),
      RenderType.entityCutout(skin),
      RenderType.entitySolid(skin)
    );
    VoxelBody body = new VoxelBody();
    Recorder recorder = new Recorder(pixels, body, 6); // arm box, then sleeve
    MultiBufferSource source = type ->
      skinTypes.contains(type) ? recorder : Ignore.INSTANCE;
    scanning = true;
    try {
      if (arm == HumanoidArm.RIGHT) {
        renderer.renderRightHand(
          new PoseStack(),
          source,
          LightTexture.FULL_BRIGHT,
          player
        );
      } else {
        renderer.renderLeftHand(
          new PoseStack(),
          source,
          LightTexture.FULL_BRIGHT,
          player
        );
      }
      recorder.flush();
    } catch (RuntimeException e) {
      return null;
    } finally {
      scanning = false;
    }
    return body.count == 0 ? null : body;
  }

  /** Collects vertices four at a time and voxelizes each face */
  private static final class Recorder implements VertexConsumer {
    private final SkinPixels pixels;
    private final VoxelBody body;
    private final float[] qx = new float[4],
      qy = new float[4],
      qz = new float[4];
    private final float[] qu = new float[4],
      qv = new float[4];
    private int filled;
    private boolean pending;
    private float x, y, z, u, v, nx, ny, nz;
    private final int baseFaces;
    private int faces;

    Recorder(SkinPixels pixels, VoxelBody body, int baseFaces) {
      this.pixels = pixels;
      this.body = body;
      this.baseFaces = baseFaces;
    }

    @Override
    public VertexConsumer addVertex(float px, float py, float pz) {
      commit();
      x = px;
      y = py;
      z = pz;
      pending = true;
      return this;
    }

    @Override
    public VertexConsumer setUv(float tu, float tv) {
      u = tu;
      v = tv;
      return this;
    }

    @Override
    public VertexConsumer setNormal(float fx, float fy, float fz) {
      nx = fx;
      ny = fy;
      nz = fz;
      return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
      return this;
    }

    @Override
    public VertexConsumer setUv1(int a, int b) {
      return this;
    }

    @Override
    public VertexConsumer setUv2(int a, int b) {
      return this;
    }

    void flush() {
      commit();
      filled = 0;
    }

    private void commit() {
      if (!pending) {
        return;
      }
      pending = false;
      qx[filled] = x;
      qy[filled] = y;
      qz[filled] = z;
      qu[filled] = u;
      qv[filled] = v;
      if (++filled == 4) {
        filled = 0;
        voxelizeFace();
      }
    }

    /** Walks every skin pixel inside this face's UV rectangle */
    private void voxelizeFace() {
      boolean outerLayer = faces++ >= baseFaces;
      // two edges from corner 0, in world space and in pixel space
      float ex1 = qx[1] - qx[0],
        ey1 = qy[1] - qy[0],
        ez1 = qz[1] - qz[0];
      float ex2 = qx[3] - qx[0],
        ey2 = qy[3] - qy[0],
        ez2 = qz[3] - qz[0];
      float du1 = (qu[1] - qu[0]) * pixels.width,
        dv1 = (qv[1] - qv[0]) * pixels.height;
      float du2 = (qu[3] - qu[0]) * pixels.width,
        dv2 = (qv[3] - qv[0]) * pixels.height;
      float det = du1 * dv2 - du2 * dv1;
      float pixelsAlong = Math.abs(du1) + Math.abs(dv1);
      if (Math.abs(det) < 1.0E-4f || pixelsAlong < 0.5f) {
        return;
      }
      float edge1 = (float) Math.sqrt(ex1 * ex1 + ey1 * ey1 + ez1 * ez1);
      float voxelSize = edge1 / pixelsAlong;
      float rx = ex1 / edge1,
        ry = ey1 / edge1,
        rz = ez1 / edge1; // along the skin's rows

      float u0 = qu[0] * pixels.width,
        v0 = qv[0] * pixels.height;
      float uMin =
        Math.min(Math.min(qu[0], qu[1]), Math.min(qu[2], qu[3])) * pixels.width;
      float uMax =
        Math.max(Math.max(qu[0], qu[1]), Math.max(qu[2], qu[3])) * pixels.width;
      float vMin =
        Math.min(Math.min(qv[0], qv[1]), Math.min(qv[2], qv[3])) *
        pixels.height;
      float vMax =
        Math.max(Math.max(qv[0], qv[1]), Math.max(qv[2], qv[3])) *
        pixels.height;

      for (
        int py = (int) Math.floor(vMin + 0.01f);
        py < Math.ceil(vMax - 0.01f);
        py++
      ) {
        for (
          int px = (int) Math.floor(uMin + 0.01f);
          px < Math.ceil(uMax - 0.01f);
          px++
        ) {
          int argb = pixels.at(px, py);
          if ((argb >>> 24) < MIN_ALPHA) {
            continue;
          }
          // where this pixel's center sits on the face (s along edge 1, t along edge 2)
          float cu = px + 0.5f - u0,
            cv = py + 0.5f - v0;
          float s = (cu * dv2 - du2 * cv) / det;
          float t = (du1 * cv - cu * dv1) / det;
          float half = voxelSize / 2;

          body.add(
            qx[0] + s * ex1 + t * ex2 - nx * half, // push half a voxel
            qy[0] + s * ey1 + t * ey2 - ny * half,
            qz[0] + s * ez1 + t * ez2 - nz * half,
            voxelSize,
            argb | 0xFF000000,
            nx,
            ny,
            nz,
            rx,
            ry,
            rz,
            outerLayer
          );
        }
      }
    }
  }

  /** Swallows everything that isn't the skin (armor, items, name tag) */
  private static final class Ignore implements VertexConsumer {
    static final Ignore INSTANCE = new Ignore();

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
      return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
      return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
      return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
      return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
      return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
      return this;
    }
  }
}
