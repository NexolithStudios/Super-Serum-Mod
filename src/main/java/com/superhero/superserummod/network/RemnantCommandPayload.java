package com.superhero.superserummod.network;

import com.superhero.superserummod.SuperSerumMod;
import com.superhero.superserummod.power.RemnantCommand;
import com.superhero.superserummod.power.TimeRemnants;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> server: a command picked from the Time Remnant wheel */
public record RemnantCommandPayload(
  int command,
  int targetId,
  BlockPos pos
) implements CustomPacketPayload {
  public static final Type<RemnantCommandPayload> TYPE = new Type<>(
    ResourceLocation.fromNamespaceAndPath(
      SuperSerumMod.MODID,
      "remnant_command"
    )
  );

  public static final StreamCodec<ByteBuf, RemnantCommandPayload> STREAM_CODEC =
    StreamCodec.composite(
      ByteBufCodecs.VAR_INT,
      RemnantCommandPayload::command,
      ByteBufCodecs.VAR_INT,
      RemnantCommandPayload::targetId,
      BlockPos.STREAM_CODEC,
      RemnantCommandPayload::pos,
      RemnantCommandPayload::new
    );

  @Override
  public Type<? extends CustomPacketPayload> type() {
    return TYPE;
  }

  public static void handle(
    RemnantCommandPayload payload,
    IPayloadContext context
  ) {
    context.enqueueWork(() -> {
      RemnantCommand command = RemnantCommand.byId(payload.command());
      if (command != null && context.player() instanceof ServerPlayer player) {
        TimeRemnants.command(
          player,
          command,
          payload.targetId(),
          payload.pos()
        );
      }
    });
  }
}
