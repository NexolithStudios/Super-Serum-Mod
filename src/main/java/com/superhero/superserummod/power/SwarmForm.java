package com.superhero.superserummod.power;

import com.superhero.superserummod.network.ModNetworking;
import com.superhero.superserummod.power.SwarmState.Mode;
import com.superhero.superserummod.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Everything the Swarm does on the server: cube, climb, squeeze, transfer, smother and the protections.
 * The voxels themselves are drawn on the client (client/swarm).
 */
public final class SwarmForm {
  /** Cube, climbing blob and smothering all fit through a 1x1 hole */
  public static final EntityDimensions SMALL_SIZE = EntityDimensions.scalable(
    0.6f,
    0.6f
  ).withEyeHeight(0.4f);

  public static final double TRANSFER_RANGE = 50;
  private static final double SMOTHER_REACH = 4;
  private static final double SMOTHER_LEASH = 6;
  private static final float SMOTHER_DAMAGE = 2; // one heart
  private static final int SMOTHER_INTERVAL = 40; // every two seconds
  private static final int SQUEEZE_COOLDOWN = 10;
  private static final int NO_ROOM_MESSAGE_GAP = 40;
  private static final float EXHAUSTION = 0.02f;

  /** Client -> server actions (SwarmActionPayload) */
  public static final int ACTION_CLIMB = 0;
  public static final int ACTION_TRANSFER = 1;
  public static final int ACTION_SMOTHER = 2;
  public static final int ACTION_SQUEEZE = 3;

  private SwarmForm() {}

  // ---- state ----

  public static SwarmState state(Player player) {
    return player.getData(ModAttachments.SWARM);
  }

  /** Safe to call anywhere, even while the player is being built */
  public static Mode mode(Player player) {
    return player.hasData(ModAttachments.SWARM)
      ? player.getData(ModAttachments.SWARM).mode
      : Mode.BODY;
  }

  public static boolean isActive(Player player) {
    return (
      player.getData(ModAttachments.POWERS).isActive(Power.SWARM) &&
      !player.isSpectator()
    );
  }

  // ---- client actions ----

  public static void handleAction(
    ServerPlayer player,
    int action,
    int entityId,
    Direction dir
  ) {
    switch (action) {
      case ACTION_CLIMB -> toggleClimb(player);
      case ACTION_TRANSFER -> transfer(player);
      case ACTION_SMOTHER -> smother(player, entityId);
      case ACTION_SQUEEZE -> squeeze(player, dir);
      default -> {
      }
    }
  }

  /** Climb key: blob on, or back into a body */
  public static void toggleClimb(ServerPlayer player) {
    Mode mode = mode(player);
    if (mode == Mode.CLIMB) {
      tryReform(player, true);
    } else if (isActive(player) && (mode == Mode.BODY || mode == Mode.CUBE)) {
      set(player, Mode.CLIMB, -1, BlockPos.ZERO, 0);
      sound(player, SoundEvents.SLIME_SQUISH_SMALL, 1.4f);
    } else if (!isActive(player)) {
      say(player, "message.superserummod.swarm_needs_power");
    }
  }

  /** Transfer key (second press): fly to the block you're looking at */
  public static void transfer(ServerPlayer player) {
    if (!isActive(player) || mode(player) != Mode.BODY) {
      say(player, "message.superserummod.swarm_transfer_needs_body");
      return;
    }
    HitResult hit = player.pick(TRANSFER_RANGE, 1f, false);
    BlockPos dest =
      hit instanceof BlockHitResult block &&
      hit.getType() == HitResult.Type.BLOCK
        ? landingSpot(player, block.getBlockPos(), block.getDirection())
        : null;
    if (dest == null) {
      say(player, "message.superserummod.swarm_transfer_nowhere");
      return;
    }
    startTransfer(player, dest);
  }

  /** Also used by the GameTests */
  public static void startTransfer(ServerPlayer player, BlockPos dest) {
    double distance = Math.sqrt(player.blockPosition().distSqr(dest));
    int duration = 8 + (int) (distance * 0.5); // 50 blocks in about 1.6 s
    set(player, Mode.TRANSFER, -1, dest, duration);
    sound(player, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.8f);
  }

  /** Where a body can stand after flying at this block face, or null */
  public static BlockPos landingSpot(
    Player player,
    BlockPos hit,
    Direction face
  ) {
    Level level = player.level();
    BlockPos stand = hit.relative(face);
    for (
      int i = 0;
      i < 4 &&
      level
        .getBlockState(stand.below())
        .getCollisionShape(level, stand.below())
        .isEmpty();
      i++
    ) {
      stand = stand.below(); // hit a wall: slide down to the ground
    }
    if (
      level
        .getBlockState(stand.below())
        .getCollisionShape(level, stand.below())
        .isEmpty()
    ) {
      return null;
    }
    AABB box = player
      .getDimensions(Pose.STANDING)
      .makeBoundingBox(Vec3.atBottomCenterOf(stand))
      .deflate(1.0E-7);
    return level.noCollision(player, box) ? stand : null;
  }

  /** Left click on a mob (or again to let go) */
  public static void smother(ServerPlayer player, int entityId) {
    if (mode(player) == Mode.SMOTHER) {
      tryReform(player, true);
      return;
    }
    if (!isActive(player) || mode(player) != Mode.BODY) {
      return;
    }
    Entity entity = player.level().getEntity(entityId);
    if (
      !(entity instanceof Mob mob) ||
      !mob.isAlive() ||
      !canSmother(mob) ||
      player.distanceToSqr(mob) > SMOTHER_REACH * SMOTHER_REACH
    ) {
      say(player, "message.superserummod.swarm_smother_cant");
      return;
    }
    set(player, Mode.SMOTHER, mob.getId(), BlockPos.ZERO, 0);
    state(player).startTick = player.level().getGameTime();
    player.displayClientMessage(
      Component.translatable(
        "message.superserummod.swarm_smother_on",
        mob.getDisplayName()
      ),
      true
    );
    sound(player, SoundEvents.SLIME_SQUISH, 0.8f);
  }

  public static boolean canSmother(LivingEntity target) {
    return (
      !target.getType().is(Tags.EntityTypes.BOSSES) &&
      target.getType() != EntityType.WARDEN
    );
  }

  /** Walking into bars, a fence, a door, a slab... flows through to the other side */
  public static void squeeze(ServerPlayer player, Direction dir) {
    Mode mode = mode(player);
    if (
      !isActive(player) ||
      (mode != Mode.BODY && mode != Mode.CUBE) ||
      dir.getAxis().isVertical()
    ) {
      return;
    }
    SwarmState state = state(player);
    long now = player.level().getGameTime();
    if (now - state.lastSqueeze < SQUEEZE_COOLDOWN) {
      return;
    }
    Vec3 dest = squeezeTarget(player, dir);
    if (dest == null) {
      return;
    }
    state.lastSqueeze = now;
    player.connection.teleport(
      dest.x,
      dest.y,
      dest.z,
      player.getYRot(),
      player.getXRot()
    );
    sound(player, SoundEvents.AMETHYST_BLOCK_STEP, 1.6f);
  }

  /** Where squeezing in this direction would take the player, or null (both sides use this) */
  public static Vec3 squeezeTarget(Player player, Direction dir) {
    Level level = player.level();
    BlockPos feet = player.blockPosition();
    BlockPos front = feet.relative(dir);
    if (!isPartial(level, front) && !isPartial(level, front.above())) {
      return null;
    }
    Vec3 dest = Vec3.atBottomCenterOf(feet.relative(dir, 2));
    Vec3 shift = dest.subtract(player.position());
    AABB box = player
      .getBoundingBox()
      .move(shift.x, shift.y, shift.z)
      .deflate(1.0E-7);
    return level.noCollision(player, box) ? dest : null;
  }

  /** Solid, but not a full cube (bars, fences, doors, trapdoors, slabs, chests...) */
  public static boolean isPartial(Level level, BlockPos pos) {
    BlockState state = level.getBlockState(pos);
    return (
      !state.getCollisionShape(level, pos).isEmpty() &&
      !state.isCollisionShapeFullBlock(level, pos)
    );
  }

  // ---- ticking ----

  /** Server, every tick */
  public static void tick(ServerPlayer player) {
    SwarmState state = state(player);
    boolean active = isActive(player);
    if (state.mode != Mode.BODY) {
      player.resetFallDistance(); // the swarm never gets hurt by falling out of these forms
      player.causeFoodExhaustion(EXHAUSTION);
    }
    switch (state.mode) {
      case BODY -> {
        if (active && player.isShiftKeyDown()) {
          startCube(player);
        }
      }
      case CUBE -> {
        if (!active || !player.isShiftKeyDown()) {
          tryReform(player, false); // stays a cube in a 1-block tunnel until there's room
        }
      }
      case CLIMB -> {
        if (!active) {
          tryReform(player, false);
        }
      }
      case TRANSFER -> {
        if (
          !active ||
          player.level().getGameTime() - state.startTick >= state.duration
        ) {
          finishTransfer(player);
        }
      }
      case SMOTHER -> tickSmother(player, state, active);
    }
  }

  private static void startCube(ServerPlayer player) {
    if (player.getAbilities().flying || player.isPassenger()) {
      return;
    }
    set(player, Mode.CUBE, -1, BlockPos.ZERO, 0);
    sound(player, SoundEvents.AMETHYST_BLOCK_BREAK, 1.6f);
  }

  private static void finishTransfer(ServerPlayer player) {
    Vec3 dest = Vec3.atBottomCenterOf(state(player).pos);
    player.connection.teleport(
      dest.x,
      dest.y,
      dest.z,
      player.getYRot(),
      player.getXRot()
    );
    player.resetFallDistance();
    set(player, Mode.BODY, -1, BlockPos.ZERO, 0);
    sound(player, SoundEvents.AMETHYST_BLOCK_PLACE, 1.3f);
  }

  private static void tickSmother(
    ServerPlayer player,
    SwarmState state,
    boolean active
  ) {
    Entity entity = player.level().getEntity(state.target);
    if (
      !active ||
      !(entity instanceof LivingEntity target) ||
      !target.isAlive() ||
      player.distanceToSqr(target) > SMOTHER_LEASH * SMOTHER_LEASH
    ) {
      tryReform(player, false);
      return;
    }
    if (target instanceof Mob mob) {
      // can't move, can't fight back
      mob.getNavigation().stop();
      mob.setTarget(null);
      mob.setJumping(false);
      Vec3 motion = mob.getDeltaMovement();
      mob.setDeltaMovement(0, Math.min(motion.y, 0), 0);
    }
    long elapsed = player.level().getGameTime() - state.startTick;
    if (elapsed > 0 && elapsed % SMOTHER_INTERVAL == 0) {
      target.hurt(player.damageSources().playerAttack(player), SMOTHER_DAMAGE);
      if (!target.isAlive()) {
        tryReform(player, false);
      }
    }
  }

  /** Back into a body if there's room to stand */
  public static void tryReform(ServerPlayer player, boolean tellIfNoRoom) {
    if (mode(player) == Mode.BODY) {
      return;
    }
    if (mode(player) == Mode.TRANSFER) {
      finishTransfer(player);
      return;
    }
    if (hasRoom(player)) {
      set(player, Mode.BODY, -1, BlockPos.ZERO, 0);
      sound(player, SoundEvents.AMETHYST_BLOCK_PLACE, 1.3f);
      return;
    }
    SwarmState state = state(player);
    long now = player.level().getGameTime();
    if (tellIfNoRoom || now - state.lastNoRoomMessage >= NO_ROOM_MESSAGE_GAP) {
      state.lastNoRoomMessage = now;
      say(player, "message.superserummod.swarm_no_room");
    }
    if (state.mode == Mode.SMOTHER) {
      set(player, Mode.CUBE, -1, BlockPos.ZERO, 0); // let go of the mob, wait as a cube
    }
  }

  static boolean hasRoom(Player player) {
    AABB standing = player
      .getDimensions(Pose.STANDING)
      .makeBoundingBox(player.position())
      .deflate(1.0E-7);
    return player.level().noCollision(player, standing);
  }

  /** Swarm switched off */
  public static void onPowerOff(ServerPlayer player) {
    tryReform(player, true);
  }

  /** Logout: back to a body right away, room or not */
  public static void clear(ServerPlayer player) {
    if (mode(player) != Mode.BODY) {
      set(player, Mode.BODY, -1, BlockPos.ZERO, 0);
    }
  }

  private static void set(
    ServerPlayer player,
    Mode mode,
    int target,
    BlockPos pos,
    int duration
  ) {
    SwarmState state = state(player);
    state.mode = mode;
    state.target = target;
    state.pos = pos;
    state.duration = duration;
    state.startTick = player.level().getGameTime();
    player.refreshDimensions();
    ModNetworking.syncSwarm(player);
  }

  private static void sound(
    ServerPlayer player,
    SoundEvent sound,
    float pitch
  ) {
    player
      .level()
      .playSound(
        null,
        player.getX(),
        player.getY(),
        player.getZ(),
        sound,
        SoundSource.PLAYERS,
        0.8f,
        pitch
      );
  }

  private static void say(ServerPlayer player, String key) {
    player.displayClientMessage(Component.translatable(key), true);
  }

  // ---- protections ----

  /** Projectiles fly straight through a swarm (both sides) */
  public static void onProjectileImpact(ProjectileImpactEvent event) {
    if (
      event.getRayTraceResult() instanceof EntityHitResult hit &&
      hit.getEntity() instanceof Player player &&
      isActive(player)
    ) {
      event.setCanceled(true);
    }
  }

  public static void onIncomingDamage(
    ServerPlayer player,
    LivingIncomingDamageEvent event
  ) {
    if (!isActive(player)) {
      return;
    }
    DamageSource source = event.getSource();
    if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
      return; // void, /kill
    }
    SwarmState state = state(player);
    if (state.mode == Mode.TRANSFER) {
      event.setCanceled(true); // nothing to hit mid-flight
      return;
    }
    if (
      state.mode == Mode.SMOTHER &&
      source.getEntity() != null &&
      source.getEntity().getId() == state.target
    ) {
      event.setCanceled(true); // the smothered mob can't fight back
      return;
    }
    if (source.is(DamageTypeTags.IS_PROJECTILE)) {
      event.setCanceled(true);
      return;
    }
    if (source.is(DamageTypeTags.IS_FALL)) {
      event.setAmount(event.getAmount() * 0.5f); // cushioned
    }
  }

  /** Falls and explosions never kill a swarm: it always keeps half a heart */
  public static void onDamage(
    ServerPlayer player,
    LivingDamageEvent.Pre event
  ) {
    if (!isActive(player)) {
      return;
    }
    DamageSource source = event.getSource();
    boolean explosion = source.is(DamageTypeTags.IS_EXPLOSION);
    if (explosion || source.is(DamageTypeTags.IS_FALL)) {
      float max = Math.max(0f, player.getHealth() - 1f);
      if (event.getNewDamage() > max) {
        event.setNewDamage(max);
      }
    }
    if (explosion && player.level() instanceof ServerLevel) {
      ModNetworking.sendSwarmBurst(player); // the body bursts and builds itself up again
    }
  }

  /** Both sides */
  public static void onEntitySize(EntityEvent.Size event) {
    if (event.getEntity() instanceof Player player && mode(player).small()) {
      event.setNewSize(SMALL_SIZE);
    }
  }
}
