package com.superhero.superserummod.client;

import com.superhero.superserummod.power.PlayerPowers;
import com.superhero.superserummod.power.Power;
import com.superhero.superserummod.power.behavior.SuperJumpBehavior;
import com.superhero.superserummod.registry.ModAttachments;
import java.util.Optional;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.network.chat.Component;

/** Simple text list of the 3 ability slots, right of the hotbar. Gets a proper design later. */
public final class AbilityHud implements LayeredDraw.Layer {
  private static final int ACTIVE = 0xFFB040FF;
  private static final int READY = 0xFFAAAAAA;
  private static final int EMPTY = 0xFF555555;
  private static final int SPEED = 0xFFFFCC33;

  @Override
  public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
    Minecraft mc = Minecraft.getInstance();
    if (mc.player == null || mc.options.hideGui) {
      return;
    }
    PlayerPowers powers = mc.player.getData(ModAttachments.POWERS);
    if (powers.owned().isEmpty()) {
      return;
    }

    boolean showSpeed = powers.has(Power.SUPER_SPEED);
    int x = graphics.guiWidth() / 2 + 98;
    int y = graphics.guiHeight() - 34 - (showSpeed ? 11 : 0);
    for (int i = 0; i < PlayerPowers.SLOT_COUNT; i++) {
      Optional<Power> slot = powers.slot(i);
      boolean active = slot.map(powers::isActive).orElse(false);
      int color = slot.isEmpty() ? EMPTY : active ? ACTIVE : READY;

      Component line = Component.literal("[")
        .append(ModKeyMappings.SLOTS[i].getTranslatedKeyMessage())
        .append("] ")
        .append(slot.map(Power::displayName).orElse(Component.literal("-")));
      graphics.drawString(mc.font, line, x, y + i * 11, color);

      if (slot.orElse(null) == Power.SUPER_JUMP && active) {
        float charge = Math.min(
          PowerKeyHandler.heldTicks(i) / (float) SuperJumpBehavior.MAX_CHARGE,
          1f
        );
        int barX = x + mc.font.width(line) + 4;
        int barY = y + i * 11 + 3;
        graphics.fill(barX, barY, barX + 40, barY + 3, 0xFF333333);
        graphics.fill(
          barX,
          barY,
          barX + (int) (40 * LaserRenderer.heat()),
          barY + 3,
          charge > 1f ? 0xFFFFFFFF : ACTIVE
        );
      }

      if (slot.orElse(null) == Power.LASER_EYES && LaserRenderer.heat() > 0f) {
        int barX = x + mc.font.width(line) + 4;
        int barY = y + i * 11 + 3;
        graphics.fill(barX, barY, barX + 40, barY + 3, 0xFF333333);
        graphics.fill(
          barX,
          barY,
          barX + (int) (40 * LaserRenderer.heat()),
          barY + 3,
          LaserRenderer.overheated() ? 0xFFFF3030 : 0xFFFF9030
        );
      }
    }
    if (showSpeed) {
      int color = powers.isActive(Power.SUPER_SPEED) ? SPEED : READY;
      graphics.drawString(
        mc.font,
        Component.translatable(
          "hud.superserummod.speed_level",
          powers.speedLevel(),
          PlayerPowers.MAX_SPEED_LEVEL
        ),
        x,
        y + PlayerPowers.SLOT_COUNT * 11,
        color
      );
    }
  }
}
