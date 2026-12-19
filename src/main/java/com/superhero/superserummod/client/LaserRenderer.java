package com.superhero.superserummod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.superhero.superserummod.client.swarm.SwarmRenderer;
import com.superhero.superserummod.power.LaserEyes;
import com.superhero.superserummod.power.PlayerPowers;
import com.superhero.superserummod.power.Power;
import com.superhero.superserummod.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Draws everyone's laser beams; tracks your own heat for the HUD */
public final class LaserRenderer {
  private static final LaserEyes.Heat HEAT = new LaserEyes.Heat();

  private LaserRenderer() {}

  public static float heat() {
    return HEAT.value;
  }

  public static boolean overheated() {
    return HEAT.overheated;
  }

  public static void onClientTick(ClientTickEvent.Post event) {
    Minecraft mc = Minecraft.getInstance();
    if (mc.player == null || mc.isPaused()) {
      return;
    }
    PlayerPowers powers = mc.player.getData(ModAttachments.POWERS);
    if (!powers.has(Power.LASER_EYES)) {
      HEAT.value = 0f;
      HEAT.overheated = false;
      return;
    }
    HEAT.tick(powers.isActive(Power.LASER_EYES));
  }

  public static void onRenderLevelStage(RenderLevelStageEvent event) {
    if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
      return;
    }
    Minecraft mc = Minecraft.getInstance();
    ClientLevel level = mc.level;
    if (level == null) {
      return;
    }
    float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
    PoseStack poseStack = event.getPoseStack();
    Vec3 camera = event.getCamera().getPosition();
    poseStack.pushPose();
    poseStack.translate(-camera.x, -camera.y, -camera.z);
    MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
    RenderType type = RenderType.lightning();
    VertexConsumer vertices = null;

    for (Player player : level.players()) {
      if (
        !player.getData(ModAttachments.POWERS).isActive(Power.LASER_EYES) ||
        SwarmRenderer.hides(player)
      ) {
        continue;
      }
      if (vertices == null) {
        vertices = buffers.getBuffer(type);
      }
      Vec3 end = LaserEyes.trace(player, partial).end();
      Vec3 view = player.getViewVector(partial);
      float yaw = player.getViewYRot(partial) * Mth.DEG_TO_RAD;
      Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
      // in first person the beams start a bit lower so you can see them
      boolean firstPerson =
        player == mc.player && mc.options.getCameraType().isFirstPerson();
      Vec3 eyes = player
        .getEyePosition(partial)
        .add(view.scale(0.3))
        .add(0, firstPerson ? -0.25 : -0.05, 0);
      for (int side = -1; side <= 1; side += 2) {
        Vec3 start = eyes.add(right.scale(0.12 * side));
        beam(poseStack.last(), vertices, start, end, 0.045f, 255, 30, 20, 140); // red glow
        beam(
          poseStack.last(),
          vertices,
          start,
          end,
          0.015f,
          255,
          220,
          200,
          255
        ); // hot core
      }
    }
    if (vertices != null) {
      buffers.endBatch(type);
    }
    poseStack.popPose();
  }

  /** A thin square tube from a to b, drawn from both sides so the winding never matters */
  private static void beam(
    PoseStack.Pose pose,
    VertexConsumer v,
    Vec3 a,
    Vec3 b,
    float half,
    int r,
    int g,
    int bl,
    int alpha
  ) {
    Vec3 dir = b.subtract(a).normalize();
    Vec3 u = dir
      .cross(Math.abs(dir.y) > 0.99 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0))
      .normalize()
      .scale(half);
    Vec3 w = dir.cross(u).normalize().scale(half);
    Vec3[] corners = {
      u.add(w),
      u.subtract(w),
      u.scale(-1).subtract(w),
      u.scale(-1).add(w),
    };
    for (int i = 0; i < 4; i++) {
      Vec3 c0 = corners[i];
      Vec3 c1 = corners[(i + 1) % 4];
      quad(
        pose,
        v,
        a.add(c0),
        a.add(c1),
        b.add(c1),
        b.add(c0),
        r,
        g,
        bl,
        alpha
      );
      quad(
        pose,
        v,
        a.add(c0),
        b.add(c0),
        b.add(c1),
        a.add(c1),
        r,
        g,
        bl,
        alpha
      );
    }
  }

  private static void quad(
    PoseStack.Pose pose,
    VertexConsumer v,
    Vec3 p0,
    Vec3 p1,
    Vec3 p2,
    Vec3 p3,
    int r,
    int g,
    int b,
    int a
  ) {
    v
      .addVertex(pose, (float) p0.x, (float) p0.y, (float) p0.z)
      .setColor(r, g, b, a);
    v
      .addVertex(pose, (float) p1.x, (float) p1.y, (float) p1.z)
      .setColor(r, g, b, a);
    v
      .addVertex(pose, (float) p2.x, (float) p2.y, (float) p2.z)
      .setColor(r, g, b, a);
    v
      .addVertex(pose, (float) p3.x, (float) p3.y, (float) p3.z)
      .setColor(r, g, b, a);
  }
}
