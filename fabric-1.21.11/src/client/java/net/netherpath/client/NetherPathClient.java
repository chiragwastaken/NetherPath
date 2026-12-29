package net.netherpath.client;

import it.unimi.dsi.fastutil.longs.LongIterator;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.netherpath.Net;
import net.netherpath.NetherPath;
import net.netherpath.plan.Planner;
import net.netherpath.plan.Spine;
import net.netherpath.plan.Style;

/** Client for legacy 1.21.x: GuiGraphics menus/HUD and a flame + soul-fire particle preview along the plan. */
public final class NetherPathClient implements ClientModInitializer {
   private static String message = "";
   private static long messageUntil;
   private static boolean pressed;
   public static boolean waiting;

   public static void say(String s) {
      message = s;
      messageUntil = System.currentTimeMillis() + 4500L;
   }

   public static boolean holding() {
      LocalPlayer p = Minecraft.getInstance().player;
      return p != null && !p.isSpectator() && p.getMainHandItem().is(NetherPath.wand);
   }

   @Override
   public void onInitializeClient() {
      Prefs.load();
      NetherPath.known = () -> Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(Net.Build.TYPE);

      ClientTickEvents.END_CLIENT_TICK.register(mc -> {
         if (mc.level == null) {
            waiting = false;
         }
         if (!mc.options.keyUse.isDown()) {
            pressed = false;
         }
         boolean screen = mc.screen != null;
         if (screen) {
            pressed = true;
         } else if (mc.player != null && mc.options.keyUse.isDown() && !pressed && holding()) {
            pressed = true;
            if (mc.player.isShiftKeyDown()) {
               mc.setScreen(new MenuScreen());
            } else {
               Draft.use();
            }
         }
         Draft.tick(mc, holding());
         previewParticles(mc);
      });

      ClientPreAttackCallback.EVENT.register((mc, player, clicks) -> {
         if (!holding()) {
            return false;
         }
         if (clicks > 0) {
            Draft.remove();
         }
         return true;
      });

      HudElementRegistry.addLast(NetherPath.id("hints"), NetherPathClient::hud);

      ClientPlayNetworking.registerGlobalReceiver(Net.Answer.TYPE, (m, ctx) -> {
         waiting = false;
         switch (m.kind()) {
            case "built":
               if (m.blocks() == 0) {
                  say("There is nothing new to build here (no room, or that path is already there).");
               } else {
                  Draft.wasBuilt();
                  say("Path built! " + m.blocks() + " blocks. Undo is in the menu if you don't like it.");
               }
               break;
            case "undone":
               Draft.wasUndone();
               say("Path removed.");
               break;
            case "nothing":
               say("There is nothing to undo.");
               break;
            case "nostyle":
               say("This server does not have that path style.");
               break;
            case "refused":
               say("Building needs creative mode and operator rights (or cheats in your own world).");
               break;
            case "failed":
               say("Something went wrong here. The details are in the game's log.");
               break;
            default:
               say("Could not build here (" + m.kind() + ").");
         }
      });
   }

   public static void build() {
      if (waiting) {
         return;
      }
      if (Draft.points.size() < 2) {
         say("Set at least two points first.");
         return;
      }
      Draft.update();
      if (Draft.line == null) {
         say(Draft.tooLong ? "This path is too long. Build it in parts." : "The points are too close together.");
         return;
      }
      if (Draft.plan == null) {
         say("Could not preview this path here.");
         return;
      }
      if (Draft.plan.blocks.isEmpty()) {
         say("There is nothing new to build here.");
         return;
      }
      if (!ClientPlayNetworking.canSend(Net.Build.TYPE)) {
         say("This server does not have NetherPath. The same mod file has to be on the server too.");
         return;
      }
      waiting = true;
      ClientPlayNetworking.send(new Net.Build(Draft.line, Prefs.settings()));
   }

   public static void undo() {
      if (waiting) {
         return;
      }
      if (!ClientPlayNetworking.canSend(Net.Undo.TYPE)) {
         say("This server does not have NetherPath.");
         return;
      }
      waiting = true;
      ClientPlayNetworking.send(new Net.Undo());
   }

   /** Flame trail along the planned line, sparks at lights, soul fire rings on the points. */
   private static void previewParticles(Minecraft mc) {
      if (!holding() || mc.level == null || mc.player == null) {
         return;
      }
      if (Draft.points.isEmpty()) {
         return;
      }
      int tick = mc.player.tickCount;
      for (int i = 0; i < Draft.points.size(); i++) {
         Spine.Point p = Draft.points.get(i);
         for (int k = 0; k < 4; k++) {
            double a = tick * 0.12 + k * 1.5708 + i * 0.7;
            double r = 0.42;
            mc.level.addParticle(
               ParticleTypes.SOUL_FIRE_FLAME, p.x() + Math.cos(a) * r, p.y() + 1.15 + 0.25 * Math.sin(tick * 0.2 + k), p.z() + Math.sin(a) * r, 0.0, 0.008, 0.0
            );
         }
         for (int k = 0; k < 3; k++) {
            mc.level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, p.x() + (k - 1) * 0.28, p.y() + 1.05, p.z(), 0.0, 0.012, 0.0);
         }
      }
      if (Draft.line == null || Draft.plan == null || Draft.plan.height == null || Draft.plan.height.length != Draft.line.n) {
         return;
      }
      int n = Draft.line.n;
      int step = Math.max(1, n / 24);
      int offset = (int)(mc.level.getGameTime() % step);
      for (int i = offset; i < n; i += step) {
         mc.level.addParticle(ParticleTypes.FLAME, Draft.line.x[i], Draft.plan.height[i] + 1.25, Draft.line.z[i], 0.0, 0.004, 0.0);
      }
      int shown = 0;
      LongIterator it = Draft.plan.blocks.keySet().iterator();
      while (it.hasNext() && shown < 18) {
         long k = it.nextLong();
         BlockState s = Draft.plan.blocks.get(k);
         if (s.getLightEmission() > 0) {
            BlockPos bp = BlockPos.of(k);
            mc.level.addParticle(ParticleTypes.END_ROD, bp.getX() + 0.5, bp.getY() + 0.8, bp.getZ() + 0.5, 0.0, 0.01, 0.0);
            shown++;
         }
      }
   }

   private static List<String[]> hints() {
      List<String[]> h = new ArrayList<>();
      if (waiting) {
         h.add(new String[]{"Building", "the path is rolling in"});
         return h;
      }
      if (Draft.dragging >= 0) {
         h.add(new String[]{"Move", "drag the point"});
         h.add(new String[]{"Let go", "drop it here"});
         return h;
      }
      if (Draft.overPoint >= 0) {
         h.add(new String[]{"Hold right-click", "drag this point"});
         h.add(new String[]{"Left-click", "remove this point"});
      } else {
         h.add(new String[]{"Right-click", Draft.points.isEmpty() ? "start a path here (in the Nether)" : "continue the path to here"});
         if (!Draft.points.isEmpty()) {
            h.add(new String[]{"Left-click", "remove last point"});
         }
      }
      h.add(new String[]{"Sneak + right-click", Draft.points.size() > 1 ? "menu: looks and BUILD" : "menu"});
      return h;
   }

   private static void hud(GuiGraphics g, DeltaTracker delta) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.options.hideGui || mc.screen instanceof MenuScreen) {
         return;
      }
      Font f = mc.font;
      boolean talk = System.currentTimeMillis() < messageUntil;
      if (talk) {
         int w = f.width(message);
         int x = (g.guiWidth() - w) / 2;
         int y = g.guiHeight() - 78;
         g.fill(x - 6, y - 5, x + w + 6, y + 12, -1072688104);
         g.drawString(f, message, x, y, -5720);
      }
      if (!holding() || mc.getDebugOverlay().showDebugScreen()) {
         return;
      }
      List<String[]> h = hints();
      int keys = 0;
      int says = 0;
      for (String[] s : h) {
         keys = Math.max(keys, f.width(s[0]));
         says = Math.max(says, f.width(s[1]));
      }
      String title;
      if (waiting) {
         title = "Building: " + Style.get(Prefs.style).name();
      } else if (Draft.line != null && Draft.plan != null) {
         title = Style.get(Prefs.style).name() + ", " + Draft.line.n + " blocks long"
            + (Draft.plan.bridges > 0 ? ", bridges over lava" : "")
            + ", " + Draft.plan.blocks.size() + " blocks to place";
      } else {
         title = Style.get(Prefs.style).name() + (Draft.points.isEmpty() ? "" : ", " + Draft.points.size() + (Draft.points.size() == 1 ? " point" : " points"));
      }
      String warn = Draft.tooLong ? "Too long: build it in parts (max " + Spine.MAX_LEN + " blocks)" : null;
      int w = Math.max(keys + 8 + says, Math.max(f.width(title), warn == null ? 0 : f.width(warn))) + 12;
      int x = 6;
      int y = 6;
      int tall = 18 + h.size() * 11 + (warn == null ? 0 : 12);
      g.fill(x, y, x + w, y + tall, -1341123560);
      g.fill(x, y, x + 2, y + tall, -1525686);
      g.drawString(f, title, x + 7, y + 4, -1525686);
      int ty = y + 16;
      for (String[] s : h) {
         g.drawString(f, s[0], x + 7, ty, -1);
         g.drawString(f, s[1], x + 15 + keys, ty, -4669240);
         ty += 11;
      }
      if (warn != null) {
         g.drawString(f, warn, x + 7, ty + 1, -34198);
      }
   }
}
