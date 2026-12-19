package com.superhero.superserummod.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

public final class ModKeyMappings {
  public static final String CATEGORY = "key.categories.superserummod";

  // Z / V / B: unused by vanilla (X and C are the creative hotbar keys)
  public static final KeyMapping[] SLOTS = {
    slot(0, GLFW.GLFW_KEY_Z),
    slot(1, GLFW.GLFW_KEY_V),
    slot(2, GLFW.GLFW_KEY_B),
  };
  public static final KeyMapping DEBUG_MENU = key(
    "debug_menu",
    GLFW.GLFW_KEY_F6
  );
  public static final KeyMapping SPEED_UP = key(
    "speed_up",
    GLFW.GLFW_KEY_EQUAL
  );
  public static final KeyMapping SPEED_DOWN = key(
    "speed_down",
    GLFW.GLFW_KEY_MINUS
  );
  public static final KeyMapping SPEED_SCROLL = key(
    "speed_scroll",
    GLFW.GLFW_KEY_LEFT_ALT
  ); // hold + scroll
  public static final KeyMapping SPEED_WHEEL = key(
    "speed_wheel",
    GLFW.GLFW_KEY_R
  );
  public static final KeyMapping REMNANT_WHEEL = key(
    "remnant_wheel",
    GLFW.GLFW_KEY_G
  );
  public static final KeyMapping SWARM_CLIMB = key(
    "swarm_climb",
    GLFW.GLFW_KEY_H
  );
  public static final KeyMapping SWARM_TRANSFER = key(
    "swarm_transfer",
    GLFW.GLFW_KEY_J
  );

  private ModKeyMappings() {}

  private static KeyMapping slot(int index, int key) {
    return new KeyMapping(
      "key.superserummod.ability_" + (index + 1),
      KeyConflictContext.IN_GAME,
      InputConstants.Type.KEYSYM,
      key,
      CATEGORY
    );
  }

  private static KeyMapping key(String name, int key) {
    return new KeyMapping(
      "key.superserummod." + name,
      KeyConflictContext.IN_GAME,
      InputConstants.Type.KEYSYM,
      key,
      CATEGORY
    );
  }

  public static void register(RegisterKeyMappingsEvent event) {
    for (KeyMapping mapping : SLOTS) {
      event.register(mapping);
    }
    event.register(DEBUG_MENU);
    event.register(SPEED_UP);
    event.register(SPEED_DOWN);
    event.register(SPEED_SCROLL);
    event.register(SPEED_WHEEL);
    event.register(REMNANT_WHEEL);
    event.register(SWARM_CLIMB);
    event.register(SWARM_TRANSFER);
  }
}
