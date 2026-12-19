package com.superhero.superserummod.power;

import com.superhero.superserummod.registry.ModAttachments;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.Tags;

/** Laser Eyes: aiming, damage, melting weak blocks and overheating */
public final class LaserEyes {
  public static final double RANGE = 32;
  private static final int HURT_EVERY = 10; // ticks
  private static final float DAMAGE = 4f;
  private static final int MELT_TICKS = 20;

  /** 0 = cool, 1 = overheated. Fills in 5 s of firing, cools in 3 s; overheated until fully cool */
  public static final class Heat {
    public static final float HEAT_PER_TICK = 1 / 100f;
    public static final float COOL_PER_TICK = 1 / 60f;
    public float value;
    public boolean overheated;

    public void tick(boolean firing) {
      if (firing && !overheated) {
        value = Math.min(1f, value + HEAT_PER_TICK);
        if (value >= 1f) {
          overheated = true;
        }
      } else {
        value = Math.max(0f, value - COOL_PER_TICK);
        if (value <= 0f) {
          overheated = false;
        }
      }
    }
  }

  public record Hit(
    Vec3 end,
    @Nullable LivingEntity entity,
    @Nullable BlockPos block
  ) {}

  private static final class Beam {
    int ticks;
    BlockPos target;
    int progress;
  }

  // server only (the client keeps its own Heat in LaserRenderer)
  private static final Map<UUID, Heat> HEAT = new HashMap<>();
  private static final Map<UUID, Beam> BEAMS = new HashMap<>();

  private LaserEyes() {}

  /** Where the beam lands. Used by the server to hit things and by the client to draw it */
  public static Hit trace(Player player, float partial) {
    Vec3 eye = player.getEyePosition(partial);
    Vec3 end = eye.add(player.getViewVector(partial).scale(RANGE));
    // normal collision, so phasing can't fire through walls
    BlockHitResult blockHit = player
      .level()
      .clip(
        new ClipContext(
          eye,
          end,
          ClipContext.Block.COLLIDER,
          ClipContext.Fluid.NONE,
          CollisionContext.empty()
        )
      );
    Vec3 stop = blockHit.getLocation();

    EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
      player,
      eye,
      stop,
      player.getBoundingBox().expandTowards(stop.subtract(eye)).inflate(1.0),
      e ->
        e instanceof LivingEntity &&
        e.isAlive() &&
        !e.isSpectator() &&
        e.getVehicle() != player,
      eye.distanceToSqr(stop)
    );
    if (entityHit != null) {
      return new Hit(
        entityHit.getLocation(),
        (LivingEntity) entityHit.getEntity(),
        null
      );
    }
    return new Hit(
      stop,
      null,
      blockHit.getType() == HitResult.Type.BLOCK ? blockHit.getBlockPos() : null
    );
  }

  /** One tick of firing, from LaserEyesBehavior.tickServer */
  public static void fire(ServerPlayer player) {
    ServerLevel level = player.serverLevel();
    Beam beam = BEAMS.computeIfAbsent(player.getUUID(), id -> new Beam());
    Hit hit = trace(player, 1f);

    if (hit.entity() != null) {
      stopMelting(level, player, beam);
      if (
        beam.ticks % HURT_EVERY == 0 &&
        hit.entity().hurt(player.damageSources().playerAttack(player), DAMAGE)
      ) {
        hit.entity().igniteForSeconds(3);
      }
    } else if (hit.block() != null) {
      melt(level, player, beam, hit.block());
    } else {
      stopMelting(level, player, beam);
    }
    if (beam.ticks % 3 == 0) {
      Vec3 end = hit.end();
      level.sendParticles(
        ParticleTypes.SMALL_FLAME,
        end.x,
        end.y,
        end.z,
        2,
        0.05,
        0.05,
        0.05,
        0.01
      );
    }
    beam.ticks++;
  }

  private static boolean isWeak(BlockState state) {
    return (
      state.is(Tags.Blocks.GLASS_BLOCKS) ||
      state.is(Tags.Blocks.GLASS_PANES) ||
      state.is(BlockTags.LEAVES) ||
      state.is(BlockTags.ICE)
    );
  }

  private static void melt(
    ServerLevel level,
    ServerPlayer player,
    Beam beam,
    BlockPos pos
  ) {
    BlockState state = level.getBlockState(pos);
    if (
      !isWeak(state) || !player.mayBuild() || !level.mayInteract(player, pos)
    ) {
      stopMelting(level, player, beam);
      return;
    }
    if (!pos.equals(beam.target)) {
      stopMelting(level, player, beam);
      beam.target = pos.immutable();
    }
    beam.progress++;
    level.destroyBlockProgress(
      breakerId(player),
      pos,
      Math.min(9, (beam.progress * 10) / MELT_TICKS)
    );
    if (beam.progress >= MELT_TICKS) {
      // lets claim / protection mods say no
      if (
        !CommonHooks.fireBlockBreak(
          level,
          player.gameMode.getGameModeForPlayer(),
          player,
          pos,
          state
        ).isCanceled()
      ) {
        level.destroyBlock(pos, false, player);
      }
      stopMelting(level, player, beam);
    }
  }

  private static void stopMelting(
    ServerLevel level,
    ServerPlayer player,
    Beam beam
  ) {
    if (beam.target != null) {
      level.destroyBlockProgress(breakerId(player), beam.target, -1);
    }
    beam.target = null;
    beam.progress = 0;
  }

  /** Our own crack id, so it doesn't clash with the player's normal mining */
  private static int breakerId(ServerPlayer player) {
    return -1 - player.getId();
  }

  /** Called when the beam switches off */
  public static void stop(ServerPlayer player) {
    Beam beam = BEAMS.remove(player.getUUID());
    if (beam != null) {
      stopMelting(player.serverLevel(), player, beam);
    }
  }

  public static boolean isOverheated(Player player) {
    Heat heat = HEAT.get(player.getUUID());
    return heat != null && heat.overheated;
  }

  /** Every player tick: heat up while firing, cool down otherwise, overheat at full */
  public static void tick(ServerPlayer player) {
    PlayerPowers powers = player.getData(ModAttachments.POWERS);
    if (!powers.has(Power.LASER_EYES)) {
      HEAT.remove(player.getUUID());
      return;
    }
    Heat heat = HEAT.computeIfAbsent(player.getUUID(), id -> new Heat());
    boolean firing = powers.isActive(Power.LASER_EYES);
    heat.tick(firing);
    if (firing && heat.overheated) {
      PowerActivation.setActive(player, Power.LASER_EYES, false);
      player.displayClientMessage(
        Component.translatable("message.superserummod.laser_overheated"),
        true
      );
      player
        .serverLevel()
        .playSound(
          null,
          player.getX(),
          player.getY(),
          player.getZ(),
          SoundEvents.FIRE_EXTINGUISH,
          SoundSource.PLAYERS,
          0.8f,
          1.2f
        );
    }
  }

  public static void clear(ServerPlayer player) {
    stop(player);
    HEAT.remove(player.getUUID());
  }
}
