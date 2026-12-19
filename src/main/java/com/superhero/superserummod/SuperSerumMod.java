package com.superhero.superserummod;

import com.mojang.logging.LogUtils;
import com.superhero.superserummod.compat.codex.CodexPages;
import com.superhero.superserummod.network.ModNetworking;
import com.superhero.superserummod.power.FlightDimensions;
import com.superhero.superserummod.power.SwarmForm;
import com.superhero.superserummod.registry.ModAttachments;
import com.superhero.superserummod.registry.ModBlockEntities;
import com.superhero.superserummod.registry.ModBlocks;
import com.superhero.superserummod.registry.ModCreativeTabs;
import com.superhero.superserummod.registry.ModDataComponents;
import com.superhero.superserummod.registry.ModEntities;
import com.superhero.superserummod.registry.ModFluids;
import com.superhero.superserummod.registry.ModItems;
import com.superhero.superserummod.registry.ModMenuTypes;
import com.superhero.superserummod.registry.ModRecipes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(SuperSerumMod.MODID)
public class SuperSerumMod {
  public static final String MODID = "superserummod";
  public static final Logger LOGGER = LogUtils.getLogger();

  public SuperSerumMod(IEventBus modEventBus) {
    ModAttachments.register(modEventBus);
    ModBlocks.register(modEventBus);
    ModBlockEntities.register(modEventBus);
    ModEntities.register(modEventBus);
    ModMenuTypes.register(modEventBus);
    ModItems.register(modEventBus);
    ModFluids.register(modEventBus);
    ModRecipes.register(modEventBus);
    ModCreativeTabs.register(modEventBus);
    ModDataComponents.register(modEventBus);
    modEventBus.addListener(ModNetworking::register);
    modEventBus.addListener(ModBlockEntities::registerCapabilities);
    modEventBus.addListener(SuperSerumMod::commonSetup);
    NeoForge.EVENT_BUS.addListener(FlightDimensions::onPlayerTick);
    NeoForge.EVENT_BUS.addListener(FlightDimensions::onEntitySize);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOW, SwarmForm::onEntitySize);
  }

  private static void commonSetup(FMLCommonSetupEvent event) {
    event.enqueueWork(CodexPages::registerLoaders);
  }
}
