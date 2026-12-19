package com.superhero.superserummod.power;

import net.minecraft.core.BlockPos;

/** What a Swarm player's voxels are doing right now (server decides, every client gets a copy) */
public final class SwarmState {
  public enum Mode {
    /** The voxel body in the player's shape (or the normal player when Swarm is off) */
    BODY,
    /** Folded into a small cube (sneak): fits through 1-block holes */
    CUBE,
    /** A crawling blob that sticks to walls and ceilings */
    CLIMB,
    /** Voxels flying to a spot up to 50 blocks away */
    TRANSFER,
    /** Wrapped around a mob, choking it */
    SMOTHER;

    /** These modes shrink the hitbox */
    public boolean small() {
      return this == CUBE || this == CLIMB || this == SMOTHER;
    }

    public static Mode byId(int id) {
      Mode[] all = values();
      return id >= 0 && id < all.length ? all[id] : BODY;
    }
  }

  public Mode mode = Mode.BODY;
  /** SMOTHER: the mob's entity id */
  public int target = -1;
  /** TRANSFER: where the body rebuilds (bottom center of this block) */
  public BlockPos pos = BlockPos.ZERO;
  /** TRANSFER: how long the flight takes, in ticks */
  public int duration;

  // server only
  public long startTick;
  public long lastSqueeze;
  public long lastNoRoomMessage;
}
