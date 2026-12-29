package net.netherpath.plugin.core;

/** How a path crosses lava or a deep gap. */
public enum Bridge {
   AUTO("auto", "auto"),
   NETHER_BRICK("nether_brick", "nether brick arch"),
   BLACKSTONE("blackstone", "blackstone beam"),
   OBSIDIAN("obsidian", "obsidian deck"),
   BOARDWALK("boardwalk", "plank boardwalk");

   public final String id;
   public final String label;

   Bridge(String id, String label) {
      this.id = id;
      this.label = label;
   }

   public static Bridge get(int i) {
      return values()[Math.floorMod(i, values().length)];
   }

   public static Bridge byId(String id) {
      if (id != null) {
         for (Bridge b : values()) {
            if (b.id.equalsIgnoreCase(id)) {
               return b;
            }
         }
      }
      return null;
   }
}
