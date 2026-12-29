package net.netherpath;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck.Require;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;
import net.netherpath.plan.Planner;
import net.netherpath.plan.Settings;
import net.netherpath.plan.Spine;
import net.netherpath.plan.Style;

/** Server side: turns an order into a paced build and remembers how to undo it. */
public final class Builder {
   public static final UUID CONSOLE = new UUID(0L, 0L);
   private static final int KEEP = 30;
   private static final Map<UUID, Deque<Job>> DONE = new HashMap<>();
   private static final Map<UUID, String> LAST_UNDO = new HashMap<>();
   private static final List<Roll> ROLLS = new ArrayList<>();

   private Builder() {
   }

   public static boolean allowed(ServerPlayer p) {
      return p.isCreative()
         && (p.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) || p.level().getServer().isSingleplayerOwner(p.nameAndId()));
   }

   public static Net.Answer order(ServerPlayer p, Spine line, Settings set) {
      if (!allowed(p)) {
         return new Net.Answer("refused", 0);
      }
      return orderFor(p.getUUID(), p.level(), line, set);
   }

   /** Used by both the network path (after the permission check) and the /netherpath console command. */
   public static Net.Answer orderFor(UUID who, ServerLevel level, Spine line, Settings set) {
      if (!Style.exists(set.style())) {
         return new Net.Answer("nostyle", 0);
      }
      Planner.Plan plan = Planner.plan(level, line, set);
      int count = plan.blocks.size();
      if (count == 0) {
         return new Net.Answer("built", 0);
      }
      settle(who);
      Roll roll = new Roll(who, level, line, plan.blocks);
      Deque<Job> jobs = DONE.computeIfAbsent(who, k -> new ArrayDeque<>());
      jobs.push(new Job(level.dimension(), roll.changes));
      while (jobs.size() > KEEP) {
         jobs.removeLast();
      }
      ROLLS.add(roll);
      return new Net.Answer("built", count);
   }

   public static Net.Answer takeBack(ServerPlayer p) {
      if (!allowed(p)) {
         return new Net.Answer("refused", 0);
      }
      return takeBackFor(p.getUUID(), p.level().getServer());
   }

   public static Net.Answer takeBackFor(UUID who, MinecraftServer server) {
      settle(who);
      Deque<Job> jobs = DONE.get(who);
      if (jobs == null || jobs.isEmpty()) {
         return new Net.Answer("nothing", 0);
      }
      Job job = jobs.pop();
      ServerLevel level = server.getLevel(job.dimension);
      if (level == null) {
         return new Net.Answer("nothing", 0);
      }
      int n = 0;
      for (int i = job.changes.size() - 1; i >= 0; i--) {
         Change c = job.changes.get(i);
         BlockPos p = BlockPos.of(c.pos);
         BlockState now = level.getBlockState(p);
         if (now.equals(c.after) && !now.equals(c.before) && level.setBlock(p, c.before, 50)) {
            n++;
         }
      }
      int still = 0;
      for (Change c : job.changes) {
         if (!c.after.equals(c.before) && level.getBlockState(BlockPos.of(c.pos)).equals(c.after)) {
            still++;
         }
      }
      LAST_UNDO.put(who, "Last undo check: restored " + n + "/" + job.changes.size() + " blocks; still matching the built path: " + still + ".");
      return new Net.Answer(n > 0 ? "undone" : "nothing", n);
   }

   /** Checks the last built path against the live world. Used by /netherpath verify and the automated tests. */
   public static List<String> verify(UUID who, ServerLevel level) {
      settle(who);
      List<String> out = new ArrayList<>();
      Deque<Job> jobs = DONE.get(who);
      if (jobs == null || jobs.isEmpty()) {
         out.add("Last build check: no build recorded.");
      } else {
         Job job = jobs.peek();
         if (!job.dimension.equals(level.dimension())) {
            out.add("Last build check: last build was in another dimension.");
         } else {
            int ok = 0;
            int still = 0;
            for (Change c : job.changes) {
               BlockState now = level.getBlockState(BlockPos.of(c.pos));
               if (now.equals(c.after)) {
                  ok++;
               } else if (!c.after.equals(c.before)) {
                  still++;
               }
            }
            out.add("Last build check: " + ok + "/" + job.changes.size() + " planned blocks are in the world; " + still + " differ.");
         }
      }
      String undo = LAST_UNDO.get(who);
      if (undo != null) {
         out.add(undo);
      }
      return out;
   }

   public static void tick() {
      if (!ROLLS.isEmpty()) {
         ROLLS.removeIf(r -> r.tick(false));
      }
   }

   public static void finish() {
      ROLLS.removeIf(r -> r.tick(true));
   }

   public static void forget() {
      ROLLS.clear();
      DONE.clear();
      LAST_UNDO.clear();
   }

   private static void settle(UUID who) {
      ROLLS.removeIf(r -> r.who.equals(who) && r.tick(true));
   }

   private static boolean put(ServerLevel level, BlockPos p, BlockState after, List<Change> changes) {
      if (level.isOutsideBuildHeight(p)) {
         return false;
      }
      BlockState before = level.getBlockState(p);
      boolean placed = level.setBlock(p, after, 50);
      if (placed) {
         changes.add(new Change(p.asLong(), before, after));
      }
      return placed;
   }

   private record Change(long pos, BlockState before, BlockState after) {
   }

   private record Job(ResourceKey<Level> dimension, List<Change> changes) {
   }

   private static final class Roll {
      final UUID who;
      final ServerLevel level;
      final Long2ObjectMap<BlockState> blocks;
      final List<Change> changes = new ArrayList<>();
      final List<List<BlockPos>> steps = new ArrayList<>();
      final double speed;
      double due;
      int at;

      Roll(UUID who, ServerLevel level, Spine line, Long2ObjectMap<BlockState> blocks) {
         this.who = who;
         this.level = level;
         this.blocks = blocks;
         int n = line.n;
         for (int i = 0; i < n; i++) {
            this.steps.add(new ArrayList<>());
         }
         boolean back = Math.hypot(line.x[n - 1] - this.playerX(level, who), line.z[n - 1] - this.playerZ(level, who))
            < Math.hypot(line.x[0] - this.playerX(level, who), line.z[0] - this.playerZ(level, who));
         Map<Long, Integer> column = new HashMap<>();
         LongIterator it = blocks.keySet().iterator();
         while (it.hasNext()) {
            long k = it.nextLong();
            BlockPos b = BlockPos.of(k);
            int at = column.computeIfAbsent(BlockPos.asLong(b.getX(), 0, b.getZ()), c -> {
               double x = b.getX() + 0.5;
               double z = b.getZ() + 0.5;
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
               return Math.min(n - 1, (back ? n - 1 - near : near) + (int)Math.sqrt(best));
            });
            this.steps.get(at).add(b);
         }
         for (List<BlockPos> l : this.steps) {
            l.sort(Comparator.comparingInt(Vec3i::getY));
         }
         this.speed = n / Math.max(16.0, Math.min(80.0, 12.0 + n / 3.0));
      }

      private double playerX(ServerLevel level, UUID who) {
         ServerPlayer p = level.getServer().getPlayerList().getPlayer(who);
         return p != null ? p.getX() : 0.0;
      }

      private double playerZ(ServerLevel level, UUID who) {
         ServerPlayer p = level.getServer().getPlayerList().getPlayer(who);
         return p != null ? p.getZ() : 0.0;
      }

      boolean tick(boolean all) {
         this.due = all ? this.steps.size() : this.due + this.speed;
         int sounds = 0;
         while (this.at < this.steps.size() && this.at < this.due) {
            boolean shown = false;
            for (BlockPos b : this.steps.get(this.at)) {
               BlockState s = this.blocks.get(b.asLong());
               if (s == null) {
                  continue;
               }
               if (put(this.level, b, s, this.changes) && !all && !s.isAir() && !shown) {
                  shown = true;
                  double x = b.getX() + 0.5;
                  double y = b.getY() + 1.05;
                  double z = b.getZ() + 0.5;
                  this.level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), x, y, z, 4, 0.25, 0.1, 0.25, 0.05);
                  if (sounds++ <= 0) {
                     BlockSoundSet t = s.getSounds(this.level);
                     float high = 0.8F + 0.5F * this.at / this.steps.size();
                     t.placeSound().ifPresent(sound -> this.level.playSound(null, b, sound, SoundSource.BLOCKS, (t.volume() + 1.0F) / 4.0F, t.pitch() * high));
                  }
               }
            }
            this.at++;
         }
         return this.at >= this.steps.size();
      }
   }
}
