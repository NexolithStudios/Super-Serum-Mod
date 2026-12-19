package com.superhero.superserummod.mixin;

import com.superhero.superserummod.client.FlightPose;
import com.superhero.superserummod.client.SpeedPose;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs right after vanilla poses the player model, so our flight pose isn't overwritten */
@Mixin(PlayerModel.class)
public class PlayerModelMixin {
  @Inject(
    method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
    at = @At("TAIL")
  )
  private void superserummod$flightPose(
    LivingEntity entity,
    float limbSwing,
    float limbSwingAmount,
    float ageInTicks,
    float netHeadYaw,
    float headPitch,
    CallbackInfo ci
  ) {
    // first-person hand rendering calls setupAnim with all zeros - leave that alone
    if (
      ageInTicks == 0f && limbSwing == 0f && netHeadYaw == 0f && headPitch == 0f
    ) {
      return;
    }
    FlightPose.applyPose((PlayerModel<?>) (Object) this, entity, ageInTicks);
    SpeedPose.applyPose((PlayerModel<?>) (Object) this, entity, ageInTicks);
  }
}
