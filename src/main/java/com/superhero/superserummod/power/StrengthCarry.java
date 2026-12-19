package com.superhero.superserummod.power;

import com.superhero.superserummod.registry.ModAttachments;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Super Strength: lift a mob over your head and throw it */
public final class StrengthCarry {
  private static final double THROW_SPEED = 2.0;
  private static final float IMPACT_DAMAGE = 6f;
  private static final int MAX_FLIGHT_TICKS = 100;

  private record Thrown(ServerPlayer thrower, int ticks) {}

  /** Mobs flying after a throw (not saved) */
  private static final Map<LivingEntity, Thrown> THROWN = new WeakHashMap<>();

  private StrengthCarry() {}

  public static boolean canPickUp(Player player, Entity target) {
    return (
      player.getMainHandItem().isEmpty() &&
      player.getData(ModAttachments.POWERS).isActive(Power.SUPER_STRENGTH) &&
      !player.isVehicle() &&
      target instanceof LivingEntity &&
      !(target instanceof Player) &&
      target.isAlive() &&
      !target.isPassenger() &&
      !target.isVehicle() &&
      !target.getType().is(Tags.EntityTypes.BOSSES) &&
      target.getBbWidth() <= 2.0f
    );
  }

  /** @return true if the mob is now carried */
  public static boolean tryPickUp(ServerPlayer player, Entity target) {
    if (!canPickUp(player, target) || !target.startRiding(player, true)) {
      return false;
    }
    player
      .serverLevel()
      .playSound(
        null,
        player.getX(),
        player.getY(),
        player.getZ(),
        SoundEvents.ARMOR_EQUIP_IRON.value(),
        SoundSource.PLAYERS,
        1f,
        0.6f
      );
    return true;
  }

  /** Called from PowerEvents, on both sides so the client doesn't also interact */
  public static void onEntityInteract(
    PlayerInteractEvent.EntityInteract event
  ) {
    Player player = event.getEntity();
    var powers = player.getData(ModAttachments.POWERS);
    if (
      event.getHand() == InteractionHand.MAIN_HAND &&
      !player.level().isClientSide &&
      powers.has(Power.SUPER_STRENGTH) &&
      !powers.isActive(Power.SUPER_STRENGTH) &&
      player.getMainHandItem().isEmpty() &&
      event.getTarget() instanceof LivingEntity
    ) {
      player.displayClientMessage(
        Component.translatable("message.superserummod.strength_off"),
        true
      );
    }
    if (
      event.getHand() != InteractionHand.MAIN_HAND ||
      !canPickUp(player, event.getTarget())
    ) {
      return;
    }
    if (player instanceof ServerPlayer serverPlayer) {
      tryPickUp(serverPlayer, event.getTarget());
    }
    event.setCancellationResult(InteractionResult.SUCCESS);
    event.setCanceled(true);
  }

  /** Called from ThrowPayload */
  public static void throwCarried(ServerPlayer player) {
    if (
      !player.getData(ModAttachments.POWERS).isActive(Power.SUPER_STRENGTH) ||
      !(player.getFirstPassenger() instanceof LivingEntity carried)
    ) {
      return;
    }
    carried.stopRiding();
    Vec3 look = player.getLookAngle();
    Vec3 start = player
      .getEyePosition()
      .add(look.scale(1.2))
      .subtract(0, carried.getBbHeight() / 2, 0);
    carried.setPos(start);
    carried.setDeltaMovement(look.scale(THROW_SPEED).add(0, 0.25, 0));
    carried.hurtMarked = true;
    THROWN.put(carried, new Thrown(player, 0));
    player.swing(InteractionHand.MAIN_HAND, true);
    player
      .serverLevel()
      .playSound(
        null,
        player.getX(),
        player.getY(),
        player.getZ(),
        SoundEvents.PLAYER_ATTACK_STRONG,
        SoundSource.PLAYERS,
        1f,
        0.6f
      );
  }

  /** Called every server tick: thrown mobs hurt when they hit something */
  public static void tick() {
    Iterator<Map.Entry<LivingEntity, Thrown>> it = THROWN.entrySet().iterator();
    while (it.hasNext()) {
      Map.Entry<LivingEntity, Thrown> entry = it.next();
      LivingEntity mob = entry.getKey();
      Thrown thrown = entry.getValue();
      if (
        !mob.isAlive() ||
        thrown.ticks() > MAX_FLIGHT_TICKS ||
        !(mob.level() instanceof ServerLevel level)
      ) {
        it.remove();
        continue;
      }
      entry.setValue(new Thrown(thrown.thrower(), thrown.ticks() + 1));
      if (thrown.ticks() < 2) {
        continue; // give it a moment to leave the player's hands
      }

      boolean hit = false;
      for (LivingEntity other : level.getEntitiesOfClass(
        LivingEntity.class,
        mob.getBoundingBox().inflate(0.3),
        e -> e != mob && e != thrown.thrower() && e.isAlive()
      )) {
        other.hurt(
          thrown.thrower().damageSources().playerAttack(thrown.thrower()),
          IMPACT_DAMAGE
        );
        Vec3 push = mob.getDeltaMovement().multiply(0.6, 0, 0.6);
        other.push(push.x, 0.3, push.z);
        other.hurtMarked = true;
        hit = true;
      }
      if (hit || mob.horizontalCollision || mob.onGround()) {
        mob.hurt(
          thrown.thrower().damageSources().playerAttack(thrown.thrower()),
          IMPACT_DAMAGE
        );
        level.sendParticles(
          ParticleTypes.EXPLOSION,
          mob.getX(),
          mob.getY() + mob.getBbHeight() / 2,
          mob.getZ(),
          1,
          0,
          0,
          0,
          0
        );
        it.remove();
      }
    }
  }

  /** Keep the carried mob turned the same way the client draws it */
  public static void tickCarrier(ServerPlayer player) {
    if (player.getFirstPassenger() instanceof LivingEntity mob) {
      float yaw = player.yBodyRot + CarryPose.of(mob).yawOffset();
      mob.setYRot(yaw);
      mob.setYBodyRot(yaw);
      mob.setYHeadRot(yaw);
      mob.setXRot(0);
    }
  }
}
