package com.yucareux.alpineclimate.climate;

import com.yucareux.alpineclimate.config.AlpineConfig;

/**
 * Computes the current snow line Y given a continuous year fraction.
 *
 * The four configured snow-line altitudes are the values at the seasonal
 * midpoints. We treat the year as a cycle and linearly interpolate between
 * neighbouring midpoints, so transitions are smooth rather than stepwise.
 *
 * Season midpoints in cycle fraction:
 *   spring  -> 0.125
 *   summer  -> 0.375
 *   autumn  -> 0.625
 *   winter  -> 0.875
 *
 * (Spring runs 0.0–0.25, summer 0.25–0.50, etc. so midpoint of spring is 0.125.)
 *
 * "Snow line" here = the lowest Y at which a column's surface should be snowy.
 * Higher Y = less snow because the line is up the mountain; lower Y = more
 * snow because the line has descended into the valley. So winter has the
 * LOWEST snow line, summer has the HIGHEST.
 */
public final class SnowLineCalculator {

   private static final double SPRING = 0.125;
   private static final double SUMMER = 0.375;
   private static final double AUTUMN = 0.625;
   private static final double WINTER = 0.875;

   /**
    * @param yearFraction position in the seasonal cycle in [0, 1). 0 is the start
    *                     of spring, 0.25 the start of summer, etc.
    */
   public static int currentSnowLine(double yearFraction) {
      double t = ((yearFraction % 1.0) + 1.0) % 1.0;

      int sp = AlpineConfig.COMMON.snowLineSpring.get();
      int su = AlpineConfig.COMMON.snowLineSummer.get();
      int au = AlpineConfig.COMMON.snowLineAutumn.get();
      int wi = AlpineConfig.COMMON.snowLineWinter.get();

      // Pick the surrounding midpoints and lerp.
      if (t < SPRING) {
         // Wrap from winter back to spring (across t=0).
         double span = 1.0 - WINTER + SPRING;          // 0.25
         double progress = (t + (1.0 - WINTER)) / span; // 0..1 across the wrap
         return lerp(wi, sp, progress);
      } else if (t < SUMMER) {
         double span = SUMMER - SPRING;
         double progress = (t - SPRING) / span;
         return lerp(sp, su, progress);
      } else if (t < AUTUMN) {
         double span = AUTUMN - SUMMER;
         double progress = (t - SUMMER) / span;
         return lerp(su, au, progress);
      } else if (t < WINTER) {
         double span = WINTER - AUTUMN;
         double progress = (t - AUTUMN) / span;
         return lerp(au, wi, progress);
      } else {
         // Wrap from winter back to spring.
         double span = 1.0 - WINTER + SPRING;
         double progress = (t - WINTER) / span;
         return lerp(wi, sp, progress);
      }
   }

   public static int permanentSnowLine() {
      return AlpineConfig.COMMON.permanentSnowLine.get();
   }

   private static int lerp(int from, int to, double t) {
      return (int) Math.round(from + (to - from) * t);
   }

   private SnowLineCalculator() {
   }
}
