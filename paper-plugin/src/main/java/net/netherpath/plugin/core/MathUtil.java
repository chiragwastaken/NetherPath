package net.netherpath.plugin.core;

/** Math.clamp is Java 21+; the plugin targets Java 17 so servers on 1.20.x can run it. */
public final class MathUtil {
   private MathUtil() {
   }

   public static int clamp(int v, int min, int max) {
      return v < min ? min : Math.min(v, max);
   }

   public static double clamp(double v, double min, double max) {
      return v < min ? min : Math.min(v, max);
   }
}
