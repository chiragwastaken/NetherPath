package net.netherpath.plan;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** A Nether path look: floor palette, stairs, rail, light, decorations and bridge palette. */
public record Style(
   String id,
   String name,
   Block icon,
   List<Style.Mix> floor,
   Block stair,
   Block rail,
   Block post,
   Block light,
   Block foundation,
   Block soil,
   List<Block> plants,
   Block rock,
   Block accent,
   List<String> decor,
   List<Block> bridgeDeck,
   Block bridgeRail,
   Block bridgePillar
) {
   public static final Map<String, Style> ALL = new LinkedHashMap<>();

   public record Mix(Block block, double weight, double edge) {
   }

   private static Style.Mix m(Block b, double w, double e) {
      return new Style.Mix(b, w, e);
   }

   public static Style get(String id) {
      Style s = ALL.get(id);
      return s != null ? s : ALL.values().iterator().next();
   }

   public static boolean exists(String id) {
      return ALL.containsKey(id);
   }

   /** Every block this style can place, in a stable readable order. */
   public Set<Block> blocks() {
      Set<Block> out = new LinkedHashSet<>();
      out.add(this.icon);
      for (Style.Mix mix : this.floor) {
         out.add(mix.block);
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
      // Room for every decoration kind (rocks, magma, crystal, gilded, crying, bones, ruins, lanterns).
      out.add(Blocks.BLACKSTONE);
      out.add(Blocks.GILDED_BLACKSTONE);
      out.add(Blocks.BASALT);
      out.add(Blocks.MAGMA_BLOCK);
      out.add(Blocks.GLOWSTONE);
      out.add(Blocks.BONE_BLOCK);
      out.add(Blocks.CRYING_OBSIDIAN);
      out.add(Blocks.OBSIDIAN);
      out.add(Blocks.NETHERRACK);
      return out;
   }

   private static void add(Style s) {
      ALL.put(s.id, s);
   }

   static {
      add(new Style(
         "nether_brick", "Nether Fortress", Blocks.NETHER_BRICKS,
         List.of(
            m(Blocks.NETHER_BRICKS, 8.0, 0.0),
            m(Blocks.CRACKED_NETHER_BRICKS, 2.5, 0.3),
            m(Blocks.CHISELED_NETHER_BRICKS, 1.4, -0.5),
            m(Blocks.RED_NETHER_BRICKS, 2.0, 0.4)
         ),
         Blocks.NETHER_BRICK_STAIRS, Blocks.NETHER_BRICK_FENCE, Blocks.NETHER_BRICKS, Blocks.GLOWSTONE,
         Blocks.NETHERRACK, Blocks.CRIMSON_NYLIUM, List.of(Blocks.CRIMSON_ROOTS, Blocks.NETHER_SPROUTS),
         Blocks.NETHER_BRICKS, Blocks.CHISELED_NETHER_BRICKS,
         List.of("ruin", "lantern", "ruin", "rock"),
         List.of(Blocks.NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS, Blocks.RED_NETHER_BRICKS),
         Blocks.NETHER_BRICK_FENCE, Blocks.NETHER_BRICKS
      ));
      add(new Style(
         "crimson", "Crimson Grove", Blocks.CRIMSON_NYLIUM,
         List.of(
            m(Blocks.CRIMSON_NYLIUM, 5.0, 0.3),
            m(Blocks.NETHERRACK, 4.0, -0.2),
            m(Blocks.CRIMSON_PLANKS, 1.6, -0.4),
            m(Blocks.NETHER_WART_BLOCK, 0.8, 0.8)
         ),
         Blocks.CRIMSON_STAIRS, Blocks.CRIMSON_FENCE, Blocks.CRIMSON_PLANKS, Blocks.SHROOMLIGHT,
         Blocks.NETHERRACK, Blocks.CRIMSON_NYLIUM,
         List.of(Blocks.CRIMSON_ROOTS, Blocks.CRIMSON_FUNGUS, Blocks.NETHER_SPROUTS, Blocks.CRIMSON_ROOTS),
         Blocks.NETHERRACK, Blocks.CRIMSON_STEM,
         List.of("fungus", "roots", "wart", "fungus", "rock"),
         List.of(Blocks.CRIMSON_PLANKS, Blocks.CRIMSON_PLANKS, Blocks.NETHER_WART_BLOCK),
         Blocks.CRIMSON_FENCE, Blocks.CRIMSON_STEM
      ));
      add(new Style(
         "warped", "Warped Forest", Blocks.WARPED_NYLIUM,
         List.of(
            m(Blocks.WARPED_NYLIUM, 5.0, 0.3),
            m(Blocks.NETHERRACK, 4.0, -0.2),
            m(Blocks.WARPED_PLANKS, 1.6, -0.4),
            m(Blocks.WARPED_WART_BLOCK, 0.8, 0.8)
         ),
         Blocks.WARPED_STAIRS, Blocks.WARPED_FENCE, Blocks.WARPED_PLANKS, Blocks.SOUL_LANTERN,
         Blocks.NETHERRACK, Blocks.WARPED_NYLIUM,
         List.of(Blocks.WARPED_ROOTS, Blocks.WARPED_FUNGUS, Blocks.NETHER_SPROUTS, Blocks.WARPED_ROOTS),
         Blocks.NETHERRACK, Blocks.WARPED_STEM,
         List.of("fungus", "roots", "wart", "fungus", "crystal"),
         List.of(Blocks.WARPED_PLANKS, Blocks.WARPED_PLANKS, Blocks.WARPED_WART_BLOCK),
         Blocks.WARPED_FENCE, Blocks.WARPED_STEM
      ));
      add(new Style(
         "soul", "Soul Valley", Blocks.SOUL_SOIL,
         List.of(
            m(Blocks.SOUL_SOIL, 6.0, -0.1),
            m(Blocks.BASALT, 2.2, 0.2),
            m(Blocks.SOUL_SAND, 1.8, 0.9),
            m(Blocks.BONE_BLOCK, 0.7, -0.6)
         ),
         Blocks.POLISHED_BLACKSTONE_STAIRS, Blocks.POLISHED_BLACKSTONE_WALL, Blocks.POLISHED_BLACKSTONE, Blocks.SOUL_LANTERN,
         Blocks.SOUL_SOIL, Blocks.SOUL_SOIL, List.of(),
         Blocks.BASALT, Blocks.BONE_BLOCK,
         List.of("bones", "rock", "bones", "crying", "lantern"),
         List.of(Blocks.SOUL_SOIL, Blocks.BASALT, Blocks.POLISHED_BLACKSTONE),
         Blocks.POLISHED_BLACKSTONE_WALL, Blocks.BASALT
      ));
      add(new Style(
         "basalt", "Basalt Delta", Blocks.BASALT,
         List.of(
            m(Blocks.BASALT, 6.0, 0.0),
            m(Blocks.SMOOTH_BASALT, 2.5, -0.2),
            m(Blocks.BLACKSTONE, 2.5, 0.3),
            m(Blocks.POLISHED_BASALT, 1.5, -0.3)
         ),
         Blocks.POLISHED_BLACKSTONE_STAIRS, Blocks.POLISHED_BLACKSTONE_WALL, Blocks.POLISHED_BLACKSTONE, Blocks.GLOWSTONE,
         Blocks.BASALT, Blocks.NETHERRACK, List.of(),
         Blocks.BASALT, Blocks.BLACKSTONE,
         List.of("basalt", "rock", "magma", "basalt", "crystal"),
         List.of(Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE),
         Blocks.POLISHED_BLACKSTONE_WALL, Blocks.BASALT
      ));
      add(new Style(
         "blackstone", "Blackstone Keep", Blocks.POLISHED_BLACKSTONE_BRICKS,
         List.of(
            m(Blocks.POLISHED_BLACKSTONE_BRICKS, 5.0, -0.2),
            m(Blocks.POLISHED_BLACKSTONE, 2.5, -0.3),
            m(Blocks.CHISELED_POLISHED_BLACKSTONE, 1.0, -0.5),
            m(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, 1.5, 0.2),
            m(Blocks.BLACKSTONE, 3.0, 0.5),
            m(Blocks.GILDED_BLACKSTONE, 0.9, 0.8)
         ),
         Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_WALL, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.SOUL_LANTERN,
         Blocks.BLACKSTONE, Blocks.CRIMSON_NYLIUM, List.of(Blocks.CRIMSON_ROOTS),
         Blocks.BLACKSTONE, Blocks.POLISHED_BLACKSTONE,
         List.of("ruin", "crying", "rock", "ruin", "gilded"),
         List.of(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE, Blocks.CHISELED_POLISHED_BLACKSTONE),
         Blocks.POLISHED_BLACKSTONE_BRICK_WALL, Blocks.BLACKSTONE
      ));
      add(new Style(
         "bastion", "Bastion Vault", Blocks.GOLD_BLOCK,
         List.of(
            m(Blocks.POLISHED_BLACKSTONE_BRICKS, 5.0, -0.2),
            m(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, 1.6, 0.2),
            m(Blocks.CHISELED_POLISHED_BLACKSTONE, 1.2, -0.5),
            m(Blocks.GILDED_BLACKSTONE, 1.8, 0.6),
            m(Blocks.ANCIENT_DEBRIS, 0.5, -0.7),
            m(Blocks.GOLD_BLOCK, 0.25, -0.8)
         ),
         Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_WALL, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.SOUL_LANTERN,
         Blocks.BLACKSTONE, Blocks.CRIMSON_NYLIUM, List.of(Blocks.CRIMSON_ROOTS),
         Blocks.GILDED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS,
         List.of("gilded", "ruin", "crying", "rock", "lantern"),
         List.of(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.GILDED_BLACKSTONE, Blocks.BLACKSTONE),
         Blocks.POLISHED_BLACKSTONE_BRICK_WALL, Blocks.POLISHED_BLACKSTONE_BRICKS
      ));
      add(new Style(
         "bridge", "Obsidian Crossing", Blocks.CRYING_OBSIDIAN,
         List.of(
            m(Blocks.OBSIDIAN, 5.0, -0.1),
            m(Blocks.CRYING_OBSIDIAN, 2.0, 0.6),
            m(Blocks.POLISHED_BLACKSTONE_BRICKS, 2.4, -0.3),
            m(Blocks.BLACKSTONE, 1.6, 0.3)
         ),
         Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_WALL, Blocks.POLISHED_BLACKSTONE, Blocks.GLOWSTONE,
         Blocks.OBSIDIAN, Blocks.CRIMSON_NYLIUM, List.of(),
         Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN,
         List.of("crying", "crystal", "crying", "rock", "lantern"),
         List.of(Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN, Blocks.BLACKSTONE),
         Blocks.POLISHED_BLACKSTONE_WALL, Blocks.OBSIDIAN
      ));
      add(new Style(
         "quartz", "Quartz Quarry", Blocks.NETHER_QUARTZ_ORE,
         List.of(
            m(Blocks.NETHERRACK, 4.0, 0.3),
            m(Blocks.NETHER_QUARTZ_ORE, 3.0, 0.2),
            m(Blocks.NETHER_GOLD_ORE, 1.2, 0.5),
            m(Blocks.SMOOTH_QUARTZ, 2.2, -0.3),
            m(Blocks.QUARTZ_BRICKS, 1.4, -0.4),
            m(Blocks.POLISHED_BLACKSTONE, 1.5, 0.6)
         ),
         Blocks.SMOOTH_QUARTZ_STAIRS, Blocks.POLISHED_BLACKSTONE_WALL, Blocks.SMOOTH_QUARTZ, Blocks.GLOWSTONE,
         Blocks.NETHERRACK, Blocks.NETHERRACK, List.of(),
         Blocks.NETHERRACK, Blocks.QUARTZ_BLOCK,
         List.of("crystal", "rock", "ruin", "gilded", "lantern"),
         List.of(Blocks.SMOOTH_QUARTZ, Blocks.QUARTZ_BRICKS, Blocks.POLISHED_BLACKSTONE),
         Blocks.POLISHED_BLACKSTONE_WALL, Blocks.QUARTZ_BLOCK
      ));
   }

   public static List<String> names() {
      List<String> out = new ArrayList<>();
      for (Style s : ALL.values()) {
         out.add(s.id);
      }
      return out;
   }
}
