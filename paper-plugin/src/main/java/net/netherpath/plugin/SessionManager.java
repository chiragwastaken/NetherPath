package net.netherpath.plugin;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class SessionManager {
   private final Map<String, Session> sessions = new HashMap<>();

   public static String key(CommandSender sender) {
      return sender instanceof Player p ? "p:" + p.getUniqueId() : "c:" + sender.getName().toLowerCase(Locale.ROOT);
   }

   public Session get(CommandSender sender) {
      String key = key(sender);
      return this.sessions.computeIfAbsent(key, k -> {
         if (sender instanceof Player p) {
            return new Session(k, p.getName(), p.getUniqueId(), p.getWorld().getName());
         }
         List<World> worlds = Bukkit.getWorlds();
         String world = worlds.isEmpty() ? null : worlds.get(0).getName();
         return new Session(k, sender.getName(), null, world);
      });
   }

   public Session byKey(String key) {
      return this.sessions.get(key);
   }

   public Session remove(CommandSender sender) {
      return this.sessions.remove(key(sender));
   }

   public Collection<Session> all() {
      return this.sessions.values();
   }

   /** Players always build in the world they stand in; console uses the session's chosen world. */
   public World world(Session session, CommandSender sender) {
      if (sender instanceof Player p) {
         return p.getWorld();
      }
      return session.worldName == null ? null : Bukkit.getWorld(session.worldName);
   }

   public World world(Session session) {
      if (session.playerId != null) {
         Player p = Bukkit.getPlayer(session.playerId);
         if (p != null) {
            return p.getWorld();
         }
      }
      return session.worldName == null ? null : Bukkit.getWorld(session.worldName);
   }
}
