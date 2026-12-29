package tech.jarno.shepherdsdelight.food;

import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import tech.jarno.shepherdsdelight.ShepherdsDelight;

/** What a food does besides filling you up. */
public interface FoodBonus {
    FoodBonus DOUSE_FIRE = new FoodBonus() {
        @Override
        public void apply(LivingEntity eater) {
            eater.clearFire();
        }

        @Override
        public Component describe() {
            return Component.translatable("tooltip.shepherdsdelight.fire_dousing").withStyle(ChatFormatting.BLUE);
        }
    };

    /** Farmer's Delight's Nourishment for five minutes, or a Golden Apple's Absorption without that mod. */
    FoodBonus NOURISHMENT = effect(() -> BuiltInRegistries.MOB_EFFECT.getOptional(new ResourceLocation(ShepherdsDelight.FARMERS_DELIGHT, "nourishment"))
            .map(nourishment -> new MobEffectInstance(nourishment, 6000))
            .orElseGet(() -> new MobEffectInstance(MobEffects.ABSORPTION, 2400)));

    /** Only called on the server. */
    void apply(LivingEntity eater);

    Component describe();

    static FoodBonus effect(MobEffect effect, int duration, int amplifier) {
        return effect(() -> new MobEffectInstance(effect, duration, amplifier));
    }

    private static FoodBonus effect(Supplier<MobEffectInstance> effect) {
        return new FoodBonus() {
            @Override
            public void apply(LivingEntity eater) {
                eater.addEffect(effect.get());
            }

            @Override
            public Component describe() {
                MobEffectInstance instance = effect.get();
                Component name = Component.translatable(instance.getDescriptionId());
                if (instance.getAmplifier() > 0) {
                    name = Component.translatable("potion.withAmplifier", name, Component.translatable("potion.potency." + instance.getAmplifier()));
                }
                return Component.translatable("potion.withDuration", name, MobEffectUtil.formatDuration(instance, 1.0F))
                        .withStyle(instance.getEffect().getCategory().getTooltipFormatting());
            }
        };
    }
}
