package com.superhero.superserummod.registry;

import com.superhero.superserummod.SuperSerumMod;
import com.superhero.superserummod.power.PlayerPowers;
import com.superhero.superserummod.power.SwarmState;
import java.util.function.Supplier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
  public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
    DeferredRegister.create(
      NeoForgeRegistries.Keys.ATTACHMENT_TYPES,
      SuperSerumMod.MODID
    );

  public static final Supplier<AttachmentType<PlayerPowers>> POWERS =
    ATTACHMENT_TYPES.register("powers", () ->
      AttachmentType.builder(PlayerPowers::new)
        .serialize(PlayerPowers.CODEC)
        .copyOnDeath() // powers are permanent
        .build()
    );

  public static final Supplier<AttachmentType<Boolean>> STREAMLINED =
    ATTACHMENT_TYPES.register("streamlined", () ->
      AttachmentType.builder(() -> false).build()
    );

  /** Swarm form state (not saved: everyone logs in as a normal body) */
  public static final Supplier<AttachmentType<SwarmState>> SWARM =
    ATTACHMENT_TYPES.register("swarm", () ->
      AttachmentType.builder(SwarmState::new).build()
    );

  private ModAttachments() {}

  public static void register(IEventBus bus) {
    ATTACHMENT_TYPES.register(bus);
  }
}
