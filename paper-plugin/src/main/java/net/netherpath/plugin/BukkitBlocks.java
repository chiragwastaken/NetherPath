package net.netherpath.plugin;

import net.netherpath.plugin.core.Block;
import net.netherpath.plugin.core.Facing;
import net.netherpath.plugin.core.WorldAccess;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;

/** Glue between the pure-Java planner and Bukkit worlds / block data. */
public final class BukkitBlocks {
   private BukkitBlocks() {
   }

   public static WorldAccess access(World world) {
      return new WorldAccess() {
         @Override
         public Block get(int x, int y, int z) {
            org.bukkit.block.Block b = world.getBlockAt(x, y, z);
            Material type = b.getType();
            Facing facing = null;
            if (type.name().endsWith("_STAIRS")) {
               BlockData data = b.getBlockData();
               if (data instanceof Directional dir) {
                  facing = facingOf(dir.getFacing());
               }
            }
            return new Block(type.name(), facing);
         }

         @Override
         public int minY() {
            return world.getMinHeight();
         }

         @Override
         public int maxY() {
            return world.getMaxHeight() - 1;
         }
      };
   }

   public static Facing facingOf(BlockFace face) {
      return switch (face) {
         case NORTH -> Facing.N;
         case EAST -> Facing.E;
         case SOUTH -> Facing.S;
         case WEST -> Facing.W;
         default -> null;
      };
   }

   public static BlockFace faceOf(Facing facing) {
      return switch (facing) {
         case N -> BlockFace.NORTH;
         case E -> BlockFace.EAST;
         case S -> BlockFace.SOUTH;
         case W -> BlockFace.WEST;
      };
   }

   public static BlockData data(Block block) {
      Material material = Material.matchMaterial(block.id());
      if (material == null || !material.isBlock()) {
         throw new IllegalArgumentException("No such block: " + block.id());
      }
      BlockData data = material.createBlockData();
      if (block.facing() != null && data instanceof Directional dir) {
         dir.setFacing(faceOf(block.facing()));
      }
      return data;
   }

   public static Material material(Block block) {
      Material material = Material.matchMaterial(block.id());
      if (material == null) {
         throw new IllegalArgumentException("No such material: " + block.id());
      }
      return material;
   }
}
