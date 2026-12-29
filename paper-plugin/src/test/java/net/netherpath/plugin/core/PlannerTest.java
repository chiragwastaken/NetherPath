package net.netherpath.plugin.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class PlannerTest {
   static final Set<String> NETHER_FLOOR = Set.of("NETHER_BRICKS", "CRACKED_NETHER_BRICKS", "CHISELED_NETHER_BRICKS", "RED_NETHER_BRICKS");
   static final Set<String> CRIMSON_FLOOR = Set.of("CRIMSON_NYLIUM", "NETHERRACK", "CRIMSON_PLANKS", "NETHER_WART_BLOCK");

   static final class FakeWorld implements WorldAccess {
      final Map<Pos, Block> blocks = new HashMap<>();
      final int minY;
      final int maxY;

      FakeWorld(int minY, int maxY) {
         this.minY = minY;
         this.maxY = maxY;
      }

      @Override
      public Block get(int x, int y, int z) {
         Block b = this.blocks.get(new Pos(x, y, z));
         return b != null ? b : Block.of("AIR");
      }

      @Override
      public int minY() {
         return this.minY;
      }

      @Override
      public int maxY() {
         return this.maxY;
      }

      void set(int x, int y, int z, String id) {
         this.blocks.put(new Pos(x, y, z), Block.of(id));
      }

      void fill(int x1, int x2, int y1, int y2, int z1, int z2, String id) {
         for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
               for (int z = z1; z <= z2; z++) {
                  this.set(x, y, z, id);
               }
            }
         }
      }

      void carve(int x1, int x2, int y1, int y2, int z1, int z2) {
         for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
               for (int z = z1; z <= z2; z++) {
                  this.blocks.remove(new Pos(x, y, z));
               }
            }
         }
      }

      void apply(Planner.Plan plan) {
         this.blocks.putAll(plan.blocks);
      }
   }

   private static FakeWorld flat() {
      FakeWorld w = new FakeWorld(0, 255);
      w.fill(0, 48, 0, 64, -16, 16, "NETHERRACK");
      return w;
   }

   /** A flat netherrack world with a lava lake from x=8 to x=24 (lava surface y=31). */
   private static FakeWorld lake() {
      FakeWorld w = flat();
      w.carve(8, 24, 32, 70, -16, 16);
      w.fill(8, 24, 31, 31, -16, 16, "LAVA");
      return w;
   }

   private static Spine line(double y1, double x2, double y2) {
      List<Spine.Point> pts = new ArrayList<>();
      pts.add(new Spine.Point(2.5, y1, 0.5));
      pts.add(new Spine.Point(x2, y2, 0.5));
      return Spine.of(pts, 0, 42L);
   }

   @Test
   void everyStyleBlockExistsIn1201() {
      assertEquals(9, Style.ALL.size());
      for (Style s : Style.ALL.values()) {
         assertTrue(s.blocks().size() >= 12, s.id() + " has too few blocks");
         for (String id : s.blocks()) {
            Material m = Material.matchMaterial(id);
            assertNotNull(m, "unknown material " + id + " in style " + s.id());
            assertTrue(m.isBlock(), id + " is not a block");
            assertTrue(m.isSolid() || m == Material.SOUL_LANTERN || m.name().endsWith("_FENCE") || m.name().endsWith("_WALL") || m.name().endsWith("_ROOTS") || m.name().endsWith("_FUNGUS") || m.name().endsWith("_SPROUTS"), id + " has unexpected material flags");
         }
      }
   }

   @Test
   void flatPathIsWalkableEveryBlock() {
      FakeWorld w = flat();
      Settings set = new Settings("nether_brick", 3, 60, 40, 60, Bridge.AUTO, true, true, 42L);
      Spine sp = line(64, 32.5, 64);
      Planner.Plan plan = Planner.plan(w, sp, set);
      assertFalse(plan.isEmpty());
      assertEquals(0, plan.bridges);
      for (int x = 2; x <= 32; x++) {
         Block floor = plan.blocks.get(new Pos(x, 64, 0));
         assertNotNull(floor, "missing floor at x=" + x);
         assertTrue(NETHER_FLOOR.contains(floor.id()) || floor.id().equals("NETHER_BRICK_STAIRS"), "bad floor " + floor + " at x=" + x);
         for (int y = 65; y <= 67; y++) {
            Block up = plan.blocks.get(new Pos(x, y, 0));
            assertTrue(up == null || up.id().equals("AIR"), "headroom blocked at x=" + x + " y=" + y);
         }
      }
      // Lights (60) and decoration (60) should show up beside the path.
      boolean light = plan.blocks.values().stream().anyMatch(b -> b.id().equals("GLOWSTONE"));
      boolean decor = plan.blocks.values().stream().anyMatch(b -> b.id().equals("CRIMSON_ROOTS") || b.id().equals("NETHER_SPROUTS") || b.id().equals("CHISELED_NETHER_BRICKS"));
      assertTrue(light, "expected a light post beside the path");
      assertTrue(decor, "expected decoration beside the path");
      assertTrue(plan.blocks.size() > 40);
   }

   @Test
   void lavaCrossingBecomesNetherBrickBridge() {
      FakeWorld w = lake();
      Settings set = new Settings("nether_brick", 3, 0, 0, 0, Bridge.AUTO, true, true, 42L);
      Spine sp = line(64, 32.5, 64);
      Planner.Plan plan = Planner.plan(w, sp, set);
      assertTrue(plan.bridges >= 15 && plan.bridges <= 19, "bridge samples: " + plan.bridges);
      for (int x = 9; x <= 23; x++) {
         Block deck = plan.blocks.get(new Pos(x, 64, 0));
         assertNotNull(deck, "missing bridge deck at x=" + x);
         assertTrue(NETHER_FLOOR.contains(deck.id()), "deck block " + deck.id() + " at x=" + x);
      }
      // rails on both sides of the bridge interior, open at the ends
      assertEquals("NETHER_BRICK_FENCE", plan.blocks.get(new Pos(12, 65, -1)).id());
      assertEquals("NETHER_BRICK_FENCE", plan.blocks.get(new Pos(12, 65, 1)).id());
      assertNull(plan.blocks.get(new Pos(8, 65, -1)));
      assertNull(plan.blocks.get(new Pos(24, 65, 1)));
      // deck underside and a pillar that goes through the lava to the lake bed
      assertEquals("NETHER_BRICKS", plan.blocks.get(new Pos(12, 63, 0)).id());
      assertTrue(plan.blocks.entrySet().stream().anyMatch(e -> e.getKey().x() >= 8 && e.getKey().x() <= 24 && e.getKey().y() == 31 && e.getValue().id().equals("NETHER_BRICKS")), "pillar should replace lava");
      assertTrue(plan.blocks.entrySet().stream().anyMatch(e -> e.getKey().x() >= 8 && e.getKey().x() <= 24 && e.getKey().y() == 50 && e.getValue().id().equals("NETHER_BRICKS")), "pillar should reach up to the deck");
   }

   @Test
   void boardwalkBridgeUsesPlanksAndFences() {
      FakeWorld w = lake();
      Settings set = new Settings("crimson", 3, 0, 0, 0, Bridge.BOARDWALK, true, true, 42L);
      Planner.Plan plan = Planner.plan(w, line(64, 32.5, 64), set);
      Block deck = plan.blocks.get(new Pos(15, 64, 0));
      assertNotNull(deck);
      assertTrue(Set.of("CRIMSON_PLANKS", "WARPED_PLANKS").contains(deck.id()), "deck: " + deck.id());
      assertEquals("CRIMSON_FENCE", plan.blocks.get(new Pos(12, 65, 1)).id());
      assertEquals("CRIMSON_STEM", plan.blocks.get(new Pos(13, 50, 0)).id());
      assertEquals("CRIMSON_STEM", plan.blocks.get(new Pos(12, 63, 0)).id());
   }

   @Test
   void explicitBlackstoneBridgeOverridesStyle() {
      FakeWorld w = lake();
      Settings set = new Settings("crimson", 3, 0, 0, 0, Bridge.BLACKSTONE, true, true, 42L);
      Planner.Plan plan = Planner.plan(w, line(64, 32.5, 64), set);
      Block deck = plan.blocks.get(new Pos(15, 64, 0));
      assertNotNull(deck);
      assertTrue(Set.of("POLISHED_BLACKSTONE_BRICKS", "BLACKSTONE", "POLISHED_BLACKSTONE", "CHISELED_POLISHED_BLACKSTONE").contains(deck.id()), "deck: " + deck.id());
      assertEquals("POLISHED_BLACKSTONE_WALL", plan.blocks.get(new Pos(12, 65, 1)).id());
      assertEquals("BLACKSTONE", plan.blocks.get(new Pos(13, 50, 0)).id());
   }

   @Test
   void mountainGetsATunnelWithHeadroomAndCeilingLight() {
      FakeWorld w = flat();
      w.fill(12, 20, 65, 74, -6, 6, "NETHERRACK");
      Settings set = new Settings("nether_brick", 3, 0, 0, 100, Bridge.AUTO, true, true, 42L);
      Spine sp = line(64, 32.5, 64);
      Planner.Plan plan = Planner.plan(w, sp, set);
      int hh = plan.height[14]; // sample near x=16
      assertTrue(hh >= 63 && hh <= 70, "tunnel height " + hh);
      Block floor = plan.blocks.get(new Pos(16, hh, 0));
      assertNotNull(floor, "floor inside mountain");
      assertTrue(NETHER_FLOOR.contains(floor.id()) || floor.id().equals("NETHER_BRICK_STAIRS"), "floor: " + floor);
      Block cleared = plan.blocks.get(new Pos(16, hh + 1, 0));
      assertNotNull(cleared, "headroom inside mountain should be carved");
      assertEquals("AIR", cleared.id());
      boolean ceilingLight = false;
      for (int i = 10; i <= 18; i++) {
         Pos c = new Pos((int)Math.floor(sp.x[i]), plan.height[i] + 3, (int)Math.floor(sp.z[i]));
         Block b = plan.blocks.get(c);
         if (b != null && b.id().equals("GLOWSTONE")) {
            ceilingLight = true;
         }
      }
      assertTrue(ceilingLight, "expected a ceiling light when both sides of the tunnel are solid");
   }

   @Test
   void slopesGetClimbableStairs() {
      FakeWorld w = new FakeWorld(0, 255);
      w.fill(0, 10, 0, 64, -16, 16, "NETHERRACK");
      w.fill(11, 20, 0, 65, -16, 16, "NETHERRACK");
      w.fill(21, 48, 0, 66, -16, 16, "NETHERRACK");
      Settings set = new Settings("nether_brick", 3, 0, 0, 0, Bridge.AUTO, true, true, 42L);
      Planner.Plan plan = Planner.plan(w, line(64, 32.5, 66), set);
      boolean climbing = plan.blocks.values().stream().anyMatch(b -> b.id().equals("NETHER_BRICK_STAIRS") && b.facing() == Facing.W);
      assertTrue(climbing, "expected west-facing stairs on the climb");
      // heights never change by more than one block per step
      for (int i = 1; i < plan.height.length; i++) {
         assertTrue(Math.abs(plan.height[i] - plan.height[i - 1]) <= 1, "step too tall at sample " + i);
      }
   }

   @Test
   void everyStyleOnlyUsesItsOwnBlocks() {
      for (Style s : Style.ALL.values()) {
         FakeWorld w = flat();
         Settings set = new Settings(s.id(), 3, 100, 30, 100, Bridge.AUTO, true, true, 7L);
         List<Spine.Point> pts = List.of(new Spine.Point(2.5, 64, 2.5), new Spine.Point(14.5, 64, 12.5), new Spine.Point(28.5, 64, 2.5));
         Spine sp = Spine.of(pts, 25, 7L);
         assertNotNull(sp, s.id());
         Planner.Plan plan = Planner.plan(w, sp, set);
         assertTrue(plan.blocks.size() > 80, s.id() + " only placed " + plan.blocks.size() + " blocks");
         for (Map.Entry<Pos, Block> e : plan.blocks.entrySet()) {
            String id = e.getValue().id();
            if (!id.equals("AIR")) {
               assertTrue(s.blocks().contains(id), s.id() + " placed foreign block " + id + " at " + e.getKey());
            }
         }
      }
   }

   @Test
   void sameSeedIsDeterministicAndOtherSeedDiffers() {
      FakeWorld w = flat();
      Settings a = new Settings("crimson", 5, 80, 50, 60, Bridge.AUTO, true, true, 1234L);
      Settings b = a.withSeed(5678L);
      List<Spine.Point> pts = List.of(new Spine.Point(2.5, 64, 2.5), new Spine.Point(20.5, 64, 10.5), new Spine.Point(36.5, 64, 2.5));
      Spine sp = Spine.of(pts, 60, 1234L);
      Planner.Plan p1 = Planner.plan(w, sp, a);
      Planner.Plan p2 = Planner.plan(w, sp, a);
      Planner.Plan p3 = Planner.plan(w, sp, b);
      assertEquals(new ArrayList<>(p1.blocks.keySet()), new ArrayList<>(p2.blocks.keySet()));
      assertEquals(new ArrayList<>(p1.blocks.values()), new ArrayList<>(p2.blocks.values()));
      assertFalse(p1.blocks.equals(p3.blocks), "a different seed should change details");
   }

   @Test
   void joinOnLeavesAnExistingPathAloneAndOffBuildsOverIt() {
      FakeWorld w = flat();
      w.fill(10, 10, 64, 64, -3, 3, "NETHER_BRICKS");
      Settings on = new Settings("crimson", 3, 0, 0, 0, Bridge.AUTO, true, true, 42L);
      Settings off = on.withJoin(false);
      Spine sp = line(64, 18.5, 64);
      Planner.Plan join = Planner.plan(w, sp, on);
      Planner.Plan over = Planner.plan(w, sp, off);
      assertNull(join.blocks.get(new Pos(10, 64, 0)), "join on should leave the existing path block alone");
      Block replaced = over.blocks.get(new Pos(10, 64, 0));
      assertNotNull(replaced, "join off should build over the existing path");
      assertTrue(CRIMSON_FLOOR.contains(replaced.id()), "replaced block " + replaced.id());
      // building the same style twice: the second plan has nothing to do
      w.apply(over);
      Planner.Plan again = Planner.plan(w, sp, off);
      assertTrue(again.isEmpty(), "second identical build should plan no changes, got " + again.blocks.size());
   }

   @Test
   void curvesAddLengthAndLimitsAreEnforced() {
      List<Spine.Point> straightPts = List.of(new Spine.Point(0.5, 64, 0.5), new Spine.Point(40.5, 64, 0.5));
      Spine straight = Spine.of(straightPts, 0, 5L);
      Spine curvy = Spine.of(straightPts, 100, 5L);
      assertNotNull(straight);
      assertNotNull(curvy);
      assertTrue(curvy.n >= straight.n, "curves should not shorten the path");
      assertTrue(curvy.n <= Spine.MAX_LEN);
      boolean swayed = false;
      for (int i = 0; i < curvy.n; i++) {
         if (Math.abs(curvy.z[i] - 0.5) > 0.35) {
            swayed = true;
            break;
         }
      }
      assertTrue(swayed, "curves should swing the line sideways");
      assertTrue(straight.n <= 41, "straight 40-block path should have 41 samples, got " + straight.n);
      assertNull(Spine.of(List.of(new Spine.Point(0.5, 64, 0.5), new Spine.Point(600.5, 64, 0.5)), 0, 5L), "too long path must be rejected");
      assertNull(Spine.of(List.of(new Spine.Point(0.5, 64, 0.5), new Spine.Point(1.0, 64, 0.5)), 0, 5L), "too short path must be rejected");
   }

   @Test
   void wideWildCurvyPathStillConnectsEveryRow() {
      FakeWorld w = new FakeWorld(0, 255);
      w.fill(0, 48, 0, 64, -16, 16, "STONE"); // none of the style's floor blocks, so every floor cell shows up in the plan
      Settings set = new Settings("warped", 9, 70, 100, 80, Bridge.AUTO, true, true, 99L);
      Spine sp = Spine.of(List.of(new Spine.Point(2.5, 64, 0.5), new Spine.Point(20.5, 64, 12.5), new Spine.Point(40.5, 64, 0.5)), 80, 99L);
      assertNotNull(sp);
      Planner.Plan plan = Planner.plan(w, sp, set);
      assertTrue(plan.blocks.size() > 300);
      Set<Long> floorCells = new HashSet<>();
      for (Map.Entry<Pos, Block> e : plan.blocks.entrySet()) {
         if (e.getKey().y() == 64 && !e.getValue().id().equals("AIR")) {
            floorCells.add(RowKey.pack(e.getKey().x(), e.getKey().z()));
         }
      }
      assertTrue(floorCells.size() > 100, "floor cells: " + floorCells.size());
      // Flood fill the floor: everything must be one connected piece.
      long start = floorCells.iterator().next();
      Set<Long> seen = new HashSet<>();
      ArrayList<Long> todo = new ArrayList<>();
      todo.add(start);
      seen.add(start);
      while (!todo.isEmpty()) {
         long k = todo.remove(todo.size() - 1);
         int x = (int)k;
         int z = (int)(k >> 32);
         int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
         for (int[] d : dirs) {
            long n = RowKey.pack(x + d[0], z + d[1]);
            if (floorCells.contains(n) && seen.add(n)) {
               todo.add(n);
            }
         }
      }
      assertEquals(floorCells.size(), seen.size(), "floor must be one connected path");
   }

   static final class RowKey {
      static long pack(int x, int z) {
         return (long)x & 0xFFFFFFFFL | ((long)z & 0xFFFFFFFFL) << 32;
      }
   }
}
