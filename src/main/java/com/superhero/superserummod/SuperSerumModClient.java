package com.superhero.superserummod;

import com.superhero.superserummod.client.*;
import com.superhero.superserummod.client.codex.MachineRecipePageRenderer;
import com.superhero.superserummod.client.debug.DebugLogAppender;
import com.superhero.superserummod.client.debug.DebugMenu;
import com.superhero.superserummod.client.portal.PortalRenderTypes;
import com.superhero.superserummod.client.portal.PortalView;
import com.superhero.superserummod.client.renderer.SonicBoomRenderer;
import com.superhero.superserummod.client.renderer.TimePortalRenderer;
import com.superhero.superserummod.client.renderer.TimeRemnantRenderer;
import com.superhero.superserummod.client.swarm.SwarmRenderer;
import com.superhero.superserummod.item.MachineBlockItem;
import com.superhero.superserummod.registry.ModBlockEntities;
import com.superhero.superserummod.registry.ModEntities;
import com.superhero.superserummod.registry.ModFluids;
import com.superhero.superserummod.registry.ModItems;
import com.superhero.superserummod.registry.ModMenuTypes;
import com.superhero.superserummod.screen.CentrifugeScreen;
import com.superhero.superserummod.screen.CrystallizerScreen;
import com.superhero.superserummod.screen.HydraulicPressScreen;
import com.superhero.superserummod.screen.MixerScreen;
import java.util.List;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.model.DynamicFluidContainerModel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredItem;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.GeoItemRenderer;

@Mod(value = SuperSerumMod.MODID, dist = Dist.CLIENT)
public class SuperSerumModClient {
  public SuperSerumModClient(IEventBus modEventBus) {
    modEventBus.addListener(SuperSerumModClient::registerScreens);
    modEventBus.addListener(SuperSerumModClient::registerRenderers);
    modEventBus.addListener(SuperSerumModClient::clientSetup);
    modEventBus.addListener(SuperSerumModClient::registerClientExtensions);
    modEventBus.addListener(SuperSerumModClient::registerItemColors);
    modEventBus.addListener(ModKeyMappings::register);
    modEventBus.addListener(SuperSerumModClient::registerGuiLayers);
    modEventBus.addListener(PortalRenderTypes::registerShaders);
    NeoForge.EVENT_BUS.addListener(PowerKeyHandler::onClientTick);
    NeoForge.EVENT_BUS.addListener(FlightController::onPlayerTick);
    NeoForge.EVENT_BUS.addListener(FlightController::onComputeFov);
    NeoForge.EVENT_BUS.addListener(FlightPose::onClientTick);
    NeoForge.EVENT_BUS.addListener(
      EventPriority.LOWEST,
      FlightPose::onRenderPre
    );
    NeoForge.EVENT_BUS.addListener(FlightPose::onRenderPost);
    NeoForge.EVENT_BUS.addListener(SonicBoomRenderer::onRenderLevelStage);
    NeoForge.EVENT_BUS.addListener(LaserRenderer::onClientTick);
    NeoForge.EVENT_BUS.addListener(LaserRenderer::onRenderLevelStage);
    NeoForge.EVENT_BUS.addListener(SpeedEffects::onClientTick);
    NeoForge.EVENT_BUS.addListener(SpeedEffects::onComputeFov);
    NeoForge.EVENT_BUS.addListener(SpeedControls::onClientTick);
    NeoForge.EVENT_BUS.addListener(SpeedControls::onMouseScroll);
    NeoForge.EVENT_BUS.addListener(SpeedMovement::onPlayerTick);
    NeoForge.EVENT_BUS.addListener(SpeedWheel::onClientTick);
    NeoForge.EVENT_BUS.addListener(SpeedPose::onClientTick);
    NeoForge.EVENT_BUS.addListener(PhasingEffects::onClientTick);
    NeoForge.EVENT_BUS.addListener(PhasingEffects::onRenderPre);
    NeoForge.EVENT_BUS.addListener(PhasingEffects::onRenderPost);
    NeoForge.EVENT_BUS.addListener(PhasingEffects::onBlockOverlay);
    NeoForge.EVENT_BUS.addListener(StrengthControls::onInteract);
    NeoForge.EVENT_BUS.addListener(PowerAnimations::onClientTick);
    NeoForge.EVENT_BUS.addListener(CarryRender::onRenderPre);
    NeoForge.EVENT_BUS.addListener(CarryRender::onRenderPost);
    NeoForge.EVENT_BUS.addListener(SwarmRenderer::onRenderLevelStage);
    NeoForge.EVENT_BUS.addListener(
      EventPriority.HIGHEST,
      SwarmRenderer::onRenderPlayerPre
    );
    NeoForge.EVENT_BUS.addListener(SwarmRenderer::onRenderArm);
    NeoForge.EVENT_BUS.addListener(DebugMenu::onClientTick);
    NeoForge.EVENT_BUS.addListener(RemnantWheel::onClientTick);
    NeoForge.EVENT_BUS.addListener(SwitchWalk::onMovementInput);
    NeoForge.EVENT_BUS.addListener(SwitchWalk::onClientTick);
    NeoForge.EVENT_BUS.addListener(SwarmControls::onClientTick);
    NeoForge.EVENT_BUS.addListener(SwarmControls::onPlayerTick);
    NeoForge.EVENT_BUS.addListener(SwarmControls::onInteract);
    NeoForge.EVENT_BUS.addListener(SwarmControls::onMovementInput);
    NeoForge.EVENT_BUS.addListener(PortalView::onRenderFrame);
    NeoForge.EVENT_BUS.addListener(PortalView::onRenderLevelStage);
  }

  private static void registerScreens(RegisterMenuScreensEvent event) {
    event.register(
      ModMenuTypes.HYDRAULIC_PRESS.get(),
      HydraulicPressScreen::new
    );
    event.register(ModMenuTypes.MIXER.get(), MixerScreen::new);
    event.register(ModMenuTypes.CRYSTALLIZER.get(), CrystallizerScreen::new);
    event.register(ModMenuTypes.CENTRIFUGE.get(), CentrifugeScreen::new);
  }

  private static void registerRenderers(
    EntityRenderersEvent.RegisterRenderers event
  ) {
    event.registerEntityRenderer(
      ModEntities.TIME_REMNANT.get(),
      TimeRemnantRenderer::new
    );
    event.registerEntityRenderer(
      ModEntities.TIME_PORTAL.get(),
      TimePortalRenderer::new
    );
    // the model, animation and texture are found by the block entity's name
    event.registerBlockEntityRenderer(
      ModBlockEntities.HYDRAULIC_PRESS.get(),
      ctx -> new GeoBlockRenderer<>(ModBlockEntities.HYDRAULIC_PRESS.get())
    );
    event.registerBlockEntityRenderer(ModBlockEntities.MIXER.get(), ctx ->
      new GeoBlockRenderer<>(ModBlockEntities.MIXER.get())
    );
    event.registerBlockEntityRenderer(
      ModBlockEntities.CRYSTALLIZER.get(),
      ctx -> new GeoBlockRenderer<>(ModBlockEntities.CRYSTALLIZER.get())
    );
    event.registerBlockEntityRenderer(ModBlockEntities.CENTRIFUGE.get(), ctx ->
      new GeoBlockRenderer<>(ModBlockEntities.CENTRIFUGE.get())
    );
  }

  private static void clientSetup(FMLClientSetupEvent event) {
    DebugLogAppender.install();
    ItemBlockRenderTypes.setRenderLayer(
      ModFluids.SUPERIUM_SOLUTION.get(),
      RenderType.translucent()
    );
    ItemBlockRenderTypes.setRenderLayer(
      ModFluids.FLOWING_SUPERIUM_SOLUTION.get(),
      RenderType.translucent()
    );
    event.enqueueWork(PowerAnimations::register);
    event.enqueueWork(MachineRecipePageRenderer::register);
  }

  private static void registerClientExtensions(
    RegisterClientExtensionsEvent event
  ) {
    event.registerFluidType(
      new IClientFluidTypeExtensions() {
        private final ResourceLocation still =
          ResourceLocation.withDefaultNamespace("block/water_still");

        private final ResourceLocation flowing =
          ResourceLocation.withDefaultNamespace("block/water_flow");

        private final ResourceLocation overlay =
          ResourceLocation.withDefaultNamespace("block/water_overlay");

        @Override
        public ResourceLocation getStillTexture() {
          return still;
        }

        @Override
        public ResourceLocation getFlowingTexture() {
          return flowing;
        }

        @Override
        public ResourceLocation getOverlayTexture() {
          return overlay;
        }

        @Override
        public int getTintColor() {
          return ModFluids.SOLUTION_COLOR;
        }
      },
      ModFluids.SUPERIUM_SOLUTION_TYPE.get()
    );

    for (DeferredItem<MachineBlockItem> machine : List.of(
      ModItems.HYDRAULIC_PRESS,
      ModItems.MIXER,
      ModItems.CRYSTALLIZER,
      ModItems.CENTRIFUGE
    )) {
      event.registerItem(
        new IClientItemExtensions() {
          private GeoItemRenderer<MachineBlockItem> renderer;

          @Override
          public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (renderer == null) {
              renderer = new GeoItemRenderer<>(
                new DefaultedBlockGeoModel<>(machine.getId())
              );
            }
            return renderer;
          }
        },
        machine.get()
      );
    }
  }

  private static void registerItemColors(
    RegisterColorHandlersEvent.Item event
  ) {
    event.register(
      new DynamicFluidContainerModel.Colors(),
      ModItems.SUPERIUM_SOLUTION_BUCKET.get()
    );
  }

  private static void registerGuiLayers(RegisterGuiLayersEvent event) {
    event.registerAbove(
      VanillaGuiLayers.HOTBAR,
      ResourceLocation.fromNamespaceAndPath(SuperSerumMod.MODID, "abilities"),
      new AbilityHud()
    );
  }
}
