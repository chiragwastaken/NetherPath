package net.netherpath.plugin;

import net.netherpath.plugin.core.MathUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.netherpath.plugin.core.Planner;
import net.netherpath.plugin.core.Spine;
import net.netherpath.plugin.core.Style;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.scheduler.BukkitTask;

/** Floating text (invisible marker armor stands, works on every 1.20+ server) + a particle preview of the plan. */
public final class HologramManager {
   private final NetherPathPlugin plugin;
   private final SessionManager sessions;
   private final Map<String, Holo> holos = new HashMap<>();
   private BukkitTask timer;
   private int beat;

   public HologramManager(NetherPathPlugin plugin, SessionManager sessions) {
      this.plugin = plugin;
      this.sessions = sessions;
   }

   public void start() {
      this.timer = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tickAll, 10L, 5L);
   }

   public void stop() {
      if (this.timer != null) {
         this.timer.cancel();
         this.timer = null;
      }
      for (String key : new ArrayList<>(this.holos.keySet())) {
         this.clear(key);
      }
   }

   public int count() {
      int n = 0;
      for (Holo h : this.holos.values()) {
         n += h.stands.size();
      }
      return n;
   }

   public void clear(String key) {
      Holo h = this.holos.remove(key);
      if (h != null) {
         for (ArmorStand as : h.stands) {
            if (as.isValid()) {
               as.remove();
            }
         }
      }
   }

   private void tickAll() {
      if (!this.plugin.getConfig().getBoolean("holograms", true)) {
         for (String key : new ArrayList<>(this.holos.keySet())) {
            this.clear(key);
         }
         return;
      }
      this.beat++;
      Set<String> live = new HashSet<>();
      for (Session s : this.sessions.all()) {
         live.add(s.key);
         this.update(s);
         if (this.beat % 2 == 0 && this.plugin.getConfig().getBoolean("preview-particles", true)) {
            this.previewParticles(s);
         }
      }
      for (String key : new ArrayList<>(this.holos.keySet())) {
         if (!live.contains(key)) {
            this.clear(key);
         }
      }
   }

   private void update(Session s) {
      World world = this.sessions.world(s);
      List<String> lines = new ArrayList<>();
      Spine.Point anchor = null;
      int[] prog = this.plugin.buildManager.progress(s.key);
      if (!s.points.isEmpty()) {
         anchor = s.points.get(s.points.size() - 1);
         int n = s.points.size();
         Spine line = n >= 2 ? Spine.of(s.points, s.curves, s.settings.seed()) : null;
         lines.add("§c§lNetherPath §7preview");
         lines.add("§7Style: §f" + Style.get(s.settings.style()).name() + " §8| §7Width: §f" + s.settings.width());
         lines.add("§7Points: §f" + n + (line != null ? " §8| §7Length: §f" + line.n + " blocks" : ""));
         if (line != null && world != null) {
            Planner.Plan plan = this.plugin.buildManager.plan(world, line, s.settings);
            lines.add("§7Plan: §f" + plan.blocks.size() + " blocks" + (plan.bridges > 0 ? " §8| §c" + plan.bridges + " over lava" : ""));
         }
         lines.add("§aBUILD: §f/netherpath build §7or sneak + right-click for the menu");
      } else if (prog != null && s.buildAnchor != null) {
         anchor = s.buildAnchor;
         lines.add("§c§lNetherPath §7building");
         lines.add("§7Style: §f" + Style.get(s.settings.style()).name());
         lines.add("§7Progress: §f" + prog[0] + "§7/§f" + prog[1] + " blocks");
         int pct = prog[1] == 0 ? 100 : (int)(prog[0] * 100L / prog[1]);
         lines.add("§7" + "█".repeat(MathUtil.clamp(pct / 10, 0, 10)) + "§8" + "█".repeat(10 - MathUtil.clamp(pct / 10, 0, 10)) + " §f" + pct + "%");
      }
      if (lines.isEmpty() || world == null || anchor == null) {
         this.clear(s.key);
         return;
      }
      Location base = new Location(world, anchor.x(), anchor.y() + 0.4, anchor.z());
      Holo holo = this.holos.get(s.key);
      boolean rebuild = holo == null || holo.stands.size() != lines.size();
      if (!rebuild) {
         for (ArmorStand as : holo.stands) {
            if (!as.isValid()) {
               rebuild = true;
               break;
            }
         }
      }
      if (rebuild) {
         this.clear(s.key);
         holo = new Holo();
         this.holos.put(s.key, holo);
         for (int i = 0; i < lines.size(); i++) {
            Location loc = this.lineLocation(base, i, lines.size());
            ArmorStand as = world.spawn(loc, ArmorStand.class);
            as.setVisible(false);
            as.setMarker(true);
            as.setSmall(true);
            as.setBasePlate(false);
            as.setGravity(false);
            as.setInvulnerable(true);
            as.setSilent(true);
            as.setCanPickupItems(false);
            as.setPersistent(false);
            as.setCustomNameVisible(true);
            as.setCustomName(lines.get(i));
            holo.stands.add(as);
         }
      } else {
         for (int i = 0; i < lines.size(); i++) {
            ArmorStand as = holo.stands.get(i);
            if (!lines.get(i).equals(as.getCustomName())) {
               as.setCustomName(lines.get(i));
            }
            Location loc = this.lineLocation(base, i, lines.size());
            if (as.getWorld() != world || as.getLocation().distanceSquared(loc) > 0.0004) {
               as.teleport(loc);
            }
         }
      }
   }

   private Location lineLocation(Location base, int i, int count) {
      return base.clone().add(0.0, (count - 1 - i) * 0.27, 0.0);
   }

   private void previewParticles(Session s) {
      if (s.points.size() < 2) {
         return;
      }
      World world = this.sessions.world(s);
      if (world == null) {
         return;
      }
      Spine line = Spine.of(s.points, s.curves, s.settings.seed());
      if (line == null) {
         return;
      }
      int step = Math.max(1, line.n / 10);
      for (int i = 0; i < line.n; i += step) {
         Location loc = new Location(world, line.x[i], line.y[i] + 1.35, line.z[i]);
         world.spawnParticle(Particle.FLAME, loc, 1, 0.05, 0.05, 0.05, 0.0);
      }
   }

   private static final class Holo {
      final List<ArmorStand> stands = new ArrayList<>();
   }
}
