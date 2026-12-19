package com.superhero.superserummod.power.behavior;

import com.superhero.superserummod.power.LaserEyes;
import com.superhero.superserummod.power.PowerBehavior;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Hold to fire. Damage, melting and heat live in LaserEyes */
public class LaserEyesBehavior implements PowerBehavior {
  @Override
  public void onActivate(ServerPlayer player) {
    if (!LaserEyes.isOverheated(player)) {
      player
        .serverLevel()
        .playSound(
          null,
          player.getX(),
          player.getY(),
          player.getZ(),
          SoundEvents.BEACON_ACTIVATE,
          SoundSource.PLAYERS,
          0.6f,
          1.8f
        );
    }
  }

  @Override
  public void onDeactivate(ServerPlayer player) {
    LaserEyes.stop(player);
  }

  @Override
  public void tickServer(ServerPlayer player) {
    if (!LaserEyes.isOverheated(player)) {
      LaserEyes.fire(player);
    }
  }
}
