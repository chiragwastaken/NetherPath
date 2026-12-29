package net.netherpath.plan;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;

/**
 * The smoothed 1-block-spaced line a path follows. Coordinates are block centres
 * (x + 0.5, z + 0.5); y is the height the player aimed at along the line.
 */
public final class Spine {
   public static final int MAX_LEN = 420;

   public final double[] x;
   public final double[] y;
   public final double[] z;
   public final int n;

   private Spine(double[] x, double[] y, double[] z) {
      this.x = x;
      this.y = y;
      this.z = z;
      this.n = x.length;
   }

   public record Point(double x, double y, double z) {
   }

   private static double rnd(long seed, int i, int salt) {
      long h = seed ^ salt * 0x9E3779B97F4A7C15L ^ (long)i * 0xBF58476D1CE4E5B9L;
      h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
      h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
      h ^= h >>> 31;
      return (h >>> 11) * 0x1.0p-53;
   }

   /** Returns null when the points are too close together or the path is too long. */
   public static Spine of(List<Point> pts, int curves, long seed) {
      if (pts == null || pts.size() < 2) {
         return null;
      }

      int segs = pts.size() - 1;
      ArrayList<double[]> dense = new ArrayList<>();
      double amount = Math.clamp(curves, 0, 100) / 100.0;

      for (int i = 0; i < segs; i++) {
         Spine.Point a = pts.get(i);
         Spine.Point b = pts.get(i + 1);
         double dx = b.x() - a.x();
         double dz = b.z() - a.z();
         double len = Math.hypot(dx, dz);
         if (len < 1.0E-4) {
            continue;
         }

         double nx = -dz / len;
         double nz = dx / len;
         double amp = amount * Math.min(3.2, 0.5 + len / 22.0);
         if (len < 8.0) {
            amp *= len / 8.0;
         }

         double s1 = rnd(seed, i, 11) * 2.0 - 1.0;
         double s2 = rnd(seed, i, 23) * 2.0 - 1.0;
         double ph = rnd(seed, i, 37) * Math.PI * 2.0;
         int steps = Math.max(2, (int)Math.ceil(len / 0.5));
         boolean last = i == segs - 1;

         for (int s = 0; s < steps + (last ? 1 : 0); s++) {
            double t = s / (double)steps;
            double env = Math.sin(Math.PI * t);
            double off = amp * env * (s1 * 0.75 + s2 * 0.55 * Math.sin(2.0 * Math.PI * t + ph) + 0.25 * Math.sin(4.0 * Math.PI * t + ph));
            dense.add(new double[]{
               a.x() + dx * t + nx * off,
               a.z() + dz * t + nz * off,
               a.y() + (b.y() - a.y()) * t
            });
         }
      }

      int m = dense.size();
      if (m < 3) {
         return null;
      }

      double[] px = new double[m];
      double[] pz = new double[m];
      double[] py = new double[m];
      for (int i = 0; i < m; i++) {
         double[] d = dense.get(i);
         px[i] = d[0];
         pz[i] = d[1];
         py[i] = d[2];
      }

      // Round off the corners between control points without moving the ends.
      for (int pass = 0; pass < 2; pass++) {
         double[] nx = px.clone();
         double[] nz = pz.clone();
         int r = 7;
         for (int i = 3; i < m - 3; i++) {
            double sx = 0.0;
            double sz = 0.0;
            int count = 0;
            int lo = Math.max(0, i - r);
            int hi = Math.min(m - 1, i + r);
            for (int k = lo; k <= hi; k++) {
               sx += px[k];
               sz += pz[k];
               count++;
            }
            nx[i] = sx / count;
            nz[i] = sz / count;
         }
         px = nx;
         pz = nz;
      }

      // Lightly smooth the height the player aimed at.
      double[] ny = py.clone();
      for (int i = 2; i < m - 2; i++) {
         double sum = 0.0;
         for (int k = -2; k <= 2; k++) {
            sum += py[i + k];
         }
         ny[i] = sum / 5.0;
      }
      py = ny;

      double[] cum = new double[m];
      for (int i = 1; i < m; i++) {
         cum[i] = cum[i - 1] + Math.hypot(px[i] - px[i - 1], pz[i] - pz[i - 1]);
      }

      double total = cum[m - 1];
      if (total < 1.5 || total > MAX_LEN + 0.5) {
         return null;
      }

      int count = Math.min(MAX_LEN, (int)Math.floor(total) + 1);
      double[] ox = new double[count];
      double[] oy = new double[count];
      double[] oz = new double[count];
      int k = 1;
      for (int i = 0; i < count; i++) {
         double want = Math.min(total, i * (total / Math.max(1, count - 1)));
         while (k < m - 1 && cum[k] < want) {
            k++;
         }
         double span = cum[k] - cum[k - 1];
         double t = span <= 1.0E-9 ? 0.0 : (want - cum[k - 1]) / span;
         ox[i] = px[k - 1] + (px[k] - px[k - 1]) * t;
         oz[i] = pz[k - 1] + (pz[k] - pz[k - 1]) * t;
         oy[i] = py[k - 1] + (py[k] - py[k - 1]) * t;
      }

      return new Spine(ox, oy, oz);
   }

   public void write(FriendlyByteBuf buf) {
      buf.writeVarInt(this.n);
      for (int i = 0; i < this.n; i++) {
         buf.writeDouble(this.x[i]);
         buf.writeDouble(this.y[i]);
         buf.writeDouble(this.z[i]);
      }
   }

   public static Spine read(FriendlyByteBuf buf) {
      int n = buf.readVarInt();
      if (n < 2 || n > MAX_LEN + 8) {
         throw new IllegalArgumentException("Bad spine length " + n);
      }
      double[] x = new double[n];
      double[] y = new double[n];
      double[] z = new double[n];
      for (int i = 0; i < n; i++) {
         x[i] = buf.readDouble();
         y[i] = buf.readDouble();
         z[i] = buf.readDouble();
      }
      return new Spine(x, y, z);
   }
}
