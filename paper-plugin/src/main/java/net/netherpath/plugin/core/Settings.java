package net.netherpath.plugin.core;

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
      width = MathUtil.clamp(width, 1, MAX_WIDTH);
      decor = MathUtil.clamp(decor, 0, 100);
      wild = MathUtil.clamp(wild, 0, 100);
      lights = MathUtil.clamp(lights, 0, 100);
      bridge = bridge == null ? Bridge.AUTO : bridge;
   }

   public static Settings defaults() {
      return new Settings("nether_brick", 4, 50, 60, 40, Bridge.AUTO, true, true, 1L);
   }

   public Settings withStyle(String v) {
      return new Settings(v, this.width, this.decor, this.wild, this.lights, this.bridge, this.tunnel, this.join, this.seed);
   }

   public Settings withWidth(int v) {
      return new Settings(this.style, v, this.decor, this.wild, this.lights, this.bridge, this.tunnel, this.join, this.seed);
   }

   public Settings withDecor(int v) {
      return new Settings(this.style, this.width, v, this.wild, this.lights, this.bridge, this.tunnel, this.join, this.seed);
   }

   public Settings withWild(int v) {
      return new Settings(this.style, this.width, this.decor, v, this.lights, this.bridge, this.tunnel, this.join, this.seed);
   }

   public Settings withLights(int v) {
      return new Settings(this.style, this.width, this.decor, this.wild, v, this.bridge, this.tunnel, this.join, this.seed);
   }

   public Settings withBridge(Bridge b) {
      return new Settings(this.style, this.width, this.decor, this.wild, this.lights, b, this.tunnel, this.join, this.seed);
   }

   public Settings withTunnel(boolean b) {
      return new Settings(this.style, this.width, this.decor, this.wild, this.lights, this.bridge, b, this.join, this.seed);
   }

   public Settings withJoin(boolean b) {
      return new Settings(this.style, this.width, this.decor, this.wild, this.lights, this.bridge, this.tunnel, b, this.seed);
   }

   public Settings withSeed(long s) {
      return new Settings(this.style, this.width, this.decor, this.wild, this.lights, this.bridge, this.tunnel, this.join, s);
   }
}
