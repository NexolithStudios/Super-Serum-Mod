package com.superhero.superserummod.client;

import com.superhero.superserummod.power.FlightDimensions;
import com.superhero.superserummod.power.Power;
import com.superhero.superserummod.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import org.joml.Vector3f;

/** Super Speed visuals: a golden spark trail for every speedster you can see, and a calmer FOV */
public final class SpeedEffects {
  private static final double TRAIL_SPEED = 0.35; // blocks/tick before the trail shows
  private static final float MAX_FOV = 1.3f; // vanilla sprinting is about 1.15
  private static final DustParticleOptions GOLD = new DustParticleOptions(
    new Vector3f(1f, 0.8f, 0.2f),
    1.2f
  );

  private SpeedEffects() {}

  public static boolean hasSpeed(Player player) {
    return player.getData(ModAttachments.POWERS).isActive(Power.SUPER_SPEED);
  }

  public static void onClientTick(ClientTickEvent.Post event) {
    ClientLevel level = Minecraft.getInstance().level;
    if (level == null || Minecraft.getInstance().isPaused()) {
      return;
    }
    RandomSource random = level.random;

    for (Player player : level.players()) {
      if (!hasSpeed(player) || player.isSpectator()) {
        continue;
      }
      Vec3 from = new Vec3(player.xo, player.yo, player.zo);
      Vec3 motion = player.position().subtract(from);
      if (motion.horizontalDistance() < TRAIL_SPEED) {
        continue;
      }

      // spread the particles along the whole distance moved this tick, so there are no gaps
      int count = 2 + (int) (motion.length() * 3);
      for (int i = 0; i < count; i++) {
        Vec3 point = from.add(motion.scale(random.nextDouble()));
        double y = point.y + random.nextDouble() * player.getBbHeight();
        double spread = player.getBbWidth() * 0.6;
        double x = point.x + (random.nextDouble() - 0.5) * spread;
        double z = point.z + (random.nextDouble() - 0.5) * spread;

        level.addParticle(GOLD, x, y, z, 0, 0, 0);
        if (random.nextInt(3) == 0) {
          level.addParticle(
            ParticleTypes.ELECTRIC_SPARK,
            x,
            y,
            z,
            (random.nextDouble() - 0.5) * 0.2,
            (random.nextDouble() - 0.5) * 0.2,
            (random.nextDouble() - 0.5) * 0.2
          );
        }
      }

      // dust kicked up at the feet
      if (player.onGround() && random.nextInt(2) == 0) {
        level.addParticle(
          ParticleTypes.CLOUD,
          from.x,
          from.y + 0.1,
          from.z,
          -motion.x * 0.1,
          0.02,
          -motion.z * 0.1
        );
      }

      // splashes while running on water
      BlockPos under = BlockPos.containing(
        player.getX(),
        player.getY() - 0.2,
        player.getZ()
      );
      if (
        level.getFluidState(under).is(FluidTags.WATER) && !player.isUnderWater()
      ) {
        for (int i = 0; i < 4; i++) {
          level.addParticle(
            ParticleTypes.SPLASH,
            from.x + (random.nextDouble() - 0.5),
            from.y + 0.1,
            from.z + (random.nextDouble() - 0.5),
            0,
            0.2,
            0
          );
        }
      }

      // sparks while running on lava
      if (level.getFluidState(under).is(FluidTags.LAVA) && !player.isInLava()) {
        for (int i = 0; i < 2; i++) {
          level.addParticle(
            ParticleTypes.LAVA,
            from.x + (random.nextDouble() - 0.5),
            from.y + 0.1,
            from.z + (random.nextDouble() - 0.5),
            0,
            0,
            0
          );
        }
      }
      level.addParticle(
        ParticleTypes.FLAME,
        from.x,
        from.y + 0.1,
        from.z,
        0,
        0.05,
        0
      );
    }
  }

  /** Vanilla widens the view with move speed - at 3x that's way too much */
  public static void onComputeFov(ComputeFovModifierEvent event) {
    Player player = event.getPlayer();
    if (hasSpeed(player) && !FlightDimensions.isFlying(player)) {
      event.setNewFovModifier(Math.min(event.getNewFovModifier(), MAX_FOV));
    }
  }
}
