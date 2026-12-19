package com.superhero.superserummod.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.superhero.superserummod.entity.TimeRemnant;
import java.util.UUID;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The owner's skin, tinted blue, see-through and flickering out of sync */
public class TimeRemnantRenderer
  extends HumanoidMobRenderer<TimeRemnant, TimeRemnantRenderer.RemnantModel>
{
  private static final int GLOW_RGB = 0xA8D8FF;
  private static final int EVIL_RGB = 0xFF6A5A;

  private final RemnantModel wide;
  private final RemnantModel slim;

  public TimeRemnantRenderer(EntityRendererProvider.Context context) {
    super(
      context,
      new RemnantModel(context.bakeLayer(ModelLayers.PLAYER), false),
      0.5f
    );
    wide = model;
    slim = new RemnantModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
  }

  @Override
  public void render(
    TimeRemnant remnant,
    float yaw,
    float partialTick,
    PoseStack pose,
    MultiBufferSource buffers,
    int light
  ) {
    if (
      remnant.script() == TimeRemnant.Script.ENTER &&
      remnant.scriptAge(partialTick) < TimeRemnant.PORTAL_OPEN
    ) {
      return;
    }
    model = skin(remnant).model() == PlayerSkin.Model.SLIM ? slim : wide;
    model.tint = tint(remnant, partialTick);
    super.render(remnant, yaw, partialTick, pose, buffers, light);
  }

  @Override
  public ResourceLocation getTextureLocation(TimeRemnant remnant) {
    return skin(remnant).texture();
  }

  @Override
  protected RenderType getRenderType(
    TimeRemnant remnant,
    boolean bodyVisible,
    boolean translucent,
    boolean glowing
  ) {
    return RenderType.entityTranslucent(getTextureLocation(remnant));
  }

  @Override
  public Vec3 getRenderOffset(TimeRemnant remnant, float partialTick) {
    if (flickering(remnant)) {
      // slips a little out of place
      float t = remnant.tickCount * 1.7f;
      return new Vec3(Mth.sin(t) * 0.08, 0, Mth.cos(t) * 0.08);
    }
    return super.getRenderOffset(remnant, partialTick);
  }

  @Override
  protected boolean shouldShowName(TimeRemnant remnant) {
    return false;
  }

  private static PlayerSkin skin(TimeRemnant remnant) {
    UUID owner = remnant.getOwnerUUID();
    if (owner == null) {
      return DefaultPlayerSkin.get(remnant.getUUID());
    }
    if (
      remnant.level().getPlayerByUUID(owner) instanceof
        AbstractClientPlayer player
    ) {
      return player.getSkin();
    }
    return DefaultPlayerSkin.get(owner);
  }

  // about 1 tick in 10 it drops out of sync
  private static boolean flickering(TimeRemnant remnant) {
    int hash = (remnant.tickCount + remnant.getId() * 31) * 0x9E3779B1;
    return (hash >>> 26) < 6;
  }

  private static int tint(TimeRemnant remnant, float partialTick) {
    float time = remnant.tickCount + partialTick;
    float alpha = flickering(remnant)
      ? 0.25f
      : 0.7f + 0.1f * Mth.sin(time * 0.3f);
    alpha *= Math.min(1f, time / 20f); // fade in over 1 s
    return (
      ((int) (alpha * 255) << 24) | (remnant.isEvil() ? EVIL_RGB : GLOW_RGB)
    );
  }

  public static class RemnantModel extends PlayerModel<TimeRemnant> {
    int tint = -1;

    public RemnantModel(ModelPart root, boolean slim) {
      super(root, slim);
    }

    @Override
    public void setupAnim(
      TimeRemnant remnant,
      float limbSwing,
      float limbSwingAmount,
      float ageInTicks,
      float netHeadYaw,
      float headPitch
    ) {
      super.setupAnim(
        remnant,
        limbSwing,
        limbSwingAmount,
        ageInTicks,
        netHeadYaw,
        headPitch
      );
      if (remnant.script() == TimeRemnant.Script.EXIT) {
        float t = remnant.scriptAge(ageInTicks - remnant.tickCount);
        if (t < TimeRemnant.WAVE_TICKS) {
          rightArm.xRot = 0;
          rightArm.yRot = 0;
          rightArm.zRot = 2.6f + Mth.sin(t * 0.8f) * 0.35f; // raised, waving side to side
          rightSleeve.copyFrom(rightArm);
        }
      }
    }

    @Override
    public void renderToBuffer(
      PoseStack pose,
      VertexConsumer buffer,
      int light,
      int overlay,
      int color
    ) {
      super.renderToBuffer(pose, buffer, light, overlay, tint);
    }
  }
}
