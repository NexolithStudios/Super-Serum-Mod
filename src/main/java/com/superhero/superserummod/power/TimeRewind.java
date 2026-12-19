package com.superhero.superserummod.power;

import com.superhero.superserummod.registry.ModAttachments;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Speed wheel: race back through the last 5 seconds and heal back to how you were */
public final class TimeRewind {
  private static final int HISTORY_TICKS = 100; // 5 s
  private static final int REWIND_TICKS = 15; // the trip back takes 0.75 s
  private static final int COOLDOWN_TICKS = 600; // 30 s

  private record Snapshot(
    double x,
    double y,
    double z,
    float yRot,
    float xRot,
    float health
  ) {}

  private static final class State {
    final ArrayDeque<Snapshot> history = new ArrayDeque<>(); // newest first
    ResourceKey<Level> dimension;
    List<Snapshot> path; // set while rewinding
    int step;
    long readyAt;
  }

  private static final Map<UUID, State> STATES = new HashMap<>();

  private TimeRewind() {}

  /** Every player tick: record where you are, or take the next step back */
  public static void tick(ServerPlayer player) {
    if (!player.getData(ModAttachments.POWERS).has(Power.SUPER_SPEED)) {
      STATES.remove(player.getUUID());
      return;
    }
    State state = STATES.computeIfAbsent(player.getUUID(), id -> new State());
    if (state.path != null) {
      stepBack(player, state);
      return;
    }
    if (state.dimension != player.level().dimension()) {
      state.history.clear(); // no rewinding through portals
      state.dimension = player.level().dimension();
    }
    state.history.addFirst(
      new Snapshot(
        player.getX(),
        player.getY(),
        player.getZ(),
        player.getYRot(),
        player.getXRot(),
        player.getHealth()
      )
    );
    while (state.history.size() > HISTORY_TICKS) {
      state.history.removeLast();
    }
  }

  /** From the speed wheel */
  public static void fire(ServerPlayer player) {
    State state = STATES.get(player.getUUID());
    if (state == null || state.path != null || state.history.size() < 2) {
      return;
    }
    long now = player.level().getGameTime();
    if (now < state.readyAt) {
      player.displayClientMessage(
        Component.translatable(
          "message.superserummod.rewind_cooldown",
          (state.readyAt - now + 19) / 20
        ),
        true
      );
      return;
    }
    state.path = new ArrayList<>(state.history);
    state.step = 0;
    state.readyAt = now + COOLDOWN_TICKS;
    player
      .serverLevel()
      .playSound(
        null,
        player.getX(),
        player.getY(),
        player.getZ(),
        SoundEvents.ILLUSIONER_CAST_SPELL,
        SoundSource.PLAYERS,
        1f,
        1.6f
      );
  }

  private static void stepBack(ServerPlayer player, State state) {
    int stride = Math.max(1, state.path.size() / REWIND_TICKS);
    Snapshot from = state.path.get(state.step);
    state.step = Math.min(state.path.size() - 1, state.step + stride);
    Snapshot to = state.path.get(state.step);

    ServerLevel level = player.serverLevel();
    level.sendParticles(
      ParticleTypes.ELECTRIC_SPARK,
      from.x(),
      from.y() + 1,
      from.z(),
      6,
      0.3,
      0.6,
      0.3,
      0.05
    );
    level.sendParticles(
      ParticleTypes.END_ROD,
      from.x(),
      from.y() + 1,
      from.z(),
      2,
      0.2,
      0.4,
      0.2,
      0.01
    );

    player.connection.teleport(to.x(), to.y(), to.z(), to.yRot(), to.xRot());
    player.setDeltaMovement(Vec3.ZERO);
    player.resetFallDistance();

    if (state.step >= state.path.size() - 1) {
      finish(player, state, to);
    }
  }

  private static void finish(ServerPlayer player, State state, Snapshot then) {
    if (then.health() > player.getHealth()) {
      player.setHealth(then.health()); // only ever heals
    }
    player.clearFire();
    player.resetFallDistance();
    state.path = null;
    state.history.clear(); // those seconds are used up
    player
      .serverLevel()
      .playSound(
        null,
        player.getX(),
        player.getY(),
        player.getZ(),
        SoundEvents.ENDERMAN_TELEPORT,
        SoundSource.PLAYERS,
        1f,
        1.4f
      );
  }

  public static boolean isRewinding(Player player) {
    State state = STATES.get(player.getUUID());
    return state != null && state.path != null;
  }

  /** Nothing can hurt you on the way back */
  public static void onIncomingDamage(
    ServerPlayer player,
    LivingIncomingDamageEvent event
  ) {
    if (isRewinding(player)) {
      event.setCanceled(true);
    }
  }

  public static void clear(ServerPlayer player) {
    STATES.remove(player.getUUID());
  }
}
