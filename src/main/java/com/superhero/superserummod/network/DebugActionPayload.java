package com.superhero.superserummod.network;

import com.superhero.superserummod.SuperSerumMod;
import com.superhero.superserummod.debug.DebugAccess;
import com.superhero.superserummod.power.PlayerPowers;
import com.superhero.superserummod.power.Power;
import com.superhero.superserummod.power.PowerActivation;
import com.superhero.superserummod.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> server: a button in the debug menu. Checked against DebugAccess on the server */
public record DebugActionPayload(
  int action,
  String power
) implements CustomPacketPayload {
  public enum Action {
    GRANT,
    REVOKE,
    TOGGLE,
    CLEAR_ALL,
  }

  public static final Type<DebugActionPayload> TYPE = new Type<>(
    ResourceLocation.fromNamespaceAndPath(SuperSerumMod.MODID, "debug_action")
  );
  public static final StreamCodec<ByteBuf, DebugActionPayload> STREAM_CODEC =
    StreamCodec.composite(
      ByteBufCodecs.VAR_INT,
      DebugActionPayload::action,
      ByteBufCodecs.STRING_UTF8,
      DebugActionPayload::power,
      DebugActionPayload::new
    );

  public DebugActionPayload(Action action, Power power) {
    this(action.ordinal(), power == null ? "" : power.name());
  }

  @Override
  public Type<? extends CustomPacketPayload> type() {
    return TYPE;
  }

  public static void handle(
    DebugActionPayload payload,
    IPayloadContext context
  ) {
    context.enqueueWork(() -> {
      if (!(context.player() instanceof ServerPlayer player)) {
        return;
      }
      String name = player.getGameProfile().getName();
      if (!DebugAccess.allowed(player)) {
        SuperSerumMod.LOGGER.warn(
          "{} sent a debug action without access",
          name
        );
        return;
      }
      if (payload.action() < 0 || payload.action() >= Action.values().length) {
        return;
      }
      Action action = Action.values()[payload.action()];
      Power power = null;
      if (!payload.power().isEmpty()) {
        try {
          power = Power.valueOf(payload.power());
        } catch (IllegalArgumentException e) {
          return;
        }
      }

      PlayerPowers powers = player.getData(ModAttachments.POWERS);
      switch (action) {
        case GRANT -> {
          if (power != null && !powers.grant(power)) {
            player.displayClientMessage(
              Component.literal("Couldn't give " + power + " (power limit?)"),
              true
            );
          }
        }
        case REVOKE -> {
          if (power != null) {
            PowerActivation.setActive(player, power, false);
            powers.revoke(power);
          }
        }
        case TOGGLE -> {
          if (power != null && powers.has(power)) {
            PowerActivation.setActive(player, power, !powers.isActive(power));
          }
        }
        case CLEAR_ALL -> {
          PowerActivation.deactivateAll(player);
          powers.clear();
        }
      }
      ModNetworking.syncPowers(player);
      SuperSerumMod.LOGGER.info(
        "[debug] {}: {} {}",
        name,
        action,
        power == null ? "" : power
      );
    });
  }
}
