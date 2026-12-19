package com.superhero.superserummod.network;

import com.superhero.superserummod.SuperSerumMod;
import com.superhero.superserummod.client.SwitchWalk;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server -> owner: walk forward into the switch portal (controls locked) */
public record RemnantSwitchPayload(
  int delay,
  int walk
) implements CustomPacketPayload {
  public static final Type<RemnantSwitchPayload> TYPE = new Type<>(
    ResourceLocation.fromNamespaceAndPath(SuperSerumMod.MODID, "remnant_switch")
  );

  public static final StreamCodec<ByteBuf, RemnantSwitchPayload> STREAM_CODEC =
    StreamCodec.composite(
      ByteBufCodecs.VAR_INT,
      RemnantSwitchPayload::delay,
      ByteBufCodecs.VAR_INT,
      RemnantSwitchPayload::walk,
      RemnantSwitchPayload::new
    );

  @Override
  public Type<? extends CustomPacketPayload> type() {
    return TYPE;
  }

  public static void handle(
    RemnantSwitchPayload payload,
    IPayloadContext context
  ) {
    context.enqueueWork(() ->
      SwitchWalk.start(payload.delay(), payload.walk())
    );
  }
}
