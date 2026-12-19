package com.superhero.superserummod.client.swarm;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.superhero.superserummod.SuperSerumMod;
import com.superhero.superserummod.power.Power;
import com.superhero.superserummod.power.SwarmForm;
import com.superhero.superserummod.power.SwarmState;
import com.superhero.superserummod.registry.ModAttachments;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/** Runs every player's swarm transformation and draws the voxels */
public final class SwarmRenderer {
  private static final ResourceLocation WHITE =
    ResourceLocation.fromNamespaceAndPath(
      SuperSerumMod.MODID,
      "textures/misc/white.png"
    );
  private static final Map<UUID, SwarmCloud> CLOUDS = new HashMap<>();
  private static ClientLevel trackedLevel;
  private static long lastFrame;

  private SwarmRenderer() {}

  public static String debugInfo(Player player) {
    SwarmCloud cloud = CLOUDS.get(player.getUUID());
    return cloud == null
      ? "none"
      : cloud.phase + ", " + cloud.mode() + ", " + cloud.body.count + " voxels";
  }

  /** An explosion hit this player: burst their voxels apart */
  public static void burst(int entityId) {
    ClientLevel level = Minecraft.getInstance().level;
    if (level != null && level.getEntity(entityId) instanceof Player player) {
      SwarmCloud cloud = CLOUDS.get(player.getUUID());
      if (cloud != null) {
        cloud.burst();
      }
    }
  }

  public static boolean hides(Player player) {
    SwarmCloud cloud = CLOUDS.get(player.getUUID());
    return cloud != null && cloud.hidesPlayer();
  }

  public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
    if (!BodyScanner.isScanning() && hides(event.getEntity())) {
      event.setCanceled(true);
    }
  }

  /** First person: the bare arm as voxels (held items still draw normally) */
  public static void onRenderArm(RenderArmEvent event) {
    if (BodyScanner.isScanning()) {
      return;
    }
    AbstractClientPlayer player = event.getPlayer();
    if (!hides(player)) {
      return;
    }
    event.setCanceled(true);
    if (SwarmForm.mode(player) != SwarmState.Mode.BODY) {
      return; // no arm as a cube, a blob, in flight or around a mob
    }
    VoxelBody arm = BodyScanner.scanArm(player, event.getArm());
    if (arm != null) {
      VertexConsumer vertices = event
        .getMultiBufferSource()
        .getBuffer(RenderType.entityCutoutNoCull(WHITE));
      VoxelDrawer.drawStill(
        event.getPoseStack().last(),
        vertices,
        arm,
        event.getPackedLight(),
        SwarmCloud.LAYER_GAP
      );
    }
  }

  public static void onRenderLevelStage(RenderLevelStageEvent event) {
    if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
      return;
    }
    Minecraft mc = Minecraft.getInstance();
    ClientLevel level = mc.level;
    if (level != trackedLevel) {
      CLOUDS.clear();
      SkinPixels.clear();
      trackedLevel = level;
    }
    if (level == null) {
      return;
    }

    long now = System.nanoTime();
    float dt = lastFrame == 0 ? 0 : Math.min((now - lastFrame) / 1.0E9f, 0.05f);
    lastFrame = now;
    if (mc.isPaused()) {
      dt = 0;
    }
    float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);

    PoseStack poseStack = event.getPoseStack();
    Vec3 camera = event.getCamera().getPosition();
    poseStack.pushPose();
    poseStack.translate(-camera.x, -camera.y, -camera.z);
    MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
    RenderType type = RenderType.entityCutoutNoCull(WHITE);
    VertexConsumer vertices = null;

    Set<UUID> present = new HashSet<>();
    for (AbstractClientPlayer player : level.players()) {
      UUID id = player.getUUID();
      present.add(id);
      SwarmState.Mode mode = SwarmForm.mode(player);
      boolean active =
        (player.getData(ModAttachments.POWERS).isActive(Power.SWARM) ||
          mode != SwarmState.Mode.BODY) &&
        !player.isSpectator();
      SwarmCloud cloud = CLOUDS.get(id);
      if (cloud != null && cloud.phase == SwarmCloud.Phase.DONE) {
        CLOUDS.remove(id); // finished last frame, the player shows from now on
        cloud = null;
      }
      Vec3 feet = player.getPosition(partial);

      if (active) {
        if (cloud == null || cloud.phase == SwarmCloud.Phase.DONE) {
          VoxelBody body = BodyScanner.scan(player, partial);
          if (body != null) {
            cloud = new SwarmCloud(body, feet);
            CLOUDS.put(id, cloud);
            level.playLocalSound(
              feet.x,
              feet.y + 1,
              feet.z,
              SoundEvents.AMETHYST_CLUSTER_BREAK,
              SoundSource.PLAYERS,
              0.8f,
              1.4f,
              false
            );
          }
        } else if (cloud.phase == SwarmCloud.Phase.MORPH_OUT) {
          cloud.resume();
        }
      } else if (
        cloud != null &&
        (cloud.phase == SwarmCloud.Phase.MORPH_IN ||
          cloud.phase == SwarmCloud.Phase.SWARM)
      ) {
        cloud.startReturn();
        level.playLocalSound(
          feet.x,
          feet.y + 1,
          feet.z,
          SoundEvents.AMETHYST_CLUSTER_PLACE,
          SoundSource.PLAYERS,
          0.8f,
          1.2f,
          false
        );
      }

      if (cloud == null) {
        continue;
      }
      cloud.setState(SwarmForm.state(player), feet);
      if (cloud.scannedTick != player.tickCount) {
        // re-scan the pose once per game tick
        cloud.scannedTick = player.tickCount;
        cloud.setPose(BodyScanner.scan(player, partial));
      }
      cloud.update(dt, player, feet);
      float crackle = cloud.takeCrackle();
      if (crackle > 0) {
        level.playLocalSound(
          feet.x,
          feet.y + 1,
          feet.z,
          SoundEvents.AMETHYST_BLOCK_HIT,
          SoundSource.PLAYERS,
          0.35f,
          crackle,
          false
        );
      }
      SoundEvent effect = cloud.takeSound();
      if (effect != null) {
        level.playLocalSound(
          feet.x,
          feet.y + 0.5,
          feet.z,
          effect,
          SoundSource.PLAYERS,
          0.7f,
          cloud.soundPitch(),
          false
        );
      }
      // in first person your own voxels would fill the camera, except when they're away from you
      boolean firstPerson =
        player == mc.player &&
        mc.options.getCameraType().isFirstPerson() &&
        mode != SwarmState.Mode.TRANSFER &&
        mode != SwarmState.Mode.SMOTHER;
      if (!firstPerson) {
        if (vertices == null) {
          vertices = buffers.getBuffer(type);
        }
        int light = LevelRenderer.getLightColor(
          level,
          BlockPos.containing(feet.add(0, 0.5, 0))
        );
        VoxelDrawer.draw(poseStack.last(), vertices, cloud, light);
      }
    }
    CLOUDS.keySet().removeIf(id -> !present.contains(id));

    if (vertices != null) {
      buffers.endBatch(type);
    }
    poseStack.popPose();
  }
}
