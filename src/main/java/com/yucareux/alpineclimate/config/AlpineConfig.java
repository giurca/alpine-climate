package com.yucareux.alpineclimate.config;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server-side configuration for Tellus Alpine Climate.
 *
 * Default snow lines are chosen for a Lauterbrunnen-style real-Earth pack with
 * world_scale=1.0 and height_offset=64 (sea level at y=64). Adjust if your pack
 * uses different scaling.
 *
 * Snow-line semantics: at the chosen season fraction, everything at or above
 * the corresponding Y level should be snowy. The intermediate snow line is
 * interpolated linearly between the four cardinal points (spring, summer,
 * autumn, winter), measured in season cycle fraction [0.0, 1.0).
 */
public final class AlpineConfig {

   public static final ModConfigSpec SPEC;
   public static final Common COMMON;

   static {
      ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
      COMMON = new Common(builder);
      SPEC = builder.build();
   }

   public static final class Common {
      // --- Snow lines per season ---
      public final ModConfigSpec.IntValue snowLineSpring;
      public final ModConfigSpec.IntValue snowLineSummer;
      public final ModConfigSpec.IntValue snowLineAutumn;
      public final ModConfigSpec.IntValue snowLineWinter;

      // Above this Y, snow is permanent regardless of season.
      public final ModConfigSpec.IntValue permanentSnowLine;

      // --- Placement budget ---
      public final ModConfigSpec.IntValue tickIntervalSeconds;
      public final ModConfigSpec.IntValue maxChunksPerPass;

      // --- Biome control ---
      public final ModConfigSpec.BooleanValue skipDesertBiomes;
      public final ModConfigSpec.ConfigValue<List<? extends String>> biomeBlacklist;

      // --- TAN integration ---
      public final ModConfigSpec.BooleanValue enableTemperatureModifier;
      public final ModConfigSpec.IntValue temperatureNeutralBaselineY;
      public final ModConfigSpec.IntValue blocksPerTemperatureStep;

      // --- General toggles ---
      public final ModConfigSpec.BooleanValue enableSnowPlacement;
      public final ModConfigSpec.BooleanValue removeSnowBelowLine;

      Common(ModConfigSpec.Builder b) {
         b.comment("Snow line altitudes per season. Snow is placed at every column with surface "
            + "Y >= this value. Interpolated linearly between seasons.").push("snow_lines");

         this.snowLineSpring = b.comment("Snow line during mid-spring. Default 700 = high meadows.")
            .defineInRange("spring", 700, -2048, 2048);
         this.snowLineSummer = b.comment("Snow line during mid-summer. Default 1500 = effectively only "
            + "permanent zone is snowy.").defineInRange("summer", 1500, -2048, 2048);
         this.snowLineAutumn = b.comment("Snow line during mid-autumn. Default 950 = mountain shoulders.")
            .defineInRange("autumn", 950, -2048, 2048);
         this.snowLineWinter = b.comment("Snow line during mid-winter. Default 200 = deep into valley floor.")
            .defineInRange("winter", 200, -2048, 2048);
         this.permanentSnowLine = b.comment("Snow line for permanent snow zone. Above this Y it is "
            + "always snowy regardless of season. Default 1100 = upper alpine.")
            .defineInRange("permanent", 1100, -2048, 2048);

         b.pop();

         b.comment("Performance budgeting for snow placement.").push("budget");
         this.tickIntervalSeconds = b.comment("How often (seconds) to run the global snow-update pass. "
            + "Lower = more responsive, higher = lighter CPU. Default 5.")
            .defineInRange("tick_interval_seconds", 5, 1, 600);
         this.maxChunksPerPass = b.comment("Maximum number of loaded chunks to update per pass. Caps "
            + "the per-tick cost on busy servers. Default 64.")
            .defineInRange("max_chunks_per_pass", 64, 1, 4096);
         b.pop();

         b.comment("Biome filtering.").push("biomes");
         this.skipDesertBiomes = b.comment("If true, skip biomes whose temperature is hot (> 1.0). "
            + "Prevents snow from forming on the Sahara at altitude. Default true.")
            .define("skip_hot_biomes", true);
         this.biomeBlacklist = b.comment("Resource locations of biomes that should never receive "
            + "alpine snow placement, regardless of altitude. e.g. ['minecraft:desert', "
            + "'minecraft:badlands'].")
            .defineList("blacklist", List.of(), o -> o instanceof String);
         b.pop();

         b.comment("Tough As Nails integration. Adjusts player-perceived temperature based on Y level.")
            .push("temperature");
         this.enableTemperatureModifier = b.comment("If true and Tough As Nails is loaded, register a "
            + "positional temperature modifier that drops temperature with altitude.")
            .define("enable_temperature_modifier", true);
         this.temperatureNeutralBaselineY = b.comment("Y level treated as neutral temperature baseline. "
            + "Above this, temperature drops by one TAN step per 'blocks_per_temperature_step'. "
            + "Default 200 = treeline altitude.")
            .defineInRange("neutral_baseline_y", 200, -2048, 2048);
         this.blocksPerTemperatureStep = b.comment("Blocks of altitude per one TAN temperature step "
            + "downward. Default 400 = 1 step every 400 m. Going from y=200 to y=2000 = 4 steps colder.")
            .defineInRange("blocks_per_temperature_step", 400, 50, 4096);
         b.pop();

         b.comment("Top-level toggles.").push("general");
         this.enableSnowPlacement = b.comment("Master toggle for the snow-placement pass.")
            .define("enable_snow_placement", true);
         this.removeSnowBelowLine = b.comment("If true, the pass also REMOVES snow layers below the "
            + "snow line as it descends/retreats. If false, only places snow (lets vanilla decay handle "
            + "removal). Default true.")
            .define("remove_snow_below_line", true);
         b.pop();
      }
   }

   private AlpineConfig() {
   }
}
