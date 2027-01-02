package tech.jarno.shepherdsdelight;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.saveddata.WeatherData;
import tech.jarno.shepherdsdelight.compat.SereneSeasons;

/** What a Weathervane shows. Comparators count in this order, so a new one goes last. */
public enum Forecast implements StringRepresentable {
    /** Indoors, or in a dimension without weather. */
    NONE("none"),
    SUN("sun"),
    RAIN("rain"),
    SNOW("snow"),
    LIGHTNING("lightning"),
    /** It's evening or night, and it stays dry until the end of the next day. Red sky at night, shepherd's delight. */
    RED("red");

    /** How far ahead it looks: five minutes. */
    public static final int TICKS_AHEAD = 5 * 60 * 20;
    private static final int DAY = 24000;
    private static final int SUNSET = 12000;

    private final String name;

    Forecast(String name) {
        this.name = name;
    }

    /** The game decides in advance when the weather changes, so this isn't a guess. Only commands and sleeping through the rain change it. */
    public static Forecast at(ServerLevel level, BlockPos pos) {
        BlockPos above = pos.above();
        // The same sky that the Weather Rack needs
        if (!level.canSeeSky(above) || level.dimensionType().skybox() != DimensionType.Skybox.OVERWORLD) {
            return NONE;
        }

        WeatherData weather = level.getWeatherData();
        boolean changes = level.getGameRules().get(GameRules.ADVANCE_WEATHER);
        int clearTime = changes ? weather.getClearWeatherTime() : 0;
        int rainTime = changes ? weather.getRainTime() : 0;
        int thunderTime = changes ? weather.getThunderTime() : 0;
        Biome.Precipitation precipitation = SereneSeasons.precipitationAt(level, above);

        if (precipitation != Biome.Precipitation.NONE && isOnIn(TICKS_AHEAD, weather.isRaining(), rainTime, clearTime)) {
            if (isOnIn(TICKS_AHEAD, weather.isThundering(), thunderTime, clearTime)) {
                return LIGHTNING;
            }
            return precipitation == Biome.Precipitation.SNOW ? SNOW : RAIN;
        }

        int time = (int) Math.floorMod(level.getDefaultClockTime(), (long) DAY);
        if (time >= SUNSET) {
            boolean dry = !weather.isRaining() && !isOnIn(DAY + SUNSET - time, false, rainTime, clearTime);
            if (dry || precipitation == Biome.Precipitation.NONE) {
                return RED;
            }
        }
        return SUN;
    }

    /**
     * Whether it rains or thunders in so many ticks.
     *
     * @param changesIn when that starts or stops, or 0 if the game hasn't decided yet. Then it takes at least a few minutes.
     * @param clearTime how long a command keeps the weather clear. Right after that, both the rain and the thunder start.
     */
    private static boolean isOnIn(int ticks, boolean now, int changesIn, int clearTime) {
        if (clearTime > 0) {
            return ticks > clearTime;
        }
        return changesIn > 0 && changesIn <= ticks ? !now : now;
    }

    public Component description() {
        return Component.translatable("forecast.shepherdsdelight." + this.name);
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
