package com.superhero.superserummod.client;

import com.superhero.superserummod.entity.TimeRemnant;
import java.util.Comparator;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Press G while your Time Remnant is out to open its command wheel */
public final class RemnantWheel {
  private static final double TARGET_RANGE = 24;
  private static final double GO_TO_RANGE = 64;

  private RemnantWheel() {}

  public static void onClientTick(ClientTickEvent.Post event) {
    Minecraft mc = Minecraft.getInstance();
    if (mc.player == null || mc.level == null) {
      return;
    }
    while (ModKeyMappings.REMNANT_WHEEL.consumeClick()) {
      if (mc.screen != null) {
        continue;
      }
      TimeRemnant remnant = findMine(mc);
      if (remnant == null) {
        mc.player.displayClientMessage(
          Component.translatable("message.superserummod.no_remnant"),
          true
        );
        continue;
      }
      mc.setScreen(
        new RemnantWheelScreen(
          remnant,
          pickTarget(mc, remnant),
          pickSpot(mc.player)
        )
      );
    }
  }

  @Nullable
  private static TimeRemnant findMine(Minecraft mc) {
    for (Entity entity : mc.level.entitiesForRendering()) {
      if (
        entity instanceof TimeRemnant remnant &&
        !remnant.isEvil() &&
        mc.player.getUUID().equals(remnant.getOwnerUUID())
      ) {
        return remnant;
      }
    }
    return null;
  }

  /** Whatever you're aiming at, or else the nearest player or hostile mob */
  @Nullable
  private static LivingEntity pickTarget(Minecraft mc, TimeRemnant remnant) {
    LocalPlayer player = mc.player;
    if (
      mc.crosshairPickEntity instanceof LivingEntity aimed &&
      valid(aimed, player, remnant)
    ) {
      return aimed;
    }
    return player
      .level()
      .getEntitiesOfClass(
        LivingEntity.class,
        player.getBoundingBox().inflate(TARGET_RANGE),
        e ->
          valid(e, player, remnant) &&
          (e instanceof Enemy || e instanceof Player)
      )
      .stream()
      .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
      .orElse(null);
  }

  private static boolean valid(
    LivingEntity entity,
    LocalPlayer player,
    TimeRemnant remnant
  ) {
    return (
      entity != player &&
      entity != remnant &&
      entity.isAlive() &&
      !(entity instanceof Player other && other.isSpectator())
    );
  }

  /** The spot in front of the block you're looking at */
  @Nullable
  private static BlockPos pickSpot(LocalPlayer player) {
    HitResult hit = player.pick(GO_TO_RANGE, 1f, false);
    if (
      hit.getType() == HitResult.Type.BLOCK &&
      hit instanceof BlockHitResult block
    ) {
      return block.getBlockPos().relative(block.getDirection());
    }
    return null;
  }
}
