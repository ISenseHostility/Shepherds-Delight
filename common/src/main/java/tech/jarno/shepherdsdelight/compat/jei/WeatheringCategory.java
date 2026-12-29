package tech.jarno.shepherdsdelight.compat.jei;

import java.util.EnumMap;
import java.util.Map;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.ShepherdsDelight;
import tech.jarno.shepherdsdelight.Weather;
import tech.jarno.shepherdsdelight.block.WeatherRackBlockEntity;
import tech.jarno.shepherdsdelight.recipe.WeatheringRecipe;

/** Food, then the weather it needs, then what it turns into. */
class WeatheringCategory implements IRecipeCategory<WeatheringRecipe> {
    static final IRecipeType<WeatheringRecipe> TYPE = IRecipeType.create(ShepherdsDelight.id("weathering"), WeatheringRecipe.class);

    private static final int WIDTH = 92;
    private static final int HEIGHT = 26;
    private static final int SLOT_Y = 5;
    private static final int WEATHER_X = 26;
    private static final int ARROW_X = 45;

    private final IDrawable icon;
    private final IDrawable arrow;
    private final Map<Weather, IDrawable> weatherIcons = new EnumMap<>(Weather.class);

    WeatheringCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemLike(ModContent.WEATHER_RACK_ITEM.get());
        this.arrow = gui.getRecipeArrow();
        for (Weather weather : Weather.values()) {
            this.weatherIcons.put(weather, gui.drawableBuilder(ShepherdsDelight.id("textures/gui/weather/" + weather.getSerializedName() + ".png"), 0, 0, 16, 16)
                    .setTextureSize(16, 16)
                    .build());
        }
    }

    @Override
    public IRecipeType<WeatheringRecipe> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return ModContent.WEATHER_RACK.get().getName();
    }

    @Override
    public IDrawable getIcon() {
        return this.icon;
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, WeatheringRecipe recipe, IFocusGroup focuses) {
        builder.addInputSlot(5, SLOT_Y).setStandardSlotBackground().addIngredients(recipe.ingredient());
        builder.addOutputSlot(WIDTH - 21, SLOT_Y).setStandardSlotBackground().add(recipe.result().create());
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, WeatheringRecipe recipe, IFocusGroup focuses) {
        builder.addDrawable(this.weatherIcons.get(recipe.weather())).setPosition(WEATHER_X, SLOT_Y);
        builder.addDrawable(this.arrow).setPosition(ARROW_X, SLOT_Y);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, WeatheringRecipe recipe, IRecipeSlotsView slots, double mouseX, double mouseY) {
        if (mouseX < WEATHER_X - 1 || mouseX > ARROW_X + this.arrow.getWidth()) {
            return;
        }
        tooltip.add(recipe.weather().displayName());
        if (recipe.weather() == Weather.LIGHTNING) {
            tooltip.add(Component.translatable("jei.shepherdsdelight.lightning", WeatherRackBlockEntity.LIGHTNING_RADIUS));
        } else {
            tooltip.add(Component.translatable("jei.shepherdsdelight.time", StringUtil.formatTickDuration(recipe.time(), 20.0F)));
        }
    }
}
