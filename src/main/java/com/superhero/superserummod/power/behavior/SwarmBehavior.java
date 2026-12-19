package com.superhero.superserummod.power.behavior;

import com.superhero.superserummod.power.PowerBehavior;
import com.superhero.superserummod.power.SwarmForm;
import net.minecraft.server.level.ServerPlayer;

/** Swarm: the voxel body is drawn client side; its forms and protections live in SwarmForm */
public class SwarmBehavior implements PowerBehavior {
  @Override
  public void onDeactivate(ServerPlayer player) {
    SwarmForm.onPowerOff(player); // back into a body (waits for room if needed)
  }
}
