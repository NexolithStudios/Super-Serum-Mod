package com.superhero.superserummod.debug;

import java.util.Set;
import java.util.UUID;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.loading.FMLEnvironment;

/** Who may open the debug menu and use its buttons */
public final class DebugAccess {
  private static final Set<UUID> ALLOWED = Set.of(
    UUID.fromString("fd2e8995-14fa-4553-81a2-53ffcf12b0c1")
  );

  private DebugAccess() {}

  /** Always allowed in a dev run (runClient), where players get a random offline UUID */
  public static boolean allowed(Player player) {
    return !FMLEnvironment.production || ALLOWED.contains(player.getUUID());
  }
}
