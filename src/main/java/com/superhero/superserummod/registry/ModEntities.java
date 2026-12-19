package com.superhero.superserummod.registry;

import com.superhero.superserummod.SuperSerumMod;
import com.superhero.superserummod.entity.TimePortal;
import com.superhero.superserummod.entity.TimeRemnant;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
  public static final DeferredRegister<EntityType<?>> ENTITIES =
    DeferredRegister.create(Registries.ENTITY_TYPE, SuperSerumMod.MODID);

  public static final DeferredHolder<
    EntityType<?>,
    EntityType<TimeRemnant>
  > TIME_REMNANT = ENTITIES.register("time_remnant", () ->
    EntityType.Builder.of(TimeRemnant::new, MobCategory.MISC)
      .sized(0.6f, 1.8f)
      .eyeHeight(1.62f)
      .clientTrackingRange(10)
      .noSummon()
      .build("time_remnant")
  );

  public static final DeferredHolder<
    EntityType<?>,
    EntityType<TimePortal>
  > TIME_PORTAL = ENTITIES.register("time_render", () ->
    EntityType.Builder.<TimePortal>of(TimePortal::new, MobCategory.MISC)
      .sized(2.5f, 2.6f)
      .clientTrackingRange(10)
      .updateInterval(20)
      .noSummon()
      .fireImmune()
      .build("time_portal")
  );

  private ModEntities() {}

  public static void register(IEventBus bus) {
    ENTITIES.register(bus);
    bus.addListener(ModEntities::registerAttributes);
  }

  private static void registerAttributes(EntityAttributeCreationEvent event) {
    event.put(TIME_REMNANT.get(), TimeRemnant.createAttributes().build());
  }
}
