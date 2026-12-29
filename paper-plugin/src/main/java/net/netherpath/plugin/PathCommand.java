package net.netherpath.plugin;

import net.netherpath.plugin.core.MathUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.netherpath.plugin.core.Bridge;
import net.netherpath.plugin.core.Planner;
import net.netherpath.plugin.core.Settings;
import net.netherpath.plugin.core.Spine;
import net.netherpath.plugin.core.Style;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** /netherpath: wand, menu, coordinate points, settings, build, undo, verify, blocks. Works from console too. */
public final class PathCommand implements CommandExecutor, TabCompleter {
   private static final String P = "§c[NetherPath] §f";
   private static final List<String> SUBS = List.of(
      "help", "wand", "menu", "add", "here", "remove", "clear", "style", "width", "curves", "decor", "edges",
      "lights", "bridge", "tunnel", "join", "shuffle", "status", "preview", "build", "undo", "verify", "blocks", "world"
   );
   private final NetherPathPlugin plugin;

   public PathCommand(NetherPathPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
      if (!sender.hasPermission("netherpath.use")) {
         sender.sendMessage("§cYou do not have permission to use NetherPath.");
         return true;
      }
      Session session = this.plugin.sessions.get(sender);
      if (args.length == 0) {
         if (sender instanceof Player player) {
            this.giveWand(player);
         } else {
            this.status(sender, session);
         }
         return true;
      }
      String sub = args[0].toLowerCase(Locale.ROOT);
      try {
         switch (sub) {
            case "help" -> this.help(sender);
            case "wand" -> {
               if (sender instanceof Player player) {
                  this.giveWand(player);
               } else {
                  sender.sendMessage(P + "Only a player can hold the wand.");
               }
            }
            case "menu" -> {
               if (sender instanceof Player player) {
                  new MenuGui(this.plugin, SessionManager.key(player)).open(player);
               } else {
                  sender.sendMessage(P + "Only a player can open the menu.");
               }
            }
            case "add" -> {
               if (args.length < 4) {
                  sender.sendMessage(P + "Usage: /netherpath add <x> <y> <z>");
                  return true;
               }
               int x = parse(args[1]);
               int y = parse(args[2]);
               int z = parse(args[3]);
               session.points.add(new Spine.Point(x + 0.5, y, z + 0.5));
               sender.sendMessage(P + "Point " + session.points.size() + " added at " + x + " " + y + " " + z + " (" + session.points.size() + " points)");
            }
            case "here" -> {
               if (!(sender instanceof Player player)) {
                  sender.sendMessage(P + "Only a player can use 'here'. Use /netherpath add <x> <y> <z>.");
                  return true;
               }
               Block target = player.getTargetBlockExact(96);
               if (target == null) {
                  player.sendMessage(P + "Look at a block within 96 blocks.");
                  return true;
               }
               session.points.add(new Spine.Point(target.getX() + 0.5, target.getY(), target.getZ() + 0.5));
               player.sendMessage(P + "Point " + session.points.size() + " added at " + target.getX() + " " + target.getY() + " " + target.getZ() + " (" + session.points.size() + " points)");
            }
            case "remove" -> {
               if (session.points.isEmpty()) {
                  sender.sendMessage(P + "No points to remove.");
               } else {
                  session.points.remove(session.points.size() - 1);
                  sender.sendMessage(P + "Point removed. Points left: " + session.points.size() + ".");
               }
            }
            case "clear" -> {
               session.points.clear();
               sender.sendMessage(P + "Points cleared. Built paths stay.");
            }
            case "style" -> {
               if (args.length < 2) {
                  sender.sendMessage(P + "Usage: /netherpath style <" + String.join("|", Style.names()) + ">");
                  return true;
               }
               String id = args[1].toLowerCase(Locale.ROOT);
               if (!Style.exists(id)) {
                  sender.sendMessage(P + "Unknown style '" + id + "'. Styles: " + String.join(", ", Style.names()));
                  return true;
               }
               session.settings = session.settings.withStyle(id);
               sender.sendMessage(P + "Style: " + Style.get(id).name() + " (" + id + ")");
            }
            case "width" -> {
               session.settings = session.settings.withWidth(this.intArg(sender, args, 1, 1, 9));
               sender.sendMessage(P + "Width: " + session.settings.width() + " blocks");
            }
            case "curves" -> {
               session.curves = this.intArg(sender, args, 0, 0, 100);
               sender.sendMessage(P + "Curves: " + session.curves);
            }
            case "decor" -> {
               session.settings = session.settings.withDecor(this.intArg(sender, args, 0, 0, 100));
               sender.sendMessage(P + "Decoration: " + session.settings.decor());
            }
            case "edges" -> {
               session.settings = session.settings.withWild(this.intArg(sender, args, 0, 0, 100));
               sender.sendMessage(P + "Edges: " + session.settings.wild());
            }
            case "lights" -> {
               session.settings = session.settings.withLights(this.intArg(sender, args, 0, 0, 100));
               sender.sendMessage(P + "Lights: " + session.settings.lights());
            }
            case "bridge" -> {
               if (args.length < 2) {
                  sender.sendMessage(P + "Usage: /netherpath bridge <auto|nether_brick|blackstone|obsidian|boardwalk>");
                  return true;
               }
               Bridge b = Bridge.byId(args[1]);
               if (b == null) {
                  sender.sendMessage(P + "Unknown bridge '" + args[1] + "'. Use: auto, nether_brick, blackstone, obsidian, boardwalk");
                  return true;
               }
               session.settings = session.settings.withBridge(b);
               sender.sendMessage(P + "Bridges: " + b.label);
            }
            case "tunnel" -> {
               session.settings = session.settings.withTunnel(this.boolArg(sender, args));
               sender.sendMessage(P + "Tunnel: " + (session.settings.tunnel() ? "on" : "off"));
            }
            case "join" -> {
               session.settings = session.settings.withJoin(this.boolArg(sender, args));
               sender.sendMessage(P + "Join paths: " + (session.settings.join() ? "on" : "off"));
            }
            case "shuffle" -> {
               session.settings = session.settings.withSeed(System.nanoTime());
               sender.sendMessage(P + "Shuffled: same path, other details.");
            }
            case "status" -> this.status(sender, session);
            case "preview" -> {
               int n = session.points.size();
               sender.sendMessage(P + "Preview: " + (n == 0 ? "no points yet." : n + " point" + (n == 1 ? "" : "s") + ", hologram and particles refresh automatically every few ticks."));
            }
            case "build" -> {
               World world = this.plugin.sessions.world(session, sender);
               if (world == null) {
                  sender.sendMessage(P + "That world is not loaded. Use /netherpath world <name> first.");
                  return true;
               }
               String result = this.plugin.buildManager.build(session, world);
               sender.sendMessage(P + result);
            }
            case "undo" -> {
               World world = this.plugin.sessions.world(session, sender);
               sender.sendMessage(P + this.plugin.buildManager.undo(session.key, world));
            }
            case "verify" -> {
               World world = this.plugin.sessions.world(session, sender);
               for (String line : this.plugin.buildManager.verify(session.key, world)) {
                  sender.sendMessage(P + line);
               }
            }
            case "blocks" -> this.listBlocks(sender, args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : null);
            case "world" -> {
               if (args.length < 2) {
                  sender.sendMessage(P + "World: " + session.worldName + ". Usage: /netherpath world <name>");
                  return true;
               }
               if (sender instanceof Player) {
                  sender.sendMessage(P + "Players build in the world they stand in. 'world' is for the console.");
                  return true;
               }
               World w = Bukkit.getWorld(args[1]);
               if (w == null) {
                  sender.sendMessage(P + "Unknown world '" + args[1] + "'. Worlds: " + String.join(", ", Bukkit.getWorlds().stream().map(World::getName).toList()));
                  return true;
               }
               session.worldName = w.getName();
               sender.sendMessage(P + "World set to " + w.getName() + ".");
            }
            default -> this.help(sender);
         }
      } catch (NumberFormatException e) {
         sender.sendMessage(P + "That number is not valid.");
      }
      return true;
   }

   private int parse(String s) {
      return Integer.parseInt(s);
   }

   private int intArg(CommandSender sender, String[] args, int def, int min, int max) {
      if (args.length < 2) {
         return def;
      }
      int v = Integer.parseInt(args[1]);
      return MathUtil.clamp(v, min, max);
   }

   private boolean boolArg(CommandSender sender, String[] args) {
      if (args.length < 2) {
         return true;
      }
      String v = args[1].toLowerCase(Locale.ROOT);
      return v.equals("true") || v.equals("on") || v.equals("yes") || v.equals("1");
   }

   private void giveWand(Player player) {
      player.getInventory().addItem(WandListener.wand(this.plugin)).values().forEach(stack -> player.getWorld().dropItemNaturally(player.getLocation(), stack));
      player.sendMessage(P + "Nether Wand added to your inventory. Right-click the ground to add points, left-click to remove, sneak + right-click for the menu.");
   }

   private void help(CommandSender sender) {
      sender.sendMessage(P + "NetherPath: hold the Nether Wand, right-click the ground to add points, left-click to remove. Sneak + right-click opens the menu.");
      sender.sendMessage(P + "Commands: /netherpath wand | menu | here | add <x> <y> <z> | remove | clear | status | preview | build | undo | verify");
      sender.sendMessage(P + "/netherpath style <id> | width <1-9> | curves <0-100> | decor <0-100> | edges <0-100> | lights <0-100>");
      sender.sendMessage(P + "/netherpath bridge <auto|nether_brick|blackstone|obsidian|boardwalk> | tunnel <true|false> | join <true|false> | shuffle");
      sender.sendMessage(P + "/netherpath blocks [style] lists every block a style can use. Console: /netherpath world <name> to pick the world to build in.");
   }

   private void listBlocks(CommandSender sender, String style) {
      if (style == null) {
         for (Style s : Style.ALL.values()) {
            sender.sendMessage(P + s.id() + " - " + s.name() + " (" + s.blocks().size() + " blocks, icon " + s.icon().toLowerCase(Locale.ROOT) + ")");
         }
         return;
      }
      if (!Style.exists(style)) {
         sender.sendMessage(P + "Unknown style '" + style + "'. Styles: " + String.join(", ", Style.names()));
         return;
      }
      Style s = Style.get(style);
      List<String> names = new ArrayList<>();
      for (String b : s.blocks()) {
         names.add(b.toLowerCase(Locale.ROOT));
      }
      sender.sendMessage(P + s.id() + " (" + s.name() + "): " + String.join(", ", names));
   }

   private void status(CommandSender sender, Session session) {
      Settings st = session.settings;
      sender.sendMessage(P + "Points: " + session.points.size() + " | style: " + st.style() + " | width: " + st.width() + " | curves: " + session.curves + " | world: " + session.worldName + " | hologram lines: " + this.plugin.holograms.count());
      sender.sendMessage(P + "decor: " + st.decor() + " | edges: " + st.wild() + " | lights: " + st.lights() + " | bridge: " + st.bridge().id + " | tunnel: " + st.tunnel() + " | join: " + st.join());
      if (session.points.size() >= 2) {
         Spine line = Spine.of(session.points, session.curves, st.seed());
         if (line == null) {
            sender.sendMessage(P + "Preview: points too close together or path too long (max " + Spine.MAX_LEN + " blocks).");
         } else {
            World world = this.plugin.sessions.world(session, sender);
            if (world == null) {
               sender.sendMessage(P + "Preview: " + line.n + " blocks long (world not loaded).");
            } else {
               Planner.Plan plan = this.plugin.buildManager.plan(world, line, st);
               sender.sendMessage(P + "Preview: " + line.n + " blocks long, " + plan.blocks.size() + " block changes, " + plan.bridges + " over lava/gaps.");
            }
         }
      }
   }

   @Override
   public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
      List<String> out = new ArrayList<>();
      if (args.length == 1) {
         for (String s : SUBS) {
            if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) {
               out.add(s);
            }
         }
      } else if (args.length == 2) {
         switch (args[0].toLowerCase(Locale.ROOT)) {
            case "style", "blocks" -> out.addAll(Style.names());
            case "bridge" -> {
               for (Bridge b : Bridge.values()) {
                  out.add(b.id);
               }
            }
            case "tunnel", "join" -> out.addAll(List.of("true", "false"));
            case "world" -> {
               for (World w : Bukkit.getWorlds()) {
                  out.add(w.getName());
               }
            }
            default -> {
            }
         }
         out.removeIf(s -> !s.startsWith(args[1].toLowerCase(Locale.ROOT)));
      }
      return out;
   }
}
