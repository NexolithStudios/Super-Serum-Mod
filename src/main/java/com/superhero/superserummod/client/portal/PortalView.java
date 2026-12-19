package com.superhero.superserummod.client.portal;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.superhero.superserummod.entity.TimePortal;
import com.superhero.superserummod.mixin.MinecraftAccessor;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Seamless portal view, base version. Before each frame, if you're looking at the front of a
 * linked portal, the world is drawn a second time from the matching spot behind the other portal
 * into our own framebuffer. The portal's front face then shows that picture in screen space, so it
 * looks like a hole straight through to the other side.
 */
public final class PortalView {
  private static final double MAX_DISTANCE = 48;

  private static TextureTarget target;
  private static boolean rendering;
  private static int viewPortal = -1;
  private static Matrix4f lastProjection;
  private static final PortalCamera CAMERA = new PortalCamera();

  private PortalView() {}

  /** True while the world is being drawn for the portal (so portals don't draw themselves into it) */
  public static boolean isRendering() {
    return rendering;
  }

  /** Should this portal's front show the view this frame? */
  public static boolean shows(TimePortal portal) {
    return !rendering && portal.getId() == viewPortal && target != null;
  }

  public static int textureId() {
    return target != null ? target.getColorTextureId() : 0;
  }

  /** Remember the main view's projection (FOV, sprint zoom and view bobbing included) */
  public static void onRenderLevelStage(RenderLevelStageEvent event) {
    if (
      !rendering && event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY
    ) {
      lastProjection = new Matrix4f(event.getProjectionMatrix());
    }
  }

  public static void onRenderFrame(RenderFrameEvent.Pre event) {
    viewPortal = -1;
    Minecraft mc = Minecraft.getInstance();
    if (
      mc.level == null ||
      mc.player == null ||
      lastProjection == null ||
      Minecraft.useShaderTransparency()
    ) {
      return; // Fabulous graphics: not supported yet, portals keep their normal look
    }
    Camera main = mc.gameRenderer.getMainCamera();
    if (!main.isInitialized()) {
      return;
    }
    TimePortal from = pick(mc.level, main.getPosition());
    if (
      from == null ||
      !(mc.level.getEntity(from.link()) instanceof TimePortal to)
    ) {
      return;
    }
    render(mc, event.getPartialTick(), main, from, to);
    viewPortal = from.getId();
  }

  /** The nearest open, linked portal whose front you're looking at */
  private static TimePortal pick(ClientLevel level, Vec3 eye) {
    TimePortal best = null;
    double bestDistance = MAX_DISTANCE * MAX_DISTANCE;
    for (Entity entity : level.entitiesForRendering()) {
      if (
        entity instanceof TimePortal portal &&
        portal.link() >= 0 &&
        portal.openness(0) > 0.05f &&
        inFront(portal, eye)
      ) {
        double distance = portal.center().distanceToSqr(eye);
        if (distance < bestDistance) {
          best = portal;
          bestDistance = distance;
        }
      }
    }
    return best;
  }

  /** The front is the side you walk in from (opposite the way the portal faces) */
  public static boolean inFront(TimePortal portal, Vec3 eye) {
    return eye.subtract(portal.center()).dot(portal.facing()) < 0;
  }

  private static void render(
    Minecraft mc,
    DeltaTracker delta,
    Camera main,
    TimePortal from,
    TimePortal to
  ) {
    RenderTarget mainTarget = mc.getMainRenderTarget();
    if (target == null) {
      target = new TextureTarget(
        mainTarget.width,
        mainTarget.height,
        true,
        Minecraft.ON_OSX
      );
      target.setClearColor(0, 0, 0, 1);
    } else if (
      target.width != mainTarget.width || target.height != mainTarget.height
    ) {
      target.resize(mainTarget.width, mainTarget.height, Minecraft.ON_OSX);
    }

    // where your eye would be if "from" were "to": same offset, turned by the difference in facing
    float turn = to.getYRot() + 180f - from.getYRot();
    Vec3 eye = to
      .center()
      .add(rotateY(main.getPosition().subtract(from.center()), turn));
    CAMERA.place(
      mc.level,
      main.getEntity(),
      eye,
      main.getYRot() + turn,
      main.getXRot(),
      delta.getGameTimeDeltaPartialTick(true)
    );

    Matrix4f view = new Matrix4f().rotation(
      CAMERA.rotation().conjugate(new Quaternionf())
    );
    Matrix4f projection = new Matrix4f(lastProjection);
    // nothing between the eye and the far portal may show: move the near plane onto that portal
    Matrix4f clipped = clipAtPlane(
      projection,
      view,
      eye,
      to.center(),
      to.facing().scale(-1)
    );

    Matrix4f oldProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
    VertexSorting oldSorting = RenderSystem.getVertexSorting();
    MinecraftAccessor access = (MinecraftAccessor) mc;
    rendering = true;
    try {
      access.superserummod$setMainRenderTarget(target);
      target.clear(Minecraft.ON_OSX);
      target.bindWrite(true);
      RenderSystem.setProjectionMatrix(
        clipped,
        VertexSorting.DISTANCE_TO_ORIGIN
      );
      mc.levelRenderer.prepareCullFrustum(eye, view, projection);
      mc.levelRenderer.renderLevel(
        delta,
        false,
        CAMERA,
        mc.gameRenderer,
        mc.gameRenderer.lightTexture(),
        view,
        clipped
      );
    } finally {
      rendering = false;
      access.superserummod$setMainRenderTarget(mainTarget);
      mainTarget.bindWrite(true);
      RenderSystem.setProjectionMatrix(oldProjection, oldSorting);
    }
  }

  /** Turn a vector around the Y axis the same way Minecraft yaw turns (degrees) */
  static Vec3 rotateY(Vec3 v, float degrees) {
    float r = degrees * Mth.DEG_TO_RAD;
    float cos = Mth.cos(r),
      sin = Mth.sin(r);
    return new Vec3(v.x * cos - v.z * sin, v.y, v.x * sin + v.z * cos);
  }

  /**
   * Oblique near plane (Lengyel): only things on the far side of the plane through planePoint,
   * facing planeNormal, get drawn. Works on any projection, view bobbing included.
   */
  static Matrix4f clipAtPlane(
    Matrix4f projection,
    Matrix4f view,
    Vec3 eye,
    Vec3 planePoint,
    Vec3 planeNormal
  ) {
    Vector3f n = view.transformDirection(
      new Vector3f(
        (float) planeNormal.x,
        (float) planeNormal.y,
        (float) planeNormal.z
      )
    );
    float d = (float) planeNormal.dot(eye.subtract(planePoint));
    if (d > -0.05f) {
      return projection; // the eye is level with (or past) the portal: nothing to clip
    }
    Vector4f plane = new Vector4f(n.x, n.y, n.z, d);
    Matrix4f inverse = new Matrix4f(projection).invert();
    Vector4f clipPlane = new Matrix4f(inverse)
      .transpose()
      .transform(new Vector4f(plane));
    Vector4f corner = inverse.transform(
      new Vector4f(Math.signum(clipPlane.x), Math.signum(clipPlane.y), 1, 1)
    );
    Vector4f lastRow = new Vector4f(
      projection.m03(),
      projection.m13(),
      projection.m23(),
      projection.m33()
    );
    float scale = (2f * lastRow.dot(corner)) / plane.dot(corner);
    Matrix4f m = new Matrix4f(projection);
    m.m02(plane.x * scale - projection.m03());
    m.m12(plane.y * scale - projection.m13());
    m.m22(plane.z * scale - projection.m23());
    m.m32(plane.w * scale - projection.m33());
    return m;
  }
}
