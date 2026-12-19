package com.superhero.superserummod.client.debug;

import com.superhero.superserummod.client.ModKeyMappings;
import com.superhero.superserummod.network.DebugActionPayload;
import com.superhero.superserummod.network.DebugActionPayload.Action;
import com.superhero.superserummod.power.PlayerPowers;
import com.superhero.superserummod.power.Power;
import com.superhero.superserummod.registry.ModAttachments;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** The F6 debug menu: live state, power buttons and the event log */
public class DebugScreen extends Screen {
  private static final int LOG_LINES = 10;
  private String shownState = "";

  public DebugScreen() {
    super(Component.literal("Super Serum Debug"));
  }

  private PlayerPowers powers() {
    return minecraft.player.getData(ModAttachments.POWERS);
  }

  private String state() {
    return powers().owned() + "|" + powers().active();
  }

  @Override
  protected void init() {
    PlayerPowers powers = powers();
    int x = width - 214;
    int y = 24;
    for (Power power : Power.values()) {
      boolean owned = powers.has(power);
      addRenderableWidget(
        Button.builder(Component.literal(owned ? "Take" : "Give"), b ->
          send(owned ? Action.REVOKE : Action.GRANT, power)
        )
          .bounds(x + 110, y, 48, 16)
          .build()
      );
      Button toggle = Button.builder(
        Component.literal(powers.isActive(power) ? "Off" : "On"),
        b -> send(Action.TOGGLE, power)
      )
        .bounds(x + 162, y, 44, 16)
        .build();
      toggle.active = owned;
      addRenderableWidget(toggle);
      y += 20;
    }
    addRenderableWidget(
      Button.builder(Component.literal("Clear all powers"), b ->
        send(Action.CLEAR_ALL, null)
      )
        .bounds(x, y + 4, 206, 16)
        .build()
    );

    int logY = height - 22;
    addRenderableWidget(
      Button.builder(Component.literal("Copy log"), b ->
        minecraft.keyboardHandler.setClipboard(DebugLog.text())
      )
        .bounds(8, logY, 80, 16)
        .build()
    );
    addRenderableWidget(
      Button.builder(Component.literal("Clear log"), b -> DebugLog.clear())
        .bounds(92, logY, 80, 16)
        .build()
    );
    shownState = state();
  }

  private void send(Action action, Power power) {
    PacketDistributor.sendToServer(new DebugActionPayload(action, power));
  }

  @Override
  public void tick() {
    if (!state().equals(shownState)) {
      rebuildWidgets(); // buttons follow the powers as the server updates them
    }
  }

  @Override
  public void render(
    GuiGraphics graphics,
    int mouseX,
    int mouseY,
    float partialTick
  ) {
    super.render(graphics, mouseX, mouseY, partialTick);
    graphics.drawString(font, title, 8, 8, 0xFFB040FF);

    int y = 24;
    for (String line : DebugMenu.liveInfo(minecraft)) {
      graphics.drawString(
        font,
        font.plainSubstrByWidth(line, width - 240),
        8,
        y,
        0xFFFFFFFF
      );
      y += 11;
    }

    int px = width - 214;
    int py = 28;
    for (Power power : Power.values()) {
      boolean active = powers().isActive(power);
      graphics.drawString(
        font,
        power.name(),
        px,
        py,
        active ? 0xFF60FF60 : 0xFFCCCCCC
      );
      py += 20;
    }

    int logTop = height - 30 - LOG_LINES * 10;
    graphics.fill(4, logTop - 4, width - 4, height - 26, 0xAA000000);
    int ly = logTop;
    for (DebugLog.Line line : DebugLog.recent(LOG_LINES)) {
      int color = switch (line.level()) {
        case 'E' -> 0xFFFF5050;
        case 'W' -> 0xFFFFD040;
        default -> 0xFFAAAAAA;
      };
      String text = line.time() + " " + line.text();
      graphics.drawString(
        font,
        font.plainSubstrByWidth(text, width - 16),
        8,
        ly,
        color
      );
      ly += 10;
    }
  }

  @Override
  public void renderBackground(
    GuiGraphics graphics,
    int mouseX,
    int mouseY,
    float partialTick
  ) {
    graphics.fill(0, 0, width, height, 0x80000000); // light dim, no blur, so you still see the game
  }

  @Override
  public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
    if (ModKeyMappings.DEBUG_MENU.matches(keyCode, scanCode)) {
      onClose();
      return true;
    }
    return super.keyPressed(keyCode, scanCode, modifiers);
  }

  @Override
  public boolean isPauseScreen() {
    return false; // keep the game running so the values stay live
  }
}
