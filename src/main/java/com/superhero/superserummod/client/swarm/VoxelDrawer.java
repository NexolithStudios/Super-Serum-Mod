package com.superhero.superserummod.client.swarm;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** Draws each voxel as a box lined up with its skin, thin as a tile on the body, a cube when loose */
final class VoxelDrawer {
  private static final float TILE_THICKNESS = 0.3f; // of a full cube
  private static final float[] U = new float[3],
    W = new float[3],
    N = new float[3];

  private VoxelDrawer() {}

  static void draw(
    PoseStack.Pose pose,
    VertexConsumer v,
    SwarmCloud cloud,
    int light
  ) {
    VoxelBody body = cloud.body;
    for (int i = 0; i < body.count; i++) {
      VoxelBody shape = cloud.shapeOf(i);
      int j = cloud.shapeIndex(i);
      float loose = cloud.loose[i];

      // the skin's own axes: along its rows (U), across (W), out of the body (N)
      N[0] = shape.nx[j];
      N[1] = shape.ny[j];
      N[2] = shape.nz[j];
      U[0] = shape.ux[j];
      U[1] = shape.uy[j];
      U[2] = shape.uz[j];
      if (cloud.aligned[i] > 0.5f) {
        // packed into the cube: lined up with the world
        N[0] = 0;
        N[1] = 1;
        N[2] = 0;
        U[0] = 1;
        U[1] = 0;
        U[2] = 0;
      }
      W[0] = N[1] * U[2] - N[2] * U[1];
      W[1] = N[2] * U[0] - N[0] * U[2];
      W[2] = N[0] * U[1] - N[1] * U[0];

      float angle = cloud.spin[i] * loose;
      if (angle != 0f) {
        rotate(U, cloud.axisX[i], cloud.axisY[i], cloud.axisZ[i], angle);
        rotate(W, cloud.axisX[i], cloud.axisY[i], cloud.axisZ[i], angle);
        rotate(N, cloud.axisX[i], cloud.axisY[i], cloud.axisZ[i], angle);
      }

      float h = (body.size[i] / 2) * cloud.scale[i];
      float hn = h * Mth.lerp(loose, TILE_THICKNESS, 1f);
      int argb = body.color[i];
      int r = (argb >> 16) & 0xFF,
        g = (argb >> 8) & 0xFF,
        b = argb & 0xFF;
      float cx = cloud.px[i],
        cy = cloud.py[i],
        cz = cloud.pz[i];

      face(pose, v, r, g, b, light, cx, cy, cz, N, hn, U, h, W, h, 1);
      face(pose, v, r, g, b, light, cx, cy, cz, N, hn, U, h, W, h, -1);
      face(pose, v, r, g, b, light, cx, cy, cz, U, h, W, h, N, hn, 1);
      face(pose, v, r, g, b, light, cx, cy, cz, U, h, W, h, N, hn, -1);
      face(pose, v, r, g, b, light, cx, cy, cz, W, h, N, hn, U, h, 1);
      face(pose, v, r, g, b, light, cx, cy, cz, W, h, N, hn, U, h, -1);
    }
  }

  /** A still voxel body (the first-person arm): full cubes, second layer lifted off */
  static void drawStill(
    PoseStack.Pose pose,
    VertexConsumer v,
    VoxelBody body,
    int light,
    float layerLift
  ) {
    for (int i = 0; i < body.count; i++) {
      N[0] = body.nx[i];
      N[1] = body.ny[i];
      N[2] = body.nz[i];
      U[0] = body.ux[i];
      U[1] = body.uy[i];
      U[2] = body.uz[i];
      W[0] = N[1] * U[2] - N[2] * U[1];
      W[1] = N[2] * U[0] - N[0] * U[2];
      W[2] = N[0] * U[1] - N[1] * U[0];

      float h = body.size[i] / 2;
      float lift = body.outer[i] ? layerLift : 0;
      float cx = body.x[i] + N[0] * lift,
        cy = body.y[i] + N[1] * lift,
        cz = body.z[i] + N[2] * lift;
      int argb = body.color[i];
      int r = (argb >> 16) & 0xFF,
        g = (argb >> 8) & 0xFF,
        b = argb & 0xFF;

      face(pose, v, r, g, b, light, cx, cy, cz, N, h, U, h, W, h, 1);
      face(pose, v, r, g, b, light, cx, cy, cz, N, h, U, h, W, h, -1);
      face(pose, v, r, g, b, light, cx, cy, cz, U, h, W, h, N, h, 1);
      face(pose, v, r, g, b, light, cx, cy, cz, U, h, W, h, N, h, -1);
      face(pose, v, r, g, b, light, cx, cy, cz, W, h, N, h, U, h, 1);
      face(pose, v, r, g, b, light, cx, cy, cz, W, h, N, h, U, h, -1);
    }
  }

  /** Rodrigues' rotation of vec around a unit axis */
  private static void rotate(
    float[] vec,
    float kx,
    float ky,
    float kz,
    float angle
  ) {
    float cos = Mth.cos(angle),
      sin = Mth.sin(angle);
    float dot = kx * vec[0] + ky * vec[1] + kz * vec[2];
    float crossX = ky * vec[2] - kz * vec[1];
    float crossY = kz * vec[0] - kx * vec[2];
    float crossZ = kx * vec[1] - ky * vec[0];
    float x = vec[0] * cos + crossX * sin + kx * dot * (1 - cos);
    float y = vec[1] * cos + crossY * sin + ky * dot * (1 - cos);
    float z = vec[2] * cos + crossZ * sin + kz * dot * (1 - cos);
    vec[0] = x;
    vec[1] = y;
    vec[2] = z;
  }

  /** One face: pushed out along `out`, spanning `a` and `b` */
  private static void face(
    PoseStack.Pose pose,
    VertexConsumer v,
    int r,
    int g,
    int b,
    int light,
    float cx,
    float cy,
    float cz,
    float[] out,
    float outSize,
    float[] a,
    float aSize,
    float[] bb,
    float bSize,
    int sign
  ) {
    float fx = cx + out[0] * outSize * sign;
    float fy = cy + out[1] * outSize * sign;
    float fz = cz + out[2] * outSize * sign;
    float ax = a[0] * aSize,
      ay = a[1] * aSize,
      az = a[2] * aSize;
    float bx = bb[0] * bSize,
      by = bb[1] * bSize,
      bz = bb[2] * bSize;
    float nx = out[0] * sign,
      ny = out[1] * sign,
      nz = out[2] * sign;
    vertex(
      pose,
      v,
      r,
      g,
      b,
      light,
      nx,
      ny,
      nz,
      fx - ax - bx,
      fy - ay - by,
      fz - az - bz
    );
    vertex(
      pose,
      v,
      r,
      g,
      b,
      light,
      nx,
      ny,
      nz,
      fx + ax - bx,
      fy + ay - by,
      fz + az - bz
    );
    vertex(
      pose,
      v,
      r,
      g,
      b,
      light,
      nx,
      ny,
      nz,
      fx + ax + bx,
      fy + ay + by,
      fz + az + bz
    );
    vertex(
      pose,
      v,
      r,
      g,
      b,
      light,
      nx,
      ny,
      nz,
      fx - ax + bx,
      fy - ay + by,
      fz - az + bz
    );
  }

  private static void vertex(
    PoseStack.Pose pose,
    VertexConsumer v,
    int r,
    int g,
    int b,
    int light,
    float nx,
    float ny,
    float nz,
    float x,
    float y,
    float z
  ) {
    v
      .addVertex(pose, x, y, z)
      .setColor(r, g, b, 255)
      .setUv(0, 0)
      .setOverlay(OverlayTexture.NO_OVERLAY)
      .setLight(light)
      .setNormal(pose, nx, ny, nz);
  }
}
