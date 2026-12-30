package tech.jarno.shepherdsdelight;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import tech.jarno.shepherdsdelight.compat.SereneSeasons;

/** The four kinds of weather that can cook food on a Weather Rack. */
public enum Weather implements StringRepresentable {
    SUN("sun"),
    RAIN("rain"),
    SNOW("snow"),
    /** Never returned by {@link #at}: a strike is a moment, not a condition. The rack listens for it instead. */
    LIGHTNING("lightning");

    public static final StringRepresentable.EnumCodec<Weather> CODEC = StringRepresentable.fromEnum(Weather::values);
    public static final StreamCodec<ByteBuf, Weather> STREAM_CODEC = ByteBufCodecs.idMapper(
            ByIdMap.continuous(Weather::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), Weather::ordinal);

    private final String name;

    Weather(String name) {
        this.name = name;
    }

    /**
     * The weather that reaches the top of the block at {@code pos}, or null if it's indoors, dark or just overcast.
     * Glass lets the sun through but keeps rain and snow out.
     */
    public static Weather at(Level level, BlockPos pos) {
        BlockPos above = pos.above();
        if (!level.canSeeSky(above)) {
            return null;
        }

        if (level.isRaining()) {
            Biome.Precipitation precipitation = SereneSeasons.precipitationAt(level, above);
            if (precipitation != Biome.Precipitation.NONE) {
                boolean covered = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, above).getY() > above.getY();
                if (covered) {
                    return null;
                }
                return precipitation == Biome.Precipitation.SNOW ? SNOW : RAIN;
            }
        }

        // The End has sky light, but no sun.
        if (level.dimensionType().skybox() != DimensionType.Skybox.OVERWORLD) {
            return null;
        }
        // It never rains in deserts, so the sun keeps shining there even while it pours elsewhere.
        float sunAngle = level.environmentAttributes().getValue(EnvironmentAttributes.SUN_ANGLE, above);
        return Mth.cos(sunAngle * Mth.DEG_TO_RAD) > 0.0F ? SUN : null;
    }

    public static Weather byName(String name) {
        return CODEC.byName(name);
    }

    public Component displayName() {
        return Component.translatable("weather.shepherdsdelight." + this.name);
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
