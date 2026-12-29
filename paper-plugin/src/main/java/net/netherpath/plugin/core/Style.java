package net.netherpath.plugin.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A Nether path look: floor palette, stairs, rail, light, decorations and bridge palette. Ids are Bukkit Material names. */
public record Style(
   String id,
   String name,
   String icon,
   List<Style.Mix> floor,
   String stair,
   String rail,
   String post,
   String light,
   String foundation,
   String soil,
   List<String> plants,
   String rock,
   String accent,
   List<String> decor,
   List<String> bridgeDeck,
   String bridgeRail,
   String bridgePillar
) {
   public static final Map<String, Style> ALL = new LinkedHashMap<>();

   public record Mix(String block, double weight, double edge) {
   }

   private static Style.Mix m(String b, double w, double e) {
      return new Style.Mix(b, w, e);
   }

   public static Style get(String id) {
      Style s = ALL.get(id);
      return s != null ? s : ALL.values().iterator().next();
   }

   public static boolean exists(String id) {
      return ALL.containsKey(id);
   }

   /** Every block this style can place (same list as the Fabric mod and /netherpath blocks). */
   public Set<String> blocks() {
      Set<String> out = new LinkedHashSet<>();
      out.add(this.icon);
      for (Style.Mix mix : this.floor) {
         out.add(mix.block());
      }
      out.add(this.stair);
      out.add(this.rail);
      out.add(this.post);
      out.add(this.light);
      out.add(this.foundation);
      out.add(this.soil);
      out.addAll(this.plants);
      out.add(this.rock);
      out.add(this.accent);
      out.addAll(this.bridgeDeck);
      out.add(this.bridgeRail);
      out.add(this.bridgePillar);
      out.add("BLACKSTONE");
      out.add("GILDED_BLACKSTONE");
      out.add("BASALT");
      out.add("MAGMA_BLOCK");
      out.add("GLOWSTONE");
      out.add("BONE_BLOCK");
      out.add("CRYING_OBSIDIAN");
      out.add("OBSIDIAN");
      out.add("NETHERRACK");
      return out;
   }

   private static void add(Style s) {
      ALL.put(s.id(), s);
   }

   static {
      add(new Style(
         "nether_brick", "Nether Fortress", "NETHER_BRICKS",
         List.of(m("NETHER_BRICKS", 8.0, 0.0), m("CRACKED_NETHER_BRICKS", 2.5, 0.3), m("CHISELED_NETHER_BRICKS", 1.4, -0.5), m("RED_NETHER_BRICKS", 2.0, 0.4)),
         "NETHER_BRICK_STAIRS", "NETHER_BRICK_FENCE", "NETHER_BRICKS", "GLOWSTONE",
         "NETHERRACK", "CRIMSON_NYLIUM", List.of("CRIMSON_ROOTS", "NETHER_SPROUTS"),
         "NETHER_BRICKS", "CHISELED_NETHER_BRICKS",
         List.of("ruin", "lantern", "ruin", "rock"),
         List.of("NETHER_BRICKS", "CRACKED_NETHER_BRICKS", "RED_NETHER_BRICKS"),
         "NETHER_BRICK_FENCE", "NETHER_BRICKS"
      ));
      add(new Style(
         "crimson", "Crimson Grove", "CRIMSON_NYLIUM",
         List.of(m("CRIMSON_NYLIUM", 5.0, 0.3), m("NETHERRACK", 4.0, -0.2), m("CRIMSON_PLANKS", 1.6, -0.4), m("NETHER_WART_BLOCK", 0.8, 0.8)),
         "CRIMSON_STAIRS", "CRIMSON_FENCE", "CRIMSON_PLANKS", "SHROOMLIGHT",
         "NETHERRACK", "CRIMSON_NYLIUM", List.of("CRIMSON_ROOTS", "CRIMSON_FUNGUS", "NETHER_SPROUTS", "CRIMSON_ROOTS"),
         "NETHERRACK", "CRIMSON_STEM",
         List.of("fungus", "roots", "wart", "fungus", "rock"),
         List.of("CRIMSON_PLANKS", "CRIMSON_PLANKS", "NETHER_WART_BLOCK"),
         "CRIMSON_FENCE", "CRIMSON_STEM"
      ));
      add(new Style(
         "warped", "Warped Forest", "WARPED_NYLIUM",
         List.of(m("WARPED_NYLIUM", 5.0, 0.3), m("NETHERRACK", 4.0, -0.2), m("WARPED_PLANKS", 1.6, -0.4), m("WARPED_WART_BLOCK", 0.8, 0.8)),
         "WARPED_STAIRS", "WARPED_FENCE", "WARPED_PLANKS", "SOUL_LANTERN",
         "NETHERRACK", "WARPED_NYLIUM", List.of("WARPED_ROOTS", "WARPED_FUNGUS", "NETHER_SPROUTS", "WARPED_ROOTS"),
         "NETHERRACK", "WARPED_STEM",
         List.of("fungus", "roots", "wart", "fungus", "crystal"),
         List.of("WARPED_PLANKS", "WARPED_PLANKS", "WARPED_WART_BLOCK"),
         "WARPED_FENCE", "WARPED_STEM"
      ));
      add(new Style(
         "soul", "Soul Valley", "SOUL_SOIL",
         List.of(m("SOUL_SOIL", 6.0, -0.1), m("BASALT", 2.2, 0.2), m("SOUL_SAND", 1.8, 0.9), m("BONE_BLOCK", 0.7, -0.6)),
         "POLISHED_BLACKSTONE_STAIRS", "POLISHED_BLACKSTONE_WALL", "POLISHED_BLACKSTONE", "SOUL_LANTERN",
         "SOUL_SOIL", "SOUL_SOIL", List.of(),
         "BASALT", "BONE_BLOCK",
         List.of("bones", "rock", "bones", "crying", "lantern"),
         List.of("SOUL_SOIL", "BASALT", "POLISHED_BLACKSTONE"),
         "POLISHED_BLACKSTONE_WALL", "BASALT"
      ));
      add(new Style(
         "basalt", "Basalt Delta", "BASALT",
         List.of(m("BASALT", 6.0, 0.0), m("SMOOTH_BASALT", 2.5, -0.2), m("BLACKSTONE", 2.5, 0.3), m("POLISHED_BASALT", 1.5, -0.3)),
         "POLISHED_BLACKSTONE_STAIRS", "POLISHED_BLACKSTONE_WALL", "POLISHED_BLACKSTONE", "GLOWSTONE",
         "BASALT", "NETHERRACK", List.of(),
         "BASALT", "BLACKSTONE",
         List.of("basalt", "rock", "magma", "basalt", "crystal"),
         List.of("BASALT", "SMOOTH_BASALT", "BLACKSTONE"),
         "POLISHED_BLACKSTONE_WALL", "BASALT"
      ));
      add(new Style(
         "blackstone", "Blackstone Keep", "POLISHED_BLACKSTONE_BRICKS",
         List.of(
            m("POLISHED_BLACKSTONE_BRICKS", 5.0, -0.2), m("POLISHED_BLACKSTONE", 2.5, -0.3),
            m("CHISELED_POLISHED_BLACKSTONE", 1.0, -0.5), m("CRACKED_POLISHED_BLACKSTONE_BRICKS", 1.5, 0.2),
            m("BLACKSTONE", 3.0, 0.5), m("GILDED_BLACKSTONE", 0.9, 0.8)
         ),
         "POLISHED_BLACKSTONE_BRICK_STAIRS", "POLISHED_BLACKSTONE_BRICK_WALL", "POLISHED_BLACKSTONE_BRICKS", "SOUL_LANTERN",
         "BLACKSTONE", "CRIMSON_NYLIUM", List.of("CRIMSON_ROOTS"),
         "BLACKSTONE", "POLISHED_BLACKSTONE",
         List.of("ruin", "crying", "rock", "ruin", "gilded"),
         List.of("POLISHED_BLACKSTONE_BRICKS", "BLACKSTONE", "CHISELED_POLISHED_BLACKSTONE"),
         "POLISHED_BLACKSTONE_BRICK_WALL", "BLACKSTONE"
      ));
      add(new Style(
         "bastion", "Bastion Vault", "GOLD_BLOCK",
         List.of(
            m("POLISHED_BLACKSTONE_BRICKS", 5.0, -0.2), m("CRACKED_POLISHED_BLACKSTONE_BRICKS", 1.6, 0.2),
            m("CHISELED_POLISHED_BLACKSTONE", 1.2, -0.5), m("GILDED_BLACKSTONE", 1.8, 0.6),
            m("ANCIENT_DEBRIS", 0.5, -0.7), m("GOLD_BLOCK", 0.25, -0.8)
         ),
         "POLISHED_BLACKSTONE_BRICK_STAIRS", "POLISHED_BLACKSTONE_BRICK_WALL", "POLISHED_BLACKSTONE_BRICKS", "SOUL_LANTERN",
         "BLACKSTONE", "CRIMSON_NYLIUM", List.of("CRIMSON_ROOTS"),
         "GILDED_BLACKSTONE", "POLISHED_BLACKSTONE_BRICKS",
         List.of("gilded", "ruin", "crying", "rock", "lantern"),
         List.of("POLISHED_BLACKSTONE_BRICKS", "GILDED_BLACKSTONE", "BLACKSTONE"),
         "POLISHED_BLACKSTONE_BRICK_WALL", "POLISHED_BLACKSTONE_BRICKS"
      ));
      add(new Style(
         "bridge", "Obsidian Crossing", "CRYING_OBSIDIAN",
         List.of(m("OBSIDIAN", 5.0, -0.1), m("CRYING_OBSIDIAN", 2.0, 0.6), m("POLISHED_BLACKSTONE_BRICKS", 2.4, -0.3), m("BLACKSTONE", 1.6, 0.3)),
         "POLISHED_BLACKSTONE_BRICK_STAIRS", "POLISHED_BLACKSTONE_WALL", "POLISHED_BLACKSTONE", "GLOWSTONE",
         "OBSIDIAN", "CRIMSON_NYLIUM", List.of(),
         "OBSIDIAN", "CRYING_OBSIDIAN",
         List.of("crying", "crystal", "crying", "rock", "lantern"),
         List.of("OBSIDIAN", "CRYING_OBSIDIAN", "BLACKSTONE"),
         "POLISHED_BLACKSTONE_WALL", "OBSIDIAN"
      ));
      add(new Style(
         "quartz", "Quartz Quarry", "NETHER_QUARTZ_ORE",
         List.of(
            m("NETHERRACK", 4.0, 0.3), m("NETHER_QUARTZ_ORE", 3.0, 0.2), m("NETHER_GOLD_ORE", 1.2, 0.5),
            m("SMOOTH_QUARTZ", 2.2, -0.3), m("QUARTZ_BRICKS", 1.4, -0.4), m("POLISHED_BLACKSTONE", 1.5, 0.6)
         ),
         "SMOOTH_QUARTZ_STAIRS", "POLISHED_BLACKSTONE_WALL", "SMOOTH_QUARTZ", "GLOWSTONE",
         "NETHERRACK", "NETHERRACK", List.of(),
         "NETHERRACK", "QUARTZ_BLOCK",
         List.of("crystal", "rock", "ruin", "gilded", "lantern"),
         List.of("SMOOTH_QUARTZ", "QUARTZ_BRICKS", "POLISHED_BLACKSTONE"),
         "POLISHED_BLACKSTONE_WALL", "QUARTZ_BLOCK"
      ));
   }

   public static List<String> names() {
      return new ArrayList<>(ALL.keySet());
   }
}
