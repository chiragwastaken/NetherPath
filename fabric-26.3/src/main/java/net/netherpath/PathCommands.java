package net.netherpath;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck.Require;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.netherpath.plan.Bridge;
import net.netherpath.plan.Planner;
import net.netherpath.plan.Settings;
import net.netherpath.plan.Spine;
import net.netherpath.plan.Style;

/** /netherpath: wand, coordinate points, settings, build and undo. Works from console too. */
public final class PathCommands {
   private static final Map<String, Session> SESSIONS = new HashMap<>();

   private PathCommands() {
   }

   public static void register() {
      CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> dispatcher.register(command()));
   }

   private static final class Session {
      final List<Spine.Point> points = new ArrayList<>();
      Settings settings = new Settings("nether_brick", 4, 50, 60, 40, Bridge.AUTO, true, true, 1L);
      int curves = 40;
   }

   private static String key(CommandSourceStack src) {
      return src.getEntity() instanceof ServerPlayer sp ? "p:" + sp.getUUID() : "c:" + src.getTextName();
   }

   private static Session session(CommandSourceStack src) {
      return SESSIONS.computeIfAbsent(key(src), k -> new Session());
   }

   private static void msg(CommandSourceStack src, String text) {
      src.sendSuccess(() -> Component.literal(text), false);
   }

   public static LiteralArgumentBuilder<CommandSourceStack> command() {
      return Commands.literal("netherpath")
         .requires(Commands.hasPermission(new Require(Permissions.COMMANDS_GAMEMASTER)))
         .executes(c -> {
            if (c.getSource().getEntity() instanceof ServerPlayer p) {
               return giveWand(c.getSource(), p);
            }
            status(c.getSource());
            return 1;
         })
         .then(Commands.literal("wand").executes(c -> giveWand(c.getSource(), c.getSource().getPlayerOrException())))
         .then(Commands.literal("help").executes(c -> {
            help(c.getSource());
            return 1;
         }))
         .then(Commands.literal("add")
            .then(Commands.argument("x", IntegerArgumentType.integer())
               .then(Commands.argument("y", IntegerArgumentType.integer())
                  .then(Commands.argument("z", IntegerArgumentType.integer()).executes(c -> {
                     int x = IntegerArgumentType.getInteger(c, "x");
                     int y = IntegerArgumentType.getInteger(c, "y");
                     int z = IntegerArgumentType.getInteger(c, "z");
                     Session s = session(c.getSource());
                     s.points.add(new Spine.Point(x + 0.5, y, z + 0.5));
                     msg(c.getSource(), "Point " + s.points.size() + " added at " + x + " " + y + " " + z + " (" + s.points.size() + " points)");
                     return 1;
                  })))))
         .then(Commands.literal("style")
            .then(Commands.argument("name", StringArgumentType.word()).executes(c -> {
               String id = StringArgumentType.getString(c, "name");
               Session s = session(c.getSource());
               if (!Style.exists(id)) {
                  msg(c.getSource(), "Unknown style '" + id + "'. Styles: " + String.join(", ", Style.names()));
                  return 0;
               }
               s.settings = s.settings.withStyle(id);
               msg(c.getSource(), "Style: " + Style.get(id).name() + " (" + id + ")");
               return 1;
            })))
         .then(Commands.literal("width")
            .then(Commands.argument("blocks", IntegerArgumentType.integer(1, 9)).executes(c -> {
               Session s = session(c.getSource());
               s.settings = s.settings.withWidth(IntegerArgumentType.getInteger(c, "blocks"));
               msg(c.getSource(), "Width: " + s.settings.width() + " blocks");
               return 1;
            })))
         .then(Commands.literal("curves")
            .then(Commands.argument("amount", IntegerArgumentType.integer(0, 100)).executes(c -> {
               Session s = session(c.getSource());
               s.curves = IntegerArgumentType.getInteger(c, "amount");
               msg(c.getSource(), "Curves: " + s.curves);
               return 1;
            })))
         .then(Commands.literal("decor")
            .then(Commands.argument("amount", IntegerArgumentType.integer(0, 100)).executes(c -> {
               Session s = session(c.getSource());
               s.settings = s.settings.withDecor(IntegerArgumentType.getInteger(c, "amount"));
               msg(c.getSource(), "Decoration: " + s.settings.decor());
               return 1;
            })))
         .then(Commands.literal("edges")
            .then(Commands.argument("amount", IntegerArgumentType.integer(0, 100)).executes(c -> {
               Session s = session(c.getSource());
               s.settings = s.settings.withWild(IntegerArgumentType.getInteger(c, "amount"));
               msg(c.getSource(), "Edges: " + s.settings.wild());
               return 1;
            })))
         .then(Commands.literal("lights")
            .then(Commands.argument("amount", IntegerArgumentType.integer(0, 100)).executes(c -> {
               Session s = session(c.getSource());
               s.settings = s.settings.withLights(IntegerArgumentType.getInteger(c, "amount"));
               msg(c.getSource(), "Lights: " + s.settings.lights());
               return 1;
            })))
         .then(Commands.literal("bridge")
            .then(Commands.argument("kind", StringArgumentType.word()).executes(c -> {
               String id = StringArgumentType.getString(c, "kind");
               Bridge b = null;
               for (Bridge v : Bridge.values()) {
                  if (v.id.equals(id)) {
                     b = v;
                  }
               }
               if (b == null) {
                  msg(c.getSource(), "Unknown bridge '" + id + "'. Use: auto, nether_brick, blackstone, obsidian, boardwalk");
                  return 0;
               }
               Session s = session(c.getSource());
               s.settings = s.settings.withBridge(b);
               msg(c.getSource(), "Bridges: " + b.label);
               return 1;
            })))
         .then(Commands.literal("tunnel")
            .then(Commands.argument("on", BoolArgumentType.bool()).executes(c -> {
               Session s = session(c.getSource());
               s.settings = s.settings.withTunnel(BoolArgumentType.getBool(c, "on"));
               msg(c.getSource(), "Tunnel: " + (s.settings.tunnel() ? "on" : "off"));
               return 1;
            })))
         .then(Commands.literal("join")
            .then(Commands.argument("on", BoolArgumentType.bool()).executes(c -> {
               Session s = session(c.getSource());
               s.settings = s.settings.withJoin(BoolArgumentType.getBool(c, "on"));
               msg(c.getSource(), "Join paths: " + (s.settings.join() ? "on" : "off"));
               return 1;
            })))
         .then(Commands.literal("shuffle").executes(c -> {
            Session s = session(c.getSource());
            s.settings = s.settings.withSeed(System.nanoTime());
            msg(c.getSource(), "Shuffled: same path, other details.");
            return 1;
         }))
         .then(Commands.literal("clear").executes(c -> {
            Session s = session(c.getSource());
            s.points.clear();
            msg(c.getSource(), "Points cleared. Built paths stay.");
            return 1;
         }))
         .then(Commands.literal("status").executes(c -> {
            status(c.getSource());
            return 1;
         }))
         .then(Commands.literal("build").executes(c -> {
            Session s = session(c.getSource());
            if (s.points.size() < 2) {
               msg(c.getSource(), "Set at least two points first: /netherpath add <x> <y> <z>");
               return 0;
            }
            Spine line = Spine.of(s.points, s.curves, s.settings.seed());
            if (line == null) {
               msg(c.getSource(), "The points are too close together, or the path is longer than " + Spine.MAX_LEN + " blocks. Build it in parts.");
               return 0;
            }
            Net.Answer a;
            if (c.getSource().getEntity() instanceof ServerPlayer p) {
               a = Builder.order(p, line, s.settings);
            } else {
               a = Builder.orderFor(Builder.CONSOLE, c.getSource().getServer().overworld(), line, s.settings);
            }
            switch (a.kind()) {
               case "built" -> {
                  if (a.blocks() == 0) {
                     msg(c.getSource(), "There is nothing new to build here (no room, or the path is already there).");
                  } else {
                     msg(c.getSource(), "Building " + a.blocks() + " blocks (" + Style.get(s.settings.style()).name() + ").");
                     s.points.clear();
                  }
               }
               case "nostyle" -> msg(c.getSource(), "Unknown style '" + s.settings.style() + "'. Styles: " + String.join(", ", Style.names()));
               case "refused" -> msg(c.getSource(), "Building with the wand needs creative mode and operator rights (or cheats in your own world).");
               default -> msg(c.getSource(), "Could not build here (" + a.kind() + ").");
            }
            return a.kind().equals("built") && a.blocks() > 0 ? 1 : 0;
         }))
         .then(Commands.literal("undo").executes(c -> {
            Net.Answer a;
            if (c.getSource().getEntity() instanceof ServerPlayer p) {
               a = Builder.takeBack(p);
            } else {
               a = Builder.takeBackFor(Builder.CONSOLE, c.getSource().getServer());
            }
            switch (a.kind()) {
               case "undone" -> msg(c.getSource(), "Removed the last path (" + a.blocks() + " blocks).");
               case "nothing" -> msg(c.getSource(), "There is nothing to undo.");
               case "refused" -> msg(c.getSource(), "Undo needs creative mode and operator rights (or cheats in your own world).");
               default -> msg(c.getSource(), "Could not undo (" + a.kind() + ").");
            }
            return 1;
         }))
         .then(Commands.literal("verify").executes(c -> {
            ServerLevel level = c.getSource().getEntity() instanceof ServerPlayer p ? p.level() : c.getSource().getServer().overworld();
            if (c.getSource().getEntity() instanceof ServerPlayer p) {
               for (String line : Builder.verify(p.getUUID(), level)) {
                  msg(c.getSource(), line);
               }
            } else {
               for (String line : Builder.verify(Builder.CONSOLE, level)) {
                  msg(c.getSource(), line);
               }
            }
            return 1;
         }))
         .then(Commands.literal("blocks")
            .executes(c -> {
               listBlocks(c.getSource(), null);
               return 1;
            })
            .then(Commands.argument("style", StringArgumentType.word()).executes(c -> {
               listBlocks(c.getSource(), StringArgumentType.getString(c, "style"));
               return 1;
            })));
   }

   private static int giveWand(CommandSourceStack src, ServerPlayer p) {
      p.getInventory().placeItemBackInInventory(new ItemStack(NetherPath.wand), Prediction.SERVER_ONLY);
      msg(src, "Nether Wand added to your inventory. Right-click the ground to add points, sneak + right-click for the menu.");
      return 1;
   }

   private static void help(CommandSourceStack src) {
      msg(src, "NetherPath: right-click with the Nether Wand to add points, left-click to remove. Sneak + right-click opens the menu.");
      msg(src, "Commands: /netherpath wand | add <x> <y> <z> | clear | build | undo | status");
      msg(src, "/netherpath style <id> | width <1-9> | curves <0-100> | decor <0-100> | edges <0-100> | lights <0-100>");
      msg(src, "/netherpath bridge <auto|nether_brick|blackstone|obsidian|boardwalk> | tunnel <true|false> | join <true|false> | shuffle");
      msg(src, "/netherpath blocks [style] lists every block a style can use.");
   }

   private static void listBlocks(CommandSourceStack src, String style) {
      if (style == null) {
         for (Style s : Style.ALL.values()) {
            msg(src, s.id() + " - " + s.name() + " (" + s.blocks().size() + " blocks, icon " + id(s.icon()) + ")");
         }
         return;
      }
      if (!Style.exists(style)) {
         msg(src, "Unknown style '" + style + "'. Styles: " + String.join(", ", Style.names()));
         return;
      }
      Style s = Style.get(style);
      List<String> names = new ArrayList<>();
      for (Block b : s.blocks()) {
         names.add(id(b));
      }
      msg(src, s.id() + " (" + s.name() + "): " + String.join(", ", names));
   }

   private static String id(Block b) {
      return BuiltInRegistries.BLOCK.getKey(b).toString();
   }

   private static void status(CommandSourceStack src) {
      Session s = session(src);
      msg(src, "Points: " + s.points.size() + " | style: " + s.settings.style() + " | width: " + s.settings.width() + " | curves: " + s.curves);
      msg(
         src,
         "decor: " + s.settings.decor() + " | edges: " + s.settings.wild() + " | lights: " + s.settings.lights() + " | bridge: " + s.settings.bridge().id + " | tunnel: " + s.settings.tunnel() + " | join: " + s.settings.join()
      );
      if (s.points.size() >= 2) {
         Spine line = Spine.of(s.points, s.curves, s.settings.seed());
         if (line == null) {
            msg(src, "Preview: points too close together or path too long (max " + Spine.MAX_LEN + " blocks).");
         } else {
            ServerLevel level = src.getServer().overworld();
            if (src.getEntity() instanceof ServerPlayer p) {
               level = p.level();
            }
            Planner.Plan plan = Planner.plan(level, line, s.settings);
            msg(src, "Preview: " + line.n + " blocks long, " + plan.blocks.size() + " block changes, " + plan.bridges + " over lava/gaps.");
         }
      }
   }
}
