package net.netherpath.plugin.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Turns a {@link Spine} and {@link Settings} into the exact block changes for a Nether path.
 * Pure Java (no Bukkit classes) so it can be unit tested against fake worlds.
 */
public final class Planner {
   private static final Block AIR = Block.of("AIR");
   private static final Set<String> AIRS = Set.of("AIR", "CAVE_AIR", "VOID_AIR");
   private static final Set<String> FLUIDS = Set.of("LAVA", "WATER", "BUBBLE_COLUMN");
   private static final Set<String> PLANTS = Set.of(
      "CRIMSON_ROOTS", "WARPED_ROOTS", "NETHER_SPROUTS", "CRIMSON_FUNGUS", "WARPED_FUNGUS",
      "BROWN_MUSHROOM", "RED_MUSHROOM", "NETHER_WART", "WEEPING_VINES", "WEEPING_VINES_PLANT",
      "TWISTING_VINES", "TWISTING_VINES_PLANT", "SHORT_GRASS", "TALL_GRASS", "FERN", "LARGE_FERN",
      "DEAD_BUSH", "SUGAR_CANE", "CACTUS", "GRASS", "TALL_SEAGRASS", "SEAGRASS", "VINE"
   );
   private static final Set<String> NOT_GROUND = Set.of(
      "BEDROCK", "FIRE", "SOUL_FIRE", "NETHER_PORTAL", "SOUL_LANTERN", "SOUL_TORCH", "SOUL_WALL_TORCH",
      "NETHER_BRICK_FENCE", "CRIMSON_FENCE", "WARPED_FENCE", "POLISHED_BLACKSTONE_WALL", "POLISHED_BLACKSTONE_BRICK_WALL",
      "IRON_BARS", "TORCH", "WALL_TORCH", "LANTERN", "REDSTONE_WIRE", "RAIL"
   );

   private static final List<String> NETHER_DECK = List.of("NETHER_BRICKS", "NETHER_BRICKS", "CRACKED_NETHER_BRICKS", "RED_NETHER_BRICKS", "CHISELED_NETHER_BRICKS");
   private static final List<String> BLACKSTONE_DECK = List.of("POLISHED_BLACKSTONE_BRICKS", "BLACKSTONE", "POLISHED_BLACKSTONE", "CHISELED_POLISHED_BLACKSTONE");
   private static final List<String> OBSIDIAN_DECK = List.of("OBSIDIAN", "OBSIDIAN", "CRYING_OBSIDIAN", "BLACKSTONE");
   private static final List<String> CRIMSON_BOARDWALK = List.of("CRIMSON_PLANKS", "CRIMSON_PLANKS", "WARPED_PLANKS", "CRIMSON_PLANKS");
   private static final List<String> WARPED_BOARDWALK = List.of("WARPED_PLANKS", "WARPED_PLANKS", "CRIMSON_PLANKS", "WARPED_PLANKS");
   private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
   /** Blocks that occur naturally in the Nether, so they never count as an already-built path. */
   private static final Set<String> NATURAL = Set.of(
      "NETHERRACK", "SOUL_SOIL", "SOUL_SAND", "CRIMSON_NYLIUM", "WARPED_NYLIUM", "BASALT", "SMOOTH_BASALT",
      "POLISHED_BASALT", "BLACKSTONE", "GILDED_BLACKSTONE", "OBSIDIAN", "BONE_BLOCK", "NETHER_QUARTZ_ORE",
      "NETHER_GOLD_ORE", "ANCIENT_DEBRIS", "MAGMA_BLOCK", "GLOWSTONE", "NETHER_WART_BLOCK", "WARPED_WART_BLOCK"
   );

   private final WorldAccess level;
   private final Spine sp;
   private final Settings set;
   private final Style st;
   private final long seed;
   private final int minY;
   private final int maxY;
   private final Map<Pos, Block> edits = new LinkedHashMap<>();
   private final int[] h;
   private final boolean[] bridge;
   private final double[] px;
   private final double[] pz;
   private final Row[] rows;
   private final int lo;
   private final int hi;
   private final double mid;
   private final double halfRange;

   private Planner(WorldAccess level, Spine sp, Settings set) {
      this.level = level;
      this.sp = sp;
      this.set = set;
      this.st = Style.get(set.style());
      this.seed = set.seed();
      this.minY = level.minY();
      this.maxY = level.maxY();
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

   public static Plan plan(WorldAccess level, Spine spine, Settings set) {
      return new Planner(level, spine, set).run();
   }

   public static final class Plan {
      public final LinkedHashMap<Pos, Block> blocks = new LinkedHashMap<>();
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

      static long key(int x, int z) {
         return (long)x & 0xFFFFFFFFL | ((long)z & 0xFFFFFFFFL) << 32;
      }

      void add(int x, int z, double t) {
         if (this.keys.add(key(x, z))) {
            this.cells.add(new Cell(x, z, t));
         }
      }

      boolean has(int x, int z) {
         return this.keys.contains(key(x, z));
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
      Facing[] stair = this.stairs();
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
      for (Map.Entry<Pos, Block> e : this.edits.entrySet()) {
         Pos p = e.getKey();
         if (!e.getValue().equals(this.real(p.x(), p.y(), p.z()))) {
            plan.blocks.put(p, e.getValue());
         }
      }
      return plan;
   }

   // ------------------------------------------------------------------ world access

   private Block real(int x, int y, int z) {
      if (y < this.minY || y > this.maxY) {
         return AIR;
      }
      Block b = this.level.get(x, y, z);
      return b != null ? b : AIR;
   }

   private Block virtual(int x, int y, int z) {
      if (y < this.minY || y > this.maxY) {
         return AIR;
      }
      Block b = this.edits.get(new Pos(x, y, z));
      return b != null ? b : this.real(x, y, z);
   }

   private void put(int x, int y, int z, Block block) {
      if (y < this.minY || y > this.maxY) {
         return;
      }
      this.edits.put(new Pos(x, y, z), block);
   }

   private void put(int x, int y, int z, String id) {
      this.put(x, y, z, Block.of(id));
   }

   private static boolean air(Block b) {
      return AIRS.contains(b.id());
   }

   private static boolean fluid(Block b) {
      return FLUIDS.contains(b.id());
   }

   private static boolean plant(Block b) {
      return PLANTS.contains(b.id());
   }

   private static boolean ground(Block b) {
      String id = b.id();
      if (AIRS.contains(id) || FLUIDS.contains(id) || PLANTS.contains(id) || NOT_GROUND.contains(id)) {
         return false;
      }
      return !id.startsWith("POTTED_") && !id.endsWith("_SIGN") && !id.endsWith("_BANNER") && !id.endsWith("_SAPLING");
   }

   private static boolean canPut(Block b) {
      return air(b) || plant(b);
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
         int start = MathUtil.clamp((int)Math.floor(this.sp.y[i]) + 4, this.minY + 2, this.maxY - 5);
         int bottom = Math.max(this.minY + 1, start - 28);
         int found = Integer.MIN_VALUE;
         for (int y = start; y >= bottom; y--) {
            Block s = this.real(cx, y, cz);
            if (s.id().equals("LAVA")) {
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
         level = MathUtil.clamp(level, this.minY + 3, this.maxY - 6);
         for (int k = a; k <= b; k++) {
            this.h[k] = level;
         }
      }

      boolean any = false;
      for (int k = 0; k < n; k++) {
         if (!this.bridge[k]) {
            any = true;
            break;
         }
      }
      if (!any) {
         for (int k = 0; k < n; k++) {
            this.h[k] = MathUtil.clamp((int)Math.floor(this.sp.y[k]), this.minY + 3, this.maxY - 6);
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
         this.h[i] = MathUtil.clamp(this.h[i], minH, maxH);
      }
      for (int i = 1; i < n; i++) {
         this.h[i] = MathUtil.clamp(this.h[i], this.h[i - 1] - 1, this.h[i - 1] + 1);
      }
      for (int i = n - 2; i >= 0; i--) {
         this.h[i] = MathUtil.clamp(this.h[i], this.h[i + 1] - 1, this.h[i + 1] + 1);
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
            row.add(x, z, MathUtil.clamp((off - this.mid) / this.halfRange, -1.0, 1.0));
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

   private Facing[] stairs() {
      int n = this.sp.n;
      Facing[] stair = new Facing[n];
      for (int i = 1; i < n; i++) {
         if (this.h[i] == this.h[i - 1] + 1) {
            stair[i] = this.dirBetween(i, i - 1);
         } else if (this.h[i - 1] == this.h[i] + 1) {
            stair[i - 1] = this.dirBetween(i - 1, i);
         }
      }
      return stair;
   }

   private Facing dirBetween(int a, int b) {
      double dx = this.sp.x[b] - this.sp.x[a];
      double dz = this.sp.z[b] - this.sp.z[a];
      if (Math.abs(dx) < 1.0E-9 && Math.abs(dz) < 1.0E-9) {
         dx = -this.px[a];
         dz = -this.pz[a];
      }
      if (Math.abs(dx) >= Math.abs(dz)) {
         return dx >= 0.0 ? Facing.E : Facing.W;
      }
      return dz >= 0.0 ? Facing.S : Facing.N;
   }

   // ------------------------------------------------------------------ styles / palette

   private List<String> deck() {
      return switch (this.set.bridge()) {
         case NETHER_BRICK -> NETHER_DECK;
         case BLACKSTONE -> BLACKSTONE_DECK;
         case OBSIDIAN -> OBSIDIAN_DECK;
         case BOARDWALK -> this.st.id().equals("warped") ? WARPED_BOARDWALK : CRIMSON_BOARDWALK;
         case AUTO -> this.st.bridgeDeck();
      };
   }

   private String railBlock(boolean onBridge) {
      if (!onBridge) {
         return this.st.rail();
      }
      return switch (this.set.bridge()) {
         case NETHER_BRICK -> "NETHER_BRICK_FENCE";
         case BLACKSTONE, OBSIDIAN -> "POLISHED_BLACKSTONE_WALL";
         case BOARDWALK -> this.st.id().equals("warped") ? "WARPED_FENCE" : "CRIMSON_FENCE";
         case AUTO -> this.st.bridgeRail();
      };
   }

   private String pillarBlock(boolean onBridge) {
      if (!onBridge) {
         return this.st.foundation();
      }
      return switch (this.set.bridge()) {
         case NETHER_BRICK -> "NETHER_BRICKS";
         case BLACKSTONE -> "BLACKSTONE";
         case OBSIDIAN -> "OBSIDIAN";
         case BOARDWALK -> this.st.id().equals("warped") ? "WARPED_STEM" : "CRIMSON_STEM";
         case AUTO -> this.st.bridgePillar();
      };
   }

   private String stairBlock(boolean onBridge) {
      if (onBridge && this.set.bridge() == Bridge.BOARDWALK) {
         return this.st.id().equals("warped") ? "WARPED_STAIRS" : "CRIMSON_STAIRS";
      }
      return this.st.stair();
   }

   private Block floorPick(int x, int z, double t) {
      double total = 0.0;
      for (Style.Mix m : this.st.floor()) {
         total += Math.max(0.03, m.weight() * Math.max(0.08, 1.0 + m.edge() * t * 0.85));
      }
      double r = this.rnd(x, z, 211) * total;
      String last = this.st.floor().get(0).block();
      for (Style.Mix m : this.st.floor()) {
         double w = Math.max(0.03, m.weight() * Math.max(0.08, 1.0 + m.edge() * t * 0.85));
         last = m.block();
         if (r < w) {
            return Block.of(last);
         }
         r -= w;
      }
      return Block.of(last);
   }

   private Block bridgePick(int x, int z) {
      List<String> deck = this.deck();
      int i = (int)(this.rnd(x, z, 223) * deck.size()) % deck.size();
      return Block.of(deck.get(i));
   }

   // ------------------------------------------------------------------ placing

   private void placeFloors(Facing[] stair) {
      int n = this.sp.n;
      for (int i = 0; i < n; i++) {
         Row row = this.rows[i];
         int hh = row.h;
         if (hh <= this.minY + 1 || hh >= this.maxY - 2) {
            continue;
         }
         for (Cell c : row.cells) {
            if (this.set.join() && existingPath(this.real(c.x, hh, c.z).id())) {
               continue; // a built path is already here: leave it alone
            }
            Block floor;
            if (stair[i] != null) {
               floor = Block.stair(this.stairBlock(row.bridge), stair[i]);
            } else if (row.bridge) {
               floor = this.bridgePick(c.x, c.z);
            } else {
               floor = this.floorPick(c.x, c.z, c.t);
            }
            this.put(c.x, hh, c.z, floor);

            for (int dy = 1; dy <= 3; dy++) {
               Block up = this.virtual(c.x, hh + dy, c.z);
               if (!air(up) && !up.id().equals("BEDROCK")) {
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
               String fill = this.pillarBlock(row.bridge);
               for (int y = hh - 1; y > g; y--) {
                  this.put(c.x, y, c.z, fill);
               }
            } else if (row.bridge) {
               this.put(c.x, hh - 1, c.z, this.pillarBlock(true));
            }
         }
      }
   }

   /** Built path blocks of any style (never natural Nether blocks) so crossing paths can join instead of overwrite. */
   private static boolean existingPath(String id) {
      if (NATURAL.contains(id)) {
         return false;
      }
      for (Style other : Style.ALL.values()) {
         if (id.equals(other.stair())) {
            return true;
         }
         for (Style.Mix m : other.floor()) {
            if (m.block().equals(id)) {
               return true;
            }
         }
         for (String d : other.bridgeDeck()) {
            if (d.equals(id)) {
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
            String pillar = this.pillarBlock(true);
            for (Cell c : row.cells) {
               int bottom = Math.max(this.minY + 1, row.h - 48);
               for (int y = row.h - 1; y >= bottom; y--) {
                  Block s = this.real(c.x, y, c.z);
                  if (ground(s)) {
                     break;
                  }
                  this.put(c.x, y, c.z, pillar);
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
                  continue;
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
            this.put(rc.x, row.h + 1, rc.z, this.railBlock(bridgeRow));
         }
      }
   }

   private void placeLights() {
      if (this.set.lights() <= 0) {
         return;
      }
      int n = this.sp.n;
      int period = MathUtil.clamp((int)Math.round(6.0 + (100 - this.set.lights()) * 0.34), 5, 44);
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
            this.put(ec.x, hh + 1, ec.z, this.st.post());
            this.put(ec.x, hh + 2, ec.z, this.st.light());
            if (!air(this.virtual(ec.x, hh + 3, ec.z))) {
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
         this.put(lx, hh + 1, lz, this.st.post());
         this.put(lx, hh + 2, lz, this.st.light());
         if (!air(this.virtual(lx, hh + 3, lz))) {
            this.put(lx, hh + 3, lz, AIR);
         }
         return;
      }
      if (this.set.tunnel()) {
         Cell c = centreCell(row);
         if (c != null && canPut(this.virtual(c.x, hh + 3, c.z))) {
            this.put(c.x, hh + 3, c.z, this.st.light());
         }
      }
   }

   private String nylium() {
      return this.st.soil().equals("WARPED_NYLIUM") ? "WARPED_NYLIUM" : "CRIMSON_NYLIUM";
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
            String soil = this.nylium();
            this.put(dx, gy, dz, soil);
            String plant = soil.equals("WARPED_NYLIUM") ? "WARPED_FUNGUS" : "CRIMSON_FUNGUS";
            for (String b : this.st.plants()) {
               if (b.equals("CRIMSON_FUNGUS") || b.equals("WARPED_FUNGUS")) {
                  plant = b;
                  break;
               }
            }
            if (canPut(this.virtual(dx, gy + 1, dz))) {
               this.put(dx, gy + 1, dz, plant);
            }
         }
         case "roots" -> {
            String soil = this.nylium();
            this.put(dx, gy, dz, soil);
            if (canPut(this.virtual(dx, gy + 1, dz))) {
               String plant = this.st.plants().isEmpty()
                  ? (soil.equals("WARPED_NYLIUM") ? "WARPED_ROOTS" : "CRIMSON_ROOTS")
                  : this.st.plants().get((int)(r * this.st.plants().size()) % this.st.plants().size());
               this.put(dx, gy + 1, dz, plant);
            }
         }
         case "wart" -> {
            String soil = this.nylium();
            String wart = soil.equals("WARPED_NYLIUM") ? "WARPED_WART_BLOCK" : "NETHER_WART_BLOCK";
            this.put(dx, gy, dz, soil);
            if (canPut(this.virtual(dx, gy + 1, dz))) {
               this.put(dx, gy + 1, dz, wart);
               if (r < 0.3 && canPut(this.virtual(dx, gy + 2, dz))) {
                  this.put(dx, gy + 2, dz, wart);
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
            this.column(dx, gy, dz, "BASALT", high);
            if (r2 < 0.4 && canPut(this.virtual(dx, gy + high + 1, dz))) {
               this.put(dx, gy + high + 1, dz, this.st.rock());
            }
         }
         case "ruin" -> {
            String accent = this.st.accent();
            if (r < 0.4) {
               if (accent.equals("POLISHED_BLACKSTONE_BRICKS")) {
                  accent = "CRACKED_POLISHED_BLACKSTONE_BRICKS";
               } else if (accent.equals("NETHER_BRICKS")) {
                  accent = "CRACKED_NETHER_BRICKS";
               }
            }
            this.column(dx, gy, dz, accent, r2 < 0.65 ? 2 : 1);
            if (r2 < 0.35) {
               this.aside(dx, gy, dz, this.st.rock());
            }
         }
         case "bones" -> {
            this.column(dx, gy, dz, "BONE_BLOCK", r2 < 0.5 ? 2 : 1);
            if (r2 < 0.35) {
               this.aside(dx, gy, dz, "BONE_BLOCK");
            }
         }
         case "magma" -> {
            this.put(dx, gy, dz, "NETHERRACK");
            if (canPut(this.virtual(dx, gy + 1, dz))) {
               this.put(dx, gy + 1, dz, "MAGMA_BLOCK");
            }
            if (r2 < 0.4) {
               this.aside(dx, gy, dz, "MAGMA_BLOCK");
            }
         }
         case "crystal" -> {
            this.column(dx, gy, dz, "GLOWSTONE", r2 < 0.45 ? 2 : 1);
            if (r < 0.4) {
               this.aside(dx, gy, dz, "GLOWSTONE");
            }
         }
         case "crying" -> {
            this.put(dx, gy, dz, "OBSIDIAN");
            String top = r < 0.6 ? "CRYING_OBSIDIAN" : "OBSIDIAN";
            if (canPut(this.virtual(dx, gy + 1, dz))) {
               this.put(dx, gy + 1, dz, top);
               if (r2 < 0.35 && canPut(this.virtual(dx, gy + 2, dz))) {
                  this.put(dx, gy + 2, dz, "CRYING_OBSIDIAN");
               }
            }
         }
         case "gilded" -> {
            this.column(dx, gy, dz, "GILDED_BLACKSTONE", 1);
            if (r2 < 0.4) {
               this.aside(dx, gy, dz, "GILDED_BLACKSTONE");
            }
         }
         case "lantern" -> {
            if (!canPut(this.virtual(dx, gy + 1, dz)) || !canPut(this.virtual(dx, gy + 2, dz))) {
               return;
            }
            this.put(dx, gy + 1, dz, this.st.post());
            this.put(dx, gy + 2, dz, this.st.light());
            if (!air(this.virtual(dx, gy + 3, dz))) {
               this.put(dx, gy + 3, dz, AIR);
            }
         }
         default -> this.column(dx, gy, dz, this.st.rock(), 1);
      }
   }

   private void column(int dx, int gy, int dz, String block, int high) {
      for (int k = 1; k <= high; k++) {
         if (gy + k >= this.maxY - 1 || !canPut(this.virtual(dx, gy + k, dz))) {
            break;
         }
         this.put(dx, gy + k, dz, block);
      }
   }

   private void aside(int dx, int gy, int dz, String block) {
      int pick = (int)(this.rnd(dx, dz, 331) * SIDES.length) % SIDES.length;
      int ax = dx + SIDES[pick][0];
      int az = dz + SIDES[pick][1];
      if (canPut(this.virtual(ax, gy + 1, az)) && ground(this.virtual(ax, gy, az))) {
         this.put(ax, gy + 1, az, block);
      }
   }
}
