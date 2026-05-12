package com.yucareux.alpineclimate;

import com.yucareux.alpineclimate.climate.SnowPlacer;
import com.yucareux.alpineclimate.config.AlpineConfig;
import com.yucareux.alpineclimate.integration.SeasonsCompat;
import com.yucareux.alpineclimate.integration.TanCompat;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(AlpineClimate.MODID)
public final class AlpineClimate {

   public static final String MODID = "alpineclimate";
   public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

   private final SnowPlacer snowPlacer = new SnowPlacer();
   private int tickCounter = 0;

   public AlpineClimate(IEventBus modEventBus, ModContainer container) {
      container.registerConfig(ModConfig.Type.COMMON, AlpineConfig.SPEC);
      modEventBus.addListener(this::onCommonSetup);
      NeoForge.EVENT_BUS.addListener(this::onLevelTick);
      NeoForge.EVENT_BUS.addListener(this::onChunkLoad);
      NeoForge.EVENT_BUS.addListener(this::onChunkUnload);

      LOGGER.info("Tellus Alpine Climate loaded. Serene Seasons={}, Tough As Nails={}",
         SeasonsCompat.isLoaded(), TanCompat.isLoaded());
   }

   private void onCommonSetup(FMLCommonSetupEvent event) {
      event.enqueueWork(TanCompat::registerIfPresent);
   }

   private void onChunkLoad(ChunkEvent.Load event) {
      if (event.getLevel() instanceof ServerLevel level
            && level.dimension() == net.minecraft.world.level.Level.OVERWORLD) {
         snowPlacer.trackChunk(level, event.getChunk().getPos());
      }
   }

   private void onChunkUnload(ChunkEvent.Unload event) {
      if (event.getLevel() instanceof ServerLevel level
            && level.dimension() == net.minecraft.world.level.Level.OVERWORLD) {
         snowPlacer.forgetChunk(level, event.getChunk().getPos());
      }
   }

   /**
    * Drives the per-level snow-update pass. We use post-tick to avoid running
    * before chunks are settled. Frequency is derived from the configured
    * {@code tick_interval_seconds} (20 ticks per real second).
    */
   private void onLevelTick(LevelTickEvent.Post event) {
      if (!(event.getLevel() instanceof ServerLevel level)) return;
      if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return;

      tickCounter++;
      int intervalTicks = Math.max(1, AlpineConfig.COMMON.tickIntervalSeconds.get()) * 20;
      if (tickCounter < intervalTicks) return;
      tickCounter = 0;

      snowPlacer.runPass(level);
   }
}
