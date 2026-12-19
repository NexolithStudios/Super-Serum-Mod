package com.superhero.superserummod.power;

import com.superhero.superserummod.power.behavior.*;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class PowerBehaviors {
  private static final Map<Power, PowerBehavior> BEHAVIORS = new EnumMap<>(
    Power.class
  );

  static {
    // placeholders until each power gets its real behavior
    for (Power power : Power.values()) {
      BEHAVIORS.put(power, new DebugBehavior(power));
    }
    BEHAVIORS.put(Power.FLIGHT, new FlightBehavior());
    BEHAVIORS.put(Power.LASER_EYES, new LaserEyesBehavior());
    BEHAVIORS.put(Power.SUPER_SPEED, new SpeedBehavior());
    BEHAVIORS.put(Power.SUPER_JUMP, new SuperJumpBehavior());
    BEHAVIORS.put(Power.SUPER_STRENGTH, new StrengthBehavior());
    BEHAVIORS.put(Power.SWARM, new SwarmBehavior());
  }

  private PowerBehaviors() {}

  public static PowerBehavior get(Power power) {
    return BEHAVIORS.get(power);
  }

  /** Shows action bar messages so activation can be tested before the real behavior exists */
  private record DebugBehavior(Power power) implements PowerBehavior {
    @Override
    public void onActivate(ServerPlayer player) {
      String key =
        power.activation() == Power.Activation.CHARGE ? "charging" : "power_on";
      player.displayClientMessage(
        Component.translatable(
          "message.superserummod." + key,
          power.displayName()
        ),
        true
      );
    }

    @Override
    public void onDeactivate(ServerPlayer player) {
      if (power.activation() != Power.Activation.CHARGE) {
        player.displayClientMessage(
          Component.translatable(
            "message.superserummod.power_off",
            power.displayName()
          ),
          true
        );
      }
    }

    @Override
    public void onChargeRelease(ServerPlayer player, int chargeTicks) {
      int percent = (chargeTicks * 100) / maxChargeTicks();
      player.displayClientMessage(
        Component.translatable(
          "message.superserummod.released",
          power.displayName(),
          percent
        ),
        true
      );
    }
  }
}
