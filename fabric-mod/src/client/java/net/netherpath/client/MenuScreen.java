package net.netherpath.client;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Button.OnPress;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.netherpath.plan.Bridge;
import net.netherpath.plan.Style;

/** The Nether Path menu: same layout as Pathmaker's panel (style grid, sliders, toggles, build/undo/clear). */
public final class MenuScreen extends Screen {
   private static final int W = 196;
   private static final int COLS = 9;
   private int left;
   private int top;
   private int icon = 23;
   private int line = 21;
   private Button build;

   private static int rows() {
      return (Style.ALL.size() + COLS - 1) / COLS;
   }

   private int tall() {
      return 16 + rows() * this.icon + 2 + 8 * this.line + 3;
   }

   public MenuScreen() {
      super(Component.literal("Nether Path"));
   }

   @Override
   protected void init() {
      this.left = 6;
      this.icon = 23;
      this.line = 21;
      if (this.tall() > this.height - 4) {
         this.icon = 20;
         this.line = 19;
      }
      if (this.tall() > this.height - 4) {
         this.icon = 18;
         this.line = 17;
      }
      this.top = Math.max(2, (this.height - this.tall()) / 2);
      int y = this.top + 16;
      int i = 0;
      int half = 91;

      for (Style s : Style.ALL.values()) {
         this.addRenderableWidget(new MenuScreen.StyleButton(this.left + 6 + i % COLS * 184 / COLS, y + i / COLS * this.icon, 19, this.icon - 1, s));
         i++;
      }

      y += rows() * this.icon + 2;
      this.slider(this.left + 6, 184, y, "Width", 1, 9, Prefs.width, v -> v + (v == 1 ? " block" : " blocks"), v -> Prefs.width = v, "How wide the path is.");
      int var7;
      this.slider(
         this.left + 6, 184, var7 = y + this.line, "Curves", 0, 100, Prefs.curves,
         v -> v == 0 ? "straight" : (v < 35 ? "gentle" : (v < 70 ? "winding" : "very winding")),
         v -> Prefs.curves = v, "How much the path swings by itself."
      );
      this.slider(
         this.left + 6, 184, y = var7 + this.line, "Decoration", 0, 100, Prefs.decor,
         v -> v == 0 ? "none" : (v < 35 ? "a little" : (v < 70 ? "normal" : "a lot")),
         v -> Prefs.decor = v, "Rocks, bones, ruins, fungi, magma and glowstone beside the path."
      );
      int var9;
      this.slider(
         this.left + 6, half, var9 = y + this.line, "Edges", 0, 100, Prefs.wild,
         v -> v < 15 ? "neat" : (v < 45 ? "rough" : (v < 75 ? "natural" : "wild")),
         v -> Prefs.wild = v, "How ragged the sides of the path are."
      );
      this.slider(
         this.left + 8 + half, half, var9, "Lights", 0, 100, Prefs.lights,
         v -> v == 0 ? "none" : (v < 35 ? "few" : (v < 70 ? "some" : "many")),
         v -> Prefs.lights = v, "Glowstone, shroomlight and soul lanterns beside the path or on bridges."
      );
      y = var9 + this.line;
      this.addRenderableWidget(
         this.button(this.left + 6, y, 132, bridge(), "How the path crosses lava and deep gaps. Click for the next kind. Auto picks the style's own bridge.", b -> {
            Bridge now = Bridge.byId(Prefs.bridge);
            Bridge next = Bridge.get(now.ordinal() + (this.minecraft != null && this.minecraft.hasShiftDown() ? -1 : 1));
            Prefs.bridge = next.id;
            b.setMessage(Component.literal(bridge()));
            Draft.changed();
         })
      );
      this.addRenderableWidget(this.button(this.left + 140, y, 50, "Shuffle", "Same path, other details.", b -> {
         Prefs.seed = System.nanoTime();
         Draft.changed();
      }));
      y += this.line;
      this.addRenderableWidget(this.button(this.left + 6, y, half, tunnel(), "On: carves headroom and ceiling lights when the path goes through netherrack. Off: only open ground.", b -> {
         Prefs.tunnel = !Prefs.tunnel;
         b.setMessage(Component.literal(tunnel()));
         Draft.changed();
      }));
      this.addRenderableWidget(this.button(this.left + 8 + half, y, half, join(), "On: blocks already there in the same style are left alone. Off: the path is built over them.", b -> {
         Prefs.join = !Prefs.join;
         b.setMessage(Component.literal(join()));
         Draft.changed();
      }));
      y += this.line;
      this.build = this.addRenderableWidget(this.button(this.left + 6, y, 184, this.label(), "Puts the path into the world. You can undo it.", b -> {
         this.onClose();
         NetherPathClient.build();
      }));
      this.build.active = this.ready();
      y += this.line;
      this.addRenderableWidget(this.button(this.left + 6, y, half, "Undo last path", "Takes the last built path away again.", b -> {
         this.onClose();
         NetherPathClient.undo();
      }));
      Button clear = this.addRenderableWidget(this.button(this.left + 8 + half, y, half, "Clear points", "Start over. Built paths stay.", b -> {
         Draft.clear();
         this.onClose();
      }));
      clear.active = !Draft.points.isEmpty();
   }

   private boolean ready() {
      return Draft.points.size() > 1 && Draft.line != null && !Draft.tooLong;
   }

   private String label() {
      if (Draft.points.size() < 2) {
         return "Set two points first";
      }
      if (Draft.tooLong) {
         return "Too long: build it in parts";
      }
      if (Draft.points.size() >= 2 && Draft.line == null && Draft.plan == null) {
         return "BUILD PATH";
      }
      return "BUILD PATH";
   }

   @Override
   public void tick() {
      if (this.build != null) {
         this.build.active = this.ready();
         this.build.setMessage(Component.literal(this.label()));
      }
   }

   private static String bridge() {
      return "Bridges: " + Bridge.byId(Prefs.bridge).label;
   }

   private static String tunnel() {
      return "Tunnel: " + (Prefs.tunnel ? "on" : "off");
   }

   private static String join() {
      return "Join paths: " + (Prefs.join ? "on" : "off");
   }

   private Button button(int x, int y, int w, String label, String tip, OnPress press) {
      return Button.builder(Component.literal(label), press).bounds(x, y, w, this.line - 1).tooltip(Tooltip.create(Component.literal(tip))).build();
   }

   private void slider(int x, int w, int y, final String name, final int min, final int max, int now, final IntFunction<String> say, final IntConsumer set, String tip) {
      AbstractSliderButton s = new AbstractSliderButton(x, y, w, this.line - 1, Component.empty(), (double)(now - min) / (max - min)) {
         {
            this.updateMessage();
         }

         private int number() {
            return min + (int)Math.round(this.value * (max - min));
         }

         @Override
         protected void updateMessage() {
            this.setMessage(Component.literal(name + ": " + say.apply(this.number())));
         }

         @Override
         protected void applyValue() {
            set.accept(this.number());
            Draft.changed();
         }
      };
      s.setTooltip(Tooltip.create(Component.literal(tip)));
      this.addRenderableWidget(s);
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g) {
      int bottom = this.top + this.tall();
      g.fill(this.left, this.top, this.left + W, bottom, -804252648);
      g.fill(this.left, this.top, this.left + W, this.top + 1, -1525686);
      Style shown = Style.get(Prefs.style);
      for (GuiEventListener c : this.children()) {
         if (c instanceof MenuScreen.StyleButton b && b.isHovered()) {
            shown = b.style;
         }
      }
      g.text(this.font, "Style: " + shown.name(), this.left + 7, this.top + 5, -1525686);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public void removed() {
      Prefs.save();
   }

   private static final class StyleButton extends Button {
      private final Style style;
      private final ItemStack icon;

      StyleButton(int x, int y, int w, int h, Style s) {
         super(x, y, w, h, Component.literal(s.name()), b -> {
            Prefs.style = s.id();
            Draft.changed();
         }, DEFAULT_NARRATION);
         this.style = s;
         this.icon = new ItemStack(s.icon());
      }

      @Override
      protected void extractContents(GuiGraphicsExtractor g) {
         boolean on = Style.get(Prefs.style) == this.style;
         g.fill(
            this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height,
            on ? -1525686 : (!this.isHovered() && !this.isFocused() ? -12959672 : -8748404)
         );
         g.fill(this.getX() + 1, this.getY() + 1, this.getX() + this.width - 1, this.getY() + this.height - 1, on ? -11911906 : -14802135);
         g.item(this.icon, this.getX() + (this.width - 16) / 2, this.getY() + (this.height - 16) / 2);
      }
   }
}
