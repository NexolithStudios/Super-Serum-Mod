package com.superhero.superserummod.power;

import com.superhero.superserummod.SuperSerumMod;
import com.superhero.superserummod.network.ModNetworking;
import com.superhero.superserummod.power.behavior.StrengthBehavior;
import com.superhero.superserummod.power.behavior.SuperJumpBehavior;
import com.superhero.superserummod.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = SuperSerumMod.MODID)
public final class PowerEvents {
  private PowerEvents() {}

  @SubscribeEvent
  public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
    if (event.getEntity() instanceof ServerPlayer player) {
      player.getData(ModAttachments.POWERS).clearActive(); // log in with everything switched off
      ModNetworking.syncPowers(player);
    }
  }

  @SubscribeEvent
  public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
    if (event.getEntity() instanceof ServerPlayer player) {
      player.getData(ModAttachments.POWERS).clearActive();
      ModNetworking.syncPowers(player);
    }
  }

  @SubscribeEvent
  public static void onPlayerTick(PlayerTickEvent.Post event) {
    if (event.getEntity() instanceof ServerPlayer player) {
      PowerActivation.tick(player);
      Phasing.tick(player);
      Tornado.tick(player);
      TimeRewind.tick(player);
      SuperJumpBehavior.tick(player);
      StrengthCarry.tickCarrier(player);
      LaserEyes.tick(player);
      SwarmForm.tick(player);
    }
  }

  @SubscribeEvent
  public static void onServerTick(ServerTickEvent.Post event) {
    StrengthCarry.tick();
    TimeRemnants.tickSwaps();
  }

  @SubscribeEvent
  public static void onIncomingDamage(LivingIncomingDamageEvent event) {
    if (event.getEntity() instanceof ServerPlayer player) {
      SpeedPassives.tryDodge(player, event);
      SpeedPassives.blockFire(player, event);
      Phasing.onIncomingDamage(player, event);
      TimeRewind.onIncomingDamage(player, event);
      SwarmForm.onIncomingDamage(player, event);
    }
  }

  @SubscribeEvent
  public static void onDamage(LivingDamageEvent.Pre event) {
    if (event.getEntity() instanceof ServerPlayer player) {
      SwarmForm.onDamage(player, event);
    }
  }

  @SubscribeEvent
  public static void onProjectileImpact(ProjectileImpactEvent event) {
    SwarmForm.onProjectileImpact(event);
  }

  @SubscribeEvent
  public static void onDeath(LivingDeathEvent event) {
    if (event.getEntity() instanceof ServerPlayer player) {
      PowerActivation.deactivateAll(player);
    }
  }

  @SubscribeEvent
  public static void onFall(LivingFallEvent event) {
    SuperJumpBehavior.onFall(event);
    StrengthBehavior.onFall(event);
  }

  @SubscribeEvent
  public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
    if (event.getEntity() instanceof ServerPlayer player) {
      PowerActivation.deactivateAll(player);
      SuperJumpBehavior.clear(player);
      StrengthBehavior.clear(player);
      LaserEyes.clear(player);
      TimeRewind.clear(player);
      TimeRemnants.clear(player);
      SwarmForm.clear(player);
    }
  }

  @SubscribeEvent
  public static void onChangeDimension(
    PlayerEvent.PlayerChangedDimensionEvent event
  ) {
    if (event.getEntity() instanceof ServerPlayer player) {
      ModNetworking.syncPowers(player);
    }
  }

  @SubscribeEvent
  public static void onEntityInteract(
    PlayerInteractEvent.EntityInteract event
  ) {
    StrengthCarry.onEntityInteract(event);
  }

  // when someone comes into view, send them that player's powers (for visuals)
  @SubscribeEvent
  public static void onStartTracking(PlayerEvent.StartTracking event) {
    if (
      event.getTarget() instanceof Player target &&
      event.getEntity() instanceof ServerPlayer viewer
    ) {
      ModNetworking.sendIfSupported(
        viewer,
        ModNetworking.powersPayload(target)
      );
      ModNetworking.sendIfSupported(viewer, ModNetworking.swarmPayload(target));
    }
  }

  @SubscribeEvent
  public static void onRegisterCommands(RegisterCommandsEvent event) {
    PowerCommand.register(event.getDispatcher());
  }
}
