package net.netherpath.plugin.core;

/** A Bukkit Material name plus optional stair facing. No Bukkit classes here so the planner is unit-testable. */
public record Block(String id, Facing facing) {
   public static Block of(String id) {
      return new Block(id, null);
   }

   public static Block stair(String id, Facing facing) {
      return new Block(id, facing);
   }
}
