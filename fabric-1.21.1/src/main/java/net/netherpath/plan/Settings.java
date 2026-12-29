package net.netherpath.plan;

public record Settings(
   String style,
   int width,
   int decor,
   int wild,
   int lights,
   Bridge bridge,
   boolean tunnel,
   boolean join,
   long seed
) {
   public static final int MAX_WIDTH = 9;

   public Settings {
      style = style == null ? "nether_brick" : style;
      width = Math.clamp(width, 1, MAX_WIDTH);
      decor = Math.clamp(decor, 0, 100);
      wild = Math.clamp(wild, 0, 100);
      lights = Math.clamp(lights, 0, 100);
      bridge = bridge == null ? Bridge.AUTO : bridge;
   }

   public Settings withStyle(String id) {
      return new Settings(id, width, decor, wild, lights, bridge, tunnel, join, seed);
   }

   public Settings withWidth(int v) {
      return new Settings(style, v, decor, wild, lights, bridge, tunnel, join, seed);
   }

   public Settings withDecor(int v) {
      return new Settings(style, width, v, wild, lights, bridge, tunnel, join, seed);
   }

   public Settings withWild(int v) {
      return new Settings(style, width, decor, v, lights, bridge, tunnel, join, seed);
   }

   public Settings withLights(int v) {
      return new Settings(style, width, decor, wild, v, bridge, tunnel, join, seed);
   }

   public Settings withBridge(Bridge b) {
      return new Settings(style, width, decor, wild, lights, b, tunnel, join, seed);
   }

   public Settings withTunnel(boolean b) {
      return new Settings(style, width, decor, wild, lights, bridge, b, join, seed);
   }

   public Settings withJoin(boolean b) {
      return new Settings(style, width, decor, wild, lights, bridge, tunnel, b, seed);
   }

   public Settings withSeed(long s) {
      return new Settings(style, width, decor, wild, lights, bridge, tunnel, join, s);
   }
}
