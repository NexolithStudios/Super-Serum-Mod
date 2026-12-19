package com.superhero.superserummod.network;

import com.superhero.superserummod.SuperSerumMod;
import com.superhero.superserummod.client.swarm.SwarmRenderer;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server -> clients: an explosion burst this player's swarm apart */
public record SwarmBurstPayload(int entityId) implements CustomPacketPayload {
  public static final Type<SwarmBurstPayload> TYPE = new Type<>(
    ResourceLocation.fromNamespaceAndPath(SuperSerumMod.MODID, "swarm_burst")
  );

  public static final StreamCodec<ByteBuf, SwarmBurstPayload> STREAM_CODEC =
    ByteBufCodecs.VAR_INT.map(
      SwarmBurstPayload::new,
      SwarmBurstPayload::entityId
    );

  @Override
  public Type<? extends CustomPacketPayload> type() {
    return TYPE;
  }

  public static void handle(
    SwarmBurstPayload payload,
    IPayloadContext context
  ) {
    context.enqueueWork(() -> SwarmRenderer.burst(payload.entityId()));
  }
}
