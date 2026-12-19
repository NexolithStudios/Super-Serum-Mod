package com.superhero.superserummod.entity;

import com.superhero.superserummod.power.TimeRemnants;
import com.superhero.superserummod.registry.ModItems;
import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A copy of a speedster pulled from a few seconds in the future */
public class TimeRemnant extends PathfinderMob {
  public static final int LIFETIME = 1200; // 60 s
  private static final double DEFEND_RANGE = 16;

  // scripted sequences
  public static final int PORTAL_OPEN = TimePortal.OPEN_TICKS;
  public static final int WAVE_TICKS = 24;
  public static final double RUN_SPEED = 0.45;
  public static final double WALK_SPEED = 0.21;
  public static final double SWITCH_PORTAL_DIST = 1.5;
  public static final int SWITCH_WALK_START = 6;
  public static final int SWITCH_SWAP = 13;
  public static final int SWITCH_END = 21;

  public enum Mode {
    FOLLOW,
    GO_TO,
    ATTACK,
    DEFEND,
  }

  public enum Script {
    NONE,
    ENTER,
    EXIT,
    SWITCH,
  }

  private static final EntityDataAccessor<Optional<UUID>> OWNER =
    SynchedEntityData.defineId(
      TimeRemnant.class,
      EntityDataSerializers.OPTIONAL_UUID
    );
  private static final EntityDataAccessor<Byte> MODE =
    SynchedEntityData.defineId(TimeRemnant.class, EntityDataSerializers.BYTE);
  private static final EntityDataAccessor<Byte> SCRIPT =
    SynchedEntityData.defineId(TimeRemnant.class, EntityDataSerializers.BYTE);
  private static final EntityDataAccessor<Boolean> EVIL =
    SynchedEntityData.defineId(
      TimeRemnant.class,
      EntityDataSerializers.BOOLEAN
    );
  private static final double EVIL_HEALTH = 30;

  private int age;

  @Nullable
  private BlockPos goToPos;

  // script state (server)
  private int scriptAge;
  private float scriptYaw;
  private float scriptSwapYaw;
  private Vec3 scriptGoal = Vec3.ZERO;

  @Nullable
  private TimePortal scriptPortal;

  // script start as the client saw it
  private int clientScriptStart;

  public TimeRemnant(EntityType<? extends TimeRemnant> type, Level level) {
    super(type, level);
    setPersistenceRequired();
  }

  public static AttributeSupplier.Builder createAttributes() {
    return Mob.createMobAttributes()
      .add(Attributes.MAX_HEALTH, 20)
      .add(Attributes.MOVEMENT_SPEED, 0.35)
      .add(Attributes.ATTACK_DAMAGE, 4)
      .add(Attributes.FOLLOW_RANGE, 48);
  }

  @Override
  protected void defineSynchedData(SynchedEntityData.Builder builder) {
    super.defineSynchedData(builder);
    builder.define(OWNER, Optional.empty());
    builder.define(MODE, (byte) Mode.FOLLOW.ordinal());
    builder.define(SCRIPT, (byte) Script.NONE.ordinal());
    builder.define(EVIL, false);
  }

  @Override
  protected void registerGoals() {
    goalSelector.addGoal(0, new FloatGoal(this));
    goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.6, true));
    goalSelector.addGoal(2, new GoToGoal(this));
    goalSelector.addGoal(3, new FollowSummonerGoal(this));
    goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8f));
    goalSelector.addGoal(5, new RandomLookAroundGoal(this));
    targetSelector.addGoal(1, new HurtByTargetGoal(this));
  }

  // ---- owner ----

  @Nullable
  public UUID getOwnerUUID() {
    return entityData.get(OWNER).orElse(null);
  }

  public void setOwner(UUID owner) {
    entityData.set(OWNER, Optional.of(owner));
  }

  @Nullable
  public Player getOwner() {
    UUID id = getOwnerUUID();
    return id == null ? null : level().getPlayerByUUID(id);
  }

  public boolean isEvil() {
    return entityData.get(EVIL);
  }

  public void setEvil(boolean evil) {
    entityData.set(EVIL, evil);
    if (evil) {
      getAttribute(Attributes.MAX_HEALTH).setBaseValue(EVIL_HEALTH);
      setHealth((float) EVIL_HEALTH);
    }
  }

  @Override
  protected Component getTypeName() {
    return isEvil()
      ? Component.translatable("entity.superserummod.evil_time_remnant")
      : super.getTypeName();
  }

  // ---- commands ----

  public Mode mode() {
    Mode[] all = Mode.values();
    int i = entityData.get(MODE);
    return i >= 0 && i < all.length ? all[i] : Mode.FOLLOW;
  }

  private void setMode(Mode mode) {
    entityData.set(MODE, (byte) mode.ordinal());
  }

  public void follow() {
    setTarget(null);
    goToPos = null;
    setMode(Mode.FOLLOW);
  }

  public void defend() {
    setTarget(null);
    goToPos = null;
    setMode(Mode.DEFEND);
  }

  public void goTo(BlockPos pos) {
    setTarget(null);
    goToPos = pos;
    setMode(Mode.GO_TO);
  }

  public void attack(LivingEntity target) {
    goToPos = null;
    setMode(Mode.ATTACK);
    setTarget(target);
  }

  // ---- scripts ----

  public Script script() {
    Script[] all = Script.values();
    int i = entityData.get(SCRIPT);
    return i >= 0 && i < all.length ? all[i] : Script.NONE;
  }

  /** Ticks since the current script started (smooth on the client) */
  public float scriptAge(float partialTick) {
    return level().isClientSide
      ? tickCount - clientScriptStart + partialTick
      : scriptAge;
  }

  private void setScript(Script script) {
    entityData.set(SCRIPT, (byte) script.ordinal());
    scriptAge = 0;
    boolean locked = script != Script.NONE;
    for (Goal.Flag flag : Goal.Flag.values()) {
      if (locked) {
        goalSelector.disableControlFlag(flag);
        targetSelector.disableControlFlag(flag);
      } else {
        goalSelector.enableControlFlag(flag);
        targetSelector.enableControlFlag(flag);
      }
    }
    if (locked) {
      getNavigation().stop();
      setTarget(null);
    } else {
      setSprinting(false);
      stopMoving();
    }
  }

  @Override
  public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
    super.onSyncedDataUpdated(key);
    if (SCRIPT.equals(key)) {
      clientScriptStart = tickCount;
    }
  }

  /** Sprint out of the portal to the spot beside the owner */
  public void startEnter(Vec3 spot, float yaw, @Nullable TimePortal portal) {
    setScript(Script.ENTER);
    scriptGoal = spot;
    scriptYaw = yaw;
    scriptPortal = portal;
    face(yaw);
  }

  /** Wave goodbye, then run into a portal */
  public void startExit() {
    if (script() == Script.NONE) {
      setScript(Script.EXIT);
    }
  }

  /** Walk forward into a portal, come out of the owner's at swapTo facing swapYaw */
  public void startSwitch(float walkYaw, Vec3 swapTo, float swapYaw) {
    setScript(Script.SWITCH);
    scriptYaw = walkYaw;
    scriptGoal = swapTo;
    scriptSwapYaw = swapYaw;
    face(walkYaw);
  }

  private void tickScript(Player owner) {
    switch (script()) {
      case ENTER -> {
        face(scriptYaw);
        if (scriptAge < PORTAL_OPEN) {
          stopMoving(); // hidden while the portal opens
          return;
        }
        setSprinting(true);
        if (scriptAge == PORTAL_OPEN + 4 && scriptPortal != null) {
          scriptPortal.closeSoon(); // it's through
        }
        if (!runToward(scriptGoal, RUN_SPEED) || scriptAge > PORTAL_OPEN + 40) {
          closePortal();
          setScript(Script.NONE);
        }
      }
      case EXIT -> {
        if (scriptAge < WAVE_TICKS) {
          stopMoving();
          faceToward(owner.position());
        } else if (scriptAge == WAVE_TICKS) {
          float yaw = getYRot() + 180;
          face(yaw);
          scriptYaw = yaw;
          Vec3 dir = Vec3.directionFromRotation(0, yaw);
          double distance = clearDistance(dir, 3);
          scriptGoal = position().add(dir.scale(distance + 0.6));
          if (level() instanceof ServerLevel server) {
            scriptPortal = TimePortal.open(
              server,
              position().add(dir.scale(distance)),
              yaw,
              60,
              isEvil()
            );
          }
        } else if (scriptAge < WAVE_TICKS + PORTAL_OPEN) {
          face(scriptYaw);
          stopMoving();
        } else {
          face(scriptYaw);
          setSprinting(true);
          if (
            !runToward(scriptGoal, RUN_SPEED) ||
            scriptAge > WAVE_TICKS + PORTAL_OPEN + 30
          ) {
            closePortal();
            TimeRemnants.leave(this);
          }
        }
      }
      case SWITCH -> {
        if (scriptAge == SWITCH_SWAP) {
          moveTo(scriptGoal.x, scriptGoal.y, scriptGoal.z, scriptSwapYaw, 0);
          scriptYaw = scriptSwapYaw;
        }
        face(scriptYaw);
        if (scriptAge >= SWITCH_WALK_START && scriptAge < SWITCH_END) {
          Vec3 step = Vec3.directionFromRotation(0, scriptYaw).scale(
            WALK_SPEED
          );
          setDeltaMovement(step.x, getDeltaMovement().y, step.z);
        } else {
          stopMoving();
        }
        if (scriptAge >= SWITCH_END) {
          setScript(Script.NONE);
        }
      }
      default -> {
      }
    }
  }

  private void closePortal() {
    if (scriptPortal != null) {
      scriptPortal.closeSoon();
      scriptPortal = null;
    }
  }

  /** Move toward goal (horizontally); false once there */
  private boolean runToward(Vec3 goal, double speed) {
    double dx = goal.x - getX();
    double dz = goal.z - getZ();
    double distance = Math.sqrt(dx * dx + dz * dz);
    if (distance < 0.3) {
      stopMoving();
      return false;
    }
    double step = Math.min(speed, distance);
    setDeltaMovement(
      (dx / distance) * step,
      getDeltaMovement().y,
      (dz / distance) * step
    );
    return true;
  }

  private void stopMoving() {
    setDeltaMovement(0, getDeltaMovement().y, 0);
  }

  private void face(float yaw) {
    setYRot(yaw);
    setYBodyRot(yaw);
    setYHeadRot(yaw);
  }

  private void faceToward(Vec3 target) {
    double dx = target.x - getX();
    double dz = target.z - getZ();
    face((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f);
  }

  /** How far it can go in dir (up to max) without hitting a wall */
  private double clearDistance(Vec3 dir, double max) {
    for (double d = max; d >= 1; d -= 0.5) {
      if (level().noCollision(this, getBoundingBox().move(dir.scale(d)))) {
        return d;
      }
    }
    return 1;
  }

  // ---- ticking ----

  @Override
  public void tick() {
    super.tick();
    if (level().isClientSide) {
      if (random.nextInt(4) == 0) {
        level().addParticle(
          ParticleTypes.ELECTRIC_SPARK,
          getRandomX(0.5),
          getRandomY(),
          getRandomZ(0.5),
          0,
          0,
          0
        );
      }
      return;
    }
    age++;
    Player owner = getOwner();
    if (owner == null || !owner.isAlive() || age > LIFETIME + 200) {
      TimeRemnants.vanish(this);
      return;
    }
    if (age >= LIFETIME) {
      startExit(); // waits for any running script to finish
    }
    if (script() != Script.NONE) {
      tickScript(owner);
      scriptAge++;
      return;
    }
    updateTarget(owner);
  }

  private void updateTarget(Player owner) {
    if (isEvil()) {
      LivingEntity target = getTarget();
      if (target == null || !target.isAlive()) {
        setTarget(owner); // it's here for you
      }
      return;
    }
    LivingEntity target = getTarget();
    if (target != null && (!target.isAlive() || target == owner)) {
      setTarget(null);
      target = null;
    }
    if (mode() == Mode.ATTACK && target == null) {
      setMode(Mode.FOLLOW); // job done
    }
    if (mode() == Mode.DEFEND) {
      if (
        target != null &&
        target.distanceToSqr(owner) > DEFEND_RANGE * DEFEND_RANGE
      ) {
        setTarget(null); // don't chase too far from you
      } else if (target == null) {
        setTarget(findThreat(owner));
      }
    }
  }

  @Nullable
  private LivingEntity findThreat(Player owner) {
    LivingEntity attacker = owner.getLastHurtByMob(); // clears itself after 5 s
    if (attacker != null && attacker.isAlive() && attacker != this) {
      return attacker;
    }
    for (Mob mob : level().getEntitiesOfClass(
      Mob.class,
      owner.getBoundingBox().inflate(12),
      m -> m.isAlive() && m.getTarget() == owner
    )) {
      return mob;
    }
    return null;
  }

  // ---- rules ----

  @Override
  public boolean hurt(DamageSource source, float amount) {
    if (
      !isEvil() &&
      source.getEntity() != null &&
      source.getEntity().getUUID().equals(getOwnerUUID())
    ) {
      return false; // you can't hit yourself
    }
    return super.hurt(source, amount);
  }

  @Override
  public boolean causeFallDamage(
    float distance,
    float multiplier,
    DamageSource source
  ) {
    return false;
  }

  @Override
  public void die(DamageSource source) {
    super.die(source);
    if (!level().isClientSide) {
      TimeRemnants.onDied(this);
    }
  }

  @Override
  protected void dropCustomDeathLoot(
    ServerLevel level,
    DamageSource source,
    boolean recentlyHit
  ) {
    super.dropCustomDeathLoot(level, source, recentlyHit);
    if (isEvil()) {
      spawnAtLocation(
        new ItemStack(
          ModItems.REFINED_SUPERIUM.getDelegate(),
          1 + random.nextInt(3)
        )
      );
    }
  }

  @Override
  protected int getBaseExperienceReward() {
    return isEvil() ? 15 : 0;
  }

  @Override
  public boolean removeWhenFarAway(double distance) {
    return false;
  }

  @Override
  public boolean shouldBeSaved() {
    return false; // never left behind in the save
  }

  // ---- goals ----

  private static final class GoToGoal extends Goal {
    private final TimeRemnant remnant;
    private int retry;

    GoToGoal(TimeRemnant remnant) {
      this.remnant = remnant;
      setFlags(EnumSet.of(Flag.MOVE));
    }

    private boolean needsToMove() {
      BlockPos pos = remnant.goToPos;
      return (
        remnant.mode() == Mode.GO_TO &&
        pos != null &&
        remnant.distanceToSqr(Vec3.atBottomCenterOf(pos)) > 1.5 * 1.5
      );
    }

    @Override
    public boolean canUse() {
      if (retry > 0) {
        retry--;
        return false;
      }
      return needsToMove();
    }

    @Override
    public boolean canContinueToUse() {
      return needsToMove() && !remnant.getNavigation().isDone();
    }

    @Override
    public void start() {
      BlockPos pos = remnant.goToPos;
      remnant
        .getNavigation()
        .moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.6);
    }

    @Override
    public void stop() {
      remnant.getNavigation().stop();
      retry = 20; // don't re-path every tick if it can't get there
    }
  }

  private static final class FollowSummonerGoal extends Goal {
    private final TimeRemnant remnant;
    private int repath;

    FollowSummonerGoal(TimeRemnant remnant) {
      this.remnant = remnant;
      setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private boolean following() {
      Mode mode = remnant.mode();
      return !remnant.isEvil() && (mode == Mode.FOLLOW || mode == Mode.DEFEND);
    }

    @Override
    public boolean canUse() {
      Player owner = remnant.getOwner();
      return following() && owner != null && remnant.distanceToSqr(owner) > 9;
    }

    @Override
    public boolean canContinueToUse() {
      Player owner = remnant.getOwner();
      return following() && owner != null && remnant.distanceToSqr(owner) > 4;
    }

    @Override
    public void start() {
      repath = 0;
    }

    @Override
    public void stop() {
      remnant.getNavigation().stop();
    }

    @Override
    public void tick() {
      Player owner = remnant.getOwner();
      if (owner == null) {
        return;
      }
      remnant.getLookControl().setLookAt(owner, 10f, remnant.getMaxHeadXRot());
      if (remnant.distanceToSqr(owner) > 32 * 32) {
        remnant.moveTo(
          owner.getX(),
          owner.getY(),
          owner.getZ(),
          remnant.getYRot(),
          remnant.getXRot()
        );
        remnant.getNavigation().stop();
        return;
      }
      if (--repath <= 0) {
        repath = 10;
        remnant.getNavigation().moveTo(owner, owner.isSprinting() ? 1.8 : 1.2);
      }
    }
  }
}
