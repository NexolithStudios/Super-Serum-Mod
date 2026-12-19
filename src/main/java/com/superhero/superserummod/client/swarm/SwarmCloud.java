package com.superhero.superserummod.client.swarm;

import com.superhero.superserummod.power.SwarmState;
import com.superhero.superserummod.power.SwarmState.Mode;
import java.util.Arrays;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One player's swarm of voxels. They keep the player's shape and copy every move, come apart while
 * running, splash on hard landings, get knocked loose by hits, burst on explosions, and fold into the
 * cube, the climbing blob, the transfer stream or a shell around a smothered mob.
 */
final class SwarmCloud {
  enum Phase {
    MORPH_IN,
    SWARM,
    MORPH_OUT,
    DONE,
  }

  // turning on / off
  private static final float RIPPLE_TIME = 0.6f; // the pop travels head -> feet (and back up when leaving)
  private static final float POP_TIME = 0.35f; // one voxel popping out
  private static final float POP_HEIGHT = 0.18f; // how far it jumps off the body while popping
  private static final float MORPH_TIME = RIPPLE_TIME + POP_TIME + 0.1f;
  private static final float CRACKLE_GAP = 0.07f;

  // the living body
  private static final float SHIMMER = 0.012f; // idle drift so the body looks alive
  static final float LAYER_GAP = 0.09f; // second layer floats ~1.5 pixels off the body
  private static final float LAYER_BOB = 0.015f;
  private static final float SNAP_DISTANCE_SQR = 16f; // teleports: jump straight there
  private static final float BREAKUP_SPEED = 4f; // blocks per second before voxels start peeling off
  private static final float SPLASH_SPEED = 10f; // falling this fast splashes on landing
  private static final float SPRING = 45f; // pulls loose voxels back
  private static final float DAMPING = 9f;
  private static final float GRAVITY = 22f;
  private static final float MAX_OFFSET = 8f;

  // other shapes
  private static final float FORM_TIME = 0.3f; // one voxel moving into the cube / blob / shell
  private static final float FORM_SPREAD = 0.25f;
  private static final float CUBE_SIZE = 0.6f;
  private static final float BLOB_RADIUS = 0.32f;

  final VoxelBody body; // colors and sizes (from the first scan)
  private VoxelBody pose; // where every voxel sits this frame
  Phase phase = Phase.MORPH_IN;
  private float time;
  int scannedTick = Integer.MIN_VALUE;

  // what the drawer reads
  final float[] px, py, pz;
  /** 0 = flat tile on the body, 1 = full cube */
  final float[] loose;
  final float[] spin;
  final float[] axisX, axisY, axisZ;
  /** Size multiplier (smaller when packed into the cube) */
  final float[] scale;
  /** Above 0.5: lined up with the world instead of the skin (inside the cube) */
  final float[] aligned;

  // per voxel
  private final float[] delay, drift, followRate, extremity;
  private final float[] ox, oy, oz, vx, vy, vz, hold; // knocked-loose offset and its motion
  private final float[] tumble, tumbleSpeed, tumbleX, tumbleY, tumbleZ;
  private final float[] form, formDelay; // 0 = body, 1 = the current other shape
  private final float[] cubeX, cubeY, cubeZ, cubeScale;
  private final float[] blobX, blobY, blobZ;
  private final int[] shellFace;
  private final float[] shellA, shellB, flyDelay;
  private final RandomSource random = RandomSource.create();

  // the swarm's state
  private Mode mode = Mode.BODY;
  private Mode shape = Mode.CUBE; // the last non-body shape, so voxels leave it smoothly
  private float modeClock;
  private float transferClock;
  private float transferTime = 1f;
  private Vec3 transferFrom = Vec3.ZERO;
  private Vec3 transferTo = Vec3.ZERO;
  private int smotherTarget = -1;

  // what happened last frame
  private Vec3 lastFeet;
  private boolean wasOnGround = true;
  private float fallSpeed;
  private int lastHurtTime;
  private float lastCrackle = -1;
  private float crackle;
  private SoundEvent sound;
  private float soundPitch;

  SwarmCloud(VoxelBody body, Vec3 feet) {
    this.body = body;
    this.pose = body;
    int n = body.count;
    px = new float[n];
    py = new float[n];
    pz = new float[n];
    loose = new float[n];
    spin = new float[n];
    axisX = new float[n];
    axisY = new float[n];
    axisZ = new float[n];
    scale = new float[n];
    aligned = new float[n];
    delay = new float[n];
    drift = new float[n];
    followRate = new float[n];
    extremity = new float[n];
    ox = new float[n];
    oy = new float[n];
    oz = new float[n];
    vx = new float[n];
    vy = new float[n];
    vz = new float[n];
    hold = new float[n];
    tumble = new float[n];
    tumbleSpeed = new float[n];
    tumbleX = new float[n];
    tumbleY = new float[n];
    tumbleZ = new float[n];
    form = new float[n];
    formDelay = new float[n];
    cubeX = new float[n];
    cubeY = new float[n];
    cubeZ = new float[n];
    cubeScale = new float[n];
    blobX = new float[n];
    blobY = new float[n];
    blobZ = new float[n];
    shellFace = new int[n];
    shellA = new float[n];
    shellB = new float[n];
    flyDelay = new float[n];
    Arrays.fill(scale, 1f);

    float bottom = body.minY();
    float span = Math.max(body.maxY() - bottom, 0.01f);
    float middle = bottom + span / 2;
    for (int i = 0; i < n; i++) {
      px[i] = (float) feet.x + body.x[i];
      py[i] = (float) feet.y + body.y[i];
      pz[i] = (float) feet.z + body.z[i];
      float fromTop = 1 - (body.y[i] - bottom) / span;
      delay[i] = RIPPLE_TIME * (fromTop * 0.85f + random.nextFloat() * 0.15f);
      drift[i] = random.nextFloat() * Mth.TWO_PI;
      followRate[i] = 25f + random.nextFloat() * 20f; // a little uneven so it reads as pieces
      axisY[i] = 1f;
      // arms, hands, feet and head peel off first when running
      float side = Mth.clamp(
        Mth.sqrt(body.x[i] * body.x[i] + body.z[i] * body.z[i]) / 0.4f,
        0f,
        1f
      );
      float end = Math.abs(body.y[i] - middle) / (span / 2);
      extremity[i] = 0.15f + 0.6f * side + 0.25f * end;

      tumbleSpeed[i] = 4f + random.nextFloat() * 8f;
      float[] axis = randomUnit();
      tumbleX[i] = axis[0];
      tumbleY[i] = axis[1];
      tumbleZ[i] = axis[2];

      formDelay[i] = random.nextFloat() * FORM_SPREAD;
      float[] dir = randomUnit();
      float radius = (float) Math.cbrt(random.nextFloat());
      blobX[i] = dir[0] * radius;
      blobY[i] = dir[1] * radius;
      blobZ[i] = dir[2] * radius;
      shellFace[i] = random.nextInt(6);
      shellA[i] = random.nextFloat();
      shellB[i] = random.nextFloat();
      flyDelay[i] = random.nextFloat();
    }
    packCube();
  }

  /** The cube is the body folded up: head voxels on top, feet at the bottom */
  private void packCube() {
    int n = body.count;
    int side = Math.max(1, (int) Math.ceil(Math.cbrt(n)));
    float spacing = CUBE_SIZE / side;
    Integer[] order = new Integer[n];
    for (int i = 0; i < n; i++) {
      order[i] = i;
    }
    Arrays.sort(order, (a, b) -> Float.compare(body.y[b], body.y[a]));
    for (int rank = 0; rank < n; rank++) {
      int i = order[rank];
      int cx = rank % side;
      int cz = (rank / side) % side;
      int cy = side - 1 - rank / (side * side);
      cubeX[i] = (cx + 0.5f) * spacing - CUBE_SIZE / 2;
      cubeY[i] = (cy + 0.5f) * spacing;
      cubeZ[i] = (cz + 0.5f) * spacing - CUBE_SIZE / 2;
      cubeScale[i] = Math.min(1.2f, spacing / Math.max(body.size[i], 1.0E-3f));
    }
  }

  private float[] randomUnit() {
    float x, y, z, length;
    do {
      x = random.nextFloat() * 2 - 1;
      y = random.nextFloat() * 2 - 1;
      z = random.nextFloat() * 2 - 1;
      length = x * x + y * y + z * z;
    } while (length > 1 || length < 1.0E-4f);
    length = Mth.sqrt(length);
    return new float[] { x / length, y / length, z / length };
  }

  // ---- control ----

  boolean hidesPlayer() {
    return phase != Phase.DONE;
  }

  Mode mode() {
    return mode;
  }

  /** Turning the power back on while changing back */
  void resume() {
    phase = Phase.SWARM;
  }

  /** Flatten back into skin, feet first */
  void startReturn() {
    phase = Phase.MORPH_OUT;
    time = 0;
    lastCrackle = -1;
    float bottom = body.minY();
    float span = Math.max(body.maxY() - bottom, 0.01f);
    for (int i = 0; i < body.count; i++) {
      float fromBottom = (body.y[i] - bottom) / span;
      delay[i] =
        RIPPLE_TIME * (fromBottom * 0.85f + random.nextFloat() * 0.15f);
    }
  }

  /** This frame's pose (same skin, so the same voxels in the same order) */
  void setPose(VoxelBody newPose) {
    if (newPose != null && newPose.count == body.count) {
      pose = newPose;
    }
  }

  /** The shape whose skin directions this voxel uses */
  VoxelBody shapeOf(int i) {
    return pose;
  }

  int shapeIndex(int i) {
    return i;
  }

  /** The server's word on what the swarm is doing */
  void setState(SwarmState state, Vec3 feet) {
    if (state.mode == mode) {
      return;
    }
    mode = state.mode;
    modeClock = 0;
    if (mode != Mode.BODY) {
      shape = mode;
    }
    if (mode == Mode.TRANSFER) {
      transferFrom = feet;
      transferTo = Vec3.atBottomCenterOf(state.pos);
      transferTime = Math.max(0.25f, state.duration / 20f);
      transferClock = 0;
      Arrays.fill(form, 1f); // the stream starts from the body as it is
    }
    if (mode == Mode.SMOTHER) {
      smotherTarget = state.target;
    }
  }

  /** An explosion: every voxel flies off, then the body builds itself up again */
  void burst() {
    for (int i = 0; i < body.count; i++) {
      float[] dir = randomUnit();
      float speed = 3f + random.nextFloat() * 5f;
      vx[i] += dir[0] * speed;
      vy[i] += Math.abs(dir[1]) * speed + 2f;
      vz[i] += dir[2] * speed;
      hold[i] = 0.6f + random.nextFloat() * 0.8f;
    }
    queueSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 0.7f);
  }

  // ---- every frame ----

  void update(float dt, AbstractClientPlayer player, Vec3 feet) {
    time += dt;
    modeClock += dt;
    transferClock += dt;

    Vec3 velocity = Vec3.ZERO;
    if (
      lastFeet != null &&
      dt > 0 &&
      feet.distanceToSqr(lastFeet) < SNAP_DISTANCE_SQR
    ) {
      velocity = feet.subtract(lastFeet).scale(1 / dt);
    }
    boolean onGround = player.onGround();
    reactToMovement(player, velocity, onGround);

    float formGoal = mode == Mode.BODY ? 0f : 1f;
    float formStep = dt / FORM_TIME;
    float speed = (float) velocity.horizontalDistance();
    boolean breakingUp =
      mode == Mode.BODY && phase == Phase.SWARM && speed > BREAKUP_SPEED;
    Entity smothered =
      shape == Mode.SMOTHER ? player.level().getEntity(smotherTarget) : null;

    for (int i = 0; i < body.count; i++) {
      // moving into (or out of) the cube / blob / stream / shell
      if (mode != Mode.TRANSFER && modeClock >= formDelay[i]) {
        form[i] =
          formGoal > form[i]
            ? Math.min(formGoal, form[i] + formStep)
            : Math.max(formGoal, form[i] - formStep);
      }
      float f = form[i] * form[i] * (3 - 2 * form[i]); // smoothstep

      // the body: popping on and off, breathing, second layer floating
      float lift = 0;
      float layer = 0;
      switch (phase) {
        case MORPH_IN -> {
          float c = Mth.clamp((time - delay[i]) / POP_TIME, 0f, 1f);
          loose[i] = c;
          lift = POP_HEIGHT * Mth.sin(c * Mth.PI);
          layer = LAYER_GAP * c;
          flip(i, c);
        }
        case SWARM -> {
          loose[i] = Math.min(1f, loose[i] + dt / POP_TIME);
          lift = SHIMMER * Mth.sin(time * 3f + drift[i]);
          layer = LAYER_GAP + LAYER_BOB * Mth.sin(time * 2f + drift[i]);
        }
        case MORPH_OUT -> {
          float c = Mth.clamp((time - delay[i]) / POP_TIME, 0f, 1f);
          loose[i] = Math.min(loose[i], 1f - c);
          lift = POP_HEIGHT * 0.6f * Mth.sin(c * Mth.PI);
          layer = LAYER_GAP * (1f - c);
          flip(i, c);
        }
        case DONE -> {
        }
      }
      if (body.outer[i]) {
        lift += layer * (1 - f);
      }
      float tx = (float) feet.x + pose.x[i] + pose.nx[i] * lift;
      float ty = (float) feet.y + pose.y[i] + pose.ny[i] * lift;
      float tz = (float) feet.z + pose.z[i] + pose.nz[i] * lift;

      // the other shape
      float shapeScale = 1f;
      if (f > 0) {
        float sx = tx,
          sy = ty,
          sz = tz;
        switch (shape) {
          case CUBE -> {
            sx = (float) feet.x + cubeX[i];
            sy = (float) feet.y + cubeY[i];
            sz = (float) feet.z + cubeZ[i];
            shapeScale = cubeScale[i];
          }
          case CLIMB -> {
            float r = BLOB_RADIUS * (1 + 0.08f * Mth.sin(time * 5f + drift[i]));
            sx = (float) feet.x + blobX[i] * r;
            sy = (float) feet.y + 0.3f + blobY[i] * r * 0.8f;
            sz = (float) feet.z + blobZ[i] * r;
            shapeScale = 0.8f;
          }
          case TRANSFER -> {
            float[] p = streamPoint(i);
            sx = p[0];
            sy = p[1];
            sz = p[2];
            shapeScale = 0.85f;
          }
          case SMOTHER -> {
            if (smothered != null) {
              float[] p = shellPoint(
                i,
                smothered.getBoundingBox().inflate(0.06)
              );
              sx = p[0];
              sy = p[1];
              sz = p[2];
              shapeScale = 0.9f;
            }
          }
          default -> {
          }
        }
        tx = Mth.lerp(f, tx, sx);
        ty = Mth.lerp(f, ty, sy);
        tz = Mth.lerp(f, tz, sz);
      }
      scale[i] = Mth.lerp(f, 1f, shapeScale);
      aligned[i] = shape == Mode.CUBE ? f : 0f;

      // running: arms, legs and head shed voxels that catch up again
      if (
        breakingUp &&
        random.nextFloat() < dt * (speed - BREAKUP_SPEED) * 0.12f * extremity[i]
      ) {
        float inv = 1 / Math.max(speed, 1.0E-3f);
        float push = 1f + random.nextFloat() * 1.5f;
        vx[i] +=
          (float) -velocity.x * inv * push + (random.nextFloat() - 0.5f) * 0.8f;
        vy[i] += (random.nextFloat() - 0.3f) * 0.8f;
        vz[i] +=
          (float) -velocity.z * inv * push + (random.nextFloat() - 0.5f) * 0.8f;
        hold[i] = Math.max(hold[i], 0.05f + random.nextFloat() * 0.2f);
      }

      // knocked loose: fly, fall, then spring back home
      if (hold[i] > 0) {
        hold[i] -= dt;
        vy[i] -= GRAVITY * dt;
        float drag = (float) Math.exp(-1.5f * dt);
        vx[i] *= drag;
        vz[i] *= drag;
      } else {
        vx[i] += (-ox[i] * SPRING - vx[i] * DAMPING) * dt;
        vy[i] += (-oy[i] * SPRING - vy[i] * DAMPING) * dt;
        vz[i] += (-oz[i] * SPRING - vz[i] * DAMPING) * dt;
      }
      ox[i] = Mth.clamp(ox[i] + vx[i] * dt, -MAX_OFFSET, MAX_OFFSET);
      oy[i] = Mth.clamp(oy[i] + vy[i] * dt, -MAX_OFFSET, MAX_OFFSET);
      oz[i] = Mth.clamp(oz[i] + vz[i] * dt, -MAX_OFFSET, MAX_OFFSET);
      tx += ox[i];
      ty += oy[i];
      tz += oz[i];

      // loose voxels land on the ground and slide instead of sinking into it
      float floor = (float) feet.y + (body.size[i] * scale[i]) / 2;
      if (onGround && mode != Mode.TRANSFER && ty < floor) {
        oy[i] += floor - ty;
        ty = floor;
        if (vy[i] < 0) {
          vy[i] = 0;
        }
        float friction = (float) Math.exp(-4f * dt);
        vx[i] *= friction;
        vz[i] *= friction;
      }
      follow(i, dt, tx, ty, tz);

      // loose voxels tumble; settled ones line up again
      if (phase == Phase.SWARM) {
        float offset = Mth.sqrt(ox[i] * ox[i] + oy[i] * oy[i] + oz[i] * oz[i]);
        float floating = shape == Mode.CUBE ? 0f : f;
        float amount = Mth.clamp(offset * 3f + floating, 0f, 1f);
        tumble[i] = (tumble[i] + tumbleSpeed[i] * dt * amount) % Mth.TWO_PI;
        spin[i] = tumble[i] * amount;
        axisX[i] = tumbleX[i];
        axisY[i] = tumbleY[i];
        axisZ[i] = tumbleZ[i];
      }
    }

    boolean rippling =
      (phase == Phase.MORPH_IN || phase == Phase.MORPH_OUT) &&
      time < RIPPLE_TIME + POP_TIME;
    if (rippling && time - lastCrackle >= CRACKLE_GAP) {
      lastCrackle = time;
      float progress = Mth.clamp(time / (RIPPLE_TIME + POP_TIME), 0f, 1f);
      crackle =
        phase == Phase.MORPH_IN
          ? 0.9f + progress * 0.8f
          : 1.7f - progress * 0.8f;
    }
    if (phase == Phase.MORPH_IN && time >= MORPH_TIME) {
      phase = Phase.SWARM;
    } else if (phase == Phase.MORPH_OUT && time >= MORPH_TIME) {
      phase = Phase.DONE;
    }
    lastFeet = feet;
  }

  /** Landings and hits */
  private void reactToMovement(
    AbstractClientPlayer player,
    Vec3 velocity,
    boolean onGround
  ) {
    if (!onGround) {
      fallSpeed = Math.max(fallSpeed, (float) -velocity.y);
    } else {
      if (!wasOnGround && fallSpeed > SPLASH_SPEED && mode != Mode.TRANSFER) {
        splash(Mth.clamp((fallSpeed - SPLASH_SPEED) / 20f, 0.2f, 1f));
      }
      fallSpeed = 0;
    }
    wasOnGround = onGround;

    if (player.hurtTime > lastHurtTime && player.hurtTime >= 9) {
      knock(player);
    }
    lastHurtTime = player.hurtTime;
  }

  /** A hard landing: voxels spread across the ground, then flow back */
  private void splash(float strength) {
    for (int i = 0; i < body.count; i++) {
      float dx =
        (float) (px[i] - (lastFeet != null ? lastFeet.x : px[i])) +
        (random.nextFloat() - 0.5f) * 0.3f;
      float dz =
        (float) (pz[i] - (lastFeet != null ? lastFeet.z : pz[i])) +
        (random.nextFloat() - 0.5f) * 0.3f;
      float length = Math.max(Mth.sqrt(dx * dx + dz * dz), 0.05f);
      float speed = (1.5f + random.nextFloat() * 2.5f) * (0.5f + strength);
      vx[i] += (dx / length) * speed;
      vy[i] -= 1f;
      vz[i] += (dz / length) * speed;
      hold[i] = (0.4f + random.nextFloat() * 0.6f) * (0.6f + strength);
    }
    queueSound(SoundEvents.SLIME_SQUISH, 1.4f);
  }

  /** A hit knocks voxels off the side that was hit */
  private void knock(AbstractClientPlayer player) {
    float angle = (player.getHurtDir() + player.getYRot()) * Mth.DEG_TO_RAD; // towards the attacker
    float ax = Mth.cos(angle),
      az = Mth.sin(angle);
    for (int i = 0; i < body.count; i++) {
      float facing = pose.nx[i] * ax + pose.nz[i] * az;
      if (facing < 0.2f || random.nextFloat() > 0.35f) {
        continue;
      }
      float speed = 2f + random.nextFloat() * 2f;
      vx[i] += -ax * speed + pose.nx[i];
      vy[i] += 0.5f + random.nextFloat();
      vz[i] += -az * speed + pose.nz[i];
      hold[i] = Math.max(hold[i], 0.15f + random.nextFloat() * 0.25f);
    }
  }

  /** Transfer: each voxel flies its own arc from the old spot to the new one */
  private float[] streamPoint(int i) {
    float start = flyDelay[i] * 0.35f * transferTime;
    float p = Mth.clamp(
      (transferClock - start) / (0.65f * transferTime),
      0f,
      1f
    );
    float e = p * p * (3 - 2 * p);
    float fromX = (float) transferFrom.x + pose.x[i],
      toX = (float) transferTo.x + pose.x[i];
    float fromY = (float) transferFrom.y + pose.y[i],
      toY = (float) transferTo.y + pose.y[i];
    float fromZ = (float) transferFrom.z + pose.z[i],
      toZ = (float) transferTo.z + pose.z[i];
    float distance = (float) transferFrom.distanceTo(transferTo);
    float arc = Math.min(6f, 0.5f + distance * 0.15f) * Mth.sin(e * Mth.PI);
    float swirl = 0.25f * Mth.sin(e * Mth.PI);
    return new float[] {
      Mth.lerp(e, fromX, toX) + Mth.cos(drift[i] + e * 6f) * swirl,
      Mth.lerp(e, fromY, toY) + arc * (0.7f + 0.3f * flyDelay[i]),
      Mth.lerp(e, fromZ, toZ) + Mth.sin(drift[i] + e * 6f) * swirl,
    };
  }

  /** Smother: voxels crawl over every side of the mob's box */
  private float[] shellPoint(int i, AABB box) {
    float crawl = time * 0.06f * (i % 2 == 0 ? 1 : -1);
    float a = shellA[i] + crawl;
    a -= Mth.floor(a);
    float b = shellB[i] + Mth.sin(time * 1.5f + drift[i]) * 0.03f;
    b = Mth.clamp(b, 0f, 1f);
    double x = Mth.lerp(a, box.minX, box.maxX);
    double y = Mth.lerp(b, box.minY, box.maxY);
    double z = Mth.lerp(a, box.minZ, box.maxZ);
    switch (shellFace[i]) {
      case 0 -> x = box.minX;
      case 1 -> x = box.maxX;
      case 2 -> z = box.minZ;
      case 3 -> z = box.maxZ;
      case 4 -> {
        y = box.maxY;
        z = Mth.lerp(b, box.minZ, box.maxZ);
      }
      default -> {
        y = box.minY + 0.02;
        z = Mth.lerp(b, box.minZ, box.maxZ);
      }
    }
    return new float[] { (float) x, (float) y, (float) z };
  }

  /** Smoothly chase the target (stable at any frame rate) */
  private void follow(int i, float dt, float tx, float ty, float tz) {
    float dx = tx - px[i],
      dy = ty - py[i],
      dz = tz - pz[i];
    if (
      dx * dx + dy * dy + dz * dz > SNAP_DISTANCE_SQR &&
      mode != Mode.TRANSFER &&
      mode != Mode.SMOTHER
    ) {
      px[i] = tx;
      py[i] = ty;
      pz[i] = tz;
      return;
    }
    float k = 1f - (float) Math.exp(-followRate[i] * dt);
    px[i] += dx * k;
    py[i] += dy * k;
    pz[i] += dz * k;
  }

  /** Peels over along the skin's rows as it pops (the drawer turns it by spin * loose) */
  private void flip(int i, float c) {
    spin[i] = c * Mth.TWO_PI;
    axisX[i] = pose.ux[i];
    axisY[i] = pose.uy[i];
    axisZ[i] = pose.uz[i];
  }

  private void queueSound(SoundEvent event, float pitch) {
    sound = event;
    soundPitch = pitch;
  }

  /** Pitch of a crackle to play this frame, or 0 for none */
  float takeCrackle() {
    float pitch = crackle;
    crackle = 0;
    return pitch;
  }

  /** A sound this swarm wants played (splash, burst), or null */
  SoundEvent takeSound() {
    SoundEvent event = sound;
    sound = null;
    return event;
  }

  float soundPitch() {
    return soundPitch;
  }
}
