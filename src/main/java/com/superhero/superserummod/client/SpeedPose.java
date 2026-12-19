package com.superhero.superserummod.client;

import com.superhero.superserummod.power.Power;
import com.superhero.superserummod.registry.ModAttachments;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Speedster running: legs and arms keep up with the speed instead of vanilla's sprint cap */
public final class SpeedPose {
  private static final float MIN_SPEED = 0.35f; // blocks/tick, a bit faster than a normal sprint
  private static final float MAX_STEP = 3f; // stride per tick, ~3x sprint cadence; faster would strobe
  private static final Map<Player, State> STATES = new WeakHashMap<>();

  private static final class State {

    float phase, prevPhase, blend, prevBlend;
  }

  private SpeedPose() {}

  public static void onClientTick(ClientTickEvent.Post event) {
    ClientLevel level = Minecraft.getInstance().level;
    if (level == null) {
      STATES.clear();
      return;
    }
    for (Player player : level.players()) {
      State state = STATES.computeIfAbsent(player, p -> new State());
      float speed = (float) player
        .position()
        .subtract(player.xo, player.yo, player.zo)
        .horizontalDistance();
      boolean running =
        player.getData(ModAttachments.POWERS).isActive(Power.SUPER_SPEED) &&
        player.onGround() &&
        speed > MIN_SPEED;
      state.prevPhase = state.phase;
      state.prevBlend = state.blend;
      state.blend += ((running ? 1f : 0f) - state.blend) * 0.3f;
      state.phase += Math.min(speed * 4f, MAX_STEP);
    }
  }

  /** Called from PlayerModelMixin after vanilla and flight posed the model */
  public static void applyPose(
    PlayerModel<?> model,
    LivingEntity entity,
    float ageInTicks
  ) {
    if (
      !(entity instanceof Player player) ||
      PoseOwner.of(player) != PoseOwner.VANILLA
    ) {
      return;
    }
    State state = STATES.get(player);
    if (state == null) {
      return;
    }
    float partial = ageInTicks - player.tickCount;
    float blend = Mth.lerp(partial, state.prevBlend, state.blend);
    if (blend < 0.01f) {
      return;
    }
    float swing = Mth.cos(
      Mth.lerp(partial, state.prevPhase, state.phase) * 0.6662f
    );
    model.rightLeg.xRot = Mth.lerp(blend, model.rightLeg.xRot, swing * 1.2f);
    model.leftLeg.xRot = Mth.lerp(blend, model.leftLeg.xRot, -swing * 1.2f);
    if (model.attackTime <= 0f) {
      // don't erase a punch
      model.rightArm.xRot = Mth.lerp(
        blend,
        model.rightArm.xRot,
        -swing * 1.4f - 0.2f
      );
      model.leftArm.xRot = Mth.lerp(
        blend,
        model.leftArm.xRot,
        swing * 1.4f - 0.2f
      );
    }
    // the outer skin layers follow the parts they sit on
    model.rightSleeve.copyFrom(model.rightArm);
    model.leftSleeve.copyFrom(model.leftArm);
    model.rightPants.copyFrom(model.rightLeg);
    model.leftPants.copyFrom(model.leftLeg);
  }
}
