package com.superhero.superserummod.client;

import com.superhero.superserummod.client.swarm.SwarmRenderer;
import com.superhero.superserummod.power.FlightDimensions;
import com.superhero.superserummod.power.PlayerPowers;
import com.superhero.superserummod.power.Power;
import com.superhero.superserummod.registry.ModAttachments;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Which system controls a player's pose, so they never fight over the model */
public enum PoseOwner {
  VANILLA,
  SWARM, // player hidden, cubes drawn instead
  FLIGHT, // FlightPose (mixin) owns the body
  CARRY,
  SLAM,
  JUMP_CHARGE;

  public static PoseOwner of(Player player) {
    PlayerPowers powers = player.getData(ModAttachments.POWERS);
    if (SwarmRenderer.hides(player)) {
      return SWARM;
    }
    if (FlightDimensions.isFlying(player)) {
      return FLIGHT;
    }
    if (player.getFirstPassenger() instanceof LivingEntity) {
      return CARRY;
    }
    if (isSlamming(player, powers)) {
      return SLAM;
    }
    if (powers.isActive(Power.SUPER_JUMP)) {
      return JUMP_CHARGE;
    }
    return VANILLA;
  }

  public static boolean isSlamming(Player player, PlayerPowers powers) {
    return (
      powers.isActive(Power.SUPER_STRENGTH) &&
      !player.onGround() &&
      player.isShiftKeyDown() &&
      player.getY() - player.yo < -0.8
    );
  }
}
