package com.superhero.superserummod.power;

import com.superhero.superserummod.entity.TimePortal;
import com.superhero.superserummod.entity.TimeRemnant;
import com.superhero.superserummod.network.ModNetworking;
import com.superhero.superserummod.network.RemnantSwitchPayload;
import com.superhero.superserummod.registry.ModEntities;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Speed wheel: one Time Remnant per player, 60 s max, 60 s cooldown after it leaves */
public final class TimeRemnants {
  private static final int COOLDOWN_TICKS = 1200;
  private static final double COMMAND_RANGE = 80;
  private static final double TARGET_RANGE = 40;
  private static final double ENTER_DISTANCE = 5;
  private static final float EVIL_CHANCE = 0.10f;

  private static final Map<UUID, TimeRemnant> ACTIVE = new HashMap<>();
  private static final Map<UUID, Long> READY_AT = new HashMap<>();
  private static final List<PendingSwap> SWAPS = new ArrayList<>();

  /** Moves the player out of the remnant's portal partway through a switch */
  private record PendingSwap(
    ServerPlayer player,
    ServerLevel level,
    Vec3 pos,
    float yaw,
    long at
  ) {}

  private TimeRemnants() {}

  /** Summon one, or send the current one away */
  public static void use(ServerPlayer player) {
    TimeRemnant current = get(player);
    if (current != null) {
      if (current.isEvil()) {
        player.displayClientMessage(
          Component.translatable("message.superserummod.remnant_evil_refuses"),
          true
        );
      } else {
        current.startExit();
      }
      return;
    }
    long now = player.level().getGameTime();
    long readyAt = READY_AT.getOrDefault(player.getUUID(), 0L);
    if (now < readyAt) {
      player.displayClientMessage(
        Component.translatable(
          "message.superserummod.remnant_cooldown",
          (readyAt - now + 19) / 20
        ),
        true
      );
      return;
    }

    summon(player, player.getRandom().nextFloat() < EVIL_CHANCE);
  }

  /** Opens the portal and sends the remnant (or the evil one) through */
  public static void summon(ServerPlayer player, boolean evil) {
    ServerLevel level = player.serverLevel();
    TimeRemnant remnant = ModEntities.TIME_REMNANT.get().create(level);
    if (remnant == null) {
      return;
    }
    float yaw = player.getYRot();
    Vec3 forward = Vec3.directionFromRotation(0, yaw);

    // where it stops: your left side
    Vec3 spot = player
      .position()
      .add(Vec3.directionFromRotation(0, yaw - 90).scale(1.5));
    if (!fits(level, remnant, spot)) {
      spot = player.position();
    }
    // where the portal opens: as far behind that spot as there's room for (up to 5)
    double back = 0;
    for (double d = 0.5; d <= ENTER_DISTANCE; d += 0.5) {
      if (!fits(level, remnant, spot.subtract(forward.scale(d)))) {
        break;
      }
      back = d;
    }
    Vec3 from = spot.subtract(forward.scale(back));

    remnant.moveTo(from.x, from.y, from.z, yaw, 0);
    remnant.setOwner(player.getUUID());
    level.addFreshEntity(remnant);
    ACTIVE.put(player.getUUID(), remnant);
    if (evil) {
      remnant.setEvil(true);
      player.displayClientMessage(
        Component.translatable("message.superserummod.remnant_evil"),
        true
      );
    }
    TimePortal portal = TimePortal.open(level, from, yaw, 60, evil);
    remnant.startEnter(spot, yaw, portal);
  }

  private static boolean fits(
    ServerLevel level,
    TimeRemnant remnant,
    Vec3 pos
  ) {
    remnant.moveTo(pos.x, pos.y, pos.z);
    return level.noCollision(remnant);
  }

  @Nullable
  public static TimeRemnant get(Player player) {
    TimeRemnant remnant = ACTIVE.get(player.getUUID());
    if (remnant != null && remnant.isRemoved()) {
      ACTIVE.remove(player.getUUID());
      return null;
    }
    return remnant;
  }

  /** From the command wheel; everything is checked again here */
  public static void command(
    ServerPlayer player,
    RemnantCommand command,
    int targetId,
    BlockPos pos
  ) {
    TimeRemnant remnant = get(player);
    if (
      remnant == null ||
      remnant.level() != player.level() ||
      remnant.script() != TimeRemnant.Script.NONE ||
      remnant.isEvil()
    ) {
      return;
    }
    switch (command) {
      case FOLLOW -> remnant.follow();
      case DEFEND -> remnant.defend();
      case GO_TO -> {
        if (
          pos.distToCenterSqr(player.position()) <=
          COMMAND_RANGE * COMMAND_RANGE
        ) {
          remnant.goTo(pos);
        }
      }
      case ATTACK -> {
        if (
          player.level().getEntity(targetId) instanceof LivingEntity target &&
          target != player &&
          target != remnant &&
          target.isAlive() &&
          target.distanceToSqr(player) <= TARGET_RANGE * TARGET_RANGE
        ) {
          remnant.attack(target);
        }
      }
      case SWITCH -> switchPlaces(player, remnant);
      case DISMISS -> remnant.startExit();
    }
  }

  /** Portals in front of you both; walk in, come out of each other's */
  public static void switchPlaces(ServerPlayer player, TimeRemnant remnant) {
    ServerLevel level = player.serverLevel();
    float yourYaw = player.getYRot();
    float theirYaw = remnant.getYRot();
    Vec3 yourPortal = player
      .position()
      .add(
        Vec3.directionFromRotation(0, yourYaw).scale(
          TimeRemnant.SWITCH_PORTAL_DIST
        )
      );
    Vec3 theirPortal = remnant
      .position()
      .add(
        Vec3.directionFromRotation(0, theirYaw).scale(
          TimeRemnant.SWITCH_PORTAL_DIST
        )
      );

    int life = TimeRemnant.SWITCH_END + TimePortal.CLOSE_TICKS; // starts closing as the walk ends
    TimePortal yours = TimePortal.open(
      level,
      yourPortal,
      yourYaw,
      life,
      false
    );
    TimePortal theirs = TimePortal.open(
      level,
      theirPortal,
      theirYaw,
      life,
      false
    );
    if (yours != null && theirs != null) {
      TimePortal.link(yours, theirs);
    }

    remnant.startSwitch(theirYaw, yourPortal, yourYaw + 180);
    SWAPS.add(
      new PendingSwap(
        player,
        level,
        theirPortal,
        theirYaw + 180,
        level.getGameTime() + TimeRemnant.SWITCH_SWAP
      )
    );
    ModNetworking.sendIfSupported(
      player,
      new RemnantSwitchPayload(
        TimeRemnant.SWITCH_WALK_START,
        TimeRemnant.SWITCH_END - TimeRemnant.SWITCH_WALK_START
      )
    );
  }

  /** Server, every tick */
  public static void tickSwaps() {
    Iterator<PendingSwap> it = SWAPS.iterator();
    while (it.hasNext()) {
      PendingSwap swap = it.next();
      ServerPlayer player = swap.player();
      if (player.hasDisconnected() || player.level() != swap.level()) {
        it.remove();
      } else if (swap.level().getGameTime() >= swap.at()) {
        player.connection.teleport(
          swap.pos().x,
          swap.pos().y,
          swap.pos().z,
          swap.yaw(),
          player.getXRot()
        );
        player.resetFallDistance();
        it.remove();
      }
    }
  }

  /** Ran into its exit portal */
  public static void leave(TimeRemnant remnant) {
    remnant.discard();
    ended(remnant);
  }

  /** Gone on the spot (owner died, logged out or left) */
  public static void vanish(TimeRemnant remnant) {
    if (remnant.level() instanceof ServerLevel level) {
      effects(level, remnant.position(), SoundEvents.ILLUSIONER_PREPARE_MIRROR);
    }
    remnant.discard();
    ended(remnant);
  }

  public static void onDied(TimeRemnant remnant) {
    ended(remnant);
  }

  public static void clear(ServerPlayer player) {
    SWAPS.removeIf(swap -> swap.player() == player);
    TimeRemnant remnant = get(player);
    if (remnant != null) {
      vanish(remnant);
    }
  }

  private static void ended(TimeRemnant remnant) {
    UUID owner = remnant.getOwnerUUID();
    if (owner == null) {
      return;
    }
    ACTIVE.remove(owner, remnant);
    READY_AT.put(owner, remnant.level().getGameTime() + COOLDOWN_TICKS);
  }

  private static void effects(ServerLevel level, Vec3 pos, SoundEvent sound) {
    level.sendParticles(
      ParticleTypes.REVERSE_PORTAL,
      pos.x,
      pos.y + 1,
      pos.z,
      40,
      0.3,
      0.8,
      0.3,
      0.05
    );
    level.sendParticles(
      ParticleTypes.ELECTRIC_SPARK,
      pos.x,
      pos.y + 1,
      pos.z,
      15,
      0.3,
      0.8,
      0.3,
      0.1
    );
    level.playSound(
      null,
      pos.x,
      pos.y,
      pos.z,
      sound,
      SoundSource.PLAYERS,
      1f,
      1.2f
    );
  }
}
