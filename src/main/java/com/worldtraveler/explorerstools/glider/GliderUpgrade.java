package com.worldtraveler.explorerstools.glider;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.registry.ModDataComponents;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What an anvil can add to a glider. Each is a component on the stack, so all three fit on one. */
public enum GliderUpgrade {
    /** Lightning leaves the glider and its rider alone. */
    COPPER_LINED("copper_lined"),
    /** Rain no longer wears it faster. */
    WAXED("waxed"),
    /** The Nether's heat no longer wears it faster. */
    FIREPROOF("fireproof");

    /** How much of the material, and how many levels, the anvil takes. */
    public static final int MATERIAL_COUNT = 4;
    public static final int LEVELS = 2;

    private final String id;
    private final TagKey<Item> material;

    GliderUpgrade(String id) {
        this.id = id;
        this.material = TagKey.create(Registries.ITEM, ExplorersTools.id("glider_upgrade/" + id));
    }

    public String id() {
        return id;
    }

    /** What the anvil takes for it: {@code #explorerstools:glider_upgrade/<id>}. */
    public TagKey<Item> material() {
        return material;
    }

    public String translationKey() {
        return "tooltip." + ExplorersTools.MOD_ID + ".glider." + id;
    }

    private DataComponentType<Unit> component() {
        return ModDataComponents.GLIDER_UPGRADES.get(this).get();
    }

    public boolean isOn(ItemStack glider) {
        return glider.has(component());
    }

    public void addTo(ItemStack glider) {
        glider.set(component(), Unit.INSTANCE);
    }
}
