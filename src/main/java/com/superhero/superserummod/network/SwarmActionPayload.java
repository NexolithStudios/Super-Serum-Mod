package com.superhero.superserummod.network;

import com.superhero.superserummod.SuperSerumMod;
import com.superhero.superserummod.power.SwarmForm;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> server: climb, transfer, smother or squeeze (the server checks everything again) */
public record SwarmActionPayload(
  int action,
  int entityId,
  Direction direction
) implements CustomPacketPayload {
  public static final Type<SwarmActionPayload> TYPE = new Type<>(
    ResourceLocation.fromNamespaceAndPath(SuperSerumMod.MODID, "swarm_action")
  );

  public static final StreamCodec<ByteBuf, SwarmActionPayload> STREAM_CODEC =
    StreamCodec.composite(
      ByteBufCodecs.VAR_INT,
      SwarmActionPayload::action,
      ByteBufCodecs.VAR_INT,
      SwarmActionPayload::entityId,
      Direction.STREAM_CODEC,
      SwarmActionPayload::direction,
      SwarmActionPayload::new
    );

  public static SwarmActionPayload of(int action) {
    return new SwarmActionPayload(action, -1, Direction.NORTH);
  }

  @Override
  public Type<? extends CustomPacketPayload> type() {
    return TYPE;
  }

  public static void handle(
    SwarmActionPayload payload,
    IPayloadContext context
  ) {
    context.enqueueWork(() -> {
      if (context.player() instanceof ServerPlayer player) {
        SwarmForm.handleAction(
          player,
          payload.action(),
          payload.entityId(),
          payload.direction()
        );
      }
    });
  }
}
