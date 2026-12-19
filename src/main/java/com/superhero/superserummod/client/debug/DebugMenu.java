package com.superhero.superserummod.client.debug;

import com.superhero.superserummod.client.*;
import com.superhero.superserummod.client.swarm.SwarmRenderer;
import com.superhero.superserummod.debug.DebugAccess;
import com.superhero.superserummod.power.*;
import com.superhero.superserummod.registry.ModAttachments;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** F6 opens the debug menu for allowed players; also logs every state change it sees */
public final class DebugMenu {
  private static final Map<String, String> LAST = new HashMap<>();

  private DebugMenu() {}

  public static void onClientTick(ClientTickEvent.Post event) {
    Minecraft mc = Minecraft.getInstance();
    LocalPlayer player = mc.player;
    if (player == null) {
      LAST.clear();
      return;
    }
    while (ModKeyMappings.DEBUG_MENU.consumeClick()) {
      if (DebugAccess.allowed(player)) {
        mc.setScreen(new DebugScreen());
      }
    }
    if (!DebugAccess.allowed(player)) {
      return;
    }
    PlayerPowers powers = player.getData(ModAttachments.POWERS);
    watch("owned", powers.owned().toString());
    watch("active", powers.active().toString());
    watch("speed level", String.valueOf(powers.speedLevel()));
    watch("pose owner", PoseOwner.of(player).name());
    watch("pose", player.getPose().name());
    watch("flying", String.valueOf(FlightDimensions.isFlying(player)));
    watch("animation", PowerAnimations.debugInfo(player));
    watch("swarm", SwarmRenderer.debugInfo(player).split(",")[0]);
    watch("laser overheated", String.valueOf(LaserRenderer.overheated()));
    watch("carrying", carried(player));
  }

  private static void watch(String key, String value) {
    String old = LAST.put(key, value);
    if (old != null && !old.equals(value)) {
      DebugLog.add('I', key + ": " + old + " -> " + value);
    }
  }

  private static String carried(LocalPlayer player) {
    return player.getFirstPassenger() instanceof LivingEntity mob
      ? mob.getType().getDescription().getString() +
        " (" +
        CarryPose.of(mob) +
        ")"
      : "nothing";
  }

  /** The live lines shown on the left of the menu */
  static List<String> liveInfo(Minecraft mc) {
    LocalPlayer p = mc.player;
    PlayerPowers powers = p.getData(ModAttachments.POWERS);
    List<String> lines = new ArrayList<>();
    lines.add(
      "FPS " +
        mc.getFps() +
        "  |  " +
        (mc.hasSingleplayerServer() ? "singleplayer" : "server")
    );
    lines.add("Player " + p.getGameProfile().getName() + "  " + p.getUUID());
    lines.add(
      String.format(
        "Pos %.2f %.2f %.2f  %s",
        p.getX(),
        p.getY(),
        p.getZ(),
        p.level().dimension().location()
      )
    );
    lines.add("Owned " + powers.owned());
    lines.add(
      "Slots " +
        powers
          .slots()
          .stream()
          .map(s -> s.map(Enum::name).orElse("-"))
          .toList()
    );
    lines.add("Active " + powers.active());
    lines.add(
      "Speed level " +
        powers.speedLevel() +
        "  abilities " +
        powers.speedAbilities()
    );
    lines.add(
      "Pose owner " +
        PoseOwner.of(p) +
        "  pose " +
        p.getPose() +
        "  flying " +
        FlightDimensions.isFlying(p)
    );
    lines.add(
      String.format(
        "Hitbox %.2f x %.2f  on ground %s",
        p.getBbWidth(),
        p.getBbHeight(),
        p.onGround()
      )
    );
    lines.add(
      String.format("Velocity %.2f blocks/tick", p.getDeltaMovement().length())
    );
    lines.add("Animation " + PowerAnimations.debugInfo(p));
    lines.add("Swarm " + SwarmRenderer.debugInfo(p));
    lines.add(
      String.format(
        "Laser heat %.0f%%%s",
        LaserRenderer.heat() * 100,
        LaserRenderer.overheated() ? " OVERHEATED" : ""
      )
    );
    lines.add("Carrying " + carried(p));
    lines.add("Looking at " + lookingAt(mc));
    return lines;
  }

  private static String lookingAt(Minecraft mc) {
    HitResult hit = mc.hitResult;
    if (hit instanceof EntityHitResult entityHit) {
      return entityHit.getEntity().getType().getDescription().getString();
    }
    if (
      hit instanceof BlockHitResult blockHit &&
      hit.getType() == HitResult.Type.BLOCK
    ) {
      return (
        mc.level
          .getBlockState(blockHit.getBlockPos())
          .getBlock()
          .getName()
          .getString() +
        " " +
        blockHit.getBlockPos().toShortString()
      );
    }
    return "nothing";
  }
}
