package com.superhero.superserummod.entity;

import com.superhero.superserummod.registry.ModEntities;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A standing ring portal that opens, stays for a while, then snaps shut */
public class TimePortal extends Entity {
  public static final float RADIUS = 1.25f;
  public static final int OPEN_TICKS = 8;
  public static final int CLOSE_TICKS = 6;

  private static final EntityDataAccessor<Integer> LIFE =
    SynchedEntityData.defineId(TimePortal.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<Boolean> EVIL =
    SynchedEntityData.defineId(TimePortal.class, EntityDataSerializers.BOOLEAN);
  private static final EntityDataAccessor<Integer> LINK =
    SynchedEntityData.defineId(TimePortal.class, EntityDataSerializers.INT);

  public TimePortal(EntityType<? extends TimePortal> type, Level level) {
    super(type, level);
    noPhysics = true;
    setNoGravity(true);
  }

  /** Opens a portal standing at pos, facing yaw, for life ticks */
  @Nullable
  public static TimePortal open(
    ServerLevel level,
    Vec3 pos,
    float yaw,
    int life,
    boolean evil
  ) {
    TimePortal portal = ModEntities.TIME_PORTAL.get().create(level);
    if (portal == null) {
      return null;
    }
    portal.moveTo(pos.x, pos.y, pos.z, yaw, 0);
    portal.entityData.set(LIFE, Math.max(life, OPEN_TICKS + CLOSE_TICKS));
    portal.entityData.set(EVIL, evil);
    level.addFreshEntity(portal);
    double y = pos.y + RADIUS;
    level.playSound(
      null,
      pos.x,
      y,
      pos.z,
      SoundEvents.BEACON_ACTIVATE,
      SoundSource.PLAYERS,
      1f,
      1.6f
    );
    level.playSound(
      null,
      pos.x,
      y,
      pos.z,
      SoundEvents.TRIDENT_THUNDER.value(),
      SoundSource.PLAYERS,
      0.3f,
      1.8f
    );
    return portal;
  }

  @Override
  protected void defineSynchedData(SynchedEntityData.Builder builder) {
    builder.define(LIFE, 40);
    builder.define(EVIL, false);
    builder.define(LINK, -1);
  }

  public static void link(TimePortal a, TimePortal b) {
    a.entityData.set(LINK, b.getId());
    b.entityData.set(LINK, a.getId());
  }

  public int life() {
    return entityData.get(LIFE);
  }

  public boolean isEvil() {
    return entityData.get(EVIL);
  }

  public int link() {
    return entityData.get(LINK);
  }

  /** Start closing now (if it wasn't about to anyway) */
  public void closeSoon() {
    int closeAt = tickCount + CLOSE_TICKS;
    if (closeAt < life()) {
      entityData.set(LIFE, closeAt);
    }
  }

  @Override
  public void tick() {
    super.tick();
    if (level().isClientSide) {
      if (random.nextInt(2) == 0 && openness(0) > 0.5f) {
        float angle = random.nextFloat() * Mth.TWO_PI;
        Vec3 p = rimPoint(angle);
        level().addParticle(
          ParticleTypes.ELECTRIC_SPARK,
          p.x,
          p.y,
          p.z,
          0,
          0,
          0
        );
      }
      return;
    }
    int life = life();
    if (tickCount == life - CLOSE_TICKS) {
      level().playSound(
        null,
        getX(),
        getY() + RADIUS,
        getZ(),
        SoundEvents.BEACON_DEACTIVATE,
        SoundSource.PLAYERS,
        1f,
        1.8f
      );
    }
    if (tickCount >= life) {
      discard();
    }
  }

  /** 0 = shut, 1 = fully open (overshoots a little while popping open) */
  public float openness(float partialTick) {
    float t = tickCount + partialTick;
    float life = life();
    if (t >= life) {
      return 0;
    }
    if (t > life - CLOSE_TICKS) {
      return (life - t) / CLOSE_TICKS;
    }
    if (t < OPEN_TICKS) {
      return easeOutBack(t / OPEN_TICKS);
    }
    return 1;
  }

  private static float easeOutBack(float x) {
    float c1 = 1.70158f;
    float c3 = c1 + 1;
    float k = x - 1;
    return 1 + c3 * k * k * k + c1 * k * k;
  }

  public Vec3 center() {
    return position().add(0, RADIUS, 0);
  }

  public Vec3 facing() {
    return Vec3.directionFromRotation(0, getYRot());
  }

  /** World position of a point on the rim, the same rotation the renderer uses */
  public Vec3 rimPoint(float angle) {
    float yaw = getYRot() * Mth.DEG_TO_RAD;
    float lx = Mth.cos(angle) * RADIUS;
    float ly = Mth.sin(angle) * RADIUS;
    return center().add(lx * Mth.cos(yaw), ly, lx * Mth.sin(yaw));
  }

  @Override
  protected void readAdditionalSaveData(CompoundTag tag) {}

  @Override
  protected void addAdditionalSaveData(CompoundTag tag) {}

  @Override
  public boolean shouldBeSaved() {
    return false;
  }
}
