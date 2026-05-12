package com.yucareux.alpineclimate.integration;

import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * Reads the current year fraction from Serene Seasons when present.
 * Falls back to a vanilla day-counter cycle when SS is absent.
 *
 * Accessed via reflection so the mod still loads (without seasonal behavior)
 * when SS isn't installed. We could have done this with a hard compile-time
 * dep, but the optional path keeps the mod usable in non-seasonal packs.
 */
public final class SeasonsCompat {

   private static final boolean SS_LOADED = ModList.get() != null && ModList.get().isLoaded("sereneseasons");
   private static volatile boolean reflectionFailed = false;

   /**
    * Returns the current year fraction in [0, 1). 0.0 = start of spring.
    */
   public static double getYearFraction(Level level) {
      if (SS_LOADED && !reflectionFailed) {
         Double fraction = readFromSereneSeasons(level);
         if (fraction != null) {
            return fraction;
         }
      }
      return vanillaFallback(level);
   }

   private static Double readFromSereneSeasons(Level level) {
      try {
         Class<?> helper = Class.forName("sereneseasons.api.season.SeasonHelper");
         Object state = helper.getMethod("getSeasonState", Level.class).invoke(null, level);
         if (state == null) return null;
         int ticks = (int) state.getClass().getMethod("getSeasonCycleTicks").invoke(state);
         int cycle = (int) state.getClass().getMethod("getCycleDuration").invoke(state);
         if (cycle <= 0) return null;
         return (double) ticks / (double) cycle;
      } catch (ClassNotFoundException ignored) {
         reflectionFailed = true;
         return null;
      } catch (ReflectiveOperationException e) {
         reflectionFailed = true;
         return null;
      }
   }

   /**
    * Without Serene Seasons we cycle through a 96-game-day "year" so the mod
    * still produces something visible (high-altitude snow waxes and wanes).
    */
   private static double vanillaFallback(Level level) {
      long dayLength = 24000L;
      long yearLength = dayLength * 96L;
      long t = level.getDayTime();
      return (double) (((t % yearLength) + yearLength) % yearLength) / (double) yearLength;
   }

   public static boolean isLoaded() {
      return SS_LOADED;
   }

   private SeasonsCompat() {
   }
}
