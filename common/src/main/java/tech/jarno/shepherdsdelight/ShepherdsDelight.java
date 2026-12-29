package tech.jarno.shepherdsdelight;

import net.minecraft.resources.Identifier;

public final class ShepherdsDelight {
    public static final String MOD_ID = "shepherdsdelight";
    /** Optional: the mod looks its effects and items up by name, and has stand-ins for when it isn't installed. */
    public static final String FARMERS_DELIGHT = "farmersdelight";

    private ShepherdsDelight() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
