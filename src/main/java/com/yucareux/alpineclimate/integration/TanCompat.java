package com.yucareux.alpineclimate.integration;

import com.yucareux.alpineclimate.AlpineClimate;
import com.yucareux.alpineclimate.config.AlpineConfig;
import net.neoforged.fml.ModList;

/**
 * Registers a TAN IPositionalTemperatureModifier that decrements the
 * environmental temperature one step per
 * {@code blocks_per_temperature_step} blocks above
 * {@code temperature_neutral_baseline_y}.
 *
 * Reflective so the mod still loads without TAN. If TAN is present we look up
 * its TemperatureHelper + TemperatureLevel classes once and cache method
 * handles.
 */
public final class TanCompat {

   private static final boolean TAN_LOADED = ModList.get() != null && ModList.get().isLoaded("toughasnails");
   private static boolean registered = false;

   public static void registerIfPresent() {
      if (!TAN_LOADED || registered) return;
      if (!AlpineConfig.COMMON.enableTemperatureModifier.get()) {
         AlpineClimate.LOGGER.info("TAN temperature modifier disabled by config.");
         return;
      }

      try {
         Class<?> helper = Class.forName("toughasnails.api.temperature.TemperatureHelper");
         Class<?> modifierIface = Class.forName("toughasnails.api.temperature.IPositionalTemperatureModifier");
         Class<?> levelEnum = Class.forName("toughasnails.api.temperature.TemperatureLevel");

         Object modifier = java.lang.reflect.Proxy.newProxyInstance(
            modifierIface.getClassLoader(),
            new Class<?>[] { modifierIface },
            new TemperatureProxy(levelEnum)
         );

         helper.getMethod("registerPositionalTemperatureModifier", modifierIface)
            .invoke(null, modifier);
         registered = true;
         AlpineClimate.LOGGER.info("Registered TAN positional temperature modifier.");
      } catch (ClassNotFoundException e) {
         AlpineClimate.LOGGER.info("Tough As Nails API not on classpath; skipping temperature integration.");
      } catch (ReflectiveOperationException e) {
         AlpineClimate.LOGGER.warn("Failed to register TAN temperature modifier", e);
      }
   }

   private static final class TemperatureProxy implements java.lang.reflect.InvocationHandler {
      private final java.lang.reflect.Method decrement;
      private final Object[] enumValues;

      TemperatureProxy(Class<?> levelEnum) throws ReflectiveOperationException {
         this.decrement = levelEnum.getMethod("decrement", int.class);
         this.enumValues = (Object[]) levelEnum.getMethod("values").invoke(null);
      }

      @Override
      public Object invoke(Object proxy, java.lang.reflect.Method method, Object[] args) throws Throwable {
         if (!"modify".equals(method.getName()) || args == null || args.length != 3) {
            return method.getDefaultValue();
         }
         net.minecraft.world.level.Level level = (net.minecraft.world.level.Level) args[0];
         net.minecraft.core.BlockPos pos = (net.minecraft.core.BlockPos) args[1];
         Object currentTemp = args[2];

         int y = pos.getY();
         int baseline = AlpineConfig.COMMON.temperatureNeutralBaselineY.get();
         int perStep = AlpineConfig.COMMON.blocksPerTemperatureStep.get();
         if (y <= baseline || perStep <= 0) {
            return currentTemp;
         }
         int steps = (y - baseline) / perStep;
         if (steps <= 0) return currentTemp;
         return decrement.invoke(currentTemp, steps);
      }
   }

   public static boolean isLoaded() {
      return TAN_LOADED;
   }

   private TanCompat() {
   }
}
