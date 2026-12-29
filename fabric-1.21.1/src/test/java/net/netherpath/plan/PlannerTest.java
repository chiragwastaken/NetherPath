package net.netherpath.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Tests the mod's own planner against the real 26.4.1 block classes (same cases as the plugin's PlannerTest). */
class PlannerTest {
   @BeforeAll
   static void boot() {
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   static final class FakeWorld implements BlockGetter {
      final Long2ObjectOpenHashMap<BlockState> map = new Long2ObjectOpenHashMap<>();

      @Override
      public BlockEntity getBlockEntity(BlockPos pos) {
         return null;
      }

      @Override
      public BlockState getBlockState(BlockPos pos) {
         BlockState s = this.map.get(pos.asLong());
         return s != null ? s : Blocks.AIR.defaultBlockState();
      }

      @Override
      public FluidState getFluidState(BlockPos pos) {
         return this.getBlockState(pos).getFluidState();
      }

      @Override
      public int getHeight() {
         return 256;
      }

      @Override
      public int getMinBuildHeight() {
         return 0;
      }

      void set(int x, int y, int z, BlockState state) {
         this.map.put(BlockPos.asLong(x, y, z), state);
      }

      void fill(int x1, int x2, int y1, int y2, int z1, int z2, BlockState state) {
         for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
               for (int z = z1; z <= z2; z++) {
                  this.set(x, y, z, state);
               }
            }
         }
      }

      void carve(int x1, int x2, int y1, int y2, int z1, int z2) {
         for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
               for (int z = z1; z <= z2; z++) {
                  this.map.remove(BlockPos.asLong(x, y, z));
               }
            }
         }
      }

      void apply(Planner.Plan plan) {
         var it = plan.blocks.long2ObjectEntrySet().iterator();
         while (it.hasNext()) {
            var e = it.next();
            this.map.put(e.getLongKey(), e.getValue());
         }
      }
   }

   private static FakeWorld flat(BlockState ground) {
      FakeWorld w = new FakeWorld();
      w.fill(0, 48, 0, 64, -16, 16, ground);
      return w;
   }

   private static FakeWorld lake() {
      FakeWorld w = flat(Blocks.NETHERRACK.defaultBlockState());
      w.carve(8, 24, 32, 70, -16, 16);
      w.fill(8, 24, 31, 31, -16, 16, Blocks.LAVA.defaultBlockState());
      return w;
   }

   private static Spine line(double y1, double x2, double y2) {
      return Spine.of(List.of(new Spine.Point(2.5, y1, 0.5), new Spine.Point(x2, y2, 0.5)), 0, 42L);
   }

   private static BlockState at(Planner.Plan plan, int x, int y, int z) {
      return plan.blocks.get(BlockPos.asLong(x, y, z));
   }

   @Test
   void stylesUseOnlyRealBlocks() {
      assertEquals(9, Style.ALL.size());
      for (Style s : Style.ALL.values()) {
         assertTrue(s.blocks().size() >= 12, s.id());
         for (Block b : s.blocks()) {
            assertNotNull(b);
            assertFalse(b == Blocks.AIR, s.id() + " uses AIR");
         }
      }
   }

   @Test
   void flatPathIsWalkableEveryBlock() {
      FakeWorld w = flat(Blocks.NETHERRACK.defaultBlockState());
      Settings set = new Settings("nether_brick", 3, 60, 40, 60, Bridge.AUTO, true, true, 42L);
      Planner.Plan plan = Planner.plan(w, line(64, 32.5, 64), set);
      assertFalse(plan.isEmpty());
      assertEquals(0, plan.bridges);
      for (int x = 2; x <= 32; x++) {
         BlockState floor = at(plan, x, 64, 0);
         assertNotNull(floor, "missing floor at x=" + x);
         Block b = floor.getBlock();
         assertTrue(b == Blocks.NETHER_BRICKS || b == Blocks.CRACKED_NETHER_BRICKS || b == Blocks.CHISELED_NETHER_BRICKS || b == Blocks.RED_NETHER_BRICKS || b == Blocks.NETHER_BRICK_STAIRS, "bad floor " + b + " at x=" + x);
         for (int y = 65; y <= 67; y++) {
            BlockState up = at(plan, x, y, 0);
            assertTrue(up == null || up.isAir(), "headroom blocked at x=" + x + " y=" + y);
         }
      }
      boolean light = plan.blocks.values().stream().anyMatch(s -> s.getBlock() == Blocks.GLOWSTONE);
      assertTrue(light, "expected a glowstone light beside the path");
   }

   @Test
   void lavaCrossingBecomesNetherBrickBridge() {
      FakeWorld w = lake();
      Settings set = new Settings("nether_brick", 3, 0, 0, 0, Bridge.AUTO, true, true, 42L);
      Planner.Plan plan = Planner.plan(w, line(64, 32.5, 64), set);
      assertTrue(plan.bridges >= 15 && plan.bridges <= 19, "bridge samples: " + plan.bridges);
      for (int x = 9; x <= 23; x++) {
         BlockState deck = at(plan, x, 64, 0);
         assertNotNull(deck, "missing deck at x=" + x);
         Block b = deck.getBlock();
         assertTrue(b == Blocks.NETHER_BRICKS || b == Blocks.CRACKED_NETHER_BRICKS || b == Blocks.CHISELED_NETHER_BRICKS || b == Blocks.RED_NETHER_BRICKS, "deck " + b);
      }
      assertNotNull(at(plan, 12, 65, -1));
      assertEquals(Blocks.NETHER_BRICK_FENCE, at(plan, 12, 65, -1).getBlock());
      assertEquals(Blocks.NETHER_BRICK_FENCE, at(plan, 12, 65, 1).getBlock());
      assertNull(at(plan, 8, 65, -1));
      assertNull(at(plan, 24, 65, 1));
      assertEquals(Blocks.NETHER_BRICKS, at(plan, 12, 63, 0).getBlock());
      assertEquals(Blocks.NETHER_BRICKS, at(plan, 13, 31, 0).getBlock(), "pillar should replace lava");
      assertEquals(Blocks.NETHER_BRICKS, at(plan, 13, 50, 0).getBlock(), "pillar should reach the deck");
   }

   @Test
   void boardwalkBridgeUsesPlanksAndFences() {
      FakeWorld w = lake();
      Settings set = new Settings("crimson", 3, 0, 0, 0, Bridge.BOARDWALK, true, true, 42L);
      Planner.Plan plan = Planner.plan(w, line(64, 32.5, 64), set);
      Block deck = at(plan, 15, 64, 0).getBlock();
      assertTrue(deck == Blocks.CRIMSON_PLANKS || deck == Blocks.WARPED_PLANKS, "deck " + deck);
      assertEquals(Blocks.CRIMSON_FENCE, at(plan, 12, 65, 1).getBlock());
      assertEquals(Blocks.CRIMSON_STEM, at(plan, 13, 50, 0).getBlock());
      assertEquals(Blocks.CRIMSON_STEM, at(plan, 12, 63, 0).getBlock());
   }

   @Test
   void mountainGetsATunnelWithHeadroomAndCeilingLight() {
      FakeWorld w = flat(Blocks.NETHERRACK.defaultBlockState());
      w.fill(12, 20, 65, 74, -6, 6, Blocks.NETHERRACK.defaultBlockState());
      Settings set = new Settings("nether_brick", 3, 0, 0, 100, Bridge.AUTO, true, true, 42L);
      Spine sp = line(64, 32.5, 64);
      Planner.Plan plan = Planner.plan(w, sp, set);
      int hh = plan.height[14];
      assertTrue(hh >= 63 && hh <= 70, "tunnel height " + hh);
      assertNotNull(at(plan, 16, hh, 0), "floor inside mountain");
      BlockState cleared = at(plan, 16, hh + 1, 0);
      assertNotNull(cleared, "headroom should be carved");
      assertTrue(cleared.isAir());
      boolean light = false;
      for (int i = 10; i <= 18; i++) {
         BlockState l = at(plan, (int)Math.floor(sp.x[i]), plan.height[i] + 3, (int)Math.floor(sp.z[i]));
         if (l != null && l.getBlock() == Blocks.GLOWSTONE) {
            light = true;
         }
      }
      assertTrue(light, "expected a ceiling light in the tunnel");
   }

   @Test
   void slopesGetClimbableStairs() {
      FakeWorld w = new FakeWorld();
      w.fill(0, 10, 0, 64, -16, 16, Blocks.NETHERRACK.defaultBlockState());
      w.fill(11, 20, 0, 65, -16, 16, Blocks.NETHERRACK.defaultBlockState());
      w.fill(21, 48, 0, 66, -16, 16, Blocks.NETHERRACK.defaultBlockState());
      Settings set = new Settings("nether_brick", 3, 0, 0, 0, Bridge.AUTO, true, true, 42L);
      Planner.Plan plan = Planner.plan(w, line(64, 32.5, 66), set);
      boolean climbing = plan.blocks.values().stream().anyMatch(s -> s.getBlock() == Blocks.NETHER_BRICK_STAIRS && s.getValue(StairBlock.FACING) == Direction.WEST);
      assertTrue(climbing, "expected west-facing stairs on the climb");
      for (int i = 1; i < plan.height.length; i++) {
         assertTrue(Math.abs(plan.height[i] - plan.height[i - 1]) <= 1);
      }
   }

   @Test
   void joinOnLeavesAnExistingPathAloneAndOffBuildsOverIt() {
      FakeWorld w = flat(Blocks.NETHERRACK.defaultBlockState());
      w.fill(10, 10, 64, 64, -3, 3, Blocks.NETHER_BRICKS.defaultBlockState());
      Settings on = new Settings("crimson", 3, 0, 0, 0, Bridge.AUTO, true, true, 42L);
      Settings off = on.withJoin(false);
      Spine sp = line(64, 18.5, 64);
      Planner.Plan join = Planner.plan(w, sp, on);
      Planner.Plan over = Planner.plan(w, sp, off);
      assertNull(at(join, 10, 64, 0), "join on should leave the existing path block alone");
      BlockState replaced = at(over, 10, 64, 0);
      assertNotNull(replaced, "join off should build over the existing path");
      assertFalse(replaced.getBlock() == Blocks.NETHER_BRICKS);
      w.apply(over);
      Planner.Plan again = Planner.plan(w, sp, off);
      assertTrue(again.isEmpty(), "second identical build should plan no changes, got " + again.blocks.size());
   }

   @Test
   void wideWildCurvyPathStaysConnected() {
      FakeWorld w = flat(Blocks.STONE.defaultBlockState());
      Settings set = new Settings("warped", 9, 70, 100, 80, Bridge.AUTO, true, true, 99L);
      Spine sp = Spine.of(List.of(new Spine.Point(2.5, 64, 0.5), new Spine.Point(20.5, 64, 12.5), new Spine.Point(40.5, 64, 0.5)), 80, 99L);
      assertNotNull(sp);
      Planner.Plan plan = Planner.plan(w, sp, set);
      Set<Long> floor = new HashSet<>();
      var it = plan.blocks.long2ObjectEntrySet().iterator();
      while (it.hasNext()) {
         var e = it.next();
         long k = e.getLongKey();
         if (BlockPos.getY(k) == 64 && !e.getValue().isAir()) {
            floor.add((long)BlockPos.getX(k) << 32 | BlockPos.getZ(k) & 0xFFFFFFFFL);
         }
      }
      assertTrue(floor.size() > 100, "floor cells: " + floor.size());
      long start = floor.iterator().next();
      Set<Long> seen = new HashSet<>();
      ArrayList<Long> todo = new ArrayList<>();
      todo.add(start);
      seen.add(start);
      int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
      while (!todo.isEmpty()) {
         long k = todo.remove(todo.size() - 1);
         int x = (int)(k >> 32);
         int z = (int)k;
         for (int[] d : dirs) {
            long n = (long)(x + d[0]) << 32 | (long)(z + d[1]) & 0xFFFFFFFFL;
            if (floor.contains(n) && seen.add(n)) {
               todo.add(n);
            }
         }
      }
      assertEquals(floor.size(), seen.size(), "floor must be one connected path");
   }

   @Test
   void sameSeedIsDeterministicAndOtherSeedDiffers() {
      FakeWorld w = flat(Blocks.NETHERRACK.defaultBlockState());
      Settings a = new Settings("crimson", 5, 80, 50, 60, Bridge.AUTO, true, true, 1234L);
      Settings b = a.withSeed(5678L);
      List<Spine.Point> pts = List.of(new Spine.Point(2.5, 64, 2.5), new Spine.Point(20.5, 64, 10.5), new Spine.Point(36.5, 64, 2.5));
      Spine sp = Spine.of(pts, 60, 1234L);
      Planner.Plan p1 = Planner.plan(w, sp, a);
      Planner.Plan p2 = Planner.plan(w, sp, a);
      Planner.Plan p3 = Planner.plan(w, sp, b);
      assertEquals(new ArrayList<>(p1.blocks.keySet()), new ArrayList<>(p2.blocks.keySet()));
      assertEquals(new ArrayList<>(p1.blocks.values()), new ArrayList<>(p2.blocks.values()));
      assertFalse(p1.blocks.equals(p3.blocks));
   }

   @Test
   void limitsAreEnforced() {
      assertNull(Spine.of(List.of(new Spine.Point(0.5, 64, 0.5), new Spine.Point(600.5, 64, 0.5)), 0, 5L));
      assertNull(Spine.of(List.of(new Spine.Point(0.5, 64, 0.5), new Spine.Point(1.0, 64, 0.5)), 0, 5L));
      assertNotNull(Spine.of(List.of(new Spine.Point(0.5, 64, 0.5), new Spine.Point(20.5, 64, 0.5)), 100, 5L));
   }
}
