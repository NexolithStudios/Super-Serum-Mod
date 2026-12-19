package com.superhero.superserummod.client;

import com.superhero.superserummod.network.SwarmActionPayload;
import com.superhero.superserummod.power.SwarmForm;
import com.superhero.superserummod.power.SwarmState.Mode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/** Swarm on the client: climb and transfer keys, crawling on walls, squeezing, smothering, no hands */
public final class SwarmControls {
  private static final double CLIMB_SPEED = 0.36; // a little faster than sprinting
  private static final double SURFACE_REACH = 0.06; // within the server's own "touching blocks" check, so crawling never counts as flying
  private static final int SQUEEZE_RETRY = 10;
  private static final DustParticleOptions MARK_OK = new DustParticleOptions(
    new Vector3f(0.65f, 0.45f, 1f),
    1.2f
  );
  private static final DustParticleOptions MARK_BAD = new DustParticleOptions(
    new Vector3f(1f, 0.25f, 0.25f),
    1.2f
  );

  private static boolean aiming;
  private static int squeezeWait;

  private SwarmControls() {}

  public static void onClientTick(ClientTickEvent.Post event) {
    LocalPlayer player = Minecraft.getInstance().player;
    if (player == null) {
      aiming = false;
      return;
    }
    Mode mode = SwarmForm.mode(player);
    boolean active = SwarmForm.isActive(player);

    while (ModKeyMappings.SWARM_CLIMB.consumeClick()) {
      if (active || mode == Mode.CLIMB) {
        send(SwarmActionPayload.of(SwarmForm.ACTION_CLIMB));
      }
    }
    while (ModKeyMappings.SWARM_TRANSFER.consumeClick()) {
      if (!active) {
        continue;
      }
      if (!aiming) {
        aiming = true;
        player.displayClientMessage(
          Component.translatable(
            "message.superserummod.swarm_transfer_aim",
            ModKeyMappings.SWARM_TRANSFER.getTranslatedKeyMessage()
          ),
          true
        );
      } else {
        aiming = false;
        send(SwarmActionPayload.of(SwarmForm.ACTION_TRANSFER));
      }
    }
    if (aiming && (!active || mode != Mode.BODY)) {
      aiming = false;
    }
    if (aiming) {
      markTarget(player);
    }
    if (squeezeWait > 0) {
      squeezeWait--;
    }
  }

  /** Sparkles where the body would rebuild (red: can't land there) */
  private static void markTarget(LocalPlayer player) {
    HitResult hit = player.pick(SwarmForm.TRANSFER_RANGE, 1f, false);
    if (
      !(hit instanceof BlockHitResult block) ||
      hit.getType() != HitResult.Type.BLOCK
    ) {
      return;
    }
    BlockPos spot = SwarmForm.landingSpot(
      player,
      block.getBlockPos(),
      block.getDirection()
    );
    Vec3 at = spot != null ? Vec3.atBottomCenterOf(spot) : hit.getLocation();
    DustParticleOptions mark = spot != null ? MARK_OK : MARK_BAD;
    for (int i = 0; i < 3; i++) {
      player
        .level()
        .addParticle(
          mark,
          at.x + (player.getRandom().nextDouble() - 0.5) * 0.6,
          at.y + player.getRandom().nextDouble() * (spot != null ? 1.8 : 0.3),
          at.z + (player.getRandom().nextDouble() - 0.5) * 0.6,
          0,
          0.02,
          0
        );
    }
  }

  /** Frozen while flying to a transfer spot or wrapped around a mob */
  public static void onMovementInput(MovementInputUpdateEvent event) {
    Mode mode = SwarmForm.mode(event.getEntity());
    if (mode != Mode.TRANSFER && mode != Mode.SMOTHER) {
      return;
    }
    Input input = event.getInput();
    input.forwardImpulse = 0;
    input.leftImpulse = 0;
    input.up = false;
    input.down = false;
    input.left = false;
    input.right = false;
    input.jumping = false;
    input.shiftKeyDown = false;
  }

  public static void onPlayerTick(PlayerTickEvent.Pre event) {
    if (!(event.getEntity() instanceof LocalPlayer player)) {
      return;
    }
    Mode mode = SwarmForm.mode(player);
    switch (mode) {
      case CLIMB -> crawl(player);
      case TRANSFER, SMOTHER -> {
        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(0, Math.min(motion.y, 0), 0);
      }
      case BODY, CUBE -> {
        if (SwarmForm.isActive(player)) {
          trySqueeze(player);
        }
      }
    }
  }

  /** The blob sticks to any surface it touches and crawls where you look */
  private static void crawl(LocalPlayer player) {
    AABB reach = player.getBoundingBox().inflate(SURFACE_REACH);
    if (player.level().noCollision(player, reach)) {
      return; // nothing to hold on to: it falls (and falls never hurt it)
    }
    Vec3 look = player.getLookAngle();
    Vec3 left = new Vec3(look.z, 0, -look.x);
    if (left.lengthSqr() > 1.0E-4) {
      left = left.normalize();
    }
    Vec3 move = look.scale(player.zza).add(left.scale(player.xxa));
    if (player.input.jumping) {
      move = move.add(0, 1, 0);
    }
    if (player.input.shiftKeyDown) {
      move = move.add(0, -1, 0);
    }
    player.setDeltaMovement(
      move.lengthSqr() > 1.0E-4
        ? move.normalize().scale(CLIMB_SPEED)
        : Vec3.ZERO
    );
    player.resetFallDistance();
  }

  /** Walking into bars, a fence, a door or a slab: ask the server to flow through */
  private static void trySqueeze(LocalPlayer player) {
    if (squeezeWait > 0 || !player.horizontalCollision || player.zza <= 0) {
      return;
    }
    Direction dir = player.getDirection();
    if (SwarmForm.squeezeTarget(player, dir) != null) {
      squeezeWait = SQUEEZE_RETRY;
      send(new SwarmActionPayload(SwarmForm.ACTION_SQUEEZE, -1, dir));
    }
  }

  /** Left click: smother a mob (or let go). Small forms have no hands at all. */
  public static void onInteract(
    InputEvent.InteractionKeyMappingTriggered event
  ) {
    Minecraft mc = Minecraft.getInstance();
    LocalPlayer player = mc.player;
    if (player == null) {
      return;
    }
    Mode mode = SwarmForm.mode(player);
    if (aiming && event.isAttack()) {
      aiming = false; // left click cancels the transfer
      cancel(event);
      return;
    }
    if (mode == Mode.SMOTHER) {
      if (event.isAttack()) {
        send(
          new SwarmActionPayload(SwarmForm.ACTION_SMOTHER, -1, Direction.NORTH)
        );
      }
      cancel(event);
      return;
    }
    if (mode != Mode.BODY) {
      cancel(event);
      return;
    }
    if (
      event.isAttack() &&
      SwarmForm.isActive(player) &&
      mc.hitResult instanceof EntityHitResult hit &&
      hit.getEntity() instanceof Mob mob &&
      SwarmForm.canSmother(mob)
    ) {
      send(
        new SwarmActionPayload(
          SwarmForm.ACTION_SMOTHER,
          mob.getId(),
          Direction.NORTH
        )
      );
      cancel(event);
    }
  }

  private static void cancel(InputEvent.InteractionKeyMappingTriggered event) {
    event.setCanceled(true);
    event.setSwingHand(false);
  }

  private static void send(SwarmActionPayload payload) {
    PacketDistributor.sendToServer(payload);
  }
}
