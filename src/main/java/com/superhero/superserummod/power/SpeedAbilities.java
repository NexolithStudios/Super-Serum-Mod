package com.superhero.superserummod.power;

import com.superhero.superserummod.network.ModNetworking;
import com.superhero.superserummod.registry.ModAttachments;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Server side of the speedster wheel. Real effects get filled in per ability. */
public final class SpeedAbilities {
  private SpeedAbilities() {}

  public static void use(ServerPlayer player, SpeedAbility ability) {
    PlayerPowers powers = player.getData(ModAttachments.POWERS);
    if (!powers.isActive(Power.SUPER_SPEED)) {
      player.displayClientMessage(
        Component.translatable("message.superserummod.needs_speed"),
        true
      );
      return;
    }
    if (ability.isToggle()) {
      setActive(player, ability, !powers.isSpeedAbilityActive(ability));
    } else {
      fire(player, ability);
    }
  }

  public static void setActive(
    ServerPlayer player,
    SpeedAbility ability,
    boolean on
  ) {
    PlayerPowers powers = player.getData(ModAttachments.POWERS);
    if (powers.isSpeedAbilityActive(ability) == on) {
      return;
    }
    if (!on && ability == SpeedAbility.PHASING && !Phasing.tryStop(player)) {
      return; // still inside a wall, Phasing.tick switches it off once we're out
    }
    powers.setSpeedAbilityActive(ability, on);
    if (ability == SpeedAbility.TORNADO) {
      if (on) {
        Tornado.start(player);
      } else {
        Tornado.stop(player);
      }
    }
    if (on && ability == SpeedAbility.PHASING) {
      player
        .level()
        .playSound(
          null,
          player.getX(),
          player.getY(),
          player.getZ(),
          SoundEvents.ILLUSIONER_MIRROR_MOVE,
          SoundSource.PLAYERS,
          0.8f,
          1.6f
        );
    }
    // tell the player it switched
    player.displayClientMessage(
      Component.translatable(
        on
          ? "message.superserummod.power_on"
          : "message.superserummod.power_off",
        ability.displayName()
      ),
      true
    );
    ModNetworking.syncPowers(player);
  }

  private static void fire(ServerPlayer player, SpeedAbility ability) {
    if (ability == SpeedAbility.TIME_REMNANT) {
      TimeRemnants.use(player);
    }
    if (ability == SpeedAbility.LIGHTNING) {
      SpeedLightning.fire(player);
    }
    if (ability == SpeedAbility.REWIND) {
      TimeRewind.fire(player);
    }
  }

  /** Called when Super Speed switches off */
  public static void deactivateAll(ServerPlayer player) {
    for (SpeedAbility ability : List.copyOf(
      player.getData(ModAttachments.POWERS).speedAbilities()
    )) {
      setActive(player, ability, false);
    }
  }
}
