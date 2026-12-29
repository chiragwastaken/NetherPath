package net.netherpath.plan;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.WallSide;

/**
 * Turns a {@link Spine} and {@link Settings} into the exact block changes for a Nether path.
 * Works on both sides: the client previews with it, the server builds with it.
 */
public final class Planner {
   private static final BlockState AIR = Blocks.AIR.defaultBlockState();

   private static final List<Block> NETHER_DECK = List.of(
      Blocks.NETHER_BRICKS, Blocks.NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.CHISELED_NETHER_BRICKS
   );
   private static final List<Block> BLACKSTONE_DECK = List.of(
      Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE, Blocks.POLISHED_BLACKSTONE, Blocks.CHISELED_POLISHED_BLACKSTONE
   );
   private static final List<Block> OBSIDIAN_DECK = List.of(
      Blocks.OBSIDIAN, Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN, Blocks.BLACKSTONE
   );
   private static final List<Block> CRIMSON_BOARDWALK = List.of(
      Blocks.CRIMSON_PLANKS, Blocks.CRIMSON_PLANKS, Blocks.WARPED_PLANKS, Blocks.CRIMSON_PLANKS
   );
   private static final List<Block> WARPED_BOARDWALK = List.of(
      Blocks.WARPED_PLANKS, Blocks.WARPED_PLANKS, Blocks.CRIMSON_PLANKS, Blocks.WARPED_PLANKS
   );
   private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
   /** Blocks that occur naturally in the Nether, so they never count as an already-built path. */
   private static final java.util.Set<Block> NATURAL = java.util.Set.of(
      Blocks.NETHERRACK, Blocks.SOUL_SOIL, Blocks.SOUL_SAND, Blocks.CRIMSON_NYLIUM, Blocks.WARPED_NYLIUM,
      Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.POLISHED_BASALT, Blocks.BLACKSTONE, Blocks.GILDED_BLACKSTONE,
      Blocks.OBSIDIAN, Blocks.BONE_BLOCK, Blocks.NETHER_QUARTZ_ORE, Blocks.NETHER_GOLD_ORE, Blocks.ANCIENT_DEBRIS,
      Blocks.MAGMA_BLOCK, Blocks.GLOWSTONE, Blocks.NETHER_WART_BLOCK, Blocks.WARPED_WART_BLOCK
   );

   private final BlockGetter level;
   private final Spine sp;
   private final Settings set;
   private final Style st;
   private final long seed;
   private final int minY;
   private final int maxY;
   private final MutableBlockPos at = new MutableBlockPos();
   private final Long2ObjectOpenHashMap<BlockState> edits = new Long2ObjectOpenHashMap<>();
   private final int[] h;
   private final boolean[] bridge;
   private final double[] px;
   private final double[] pz;
   private final Row[] rows;
   private final int lo;
   private final int hi;
   private final double mid;
   private final double halfRange;

   private Planner(BlockGetter level, Spine sp, Settings set) {
      this.level = level;
      this.sp = sp;
      this.set = set;
      this.st = Style.get(set.style());
      this.seed = set.seed();
      this.minY = level.getMinBuildHeight();
      this.maxY = level.getMaxBuildHeight() - 1;
      this.h = new int[sp.n];
      this.bridge = new boolean[sp.n];
      this.px = new double[sp.n];
      this.pz = new double[sp.n];
      this.rows = new Row[sp.n];
      int w = set.width();
      this.lo = -(w - 1) / 2;
      this.hi = this.lo + w - 1;
      this.mid = (this.lo + this.hi) / 2.0;
      this.halfRange = Math.max(1.0, (this.hi - this.lo) / 2.0);
   }

   public static Plan plan(BlockGetter level, Spine spine, Settings set) {
      return new Planner(level, spine, set).run();
   }

   public static final class Plan {
      public final Long2ObjectLinkedOpenHashMap<BlockState> blocks = new Long2ObjectLinkedOpenHashMap<>();
      public int length;
      public int bridges;
      public int[] height;

      public boolean isEmpty() {
         return this.blocks.isEmpty();
      }
   }

   private static final class Cell {
      final int x;
      final int z;
      final double t;

      Cell(int x, int z, double t) {
         this.x = x;
         this.z = z;
         this.t = t;
      }
   }

   private static final class Row {
      final int h;
      final boolean bridge;
      final List<Cell> cells = new ArrayList<>(9);
      final HashSet<Long> keys = new LinkedHashSet<>();

      Row(int h, boolean bridge) {
         this.h = h;
         this.bridge = bridge;
      }

      void add(int x, int z, double t) {
         long k = BlockPos.asLong(x, 0, z);
         if (this.keys.add(k)) {
            this.cells.add(new Cell(x, z, t));
         }
      }

      boolean has(int x, int z) {
         return this.keys.contains(BlockPos.asLong(x, 0, z));
      }
   }

   private Plan run() {
      int n = this.sp.n;

      for (int i = 0; i < n; i++) {
         int a = Math.max(0, i - 1);
         int b = Math.min(n - 1, i + 1);
         double tx = this.sp.x[b] - this.sp.x[a];
         double tz = this.sp.z[b] - this.sp.z[a];
         double len = Math.hypot(tx, tz);
         if (len < 1.0E-9) {
            this.px[i] = 1.0;
            this.pz[i] = 0.0;
         } else {
            this.px[i] = -tz / len;
            this.pz[i] = tx / len;
         }
      }

      this.findGround();
      this.smoothAndLimit();
      this.buildRows();

      Direction[] stair = this.stairs();
      this.placeFloors(stair);
      this.placePillars();
      this.placeRails();
      this.placeLights();
      this.placeDecor();

      Plan plan = new Plan();
      plan.length = n;
      plan.height = this.h.clone();
      for (int i = 0; i < n; i++) {
         if (this.bridge[i]) {
            plan.bridges++;
         }
      }

      this.connectRails();
      LongIterator it = this.edits.keySet().iterator();
      while (it.hasNext()) {
         long k = it.nextLong();
         BlockState state = this.edits.get(k);
         int x = BlockPos.getX(k);
         int y = BlockPos.getY(k);
         int z = BlockPos.getZ(k);
         if (!state.equals(this.real(x, y, z))) {
            plan.blocks.put(k, state);
         }
      }
      return plan;
   }

   // ------------------------------------------------------------------ world access

   private BlockState real(int x, int y, int z) {
      if (y < this.minY || y > this.maxY) {
         return AIR;
      }
      return this.level.getBlockState(this.at.set(x, y, z));
   }

   private BlockState virtual(int x, int y, int z) {
      if (y < this.minY || y > this.maxY) {
         return AIR;
      }
      BlockState s = this.edits.get(BlockPos.asLong(x, y, z));
      return s != null ? s : this.level.getBlockState(this.at.set(x, y, z));
   }

   private void put(int x, int y, int z, BlockState state) {
      if (y < this.minY || y > this.maxY) {
         return;
      }
      this.edits.put(BlockPos.asLong(x, y, z), state);
   }

   private static boolean fluid(BlockState s) {
      return s.is(Blocks.LAVA) || s.is(Blocks.WATER);
   }

   private static boolean plant(BlockState s) {
      Block b = s.getBlock();
      return b == Blocks.CRIMSON_ROOTS
         || b == Blocks.WARPED_ROOTS
         || b == Blocks.NETHER_SPROUTS
         || b == Blocks.CRIMSON_FUNGUS
         || b == Blocks.WARPED_FUNGUS
         || b == Blocks.BROWN_MUSHROOM
         || b == Blocks.RED_MUSHROOM
         || b == Blocks.NETHER_WART
         || b == Blocks.WEEPING_VINES
         || b == Blocks.WEEPING_VINES_PLANT
         || b == Blocks.TWISTING_VINES
         || b == Blocks.TWISTING_VINES_PLANT
         || b == Blocks.SHORT_GRASS
         || b == Blocks.TALL_GRASS
         || b == Blocks.FERN
         || b == Blocks.LARGE_FERN
         || b == Blocks.DEAD_BUSH
         || b == Blocks.SUGAR_CANE
         || b == Blocks.CACTUS;
   }

   private static boolean ground(BlockState s) {
      if (s.isAir() || fluid(s) || plant(s)) {
         return false;
      }
      Block b = s.getBlock();
      if (b == Blocks.BEDROCK || b == Blocks.FIRE || b == Blocks.SOUL_FIRE || b == Blocks.NETHER_PORTAL) {
         return false;
      }
      return s.isSolid();
   }

   private static boolean canPut(BlockState s) {
      return s.isAir() || plant(s);
   }

   // ------------------------------------------------------------------ random

   private long hash(int x, int z, int salt) {
      long v = this.seed ^ (long)salt * 0x9E3779B97F4A7C15L;
      v ^= (long)x * 0xBF58476D1CE4E5B9L;
      v = Long.rotateLeft(v, 27) * 0x94D049BB133111EBL;
      v ^= (long)z * 0xD6E8FEB86659FD93L;
      v ^= v >>> 32;
      return v * 0x94D049BB133111EBL;
   }

   private double rnd(int x, int z, int salt) {
      return (this.hash(x, z, salt) >>> 11) * 0x1.0p-53;
   }

   private double rndI(int i, int salt) {
      long v = this.seed ^ (long)salt * 0xC2B2AE3D27D4EB4FL ^ (long)i * 0x9E3779B97F4A7C15L;
      v = (v ^ v >>> 30) * 0xBF58476D1CE4E5B9L;
      v = (v ^ v >>> 27) * 0x94D049BB133111EBL;
      v ^= v >>> 31;
      return (v >>> 11) * 0x1.0p-53;
   }

   // ------------------------------------------------------------------ curve -> heights

   private void findGround() {
      int n = this.sp.n;
      int[] raw = new int[n];
      boolean[] gap = new boolean[n];
      int[] lavaTop = new int[n];
      java.util.Arrays.fill(lavaTop, -1);

      for (int i = 0; i < n; i++) {
         int cx = (int)Math.floor(this.sp.x[i]);
         int cz = (int)Math.floor(this.sp.z[i]);
         int start = Math.clamp((int)Math.floor(this.sp.y[i]) + 4, this.minY + 2, this.maxY - 5);
         int bottom = Math.max(this.minY + 1, start - 28);
         int found = Integer.MIN_VALUE;

         for (int y = start; y >= bottom; y--) {
            BlockState s = this.real(cx, y, cz);
            if (s.is(Blocks.LAVA)) {
               gap[i] = true;
               lavaTop[i] = y;
               break;
            }
            if (ground(s)) {
               found = y;
               break;
            }
         }

         if (!gap[i]) {
            if (found == Integer.MIN_VALUE) {
               gap[i] = true;
            } else {
               raw[i] = found;
               this.h[i] = found;
            }
         }
      }

      // Bridge runs: decide one deck height for every lava/gap run.
      int i = 0;
      while (i < n) {
         if (!gap[i]) {
            this.bridge[i] = false;
            i++;
            continue;
         }
         int a = i;
         while (i < n && gap[i]) {
            this.bridge[i] = true;
            i++;
         }
         int b = i - 1;
         int ph = a > 0 ? raw[a - 1] : -1;
         int nh = b < n - 1 ? raw[b + 1] : -1;
         int target;
         if (ph >= 0 && nh >= 0) {
            target = (ph + nh) / 2;
         } else if (ph >= 0) {
            target = ph;
         } else if (nh >= 0) {
            target = nh;
         } else {
            target = (int)Math.floor(this.sp.y[(a + b) / 2]);
         }
         int top = -1;
         for (int k = a; k <= b; k++) {
            top = Math.max(top, lavaTop[k]);
         }
         int lowBank = ph >= 0 && nh >= 0 ? Math.min(ph, nh) : (ph >= 0 ? ph : nh);
         int level = Math.max(top + 1, target);
         if (lowBank >= 0) {
            level = Math.min(level, Math.max(top + 1, lowBank));
         }
         level = Math.clamp(level, this.minY + 3, this.maxY - 6);
         for (int k = a; k <= b; k++) {
            this.h[k] = level;
         }
      }

      // If the whole path is over a gap (odd but possible), keep it at the aimed height.
      boolean any = false;
      for (int k = 0; k < n; k++) {
         if (!this.bridge[k]) {
            any = true;
            break;
         }
      }
      if (!any) {
         for (int k = 0; k < n; k++) {
            this.h[k] = Math.clamp((int)Math.floor(this.sp.y[k]), this.minY + 3, this.maxY - 6);
         }
      }
   }

   private void smoothAndLimit() {
      int n = this.sp.n;
      int[] sm = this.h.clone();
      for (int i = 2; i < n - 2; i++) {
         if (this.bridge[i]) {
            continue;
         }
         double sum = 0.0;
         int count = 0;
         for (int k = -2; k <= 2; k++) {
            if (!this.bridge[i + k]) {
               sum += this.h[i + k];
               count++;
            }
         }
         sm[i] = (int)Math.round(sum / count);
      }
      System.arraycopy(sm, 0, this.h, 0, n);

      int minH = this.minY + 3;
      int maxH = this.maxY - 6;
      for (int i = 0; i < n; i++) {
         this.h[i] = Math.clamp(this.h[i], minH, maxH);
      }
      // Walkable: never more than one block up or down between neighbours.
      for (int i = 1; i < n; i++) {
         this.h[i] = Math.clamp(this.h[i], this.h[i - 1] - 1, this.h[i - 1] + 1);
      }
      for (int i = n - 2; i >= 0; i--) {
         this.h[i] = Math.clamp(this.h[i], this.h[i + 1] - 1, this.h[i + 1] + 1);
      }
   }

   private void buildRows() {
      int n = this.sp.n;
      int w = this.set.width();
      double wild = this.set.wild() / 100.0;

      for (int i = 0; i < n; i++) {
         Row row = new Row(this.h[i], this.bridge[i]);
         for (int k = 0; k < w; k++) {
            int off = this.lo + k;
            int x = (int)Math.floor(this.sp.x[i] + this.px[i] * off);
            int z = (int)Math.floor(this.sp.z[i] + this.pz[i] * off);
            boolean edge = w > 1 && (k == 0 || k == w - 1);
            if (edge && this.rnd(x, z, 71) < wild * 0.34) {
               continue;
            }
            row.add(x, z, Math.clamp((off - this.mid) / this.halfRange, -1.0, 1.0));
         }
         if (w == 1 && wild > 0.0) {
            int first = this.rndI(i, 93) < 0.5 ? -1 : 1;
            for (int s = 0; s < 2; s++) {
               int off = s == 0 ? first : -first;
               if (this.rndI(i, 97 + s) < wild * 0.22) {
                  int x = (int)Math.floor(this.sp.x[i] + this.px[i] * off);
                  int z = (int)Math.floor(this.sp.z[i] + this.pz[i] * off);
                  row.add(x, z, off);
               }
            }
         }
         if (row.cells.isEmpty()) {
            row.add((int)Math.floor(this.sp.x[i]), (int)Math.floor(this.sp.z[i]), 0.0);
         }
         this.rows[i] = row;
      }

      // Make sure every row touches the row before it by a side (no diagonal-only steps).
      for (int i = 1; i < n; i++) {
         Row prev = this.rows[i - 1];
         Row cur = this.rows[i];
         List<Cell> copy = new ArrayList<>(cur.cells);
         for (Cell c : copy) {
            boolean side = false;
            Cell best = null;
            int bestD = Integer.MAX_VALUE;
            for (Cell p : prev.cells) {
               int dx = Math.abs(p.x - c.x);
               int dz = Math.abs(p.z - c.z);
               if (dx + dz <= 1) {
                  side = true;
                  break;
               }
               int man = dx + dz;
               if (man < bestD) {
                  bestD = man;
                  best = p;
               }
            }
            if (side || best == null) {
               continue;
            }
            if (Math.abs(best.x - c.x) <= 1 && Math.abs(best.z - c.z) <= 1) {
               // diagonal neighbours: add both corners so the join is a proper side step
               cur.add(c.x, best.z, c.t);
               cur.add(best.x, c.z, c.t);
            } else {
               // wide diagonal rows can be two blocks apart: add the cells in between
               int x = best.x;
               int z = best.z;
               while (x != c.x || z != c.z) {
                  if (x != c.x && (z == c.z || Math.abs(c.x - x) >= Math.abs(c.z - z))) {
                     x += Integer.signum(c.x - x);
                  } else {
                     z += Integer.signum(c.z - z);
                  }
                  if (x != c.x || z != c.z) {
                     cur.add(x, z, c.t);
                  }
               }
            }
         }
      }
   }

   private Direction[] stairs() {
      int n = this.sp.n;
      Direction[] stair = new Direction[n];
      for (int i = 1; i < n; i++) {
         if (this.h[i] == this.h[i - 1] + 1) {
            stair[i] = this.dirBetween(i, i - 1);
         } else if (this.h[i - 1] == this.h[i] + 1) {
            stair[i - 1] = this.dirBetween(i - 1, i);
         }
      }
      return stair;
   }

   private Direction dirBetween(int a, int b) {
      double dx = this.sp.x[b] - this.sp.x[a];
      double dz = this.sp.z[b] - this.sp.z[a];
      if (Math.abs(dx) < 1.0E-9 && Math.abs(dz) < 1.0E-9) {
         dx = -this.px[a];
         dz = -this.pz[a];
      }
      if (Math.abs(dx) >= Math.abs(dz)) {
         return dx >= 0.0 ? Direction.EAST : Direction.WEST;
      }
      return dz >= 0.0 ? Direction.SOUTH : Direction.NORTH;
   }

   // ------------------------------------------------------------------ styles / palette

   private List<Block> deck() {
      return switch (this.set.bridge()) {
         case NETHER_BRICK -> NETHER_DECK;
         case BLACKSTONE -> BLACKSTONE_DECK;
         case OBSIDIAN -> OBSIDIAN_DECK;
         case BOARDWALK -> this.st.id().equals("warped") ? WARPED_BOARDWALK : CRIMSON_BOARDWALK;
         case AUTO -> this.st.bridgeDeck();
      };
   }

   private Block railBlock(boolean onBridge) {
      if (!onBridge) {
         return this.st.rail();
      }
      return switch (this.set.bridge()) {
         case NETHER_BRICK -> Blocks.NETHER_BRICK_FENCE;
         case BLACKSTONE, OBSIDIAN -> Blocks.POLISHED_BLACKSTONE_WALL;
         case BOARDWALK -> this.st.id().equals("warped") ? Blocks.WARPED_FENCE : Blocks.CRIMSON_FENCE;
         case AUTO -> this.st.bridgeRail();
      };
   }

   private Block pillarBlock(boolean onBridge) {
      if (!onBridge) {
         return this.st.foundation();
      }
      return switch (this.set.bridge()) {
         case NETHER_BRICK -> Blocks.NETHER_BRICKS;
         case BLACKSTONE -> Blocks.BLACKSTONE;
         case OBSIDIAN -> Blocks.OBSIDIAN;
         case BOARDWALK -> this.st.id().equals("warped") ? Blocks.WARPED_STEM : Blocks.CRIMSON_STEM;
         case AUTO -> this.st.bridgePillar();
      };
   }

   private Block stairBlock(boolean onBridge) {
      if (onBridge && this.set.bridge() == Bridge.BOARDWALK) {
         return this.st.id().equals("warped") ? Blocks.WARPED_STAIRS : Blocks.CRIMSON_STAIRS;
      }
      return this.st.stair();
   }

   private static BlockState stairState(Block block, Direction facing) {
      BlockState s = block.defaultBlockState();
      if (s.hasProperty(StairBlock.FACING)) {
         s = s.setValue(StairBlock.FACING, facing);
      }
      if (s.hasProperty(StairBlock.HALF)) {
         s = s.setValue(StairBlock.HALF, Half.BOTTOM);
      }
      return s;
   }

   private BlockState floorPick(int x, int z, double t) {
      double total = 0.0;
      for (Style.Mix m : this.st.floor()) {
         total += Math.max(0.03, m.weight() * Math.max(0.08, 1.0 + m.edge() * t * 0.85));
      }
      double r = this.rnd(x, z, 211) * total;
      Block last = this.st.floor().get(0).block();
      for (Style.Mix m : this.st.floor()) {
         double w = Math.max(0.03, m.weight() * Math.max(0.08, 1.0 + m.edge() * t * 0.85));
         last = m.block();
         if (r < w) {
            return last.defaultBlockState();
         }
         r -= w;
      }
      return last.defaultBlockState();
   }

   private BlockState bridgePick(int x, int z) {
      List<Block> deck = this.deck();
      int i = (int)(this.rnd(x, z, 223) * deck.size()) % deck.size();
      return deck.get(i).defaultBlockState();
   }

   // ------------------------------------------------------------------ placing

   private void placeFloors(Direction[] stair) {
      int n = this.sp.n;
      for (int i = 0; i < n; i++) {
         Row row = this.rows[i];
         int hh = row.h;
         if (hh <= this.minY + 1 || hh >= this.maxY - 2) {
            continue;
         }
         for (Cell c : row.cells) {
            if (this.set.join() && existingPath(this.real(c.x, hh, c.z).getBlock())) {
               continue; // a built path is already here: leave it alone
            }
            BlockState floor;
            if (stair[i] != null) {
               floor = stairState(this.stairBlock(row.bridge), stair[i]);
            } else if (row.bridge) {
               floor = this.bridgePick(c.x, c.z);
            } else {
               floor = this.floorPick(c.x, c.z, c.t);
            }
            this.put(c.x, hh, c.z, floor);

            for (int dy = 1; dy <= 3; dy++) {
               BlockState up = this.virtual(c.x, hh + dy, c.z);
               if (!up.isAir() && !up.is(Blocks.BEDROCK)) {
                  this.put(c.x, hh + dy, c.z, AIR);
               }
            }

            int g = -1;
            int limit = Math.max(this.minY + 1, hh - 14);
            for (int y = hh - 1; y >= limit; y--) {
               if (ground(this.virtual(c.x, y, c.z))) {
                  g = y;
                  break;
               }
            }
            if (g >= 0 && g < hh - 1) {
               Block fill = this.pillarBlock(row.bridge);
               for (int y = hh - 1; y > g; y--) {
                  this.put(c.x, y, c.z, fill.defaultBlockState());
               }
            } else if (row.bridge) {
               // second layer under the deck so bridges never look paper thin
               this.put(c.x, hh - 1, c.z, this.pillarBlock(true).defaultBlockState());
            }
         }
      }
   }

   /** Built path blocks of any style (never natural Nether blocks) so crossing paths can join instead of overwrite. */
   private static boolean existingPath(Block b) {
      if (NATURAL.contains(b)) {
         return false;
      }
      for (Style other : Style.ALL.values()) {
         if (b == other.stair()) {
            return true;
         }
         for (Style.Mix m : other.floor()) {
            if (m.block() == b) {
               return true;
            }
         }
         for (Block d : other.bridgeDeck()) {
            if (d == b) {
               return true;
            }
         }
      }
      return false;
   }

   private void placePillars() {
      int n = this.sp.n;
      int i = 0;
      while (i < n) {
         if (!this.bridge[i]) {
            i++;
            continue;
         }
         int a = i;
         while (i < n && this.bridge[i]) {
            i++;
         }
         int b = i - 1;
         for (int k = a; k <= b; k++) {
            if (k != a && k != b && (k - a) % 5 != 0) {
               continue;
            }
            Row row = this.rows[k];
            Block pillar = this.pillarBlock(true);
            for (Cell c : row.cells) {
               int bottom = Math.max(this.minY + 1, row.h - 48);
               for (int y = row.h - 1; y >= bottom; y--) {
                  BlockState s = this.real(c.x, y, c.z);
                  if (ground(s)) {
                     break;
                  }
                  this.put(c.x, y, c.z, pillar.defaultBlockState());
               }
            }
         }
      }
   }

   private static Cell edgeCell(Row row, int side) {
      Cell best = null;
      for (Cell c : row.cells) {
         if (best == null || (side < 0 ? c.t < best.t : c.t > best.t)) {
            best = c;
         }
      }
      return best;
   }

   private static Cell centreCell(Row row) {
      Cell best = null;
      for (Cell c : row.cells) {
         if (best == null || Math.abs(c.t) < Math.abs(best.t)) {
            best = c;
         }
      }
      return best;
   }

   private boolean needsRail(int i, int side) {
      Row row = this.rows[i];
      double off = side < 0 ? this.lo - 1 : this.hi + 1;
      int ox = (int)Math.floor(this.sp.x[i] + this.px[i] * off);
      int oz = (int)Math.floor(this.sp.z[i] + this.pz[i] * off);
      for (int y = row.h + 2; y >= row.h - 2; y--) {
         if (ground(this.virtual(ox, y, oz))) {
            return y < row.h - 1;
         }
      }
      return true;
   }

   private boolean isPathNear(int x, int z, int i) {
      int a = Math.max(0, i - 2);
      int b = Math.min(this.sp.n - 1, i + 2);
      for (int j = a; j <= b; j++) {
         if (this.rows[j].has(x, z)) {
            return true;
         }
      }
      return false;
   }

   private void placeRails() {
      int n = this.sp.n;
      for (int i = 1; i < n - 1; i++) {
         Row row = this.rows[i];
         if (row.cells.size() < 2) {
            continue;
         }
         boolean bridgeRow = row.bridge;
         boolean bridgeEnd = bridgeRow && (!this.rows[i - 1].bridge || !this.rows[i + 1].bridge);
         for (int side = -1; side <= 1; side += 2) {
            Cell rc = edgeCell(row, side);
            if (rc == null) {
               continue;
            }
            if (bridgeRow) {
               if (bridgeEnd) {
                  continue; // open ends so you can walk onto the bridge
               }
            } else {
               if (i < 3 || i > n - 4 || i % 12 == 0) {
                  continue;
               }
               if (!this.needsRail(i, side)) {
                  continue;
               }
            }
            if (!canPut(this.virtual(rc.x, row.h + 1, rc.z))) {
               continue;
            }
            this.put(rc.x, row.h + 1, rc.z, this.railBlock(bridgeRow).defaultBlockState());
         }
      }
   }

   private void placeLights() {
      if (this.set.lights() <= 0) {
         return;
      }
      int n = this.sp.n;
      int period = Math.clamp((int)Math.round(6.0 + (100 - this.set.lights()) * 0.34), 5, 44);
      int start = Math.min(4, Math.max(1, n / 3));
      int count = 0;
      for (int i = start; i < n - 3; i += period) {
         this.placeLight(i, count++);
      }
   }

   private void placeLight(int i, int count) {
      Row row = this.rows[i];
      int hh = row.h;
      boolean leftFirst = count % 2 == 0;
      for (int attempt = 0; attempt < 2; attempt++) {
         int side = (attempt == 0) == leftFirst ? -1 : 1;
         if (row.bridge) {
            Cell ec = edgeCell(row, side);
            if (ec == null || !canPut(this.virtual(ec.x, hh + 1, ec.z)) || !canPut(this.virtual(ec.x, hh + 2, ec.z))) {
               continue;
            }
            this.put(ec.x, hh + 1, ec.z, this.st.post().defaultBlockState());
            this.put(ec.x, hh + 2, ec.z, this.st.light().defaultBlockState());
            if (!this.virtual(ec.x, hh + 3, ec.z).isAir()) {
               this.put(ec.x, hh + 3, ec.z, AIR);
            }
            return;
         }
         double off = side < 0 ? this.lo - 1 : this.hi + 1;
         int lx = (int)Math.floor(this.sp.x[i] + this.px[i] * off);
         int lz = (int)Math.floor(this.sp.z[i] + this.pz[i] * off);
         if (this.isPathNear(lx, lz, i)) {
            continue;
         }
         if (!ground(this.virtual(lx, hh, lz))) {
            continue;
         }
         if (!canPut(this.virtual(lx, hh + 1, lz)) || !canPut(this.virtual(lx, hh + 2, lz))) {
            continue;
         }
         this.put(lx, hh + 1, lz, this.st.post().defaultBlockState());
         this.put(lx, hh + 2, lz, this.st.light().defaultBlockState());
         if (!this.virtual(lx, hh + 3, lz).isAir()) {
            this.put(lx, hh + 3, lz, AIR);
         }
         return;
      }
      if (this.set.tunnel()) {
         Cell c = centreCell(row);
         if (c != null && canPut(this.virtual(c.x, hh + 3, c.z))) {
            this.put(c.x, hh + 3, c.z, this.st.light().defaultBlockState());
         }
      }
   }

   private Block nylium() {
      return this.st.soil() == Blocks.WARPED_NYLIUM ? Blocks.WARPED_NYLIUM : Blocks.CRIMSON_NYLIUM;
   }

   private void placeDecor() {
      if (this.set.decor() <= 0 || this.st.decor().isEmpty()) {
         return;
      }
      int n = this.sp.n;
      double chance = this.set.decor() / 100.0 * 0.17;
      int last = -99;
      for (int i = 5; i < n - 5; i++) {
         if (this.rows[i].bridge || i - last < 3) {
            continue;
         }
         if (this.rndI(i, 131) >= chance) {
            continue;
         }
         int side = this.rndI(i, 137) < 0.5 ? -1 : 1;
         if (this.placeDecorAt(i, side, 1) || this.placeDecorAt(i, -side, 1) || this.placeDecorAt(i, side, 2)) {
            last = i;
         }
      }
   }

   private boolean placeDecorAt(int i, int side, int dist) {
      Row row = this.rows[i];
      int hh = row.h;
      double off = (side < 0 ? this.lo - 1 : this.hi + 1) + side * (dist - 1);
      int dx = (int)Math.floor(this.sp.x[i] + this.px[i] * off);
      int dz = (int)Math.floor(this.sp.z[i] + this.pz[i] * off);
      if (this.isPathNear(dx, dz, i)) {
         return false;
      }
      int gy = Integer.MIN_VALUE;
      for (int y = hh + 4; y >= hh - 4; y--) {
         if (ground(this.virtual(dx, y, dz))) {
            gy = y;
            break;
         }
      }
      if (gy == Integer.MIN_VALUE) {
         return false;
      }
      if (!canPut(this.virtual(dx, gy + 1, dz))) {
         return false;
      }
      if (gy + 4 > this.maxY) {
         return false;
      }
      List<String> list = this.st.decor();
      String kind = list.get((int)(this.rndI(i, 149) * list.size()) % list.size());
      this.placeKind(kind, dx, gy, dz, i);
      return true;
   }

   private void placeKind(String kind, int dx, int gy, int dz, int i) {
      double r = this.rnd(dx, dz, 307);
      double r2 = this.rnd(dx, dz, 311 + i);
      switch (kind) {
         case "fungus" -> {
            Block soil = this.nylium();
            this.put(dx, gy, dz, soil.defaultBlockState());
            Block plant = soil == Blocks.WARPED_NYLIUM ? Blocks.WARPED_FUNGUS : Blocks.CRIMSON_FUNGUS;
            for (Block b : this.st.plants()) {
               if (b == Blocks.CRIMSON_FUNGUS || b == Blocks.WARPED_FUNGUS) {
                  plant = b;
                  break;
               }
            }
            if (canPut(this.virtual(dx, gy + 1, dz))) {
               this.put(dx, gy + 1, dz, plant.defaultBlockState());
            }
         }
         case "roots" -> {
            Block soil = this.nylium();
            this.put(dx, gy, dz, soil.defaultBlockState());
            if (canPut(this.virtual(dx, gy + 1, dz))) {
               Block plant = this.st.plants().isEmpty() ? (soil == Blocks.WARPED_NYLIUM ? Blocks.WARPED_ROOTS : Blocks.CRIMSON_ROOTS) : this.st.plants().get((int)(r * this.st.plants().size()) % this.st.plants().size());
               this.put(dx, gy + 1, dz, plant.defaultBlockState());
            }
         }
         case "wart" -> {
            Block soil = this.nylium();
            Block wart = soil == Blocks.WARPED_NYLIUM ? Blocks.WARPED_WART_BLOCK : Blocks.NETHER_WART_BLOCK;
            this.put(dx, gy, dz, soil.defaultBlockState());
            if (canPut(this.virtual(dx, gy + 1, dz))) {
               this.put(dx, gy + 1, dz, wart.defaultBlockState());
               if (r < 0.3 && canPut(this.virtual(dx, gy + 2, dz))) {
                  this.put(dx, gy + 2, dz, wart.defaultBlockState());
               }
            }
         }
         case "rock" -> {
            this.column(dx, gy, dz, this.st.rock(), r < 0.4 ? 2 : 1);
            if (r2 < 0.35) {
               this.aside(dx, gy, dz, this.st.rock());
            }
         }
         case "basalt" -> {
            int high = r < 0.45 ? 3 : 2;
            this.column(dx, gy, dz, Blocks.BASALT, high);
            if (r2 < 0.4 && canPut(this.virtual(dx, gy + high + 1, dz))) {
               this.put(dx, gy + high + 1, dz, this.st.rock().defaultBlockState());
            }
         }
         case "ruin" -> {
            Block accent = this.st.accent();
            if (r < 0.4) {
               if (accent == Blocks.POLISHED_BLACKSTONE_BRICKS) {
                  accent = Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS;
               } else if (accent == Blocks.NETHER_BRICKS) {
                  accent = Blocks.CRACKED_NETHER_BRICKS;
               }
            }
            this.column(dx, gy, dz, accent, r2 < 0.65 ? 2 : 1);
            if (r2 < 0.35) {
               this.aside(dx, gy, dz, this.st.rock());
            }
         }
         case "bones" -> {
            this.column(dx, gy, dz, Blocks.BONE_BLOCK, r2 < 0.5 ? 2 : 1);
            if (r2 < 0.35) {
               this.aside(dx, gy, dz, Blocks.BONE_BLOCK);
            }
         }
         case "magma" -> {
            this.put(dx, gy, dz, Blocks.NETHERRACK.defaultBlockState());
            if (canPut(this.virtual(dx, gy + 1, dz))) {
               this.put(dx, gy + 1, dz, Blocks.MAGMA_BLOCK.defaultBlockState());
            }
            if (r2 < 0.4) {
               this.aside(dx, gy, dz, Blocks.MAGMA_BLOCK);
            }
         }
         case "crystal" -> {
            this.column(dx, gy, dz, Blocks.GLOWSTONE, r2 < 0.45 ? 2 : 1);
            if (r < 0.4) {
               this.aside(dx, gy, dz, Blocks.GLOWSTONE);
            }
         }
         case "crying" -> {
            this.put(dx, gy, dz, Blocks.OBSIDIAN.defaultBlockState());
            Block top = r < 0.6 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN;
            if (canPut(this.virtual(dx, gy + 1, dz))) {
               this.put(dx, gy + 1, dz, top.defaultBlockState());
               if (r2 < 0.35 && canPut(this.virtual(dx, gy + 2, dz))) {
                  this.put(dx, gy + 2, dz, Blocks.CRYING_OBSIDIAN.defaultBlockState());
               }
            }
         }
         case "gilded" -> {
            this.column(dx, gy, dz, Blocks.GILDED_BLACKSTONE, 1);
            if (r2 < 0.4) {
               this.aside(dx, gy, dz, Blocks.GILDED_BLACKSTONE);
            }
         }
         case "lantern" -> {
            if (!canPut(this.virtual(dx, gy + 1, dz)) || !canPut(this.virtual(dx, gy + 2, dz))) {
               return;
            }
            this.put(dx, gy + 1, dz, this.st.post().defaultBlockState());
            this.put(dx, gy + 2, dz, this.st.light().defaultBlockState());
            if (!this.virtual(dx, gy + 3, dz).isAir()) {
               this.put(dx, gy + 3, dz, AIR);
            }
         }
         default -> this.column(dx, gy, dz, this.st.rock(), 1);
      }
   }

   private void column(int dx, int gy, int dz, Block block, int high) {
      for (int k = 1; k <= high; k++) {
         if (gy + k >= this.maxY - 1 || !canPut(this.virtual(dx, gy + k, dz))) {
            break;
         }
         this.put(dx, gy + k, dz, block.defaultBlockState());
      }
   }

   private void aside(int dx, int gy, int dz, Block block) {
      int pick = (int)(this.rnd(dx, dz, 331) * SIDES.length) % SIDES.length;
      int ax = dx + SIDES[pick][0];
      int az = dz + SIDES[pick][1];
      if (canPut(this.virtual(ax, gy + 1, az)) && ground(this.virtual(ax, gy, az))) {
         this.put(ax, gy + 1, az, block.defaultBlockState());
      }
   }

   // ------------------------------------------------------------------ rails connect to neighbours

   private void connectRails() {
      List<Long> rails = new ArrayList<>();
      LongIterator it = this.edits.keySet().iterator();
      while (it.hasNext()) {
         long k = it.nextLong();
         Block b = this.edits.get(k).getBlock();
         if (b instanceof FenceBlock || b instanceof WallBlock) {
            rails.add(k);
         }
      }
      for (long k : rails) {
         int x = BlockPos.getX(k);
         int y = BlockPos.getY(k);
         int z = BlockPos.getZ(k);
         BlockState s = this.edits.get(k);
         if (s.getBlock() instanceof FenceBlock) {
            s = this.withFence(s, Direction.NORTH, this.solidAt(x, y, z - 1));
            s = this.withFence(s, Direction.SOUTH, this.solidAt(x, y, z + 1));
            s = this.withFence(s, Direction.WEST, this.solidAt(x - 1, y, z));
            s = this.withFence(s, Direction.EAST, this.solidAt(x + 1, y, z));
         } else {
            s = this.withWall(s, WallBlock.NORTH_WALL, this.solidAt(x, y, z - 1));
            s = this.withWall(s, WallBlock.SOUTH_WALL, this.solidAt(x, y, z + 1));
            s = this.withWall(s, WallBlock.WEST_WALL, this.solidAt(x - 1, y, z));
            s = this.withWall(s, WallBlock.EAST_WALL, this.solidAt(x + 1, y, z));
            if (s.hasProperty(WallBlock.UP)) {
               s = s.setValue(WallBlock.UP, true);
            }
         }
         this.edits.put(k, s);
      }
   }

   private boolean solidAt(int x, int y, int z) {
      BlockState s = this.virtual(x, y, z);
      return !s.isAir() && (s.isSolid() || s.getBlock() instanceof FenceBlock || s.getBlock() instanceof WallBlock);
   }

   private BlockState withFence(BlockState s, Direction d, boolean on) {
      if (s.getBlock() instanceof FenceBlock) {
         if (d == Direction.NORTH && s.hasProperty(FenceBlock.NORTH)) {
            s = s.setValue(FenceBlock.NORTH, on);
         } else if (d == Direction.SOUTH && s.hasProperty(FenceBlock.SOUTH)) {
            s = s.setValue(FenceBlock.SOUTH, on);
         } else if (d == Direction.WEST && s.hasProperty(FenceBlock.WEST)) {
            s = s.setValue(FenceBlock.WEST, on);
         } else if (d == Direction.EAST && s.hasProperty(FenceBlock.EAST)) {
            s = s.setValue(FenceBlock.EAST, on);
         }
      }
      return s;
   }

   private BlockState withWall(BlockState s, net.minecraft.world.level.block.state.properties.EnumProperty<WallSide> prop, boolean on) {
      if (s.hasProperty(prop)) {
         s = s.setValue(prop, on ? WallSide.LOW : WallSide.NONE);
      }
      return s;
   }
}
