package net.netherpath.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.netherpath.plan.Planner;
import net.netherpath.plan.Spine;

/** The player's draft: points, the looked-at spot, and the live preview of the planned path. */
public final class Draft {
   public static final double REACH = 120.0;
   public static final List<Spine.Point> points = new ArrayList<>();
   private static List<Spine.Point> built = List.of();
   public static Spine line;
   public static Planner.Plan plan;
   public static boolean tooLong;
   public static int overPoint = -1;
   public static int dragging = -1;
   public static Spine.Point target;
   private static boolean dirty;
   private static int wait;
   private static int age;
   private static ClientLevel level;

   private Draft() {
   }

   public static void changed() {
      dirty = true;
   }

   public static void clear() {
      points.clear();
      dragging = -1;
      overPoint = -1;
      drop();
   }

   private static void drop() {
      line = null;
      plan = null;
      tooLong = false;
      dirty = false;
   }

   public static void tick(Minecraft mc, boolean holding) {
      if (mc.level != level) {
         level = mc.level;
         clear();
         built = List.of();
      }
      LocalPlayer p = mc.player;
      if (p == null || level == null) {
         return;
      }
      if (!holding) {
         dragging = -1;
         overPoint = -1;
         target = null;
         if (line != null || plan != null) {
            drop();
         }
         return;
      }
      look(p);
      if (dragging >= points.size()) {
         dragging = -1;
      }
      if (dragging >= 0) {
         if (!mc.options.keyUse.isDown()) {
            dragging = -1;
         } else if (target != null) {
            Spine.Point old = points.get(dragging);
            if (old.x() != target.x() || old.y() != target.y() || old.z() != target.z()) {
               points.set(dragging, target);
               dirty = true;
            }
         }
      }
      if (++age % 40 == 0 && points.size() > 1 && !dirty) {
         dirty = true; // refresh in case the world changed under the preview
      }
      if (wait > 0) {
         wait--;
      } else if (dirty) {
         long t = System.nanoTime();
         compute();
         wait = (int)Math.min(20L, 1L + (System.nanoTime() - t) / 12000000L);
      }
   }

   public static void update() {
      dirty = false;
      compute();
   }

   private static void compute() {
      dirty = false;
      if (points.size() >= 2 && level != null) {
         line = Spine.of(points, Prefs.curves, Prefs.settings().seed());
         tooLong = line == null && planarLength() > 2.0;
         if (line == null) {
            plan = null;
         } else {
            try {
               plan = Planner.plan(level, line, Prefs.settings());
            } catch (RuntimeException e) {
               plan = null;
            }
         }
      } else {
         line = null;
         plan = null;
         tooLong = false;
      }
   }

   private static double planarLength() {
      double sum = 0.0;
      for (int i = 1; i < points.size(); i++) {
         sum += Math.hypot(points.get(i).x() - points.get(i - 1).x(), points.get(i).z() - points.get(i - 1).z());
      }
      return sum;
   }

   public static void use() {
      if (overPoint >= 0) {
         dragging = overPoint;
         return;
      }
      if (target == null) {
         NetherPathClient.say("Too far away. Aim at the ground a bit closer.");
         return;
      }
      if (!points.isEmpty()) {
         Spine.Point last = points.getLast();
         if (Math.hypot(last.x() - target.x(), last.z() - target.z()) < 1.5) {
            return;
         }
      }
      points.add(new Spine.Point(target.x(), target.y(), target.z()));
      dirty = true;
   }

   public static void remove() {
      if (!points.isEmpty()) {
         points.remove(overPoint >= 0 && overPoint < points.size() ? overPoint : points.size() - 1);
         overPoint = -1;
         dragging = -1;
         dirty = true;
      }
   }

   public static boolean corner(int i) {
      return i > 0 && i < points.size() - 1;
   }

   public static void wasBuilt() {
      built = List.copyOf(points);
      clear();
   }

   public static void wasUndone() {
      if (points.isEmpty() && !built.isEmpty()) {
         points.addAll(built);
         dirty = true;
         wait = 5;
         age = 35;
      }
      built = List.of();
   }

   private static void look(LocalPlayer p) {
      Vec3 eye = p.getEyePosition();
      Vec3 dir = p.getViewVector(1.0F);
      BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(dir.scale(REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
      target = null;
      if (hit.getType() != Type.MISS) {
         BlockPos clicked = hit.getBlockPos().relative(hit.getDirection());
         target = at(clicked.getX(), clicked.getY(), clicked.getZ());
      }
      if (dragging >= 0) {
         overPoint = dragging;
         return;
      }
      overPoint = -1;
      double best = 1.0;
      for (int i = 0; i < points.size(); i++) {
         Spine.Point pt = points.get(i);
         Vec3 at = new Vec3(pt.x(), pt.y() + 1.6, pt.z());
         double along = at.subtract(eye).dot(dir);
         if (along < 0.0 || along > 260.0) {
            continue;
         }
         double off = eye.add(dir.scale(along)).distanceTo(at) / (0.75 + along * 0.022);
         if (off < best) {
            best = off;
            overPoint = i;
         }
      }
   }

   private static Spine.Point at(int x, int by, int z) {
      int top = level.getMaxBuildHeight() - 2;
      int bottom = Math.max(level.getMinBuildHeight() + 1, by - 4);
      int start = Math.min(by + 2, top);
      int gy = Math.max(bottom, Math.min(by, top));
      for (int y = start; y >= bottom; y--) {
         BlockState s = level.getBlockState(new BlockPos(x, y, z));
         if (s.isAir()) {
            continue;
         }
         if (!s.getFluidState().isEmpty()) {
            gy = Math.min(top, y + 1);
            break;
         }
         if (s.isSolid()) {
            gy = y;
            break;
         }
      }
      return new Spine.Point(x + 0.5, gy, z + 0.5);
   }
}
