package com.superhero.superserummod.network;

import com.superhero.superserummod.power.PlayerPowers;
import com.superhero.superserummod.power.SwarmState;
import com.superhero.superserummod.registry.ModAttachments;
import java.util.List;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworking {
  private ModNetworking() {}

  public static void register(RegisterPayloadHandlersEvent event) {
    PayloadRegistrar registrar = event.registrar("1");
    registrar.playToClient(
      SyncPowersPayload.TYPE,
      SyncPowersPayload.STREAM_CODEC,
      SyncPowersPayload::handle
    );
    registrar.playToServer(
      PowerKeyPayload.TYPE,
      PowerKeyPayload.STREAM_CODEC,
      PowerKeyPayload::handle
    );
    registrar.playToServer(
      FlightStatePayload.TYPE,
      FlightStatePayload.STREAM_CODEC,
      FlightStatePayload::handle
    );
    registrar.playToServer(
      SpeedLevelPayload.TYPE,
      SpeedLevelPayload.STREAM_CODEC,
      SpeedLevelPayload::handle
    );
    registrar.playToServer(
      SpeedAbilityPayload.TYPE,
      SpeedAbilityPayload.STREAM_CODEC,
      SpeedAbilityPayload::handle
    );
    registrar.playToServer(
      ThrowPayload.TYPE,
      ThrowPayload.STREAM_CODEC,
      ThrowPayload::handle
    );
    registrar.playToServer(
      DebugActionPayload.TYPE,
      DebugActionPayload.STREAM_CODEC,
      DebugActionPayload::handle
    );
    registrar.playToServer(
      RemnantCommandPayload.TYPE,
      RemnantCommandPayload.STREAM_CODEC,
      RemnantCommandPayload::handle
    );
    registrar.playToClient(
      RemnantSwitchPayload.TYPE,
      RemnantSwitchPayload.STREAM_CODEC,
      RemnantSwitchPayload::handle
    );
    registrar.playToClient(
      SwarmStatePayload.TYPE,
      SwarmStatePayload.STREAM_CODEC,
      SwarmStatePayload::handle
    );
    registrar.playToClient(
      SwarmBurstPayload.TYPE,
      SwarmBurstPayload.STREAM_CODEC,
      SwarmBurstPayload::handle
    );
    registrar.playToServer(
      SwarmActionPayload.TYPE,
      SwarmActionPayload.STREAM_CODEC,
      SwarmActionPayload::handle
    );
  }

  public static SyncPowersPayload powersPayload(Player player) {
    PlayerPowers powers = player.getData(ModAttachments.POWERS);
    return new SyncPowersPayload(
      player.getId(),
      powers.owned(),
      powers.slots(),
      List.copyOf(powers.active()),
      powers.speedLevel(),
      List.copyOf(powers.speedAbilities())
    );
  }

  /** Sends a player's powers to themselves and everyone near enough to see them */
  public static void syncPowers(ServerPlayer player) {
    SyncPowersPayload payload = powersPayload(player);
    ServerLevel level = player.serverLevel();
    // everyone with this chunk loaded, including the player themselves
    for (ServerPlayer viewer : level
      .getChunkSource()
      .chunkMap.getPlayers(player.chunkPosition(), false)) {
      sendIfSupported(viewer, payload);
    }
    sendIfSupported(player, payload); // in case they aren't in the list yet (just logged in)
    syncSwarm(player);
  }

  /** Only sends to connections that have our mod (skips mock/fake players and vanilla clients) */
  public static void sendIfSupported(
    ServerPlayer player,
    CustomPacketPayload payload
  ) {
    if (player.connection != null && player.connection.hasChannel(payload)) {
      PacketDistributor.sendToPlayer(player, payload);
    }
  }

  public static SwarmStatePayload swarmPayload(Player player) {
    SwarmState state = player.getData(ModAttachments.SWARM);
    return new SwarmStatePayload(
      player.getId(),
      state.mode.ordinal(),
      state.target,
      state.pos,
      state.duration
    );
  }

  /** An explosion just burst this swarm apart (everyone who can see it) */
  public static void sendSwarmBurst(ServerPlayer player) {
    SwarmBurstPayload payload = new SwarmBurstPayload(player.getId());
    for (ServerPlayer viewer : player
      .serverLevel()
      .getChunkSource()
      .chunkMap.getPlayers(player.chunkPosition(), false)) {
      if (viewer != player) {
        sendIfSupported(viewer, payload);
      }
    }
    sendIfSupported(player, payload);
  }

  /** Sends a player's swarm state to themselves and everyone who can see them */
  public static void syncSwarm(ServerPlayer player) {
    SwarmStatePayload payload = swarmPayload(player);
    for (ServerPlayer viewer : player
      .serverLevel()
      .getChunkSource()
      .chunkMap.getPlayers(player.chunkPosition(), false)) {
      if (viewer != player) {
        sendIfSupported(viewer, payload);
      }
    }
    sendIfSupported(player, payload);
  }
}
