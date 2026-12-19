package com.superhero.superserummod.power;

import com.superhero.superserummod.registry.ModAttachments;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Super Speed passives that switch on by themselves when you're going fast enough */
public final class SpeedPassives {
  // blocks per tick (1 b/t = 20 m/s)
  public static final double WATER_RUN_SPEED = 0.5;
  public static final double LAVA_RUN_SPEED = 0.9;
  public static final int LAVA_RUN_LEVEL = 6;
  public static final double RAM_SPEED = 0.8;
  private static final double RAM_DAMAGE = 5.0; // damage per b/t of speed
  private static final double DODGE_MIN_SPEED = 0.3;
  private static final double DODGE_PER_LEVEL = 0.05;

  private SpeedPassives() {}

  public static boolean isSpeeding(Player player) {
    return (
      player.getData(ModAttachments.POWERS).isActive(Power.SUPER_SPEED) &&
      !player.isSpectator()
    );
  }

  /** Server: the client's movement. Client: our own velocity. Same idea on both sides. */
  private static double horizontalSpeed(Player player) {
    return player.getKnownMovement().horizontalDistance();
  }

  // ---- water running (called from LivingEntityMixin) ----

  public static boolean canRunOnFluid(Player player, FluidState fluid) {
    if (!isSpeeding(player) || player.isShiftKeyDown()) {
      // sneak to dive in
      return false;
    }
    if (fluid.is(FluidTags.WATER)) {
      return horizontalSpeed(player) >= WATER_RUN_SPEED;
    }
    return fluid.is(FluidTags.LAVA) && isLavaRunning(player);
  }

  /** Fast enough (and high enough level) to cross lava without burning */
  public static boolean isLavaRunning(Player player) {
    return (
      isSpeeding(player) &&
      player.getData(ModAttachments.POWERS).speedLevel() >= LAVA_RUN_LEVEL &&
      horizontalSpeed(player) >= LAVA_RUN_SPEED
    );
  }

  /** Lava, fire and burning can't touch you while you're lava running */
  public static void blockFire(
    ServerPlayer player,
    LivingIncomingDamageEvent event
  ) {
    if (event.getSource().is(DamageTypeTags.IS_FIRE) && isLavaRunning(player)) {
      event.setCanceled(true);
      player.clearFire(); // touching lava lights you before it hurts you
    }
  }

  // ---- speed damage (server, every tick while Super Speed is on) ----

  public static void ram(ServerPlayer player) {
    Vec3 motion = player.getKnownMovement();
    double speed = motion.horizontalDistance();
    if (speed < RAM_SPEED) {
      return;
    }
    // everything along the path we just ran, not just where we ended up
    AABB path = player
      .getBoundingBox()
      .expandTowards(motion.scale(-1))
      .inflate(0.2);
    Vec3 dir = new Vec3(motion.x, 0, motion.z).normalize();

    for (LivingEntity target : player
      .level()
      .getEntitiesOfClass(
        LivingEntity.class,
        path,
        e ->
          e != player &&
          e.isAlive() &&
          !e.isSpectator() &&
          !player.isAlliedTo(e) &&
          !(e instanceof TamableAnimal pet && pet.isOwnedBy(player))
      )) {
      float damage = (float) (speed * RAM_DAMAGE);
      if (target.hurt(player.damageSources().playerAttack(player), damage)) {
        target.knockback(Math.min(speed * 0.8, 3.0), -dir.x, -dir.z);
        player
          .level()
          .playSound(
            null,
            target.getX(),
            target.getY(),
            target.getZ(),
            SoundEvents.PLAYER_ATTACK_KNOCKBACK,
            SoundSource.PLAYERS,
            1f,
            1.2f
          );
      }
    }
  }

  // ---- auto-dodge ----

  public static void tryDodge(
    ServerPlayer player,
    LivingIncomingDamageEvent event
  ) {
    DamageSource source = event.getSource();
    boolean dodgeable =
      source.is(DamageTypeTags.IS_PROJECTILE) ||
      source.getDirectEntity() instanceof LivingEntity;
    if (
      !isSpeeding(player) ||
      !dodgeable ||
      source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) ||
      horizontalSpeed(player) < DODGE_MIN_SPEED
    ) {
      return;
    }
    int level = player.getData(ModAttachments.POWERS).speedLevel();
    if (player.getRandom().nextDouble() >= level * DODGE_PER_LEVEL) {
      return;
    }

    event.setCanceled(true);

    // sidestep away from the hit
    Vec3 from =
      source.getSourcePosition() != null
        ? source.getSourcePosition()
        : player.position();
    Vec3 toward = player.position().subtract(from);
    Vec3 side = new Vec3(-toward.z, 0, toward.x)
      .normalize()
      .scale(player.getRandom().nextBoolean() ? 0.8 : -0.8);
    player.setDeltaMovement(player.getDeltaMovement().add(side));
    player.hurtMarked = true; // sends the new velocity to the client

    player
      .serverLevel()
      .sendParticles(
        ParticleTypes.CLOUD,
        player.getX(),
        player.getY() + 1,
        player.getZ(),
        6,
        0.3,
        0.5,
        0.3,
        0.02
      );
    player
      .level()
      .playSound(
        null,
        player.getX(),
        player.getY(),
        player.getZ(),
        SoundEvents.PLAYER_ATTACK_NODAMAGE,
        SoundSource.PLAYERS,
        1f,
        1.5f
      );
  }
}
