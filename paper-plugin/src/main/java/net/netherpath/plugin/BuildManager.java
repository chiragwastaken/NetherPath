package net.netherpath.plugin;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.netherpath.plugin.core.Block;
import net.netherpath.plugin.core.Facing;
import net.netherpath.plugin.core.Planner;
import net.netherpath.plugin.core.Pos;
import net.netherpath.plugin.core.Settings;
import net.netherpath.plugin.core.Spine;
import net.netherpath.plugin.core.Style;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.Fence;
import org.bukkit.block.data.type.Wall;
import org.bukkit.scheduler.BukkitTask;

/** Places planned paths with a short roll animation, keeps undo history and verifies builds. */
public final class BuildManager {
   private final NetherPathPlugin plugin;
   private final Map<String, Deque<Job>> done = new HashMap<>();
   private final Map<String, BuildTask> active = new HashMap<>();
   private final Map<String, String> lastUndo = new HashMap<>();

   public BuildManager(NetherPathPlugin plugin) {
      this.plugin = plugin;
   }

   public boolean building(String key) {
      return this.active.containsKey(key);
   }

   /** {placed, total} while a build is rolling, otherwise null. */
   public int[] progress(String key) {
      BuildTask t = this.active.get(key);
      return t == null ? null : new int[]{t.placed, t.total};
   }

   public String build(Session session, World world) {
      if (session.points.size() < 2) {
         return "Set at least two points first: /netherpath add <x> <y> <z> or use the wand.";
      }
      if (!Style.exists(session.settings.style())) {
         return "Unknown style '" + session.settings.style() + "'. Styles: " + String.join(", ", Style.names());
      }
      if (world == null) {
         return "That world is not loaded.";
      }
      Spine line = Spine.of(session.points, session.curves, session.settings.seed());
      if (line == null) {
         return "The points are too close together, or the path is longer than " + Spine.MAX_LEN + " blocks. Build it in parts.";
      }
      Planner.Plan plan = this.plan(world, line, session.settings);
      if (plan.blocks.isEmpty()) {
         return "There is nothing new to build here (no room, or the path is already there).";
      }
      this.finishActive(session.key);
      BuildTask task = new BuildTask(session.key, world, line, plan);
      this.active.put(session.key, task);
      Deque<Job> jobs = this.done.computeIfAbsent(session.key, k -> new ArrayDeque<>());
      jobs.push(new Job(world.getName(), task.changes));
      while (jobs.size() > 30) {
         jobs.removeLast();
      }
      this.lastUndo.remove(session.key);
      session.buildAnchor = new Spine.Point(line.x[line.n / 2], (plan.height != null ? plan.height[line.n / 2] : line.y[line.n / 2]) + 2.9, line.z[line.n / 2]);
      session.worldName = world.getName();
      session.points.clear();
      int period = Math.max(1, this.plugin.getConfig().getInt("step-ticks", 1));
      task.task = Bukkit.getScheduler().runTaskTimer(this.plugin, task, 1L, period);
      return "Building " + plan.blocks.size() + " blocks (" + Style.get(session.settings.style()).name() + ").";
   }

   /** Loads the chunks along the line, then plans. Used by build, the hologram preview and /netherpath status. */
   public Planner.Plan plan(World world, Spine line, Settings set) {
      this.loadChunks(world, line);
      return Planner.plan(BukkitBlocks.access(world), line, set);
   }

   public String undo(String key, World fallback) {
      this.finishActive(key);
      Deque<Job> jobs = this.done.get(key);
      if (jobs == null || jobs.isEmpty()) {
         return "There is nothing to undo.";
      }
      Job job = jobs.pop();
      World world = Bukkit.getWorld(job.worldName);
      if (world == null) {
         world = fallback;
      }
      if (world == null) {
         return "The world of the last path is not loaded.";
      }
      int n = 0;
      for (int i = job.changes.size() - 1; i >= 0; i--) {
         Change c = job.changes.get(i);
         org.bukkit.block.Block b = world.getBlockAt(c.pos.x(), c.pos.y(), c.pos.z());
         if (matches(b, c.after)) {
            b.setBlockData(c.beforeData, false);
            n++;
         }
      }
      int still = 0;
      for (Change c : job.changes) {
         if (matches(world.getBlockAt(c.pos.x(), c.pos.y(), c.pos.z()), c.after)) {
            still++;
         }
      }
      this.lastUndo.put(key, "Last undo check: restored " + n + "/" + job.changes.size() + " blocks; still matching the built path: " + still + ".");
      return "Removed the last path (" + n + " blocks).";
   }

   public List<String> verify(String key, World fallback) {
      this.finishActive(key);
      List<String> out = new ArrayList<>();
      Deque<Job> jobs = this.done.get(key);
      if (jobs == null || jobs.isEmpty()) {
         out.add("Last build check: no build recorded.");
      } else {
         Job job = jobs.peek();
         World world = Bukkit.getWorld(job.worldName);
         if (world == null) {
            world = fallback;
         }
         if (world == null) {
            out.add("Last build check: world not loaded.");
         } else {
            int ok = 0;
            int differ = 0;
            for (Change c : job.changes) {
               org.bukkit.block.Block b = world.getBlockAt(c.pos.x(), c.pos.y(), c.pos.z());
               if (matches(b, c.after)) {
                  ok++;
               } else if (!c.beforeType.name().equals(c.after.id()) || c.after.facing() != null) {
                  differ++;
               }
            }
            out.add("Last build check: " + ok + "/" + job.changes.size() + " planned blocks are in the world; " + differ + " differ.");
         }
      }
      String undo = this.lastUndo.get(key);
      if (undo != null) {
         out.add(undo);
      }
      return out;
   }

   public void shutdown() {
      for (BuildTask t : new ArrayList<>(this.active.values())) {
         if (t.task != null) {
            t.task.cancel();
         }
      }
      this.active.clear();
      this.done.clear();
      this.lastUndo.clear();
   }

   private void finishActive(String key) {
      BuildTask t = this.active.get(key);
      if (t != null) {
         t.tick(true);
      }
   }

   private void taskFinished(String key, BuildTask task) {
      if (this.active.get(key) == task) {
         this.active.remove(key);
      }
      if (task.task != null) {
         task.task.cancel();
      }
   }

   private void loadChunks(World world, Spine line) {
      int last = Integer.MIN_VALUE;
      for (int i = 0; i < line.n; i++) {
         int cx = ((int)Math.floor(line.x[i])) >> 4;
         int cz = ((int)Math.floor(line.z[i])) >> 4;
         int packed = (cx & 0xFFFF) << 16 | cz & 0xFFFF;
         if (packed != last) {
            last = packed;
            world.getChunkAt(cx, cz);
         }
      }
   }

   static boolean matches(org.bukkit.block.Block b, Block after) {
      Material type = b.getType();
      if (!type.name().equals(after.id())) {
         return false;
      }
      if (after.facing() != null) {
         BlockData data = b.getBlockData();
         if (data instanceof Directional dir) {
            Facing f = BukkitBlocks.facingOf(dir.getFacing());
            return f == after.facing();
         }
      }
      return true;
   }

   private static void connectRail(World world, Pos pos) {
      org.bukkit.block.Block b = world.getBlockAt(pos.x(), pos.y(), pos.z());
      BlockData data = b.getBlockData();
      if (data instanceof Fence fence) {
         for (BlockFace face : new BlockFace[]{BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST}) {
            org.bukkit.block.Block nb = b.getRelative(face);
            fence.setFace(face, connects(nb.getType()));
         }
         b.setBlockData(fence, false);
      } else if (data instanceof Wall wall) {
         wall.setUp(true);
         for (BlockFace face : new BlockFace[]{BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST}) {
            org.bukkit.block.Block nb = b.getRelative(face);
            wall.setHeight(face, connects(nb.getType()) ? Wall.Height.LOW : Wall.Height.NONE);
         }
         b.setBlockData(wall, false);
      }
   }

   private static boolean connects(Material type) {
      if (type.isAir()) {
         return false;
      }
      String n = type.name();
      if (n.equals("CRIMSON_ROOTS") || n.equals("WARPED_ROOTS") || n.equals("NETHER_SPROUTS") || n.equals("CRIMSON_FUNGUS")
         || n.equals("WARPED_FUNGUS") || n.equals("SHORT_GRASS") || n.equals("FERN") || n.equals("DEAD_BUSH") || n.endsWith("_SAPLING")) {
         return false;
      }
      return type.isSolid() || n.endsWith("_FENCE") || n.endsWith("_WALL") || n.equals("IRON_BARS");
   }

   private record Change(Pos pos, Material beforeType, BlockData beforeData, Block after) {
   }

   private record Job(String worldName, List<Change> changes) {
   }

   private static final class BuildTask implements Runnable {
      final String key;
      final World world;
      final Planner.Plan plan;
      final List<List<Pos>> steps;
      final List<Change> changes = new ArrayList<>();
      final List<Pos> rails = new ArrayList<>();
      final double speed;
      double due;
      int at;
      int placed;
      final int total;
      int sounds;
      BukkitTask task;
      boolean finished;

      BuildTask(String key, World world, Spine line, Planner.Plan plan) {
         this.key = key;
         this.world = world;
         this.plan = plan;
         int n = line.n;
         this.total = plan.blocks.size();
         this.steps = new ArrayList<>(n);
         for (int i = 0; i < n; i++) {
            this.steps.add(new ArrayList<>());
         }
         Map<Long, Integer> column = new HashMap<>();
         for (Pos b : plan.blocks.keySet()) {
            int step = column.computeIfAbsent((long)b.x() << 32 ^ (long)b.z() & 0xFFFFFFFFL, c -> {
               double x = b.x() + 0.5;
               double z = b.z() + 0.5;
               double best = Double.MAX_VALUE;
               int near = 0;
               for (int i = 0; i < n; i++) {
                  double dx = line.x[i] - x;
                  double dz = line.z[i] - z;
                  double d = dx * dx + dz * dz;
                  if (d < best) {
                     best = d;
                     near = i;
                  }
               }
               return Math.min(n - 1, near + (int)Math.sqrt(best));
            });
            this.steps.get(step).add(b);
         }
         for (List<Pos> l : this.steps) {
            l.sort(Comparator.comparingInt(Pos::y));
         }
         this.speed = Math.max(1.0, n / Math.max(16.0, Math.min(80.0, 12.0 + n / 3.0)));
      }

      @Override
      public void run() {
         this.tick(false);
      }

      void tick(boolean all) {
         if (this.finished) {
            return;
         }
         this.due = all ? this.steps.size() : Math.min(this.steps.size(), this.due + this.speed);
         while (this.at < this.steps.size() && this.at < this.due) {
            for (Pos p : this.steps.get(this.at)) {
               this.apply(p, !all);
            }
            this.at++;
         }
         if (all || this.at >= this.steps.size()) {
            this.finish();
         }
      }

      private void apply(Pos p, boolean fx) {
         Block after = this.plan.blocks.get(p);
         BlockData data;
         try {
            data = BukkitBlocks.data(after);
         } catch (RuntimeException e) {
            return;
         }
         this.world.getChunkAt(p.x() >> 4, p.z() >> 4);
         org.bukkit.block.Block b = this.world.getBlockAt(p.x(), p.y(), p.z());
         BlockData before = b.getBlockData().clone();
         Material beforeType = b.getType();
         b.setBlockData(data, false);
         this.changes.add(new Change(p, beforeType, before, after));
         this.placed++;
         if (after.id().endsWith("_FENCE") || after.id().endsWith("_WALL")) {
            this.rails.add(p);
         }
         if (fx && !after.id().equals("AIR") && this.placed % 4 == 0 && this.pluginCfgParticles()) {
            Location loc = new Location(this.world, p.x() + 0.5, p.y() + 1.05, p.z() + 0.5);
            this.world.spawnParticle(Particle.FLAME, loc, 1, 0.2, 0.1, 0.2, 0.01);
            if (this.sounds++ < 8) {
               this.world.playSound(loc, Sound.BLOCK_STONE_PLACE, 0.5F, 0.85F + java.util.concurrent.ThreadLocalRandom.current().nextFloat() * 0.3F);
            }
         }
      }

      private boolean pluginCfgParticles() {
         return Bukkit.getPluginManager().getPlugin("NetherPath") instanceof NetherPathPlugin p && p.getConfig().getBoolean("preview-particles", true);
      }

      private void finish() {
         if (this.finished) {
            return;
         }
         this.finished = true;
         for (Pos p : this.rails) {
            connectRail(this.world, p);
         }
         if (Bukkit.getPluginManager().getPlugin("NetherPath") instanceof NetherPathPlugin p) {
            p.buildManager.taskFinished(this.key, this);
         }
      }
   }
}
