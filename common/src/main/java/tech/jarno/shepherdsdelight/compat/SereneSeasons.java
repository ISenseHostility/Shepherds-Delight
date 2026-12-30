package tech.jarno.shepherdsdelight.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.slf4j.LoggerFactory;
import tech.jarno.shepherdsdelight.ShepherdsDelight;

/**
 * Serene Seasons makes it snow in winter and keeps jungles dry for a part of the year, but the biomes don't know about that:
 * {@link Biome#getPrecipitationAt} still says what would fall without seasons. So this asks Serene Seasons, if it's installed.
 */
public final class SereneSeasons {
    /** The method that also decides what players see falling. Null without Serene Seasons. */
    private static final MethodHandle PRECIPITATION = find();

    private SereneSeasons() {
    }

    private static MethodHandle find() {
        Class<?> hooks;
        try {
            hooks = Class.forName("sereneseasons.season.SeasonHooks", false, SereneSeasons.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            return null;
        }
        try {
            return MethodHandles.lookup().findStatic(hooks, "getPrecipitationAtSeasonal",
                    MethodType.methodType(Biome.Precipitation.class, Level.class, Holder.class, BlockPos.class, int.class));
        } catch (ReflectiveOperationException e) {
            LoggerFactory.getLogger(ShepherdsDelight.MOD_ID).warn("Weather Racks ignore the seasons, because they don't know this version of Serene Seasons", e);
            return null;
        }
    }

    /** What falls at this spot when it rains: rain, snow or nothing. */
    public static Biome.Precipitation precipitationAt(Level level, BlockPos pos) {
        Holder<Biome> biome = level.getBiome(pos);
        if (PRECIPITATION == null) {
            return biome.value().getPrecipitationAt(pos, level.getSeaLevel());
        }
        try {
            return (Biome.Precipitation) PRECIPITATION.invokeExact(level, biome, pos, level.getSeaLevel());
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e); // It declares no checked exceptions
        }
    }
}
