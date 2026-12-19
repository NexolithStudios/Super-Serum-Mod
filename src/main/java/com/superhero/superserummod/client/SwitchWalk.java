package com.superhero.superserummod.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

/** During a switch: hold still while the portals open, then walk straight in */
public final class SwitchWalk {
  private static int delay;
  private static int walk;

  private SwitchWalk() {}

  public static void start(int delayTicks, int walkTicks) {
    delay = delayTicks;
    walk = walkTicks;
  }

  public static void onMovementInput(MovementInputUpdateEvent event) {
    if (walk <= 0) {
      return;
    }
    Input input = event.getInput();
    boolean walking = delay <= 0;
    input.forwardImpulse = walking ? 1 : 0;
    input.leftImpulse = 0;
    input.up = walking;
    input.down = false;
    input.left = false;
    input.right = false;
    input.jumping = false;
    input.shiftKeyDown = false;
  }

  public static void onClientTick(ClientTickEvent.Post event) {
    if (walk <= 0) {
      return;
    }
    Minecraft mc = Minecraft.getInstance();
    if (mc.player == null) {
      walk = 0;
      return;
    }
    mc.player.setSprinting(false); // walk, don't run past the portal
    if (delay > 0) {
      delay--;
    } else {
      walk--;
    }
  }
}
