package net.netherpath.client;

import it.unimi.dsi.fastutil.longs.LongIterator;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents.AfterBlockOutlineExtraction;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.netherpath.Net;
import net.netherpath.NetherPath;
import net.netherpath.plan.Bridge;
import net.netherpath.plan.Planner;
import net.netherpath.plan.Spine;
import net.netherpath.plan.Style;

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
         boolean screen = mc.gui.screen() != null;
         if (screen) {
            pressed = true; // do not treat the click that closed a screen as a path click
         } else if (mc.player != null && mc.options.keyUse.isDown() && !pressed && holding()) {
            pressed = true;
            if (mc.player.isShiftKeyDown()) {
               mc.gui.setScreen(new MenuScreen());
            } else {
               Draft.use();
            }
         }
         Draft.tick(mc, holding()); // keep the preview and ghost visible behind the open menu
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
      LevelExtractionEvents.AFTER_BLOCK_OUTLINE_EXTRACTION.register((AfterBlockOutlineExtraction)(ctx, hit) -> draw());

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

   private static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gui.hud.isHidden() || mc.gui.screen() instanceof MenuScreen) {
         return;
      }
      Font f = mc.font;
      boolean talk = System.currentTimeMillis() < messageUntil;
      if (talk) {
         int w = f.width(message);
         int x = (g.guiWidth() - w) / 2;
         int y = g.guiHeight() - 78;
         g.fill(x - 6, y - 5, x + w + 6, y + 12, -1072688104);
         g.text(f, message, x, y, -5720);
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
      g.text(f, title, x + 7, y + 4, -1525686);
      int ty = y + 16;
      for (String[] s : h) {
         g.text(f, s[0], x + 7, ty, -1);
         g.text(f, s[1], x + 15 + keys, ty, -4669240);
         ty += 11;
      }
      if (warn != null) {
         g.text(f, warn, x + 7, ty + 1, -34198);
      }
   }

   private static void draw() {
      Minecraft mc = Minecraft.getInstance();
      if (!holding()) {
         return;
      }
      if (Draft.line == null && Draft.points.isEmpty() && Draft.target == null) {
         return;
      }
      if (Draft.line != null && Draft.plan != null && Draft.plan.height != null && Draft.plan.height.length == Draft.line.n) {
         for (int i = 1; i < Draft.line.n; i++) {
            segment(
               Draft.line.x[i - 1], Draft.plan.height[i - 1] + 1.9, Draft.line.z[i - 1],
               Draft.line.x[i], Draft.plan.height[i] + 1.9, Draft.line.z[i],
               1.0F, 0.55F, 0.18F
            );
         }
      }
      if (Draft.plan != null) {
         drawGhost(Draft.plan);
      }
      for (int i = 0; i < Draft.points.size(); i++) {
         Spine.Point p = Draft.points.get(i);
         boolean hot = i == Draft.overPoint;
         double s = hot ? 0.34 : 0.24;
         float b = hot ? 1.0F : 0.3F;
         Gizmos.cuboid(
            new AABB(p.x() - s, p.y() + 1.65 - s, p.z() - s, p.x() + s, p.y() + 1.65 + s, p.z() + s),
            GizmoStyle.stroke(color(1.0F, hot ? 1.0F : 0.75F, b, 1.0F), thick())
         );
         segment(p.x(), p.y() + 1.0, p.z(), p.x(), p.y() + 1.65 - s, p.z(), 1.0F, 0.55F, 0.18F);
      }
      if (Draft.target != null && Draft.dragging < 0 && Draft.overPoint < 0) {
         double x = Math.floor(Draft.target.x());
         double y = Math.floor(Draft.target.y()) + 1.0;
         double z = Math.floor(Draft.target.z());
         Gizmos.cuboid(new AABB(x, y + 0.02, z, x + 1.0, y + 0.05, z + 1.0), GizmoStyle.stroke(color(1.0F, 0.85F, 0.7F, 0.8F), thick()));
      }
      for (int i = 0; i < Draft.points.size(); i++) {
         Spine.Point p = Draft.points.get(i);
         double s = i == Draft.overPoint ? 0.3 : 0.2;
         Gizmos.cuboid(
               new AABB(p.x() - s, p.y() + 1.65 - s, p.z() - s, p.x() + s, p.y() + 1.65 + s, p.z() + s),
               GizmoStyle.fill(color(1.0F, i == Draft.overPoint ? 1.0F : 0.6F, i == Draft.overPoint ? 0.85F : 0.15F, 0.8F))
            )
            .setAlwaysOnTop();
      }
   }

   private static void drawGhost(Planner.Plan plan) {
      int shown = 0;
      int cap = 1400;
      LongIterator it = plan.blocks.keySet().iterator();
      while (it.hasNext() && shown < cap) {
         long k = it.nextLong();
         BlockState s = plan.blocks.get(k);
         if (s.isAir()) {
            continue;
         }
         int x = BlockPos.getX(k);
         int y = BlockPos.getY(k);
         int z = BlockPos.getZ(k);
         BlockState above = plan.blocks.get(BlockPos.asLong(x, y + 1, z));
         if (above != null && !above.isAir()) {
            continue; // support fill under the floor/bridge: do not clutter the preview with pillars
         }
         boolean light = s.getLightEmission() > 0;
         float r = light ? 1.0F : 0.95F;
         float gr = light ? 0.9F : 0.45F;
         float b = light ? 0.3F : 0.2F;
         Gizmos.cuboid(new AABB(x + 0.06, y + 0.06, z + 0.06, x + 0.94, y + 0.94, z + 0.94), GizmoStyle.fill(color(r, gr, b, 0.34F))).setAlwaysOnTop();
         shown++;
      }
   }

   private static void segment(double ax, double ay, double az, double bx, double by, double bz, float r, float g, float b) {
      Gizmos.line(new Vec3(ax, ay, az), new Vec3(bx, by, bz), color(r, g, b, 1.0F), thick());
   }

   private static int color(float r, float g, float b, float a) {
      return Math.round(a * 255.0F) << 24 | Math.round(r * 255.0F) << 16 | Math.round(g * 255.0F) << 8 | Math.round(b * 255.0F);
   }

   private static float thick() {
      return Math.max(2.5F, Minecraft.getInstance().getWindow().getWidth() / 1920.0F * 2.5F);
   }
}
