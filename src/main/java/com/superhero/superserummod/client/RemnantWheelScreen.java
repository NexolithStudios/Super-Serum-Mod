package com.superhero.superserummod.client;

import com.superhero.superserummod.entity.TimeRemnant;
import com.superhero.superserummod.network.RemnantCommandPayload;
import com.superhero.superserummod.power.RemnantCommand;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

/** Radial menu for the Time Remnant: point at a command and release G (or click) */
public class RemnantWheelScreen extends Screen {
  private static final int RADIUS = 75;
  private static final int DEAD_ZONE = 20;
  private static final int BOX_W = 100;
  private static final int BOX_H = 20;
  private static final int GOLD = 0xFFFFCC33;
  private static final int SLOTS = RemnantCommand.values().length;

  private final TimeRemnant remnant;

  @Nullable
  private final LivingEntity target;

  @Nullable
  private final BlockPos spot;

  private int hovered = -1;

  public RemnantWheelScreen(
    TimeRemnant remnant,
    @Nullable LivingEntity target,
    @Nullable BlockPos spot
  ) {
    super(Component.translatable("screen.superserummod.remnant_wheel"));
    this.remnant = remnant;
    this.target = target;
    this.spot = spot;
  }

  @Override
  public boolean isPauseScreen() {
    return false;
  }

  @Override
  public void render(
    GuiGraphics graphics,
    int mouseX,
    int mouseY,
    float partialTick
  ) {
    int cx = width / 2;
    int cy = height / 2;
    hovered = slotAt(mouseX - cx, mouseY - cy);

    for (int i = 0; i < SLOTS; i++) {
      RemnantCommand command = RemnantCommand.values()[i];
      double angle = -Math.PI / 2 + i * ((Math.PI * 2) / SLOTS); // first slot at the top
      int x = cx + (int) (Math.cos(angle) * RADIUS) - BOX_W / 2;
      int y = cy + (int) (Math.sin(angle) * RADIUS) - BOX_H / 2;

      boolean usable = usable(command);
      boolean hover = usable && i == hovered;
      graphics.fill(
        x,
        y,
        x + BOX_W,
        y + BOX_H,
        hover ? 0xC0806010 : 0xA0000000
      );
      if (isCurrent(command)) {
        graphics.renderOutline(x, y, BOX_W, BOX_H, GOLD);
      }
      int color = !usable ? 0xFF555555 : hover ? 0xFFFFFFFF : command.color();
      graphics.drawCenteredString(
        font,
        label(command),
        x + BOX_W / 2,
        y + (BOX_H - 8) / 2,
        color
      );
    }

    int secondsLeft = Math.max(
      0,
      (TimeRemnant.LIFETIME - remnant.tickCount) / 20
    );
    graphics.drawCenteredString(
      font,
      Component.literal(secondsLeft + "s"),
      cx,
      cy - 4,
      GOLD
    );
  }

  private Component label(RemnantCommand command) {
    if (command == RemnantCommand.ATTACK && target != null) {
      return Component.translatable(
        "remnant_command.superserummod.attack_target",
        target.getDisplayName()
      );
    }
    return command.displayName();
  }

  private boolean usable(RemnantCommand command) {
    return switch (command) {
      case ATTACK -> target != null;
      case GO_TO -> spot != null;
      default -> true;
    };
  }

  private boolean isCurrent(RemnantCommand command) {
    return switch (command) {
      case FOLLOW -> remnant.mode() == TimeRemnant.Mode.FOLLOW;
      case GO_TO -> remnant.mode() == TimeRemnant.Mode.GO_TO;
      case ATTACK -> remnant.mode() == TimeRemnant.Mode.ATTACK;
      case DEFEND -> remnant.mode() == TimeRemnant.Mode.DEFEND;
      default -> false;
    };
  }

  private static int slotAt(int dx, int dy) {
    if (dx * dx + dy * dy < DEAD_ZONE * DEAD_ZONE) {
      return -1;
    }
    double step = (Math.PI * 2) / SLOTS;
    double angle = Math.atan2(dy, dx) + Math.PI / 2; // 0 = straight up
    if (angle < 0) {
      angle += Math.PI * 2;
    }
    return (int) Math.round(angle / step) % SLOTS;
  }

  @Override
  public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
    if (ModKeyMappings.REMNANT_WHEEL.matches(keyCode, scanCode)) {
      select();
      return true;
    }
    return super.keyReleased(keyCode, scanCode, modifiers);
  }

  @Override
  public boolean mouseClicked(double mouseX, double mouseY, int button) {
    if (button == 0) {
      select();
      return true;
    }
    return super.mouseClicked(mouseX, mouseY, button);
  }

  private void select() {
    if (hovered >= 0) {
      RemnantCommand command = RemnantCommand.values()[hovered];
      if (usable(command)) {
        PacketDistributor.sendToServer(
          new RemnantCommandPayload(
            command.ordinal(),
            target != null ? target.getId() : -1,
            spot != null ? spot : BlockPos.ZERO
          )
        );
      }
    }
    onClose();
  }
}
