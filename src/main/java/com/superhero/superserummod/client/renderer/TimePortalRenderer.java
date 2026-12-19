package com.superhero.superserummod.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.superhero.superserummod.SuperSerumMod;
import com.superhero.superserummod.client.portal.PortalRenderTypes;
import com.superhero.superserummod.client.portal.PortalView;
import com.superhero.superserummod.entity.TimePortal;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;

/** Spinning ring portal: dark tunnel, rings rushing inward, swirl, glowing rim, curling lightning */
public class TimePortalRenderer extends EntityRenderer<TimePortal> {
  private static final ResourceLocation WHITE =
    ResourceLocation.fromNamespaceAndPath(
      SuperSerumMod.MODID,
      "textures/misc/white.png"
    );
  private static final float R = TimePortal.RADIUS;
  private static final float DEPTH = 0.28f; // how far back the tunnel goes
  private static final int SEGMENTS = 48;
  private static final int RINGS = 7;
  private static final int ARMS = 5;
  private static final int ARCS = 4;
  private static final float[] CALM = { 0.45f, 0.75f, 1f };
  private static final float[] EVIL = { 1f, 0.25f, 0.2f };
  private static final float[] WHITE_RGB = { 1f, 1f, 1f };

  public TimePortalRenderer(EntityRendererProvider.Context context) {
    super(context);
  }

  @Override
  public ResourceLocation getTextureLocation(TimePortal portal) {
    return WHITE;
  }

  @Override
  public void render(
    TimePortal portal,
    float yaw,
    float partialTick,
    PoseStack pose,
    MultiBufferSource buffers,
    int light
  ) {
    float open = portal.openness(partialTick);
    if (open <= 0.01f) {
      return;
    }
    float time = portal.tickCount + partialTick;
    float[] color = portal.isEvil() ? EVIL : CALM;

    pose.pushPose();
    pose.translate(0, R, 0);
    pose.mulPose(Axis.YP.rotationDegrees(-portal.getYRot()));
    pose.scale(open, open, 1);

    if (PortalView.shows(portal)) {
      view(pose.last().pose(), buffers.getBuffer(PortalRenderTypes.VIEW));
    }
    if (portal.link() >= 0) {
      pose.scale(1, 1, -1);
    }

    hole(
      pose,
      buffers.getBuffer(RenderType.entityTranslucent(WHITE)),
      portal.isEvil()
    );

    VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
    Matrix4f m = pose.last().pose();
    tunnel(m, glow, time, color);
    swirl(m, glow, time, color);
    rim(m, glow, time, color);
    lightning(m, glow, portal, time, color);

    pose.popPose();
    super.render(portal, yaw, partialTick, pose, buffers, light);
  }

  // ---- pieces ----

  /** The front face of a linked portal: the world on the other side (see PortalView) */
  private static void view(Matrix4f m, VertexConsumer vc) {
    float radius = R * 0.97f;
    float z = -0.002f; // just in front of the rim
    for (int i = 0; i < SEGMENTS; i++) {
      float a0 = angle(i);
      float a1 = angle(i + 1);
      // wound to face the front (-Z), so the back of the portal keeps its tunnel
      vc.addVertex(m, 0, 0, z);
      vc.addVertex(m, Mth.cos(a1) * radius, Mth.sin(a1) * radius, z);
      vc.addVertex(m, Mth.cos(a0) * radius, Mth.sin(a0) * radius, z);
    }
  }

  /** The dark back wall of the tunnel */
  private static void hole(PoseStack pose, VertexConsumer vc, boolean evil) {
    PoseStack.Pose last = pose.last();
    float r = evil ? 0.10f : 0.02f;
    float g = evil ? 0.01f : 0.03f;
    float b = evil ? 0.02f : 0.10f;
    float radius = R * 0.98f;
    for (int i = 0; i < SEGMENTS; i++) {
      float a0 = angle(i);
      float a1 = angle(i + 1);
      dark(vc, last, 0, 0, r, g, b);
      dark(vc, last, 0, 0, r, g, b);
      dark(vc, last, Mth.cos(a0) * radius, Mth.sin(a0) * radius, r, g, b);
      dark(vc, last, Mth.cos(a1) * radius, Mth.sin(a1) * radius, r, g, b);
    }
  }

  private static void dark(
    VertexConsumer vc,
    PoseStack.Pose last,
    float x,
    float y,
    float r,
    float g,
    float b
  ) {
    vc
      .addVertex(last.pose(), x, y, -DEPTH - 0.02f)
      .setColor(r, g, b, 0.92f)
      .setUv(0.5f, 0.5f)
      .setOverlay(OverlayTexture.NO_OVERLAY)
      .setLight(LightTexture.FULL_BRIGHT)
      .setNormal(last, 0, 0, 1);
  }

  /** Rings rushing from the rim down into the tunnel, plus a faint light at the end */
  private static void tunnel(
    Matrix4f m,
    VertexConsumer vc,
    float time,
    float[] c
  ) {
    for (int k = 0; k < RINGS; k++) {
      float phase = frac(time * 0.035f + k / (float) RINGS); // 0 at the rim, 1 at the far end
      float outer = R * (1 - phase);
      float width = 0.05f + 0.12f * (1 - phase);
      float alpha = (1 - phase) * Math.min(1f, phase * 6) * 0.55f;
      band(
        m,
        vc,
        Math.max(0, outer - width),
        outer,
        -DEPTH * phase,
        c,
        alpha * 0.15f,
        alpha
      );
    }
    band(m, vc, 0, R * 0.3f, -DEPTH, c, 0.35f, 0f);
  }

  /** Spiral streaks twisting inward */
  private static void swirl(
    Matrix4f m,
    VertexConsumer vc,
    float time,
    float[] c
  ) {
    int steps = 16;
    for (int arm = 0; arm < ARMS; arm++) {
      float base = (arm * Mth.TWO_PI) / ARMS + time * 0.12f;
      for (int j = 0; j < steps; j++) {
        float s0 = 1 - (0.92f * j) / steps;
        float s1 = 1 - (0.92f * (j + 1)) / steps;
        float a0 = base + (1 - s0) * 3.2f;
        float a1 = base + (1 - s1) * 3.2f;
        segment(
          m,
          vc,
          Mth.cos(a0) * R * s0,
          Mth.sin(a0) * R * s0,
          -DEPTH * (1 - s0),
          Mth.cos(a1) * R * s1,
          Mth.sin(a1) * R * s1,
          -DEPTH * (1 - s1),
          0.09f * s0,
          c,
          0.25f * s0
        );
      }
    }
  }

  /** Bright flickering edge with a soft outer glow */
  private static void rim(
    Matrix4f m,
    VertexConsumer vc,
    float time,
    float[] c
  ) {
    float flicker = 0.85f + 0.15f * Mth.sin(time * 1.7f);
    band(m, vc, R * 0.93f, R, 0.01f, c, 0.2f * flicker, 0.9f * flicker);
    band(m, vc, R, R * 1.12f, 0.01f, c, 0.9f * flicker, 0f);
    band(m, vc, R * 0.97f, R * 1.01f, 0.015f, WHITE_RGB, 0.8f, 0.8f);
  }

  /** Jagged arcs curling around the rim, re-shaped every 2 ticks */
  private static void lightning(
    Matrix4f m,
    VertexConsumer vc,
    TimePortal portal,
    float time,
    float[] c
  ) {
    long step = portal.tickCount / 2;
    int points = 10;
    for (int arc = 0; arc < ARCS; arc++) {
      RandomSource rand = RandomSource.create(
        portal.getId() * 9973L + step * 31L + arc
      );
      if (rand.nextFloat() < 0.25f) {
        continue; // flicker out now and then
      }
      float start = (arc * Mth.TWO_PI) / ARCS + time * 0.15f;
      float span = 1.2f + rand.nextFloat();
      float px = Mth.cos(start) * R;
      float py = Mth.sin(start) * R;
      for (int j = 1; j <= points; j++) {
        float a = start + (span * j) / points;
        float jitter = j == points ? 0 : (rand.nextFloat() - 0.5f) * 0.22f;
        float r = R * (1 + jitter);
        float x = Mth.cos(a) * r;
        float y = Mth.sin(a) * r;
        segment(m, vc, px, py, 0.03f, x, y, 0.03f, 0.07f, c, 0.6f); // glow
        segment(m, vc, px, py, 0.035f, x, y, 0.035f, 0.02f, WHITE_RGB, 1f); // hot core
        px = x;
        py = y;
      }
    }
  }

  // ---- geometry helpers ----

  /** A flat ring between two radii; alpha fades from inner to outer edge */
  private static void band(
    Matrix4f m,
    VertexConsumer vc,
    float rIn,
    float rOut,
    float z,
    float[] c,
    float alphaIn,
    float alphaOut
  ) {
    for (int i = 0; i < SEGMENTS; i++) {
      float a0 = angle(i);
      float a1 = angle(i + 1);
      float c0 = Mth.cos(a0),
        s0 = Mth.sin(a0),
        c1 = Mth.cos(a1),
        s1 = Mth.sin(a1);
      quad(
        m,
        vc,
        c,
        c0 * rIn,
        s0 * rIn,
        z,
        alphaIn,
        c0 * rOut,
        s0 * rOut,
        z,
        alphaOut,
        c1 * rOut,
        s1 * rOut,
        z,
        alphaOut,
        c1 * rIn,
        s1 * rIn,
        z,
        alphaIn
      );
    }
  }

  /** A thick line in the portal's plane */
  private static void segment(
    Matrix4f m,
    VertexConsumer vc,
    float x0,
    float y0,
    float z0,
    float x1,
    float y1,
    float z1,
    float width,
    float[] c,
    float alpha
  ) {
    float dx = x1 - x0;
    float dy = y1 - y0;
    float len = Mth.sqrt(dx * dx + dy * dy);
    if (len < 1e-4f) {
      return;
    }
    float nx = (-dy / len) * width * 0.5f;
    float ny = (dx / len) * width * 0.5f;
    quad(
      m,
      vc,
      c,
      x0 - nx,
      y0 - ny,
      z0,
      alpha,
      x0 + nx,
      y0 + ny,
      z0,
      alpha,
      x1 + nx,
      y1 + ny,
      z1,
      alpha,
      x1 - nx,
      y1 - ny,
      z1,
      alpha
    );
  }

  /** Both windings, since the lightning render type culls back faces */
  private static void quad(
    Matrix4f m,
    VertexConsumer vc,
    float[] c,
    float x0,
    float y0,
    float z0,
    float a0,
    float x1,
    float y1,
    float z1,
    float a1,
    float x2,
    float y2,
    float z2,
    float a2,
    float x3,
    float y3,
    float z3,
    float a3
  ) {
    vertex(m, vc, x0, y0, z0, c, a0);
    vertex(m, vc, x1, y1, z1, c, a1);
    vertex(m, vc, x2, y2, z2, c, a2);
    vertex(m, vc, x3, y3, z3, c, a3);
    vertex(m, vc, x3, y3, z3, c, a3);
    vertex(m, vc, x2, y2, z2, c, a2);
    vertex(m, vc, x1, y1, z1, c, a1);
    vertex(m, vc, x0, y0, z0, c, a0);
  }

  private static void vertex(
    Matrix4f m,
    VertexConsumer vc,
    float x,
    float y,
    float z,
    float[] c,
    float alpha
  ) {
    vc.addVertex(m, x, y, z).setColor(c[0], c[1], c[2], alpha);
  }

  private static float angle(int i) {
    return (i * Mth.TWO_PI) / SEGMENTS;
  }

  private static float frac(float x) {
    return x - Mth.floor(x);
  }
}
