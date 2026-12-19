package com.superhero.superserummod.client.portal;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/** A camera we can put anywhere: the eye on the far side of a portal */
public class PortalCamera extends Camera {
  void place(
    BlockGetter level,
    Entity entity,
    Vec3 pos,
    float yaw,
    float pitch,
    float partialTick
  ) {
    setup(level, entity, true, false, partialTick); // "detatched", so you can see yourself through it
    setRotation(yaw, pitch, 0);
    setPosition(pos);
  }
}
