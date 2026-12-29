package net.netherpath.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.netherpath.plan.Bridge;
import net.netherpath.plan.Settings;
import net.netherpath.plan.Style;

public final class Prefs {
   public static String style = "nether_brick";
   public static int width = 4;
   public static int curves = 40;
   public static int decor = 50;
   public static int wild = 60;
   public static int lights = 40;
   public static String bridge = "auto";
   public static boolean tunnel = true;
   public static boolean join = true;
   public static long seed = 1L;

   private Prefs() {
   }

   public static Settings settings() {
      return new Settings(Style.exists(style) ? style : "nether_brick", width, decor, wild, lights, Bridge.byId(bridge), tunnel, join, seed);
   }

   static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("netherpath.json");
   }

   public static void load() {
      try {
         if (!Files.exists(file())) {
            return;
         }
         JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
         if (o.has("style")) {
            style = o.get("style").getAsString();
         }
         width = Math.clamp(o.get("width").getAsInt(), 1, 9);
         curves = Math.clamp(o.get("curves").getAsInt(), 0, 100);
         decor = Math.clamp(o.get("decor").getAsInt(), 0, 100);
         if (o.has("wild")) {
            wild = Math.clamp(o.get("wild").getAsInt(), 0, 100);
         }
         if (o.has("lights")) {
            lights = Math.clamp(o.get("lights").getAsInt(), 0, 100);
         }
         if (o.has("bridge")) {
            bridge = Bridge.byId(o.get("bridge").getAsString()).id;
         }
         if (o.has("tunnel")) {
            tunnel = o.get("tunnel").getAsBoolean();
         }
         if (o.has("join")) {
            join = o.get("join").getAsBoolean();
         }
      } catch (Exception e) {
         System.err.println("[netherpath] settings not readable, using defaults: " + e);
      }
   }

   public static void save() {
      JsonObject o = new JsonObject();
      o.addProperty("style", style);
      o.addProperty("width", width);
      o.addProperty("curves", curves);
      o.addProperty("decor", decor);
      o.addProperty("wild", wild);
      o.addProperty("lights", lights);
      o.addProperty("bridge", bridge);
      o.addProperty("tunnel", tunnel);
      o.addProperty("join", join);
      try {
         Files.writeString(file(), o.toString());
      } catch (Exception e) {
         System.err.println("[netherpath] settings not saved: " + e);
      }
   }
}
