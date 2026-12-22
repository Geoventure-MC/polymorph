package fr.geoventure.polytest;

import com.illusivesoulworks.polymorph.client.RecipesWidget;
import java.io.File;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.SmithingScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Pilote un vrai client : ouvre le bouton de choix, clique sur l'autre résultat, prend des captures. */
@Mod(value = "polytest", dist = Dist.CLIENT)
public class PolyTestClient {

  private Screen current;
  private int age;
  private int played;
  private int waiting;

  public PolyTestClient() {
    if (Boolean.getBoolean("polytest.client")) {
      NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> this.tick());
    }
  }

  private void tick() {
    Minecraft mc = Minecraft.getInstance();
    if (mc.player == null) {
      if (++this.waiting > 2400) {
        PolyTest.LOG.error("POLYTEST CLIENT jamais connecté, écran {}", mc.gui.screen());
        mc.stop();
      }
      return;
    }
    this.played++;
    if (this.played == 540) {
      mc.gui.setScreen(new InventoryScreen(mc.player));
    }
    if (this.played > 1700) {
      PolyTest.LOG.info("POLYTEST CLIENT FIN");
      mc.stop();
      return;
    }
    Screen screen = mc.gui.screen();
    if (screen != this.current) {
      this.current = screen;
      this.age = 0;
    }
    this.age++;
    if (!(screen instanceof AbstractContainerScreen<?> container)) {
      return;
    }
    var widget = RecipesWidget.get().orElse(null);
    if (widget == null) {
      if (this.age == 40) {
        PolyTest.LOG.error("POLYTEST CLIENT pas de widget sur {}", screen.getClass().getSimpleName());
      }
      return;
    }
    String name = screen.getClass().getSimpleName();
    int result = screen instanceof AbstractFurnaceScreen<?> ? 2 : screen instanceof SmithingScreen ? 3 : 0;
    int left = com.illusivesoulworks.polymorph.platform.Services.CLIENT_PLATFORM.getScreenLeft(container);
    int top = com.illusivesoulworks.polymorph.platform.Services.CLIENT_PLATFORM.getScreenTop(container);
    var outputs = widget.getSelectionWidget().getOutputWidgets();
    switch (this.age) {
      case 40 -> {
        PolyTest.LOG.info("POLYTEST CLIENT {} choix={} resultat={}", name, outputs.size(),
            container.getMenu().getSlot(result).getItem());
        shot(mc, name + "-1-bouton");
      }
      case 50 -> click(screen, left + widget.getXPos() + 8, top + widget.getYPos() + 8);
      case 60 -> {
        PolyTest.LOG.info("POLYTEST CLIENT {} liste ouverte={}", name,
            widget.getSelectionWidget().isActive());
        shot(mc, name + "-2-liste");
      }
      case 70 -> {
        for (var output : outputs) {
          if (output.getOutput().is(container.getMenu().getSlot(result).getItem().getItem())) {
            continue;
          }
          PolyTest.LOG.info("POLYTEST CLIENT {} clic sur {}", name, output.getOutput());
          click(screen, output.getX() + 12, output.getY() + 12);
          break;
        }
      }
      case 100 -> {
        PolyTest.LOG.info("POLYTEST CLIENT {} apres choix resultat={} liste ouverte={}", name,
            container.getMenu().getSlot(result).getItem(), widget.getSelectionWidget().isActive());
        shot(mc, name + "-3-choisi");
      }
      default -> {
      }
    }
  }

  private static void click(Screen screen, double x, double y) {
    boolean taken = ClientHooks.onScreenMouseClickedPre(screen,
        new MouseButtonEvent(x, y, new MouseButtonInfo(
            com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
    PolyTest.LOG.info("POLYTEST CLIENT clic {},{} pris={}", (int) x, (int) y, taken);
  }

  private static void shot(Minecraft mc, String name) {
    Screenshot.grab(new File("."), "polytest-" + name + ".png",
        mc.gameRenderer.mainRenderTarget(), 1, c -> { });
  }
}
