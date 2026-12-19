package com.superhero.superserummod.power;

import net.minecraft.network.chat.Component;

/** The Time Remnant command wheel, clockwise from the top */
public enum RemnantCommand {
  FOLLOW(0xFF8FD3FF),
  GO_TO(0xFFB0FFB0),
  ATTACK(0xFFFF6B6B),
  DEFEND(0xFFFFE066),
  SWITCH(0xFFB98CFF),
  DISMISS(0xFFD8D8D8);

  private final int color;

  RemnantCommand(int color) {
    this.color = color;
  }

  public int color() {
    return color;
  }

  public Component displayName() {
    return Component.translatable(
      "remnant_command.superserummod." + name().toLowerCase()
    );
  }

  public static RemnantCommand byId(int id) {
    RemnantCommand[] all = values();
    return id >= 0 && id < all.length ? all[id] : null;
  }
}
