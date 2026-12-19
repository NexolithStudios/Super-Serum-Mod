package com.superhero.superserummod.network;

import com.superhero.superserummod.SuperSerumMod;
import com.superhero.superserummod.power.SwarmState;
import com.superhero.superserummod.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server -> clients: what a player's swarm is doing (body, cube, climb, transfer, smother) */
public record SwarmStatePayload(
  int entityId,
  int mode,
  int target,
  BlockPos pos,
  int duration
) implements CustomPacketPayload {
  public static final Type<SwarmStatePayload> TYPE = new Type<>(
    ResourceLocation.fromNamespaceAndPath(SuperSerumMod.MODID, "swarm_state")
  );

  public static final StreamCodec<ByteBuf, SwarmStatePayload> STREAM_CODEC =
    StreamCodec.composite(
      ByteBufCodecs.VAR_INT,
      SwarmStatePayload::entityId,
      ByteBufCodecs.VAR_INT,
      SwarmStatePayload::mode,
      ByteBufCodecs.VAR_INT,
      SwarmStatePayload::target,
      BlockPos.STREAM_CODEC,
      SwarmStatePayload::pos,
      ByteBufCodecs.VAR_INT,
      SwarmStatePayload::duration,
      SwarmStatePayload::new
    );

  @Override
  public Type<? extends CustomPacketPayload> type() {
    return TYPE;
  }

  public static void handle(
    SwarmStatePayload payload,
    IPayloadContext context
  ) {
    context.enqueueWork(() -> {
      if (
        context.player().level().getEntity(payload.entityId()) instanceof
          Player player
      ) {
        SwarmState state = player.getData(ModAttachments.SWARM);
        state.mode = SwarmState.Mode.byId(payload.mode());
        state.target = payload.target();
        state.pos = payload.pos();
        state.duration = payload.duration();
        player.refreshDimensions();
      }
    });
  }
}
