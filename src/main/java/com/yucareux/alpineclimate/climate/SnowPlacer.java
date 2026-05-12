package com.yucareux.alpineclimate.climate;

import com.yucareux.alpineclimate.config.AlpineConfig;
import com.yucareux.alpineclimate.integration.SeasonsCompat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Iterates the set of loaded chunks per level and places or removes
 * snow_layer blocks so the world's snow line matches the current season.
 *
 * Loaded-chunk tracking is maintained externally via ChunkEvent.Load /
 * ChunkEvent.Unload callbacks routed through {@link #trackChunk} and
 * {@link #forgetChunk}, because ChunkMap.getChunks() is protected in 1.21.
 *
 * Each pass walks at most {@code max_chunks_per_pass} loaded chunks in
 * round-robin order so the entire loaded set is covered over multiple
 * passes; nothing starves.
 */
public final class SnowPlacer {

   private static final BlockState SNOW = Blocks.SNOW.defaultBlockState();

   private final Map<ResourceKey<Level>, Set<ChunkPos>> loaded = new HashMap<>();
   private final Map<ResourceKey<Level>, Deque<ChunkPos>> queue = new HashMap<>();

   private Set<ResourceLocation> cachedBlacklist;
   private List<? extends String> cachedBlacklistRaw;

   // --- Tracking API used by the ChunkEvent listeners ---

   public void trackChunk(ServerLevel level, ChunkPos pos) {
      loaded.computeIfAbsent(level.dimension(), k -> new HashSet<>()).add(pos);
   }

   public void forgetChunk(ServerLevel level, ChunkPos pos) {
      Set<ChunkPos> set = loaded.get(level.dimension());
      if (set != null) set.remove(pos);
      Deque<ChunkPos> q = queue.get(level.dimension());
      if (q != null) q.remove(pos);
   }

   // --- Worker entrypoint ---

   public void runPass(ServerLevel level) {
      if (!AlpineConfig.COMMON.enableSnowPlacement.get()) return;

      Set<ChunkPos> loadedForLevel = loaded.get(level.dimension());
      if (loadedForLevel == null || loadedForLevel.isEmpty()) return;

      Deque<ChunkPos> q = queue.computeIfAbsent(level.dimension(), k -> new ArrayDeque<>());
      if (q.isEmpty()) q.addAll(new ArrayList<>(loadedForLevel));

      double yearFraction = SeasonsCompat.getYearFraction(level);
      int seasonalLine = SnowLineCalculator.currentSnowLine(yearFraction);
      int permanentLine = SnowLineCalculator.permanentSnowLine();
      boolean removeBelow = AlpineConfig.COMMON.removeSnowBelowLine.get();
      boolean skipHotBiomes = AlpineConfig.COMMON.skipDesertBiomes.get();
      Set<ResourceLocation> blacklist = blacklist();

      int budget = AlpineConfig.COMMON.maxChunksPerPass.get();
      int processed = 0;
      while (!q.isEmpty() && processed < budget) {
         ChunkPos pos = q.pollFirst();
         if (!loadedForLevel.contains(pos)) continue;
         ChunkAccess access = level.getChunkSource().getChunkNow(pos.x, pos.z);
         if (!(access instanceof LevelChunk chunk)) continue;

         processChunk(level, chunk, seasonalLine, permanentLine, removeBelow,
            skipHotBiomes, blacklist);
         processed++;
      }
   }

   private void processChunk(ServerLevel level, LevelChunk chunk, int snowLine,
                             int permanentLine, boolean removeBelow,
                             boolean skipHotBiomes, Set<ResourceLocation> blacklist) {
      int minBuild = level.getMinBuildHeight();
      int maxBuild = level.getMaxBuildHeight();
      ChunkPos pos = chunk.getPos();
      BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

      for (int lx = 0; lx < 16; lx++) {
         for (int lz = 0; lz < 16; lz++) {
            int x = pos.getMinBlockX() + lx;
            int z = pos.getMinBlockZ() + lz;

            int surfaceY = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, lx, lz);
            if (surfaceY < minBuild || surfaceY >= maxBuild) continue;

            cursor.set(x, surfaceY, z);
            if (biomeSkipped(level, cursor, skipHotBiomes, blacklist)) continue;

            BlockState here = level.getBlockState(cursor);
            BlockState below = level.getBlockState(cursor.below());

            boolean shouldBeSnow = surfaceY >= snowLine || surfaceY >= permanentLine;

            if (shouldBeSnow) {
               // Don't place on water/lava, don't smother existing solid blocks.
               if (here.isAir() && SNOW.canSurvive(level, cursor)
                     && !below.is(Blocks.WATER) && !below.is(Blocks.LAVA)) {
                  level.setBlock(cursor.immutable(), SNOW, 2);
               }
            } else if (removeBelow && here.getBlock() instanceof SnowLayerBlock) {
               level.removeBlock(cursor.immutable(), false);
            }
         }
      }
   }

   private boolean biomeSkipped(ServerLevel level, BlockPos pos, boolean skipHotBiomes,
                                Set<ResourceLocation> blacklist) {
      Holder<Biome> biome = level.getBiome(pos);
      if (skipHotBiomes && biome.value().getBaseTemperature() > 1.0F) return true;
      if (!blacklist.isEmpty()) {
         ResourceLocation id = biome.unwrapKey().map(key -> key.location()).orElse(null);
         if (id != null && blacklist.contains(id)) return true;
      }
      return false;
   }

   private Set<ResourceLocation> blacklist() {
      List<? extends String> current = AlpineConfig.COMMON.biomeBlacklist.get();
      if (current != cachedBlacklistRaw) {
         cachedBlacklistRaw = current;
         Set<ResourceLocation> parsed = new HashSet<>();
         for (String s : current) {
            ResourceLocation id = ResourceLocation.tryParse(s);
            if (id != null) parsed.add(id);
         }
         cachedBlacklist = parsed;
      }
      return cachedBlacklist;
   }
}
