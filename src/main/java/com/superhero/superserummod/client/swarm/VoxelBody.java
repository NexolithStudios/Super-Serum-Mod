package com.superhero.superserummod.client.swarm;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Skin pixels as voxels: position (relative to the feet), size, color, and which way the skin faced */
final class VoxelBody {
  private static final float CELL = 1 / 16f; // a bit bigger than one skin pixel on the body

  int count;
  float[] x, y, z, size;
  float[] nx, ny, nz; // the skin's facing (out of the body)
  float[] ux, uy, uz; // along the skin's rows, so tiles line up like the skin
  int[] color;
  boolean[] outer; // hat / jacket / sleeves / pants layer

  VoxelBody() {
    this(2048);
  }

  private VoxelBody(int capacity) {
    x = new float[capacity];
    y = new float[capacity];
    z = new float[capacity];
    size = new float[capacity];
    nx = new float[capacity];
    ny = new float[capacity];
    nz = new float[capacity];
    ux = new float[capacity];
    uy = new float[capacity];
    uz = new float[capacity];
    color = new int[capacity];
    outer = new boolean[capacity];
  }

  void add(
    float px,
    float py,
    float pz,
    float voxelSize,
    int argb,
    float fnx,
    float fny,
    float fnz,
    float fux,
    float fuy,
    float fuz,
    boolean outerLayer
  ) {
    if (count == x.length) {
      int grown = count * 2;
      x = Arrays.copyOf(x, grown);
      y = Arrays.copyOf(y, grown);
      z = Arrays.copyOf(z, grown);
      size = Arrays.copyOf(size, grown);
      nx = Arrays.copyOf(nx, grown);
      ny = Arrays.copyOf(ny, grown);
      nz = Arrays.copyOf(nz, grown);
      ux = Arrays.copyOf(ux, grown);
      uy = Arrays.copyOf(uy, grown);
      uz = Arrays.copyOf(uz, grown);
      color = Arrays.copyOf(color, grown);
      outer = Arrays.copyOf(outer, grown);
    }
    x[count] = px;
    y[count] = py;
    z[count] = pz;
    size[count] = voxelSize;
    color[count] = argb;
    nx[count] = fnx;
    ny[count] = fny;
    nz[count] = fnz;
    ux[count] = fux;
    uy[count] = fuy;
    uz[count] = fuz;
    outer[count] = outerLayer;
    count++;
  }

  void shift(float dx, float dy, float dz) {
    for (int i = 0; i < count; i++) {
      x[i] += dx;
      y[i] += dy;
      z[i] += dz;
    }
  }

  /** Drops base-layer voxels that an outer-layer voxel sits right on top of */
  VoxelBody withoutHiddenPixels() {
    Map<Long, List<Integer>> grid = new HashMap<>();
    for (int i = 0; i < count; i++) {
      if (outer[i]) {
        grid
          .computeIfAbsent(key(cell(x[i]), cell(y[i]), cell(z[i])), k ->
            new ArrayList<>()
          )
          .add(i);
      }
    }
    VoxelBody kept = new VoxelBody(Math.max(count, 16));
    for (int i = 0; i < count; i++) {
      if (!outer[i] && covered(grid, i)) {
        continue;
      }
      kept.add(
        x[i],
        y[i],
        z[i],
        size[i],
        color[i],
        nx[i],
        ny[i],
        nz[i],
        ux[i],
        uy[i],
        uz[i],
        outer[i]
      );
    }
    return kept;
  }

  private boolean covered(Map<Long, List<Integer>> grid, int i) {
    int cx = cell(x[i]),
      cy = cell(y[i]),
      cz = cell(z[i]);
    float reach = size[i] * 0.75f;
    for (int ox = -1; ox <= 1; ox++) {
      for (int oy = -1; oy <= 1; oy++) {
        for (int oz = -1; oz <= 1; oz++) {
          List<Integer> near = grid.get(key(cx + ox, cy + oy, cz + oz));
          if (near == null) {
            continue;
          }
          for (int j : near) {
            float dx = x[j] - x[i],
              dy = y[j] - y[i],
              dz = z[j] - z[i];
            if (dx * dx + dy * dy + dz * dz < reach * reach) {
              return true;
            }
          }
        }
      }
    }
    return false;
  }

  private static int cell(float v) {
    return (int) Math.floor(v / CELL);
  }

  private static long key(int cx, int cy, int cz) {
    return (
      ((long) (cx & 0x1FFFFF) << 42) |
      ((long) (cy & 0x1FFFFF) << 21) |
      (cz & 0x1FFFFF)
    );
  }

  float minY() {
    float min = Float.MAX_VALUE;
    for (int i = 0; i < count; i++) {
      min = Math.min(min, y[i]);
    }
    return min;
  }

  float maxY() {
    float max = -Float.MAX_VALUE;
    for (int i = 0; i < count; i++) {
      max = Math.max(max, y[i]);
    }
    return max;
  }
}
