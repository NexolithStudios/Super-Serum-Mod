package com.superhero.superserummod.power;

import com.mojang.serialization.Codec;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;

/** Speedster abilities picked from the radial wheel while Super Speed is on */
public enum SpeedAbility implements StringRepresentable {
  PHASING(true, 0xFF8FD3FF),
  TIME_REMNANT(false, 0xFFB98CFF),
  LIGHTNING(false, 0xFFFFE066),
  TORNADO(true, 0xFFD8D8D8),
  REWIND(false, 0xFFFFB347);

  public static final int WHEEL_SLOTS = 5;

  public static final Codec<SpeedAbility> CODEC = StringRepresentable.fromEnum(
    SpeedAbility::values
  );
  public static final StreamCodec<FriendlyByteBuf, SpeedAbility> STREAM_CODEC =
    NeoForgeStreamCodecs.enumCodec(SpeedAbility.class);

  private final boolean toggle;
  private final int color;

  SpeedAbility(boolean toggle, int color) {
    this.toggle = toggle;
    this.color = color;
  }

  /** true = switches on/off, false = fires once */
  public boolean isToggle() {
    return toggle;
  }

  public int color() {
    return color;
  }

  @Override
  public String getSerializedName() {
    return name().toLowerCase();
  }

  public Component displayName() {
    return Component.translatable(
      "speed_ability.superserummod." + getSerializedName()
    );
  }

  /** @return the ability in that wheel slot, or null for an empty slot */
  public static SpeedAbility inSlot(int slot) {
    return slot >= 0 && slot < values().length ? values()[slot] : null;
  }
}
