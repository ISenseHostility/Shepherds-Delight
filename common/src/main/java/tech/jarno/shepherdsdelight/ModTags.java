package tech.jarno.shepherdsdelight;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public final class ModTags {
    /** Cuts a slice off a Four Skies Pie instead of eating it. */
    public static final TagKey<Item> KNIVES = TagKey.create(Registries.ITEM, ShepherdsDelight.id("knives"));

    private ModTags() {
    }
}
