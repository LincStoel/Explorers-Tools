package com.worldtraveler.explorerstools.glider;

import com.worldtraveler.explorerstools.config.Feature;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.AnvilUpdateEvent;

/** Adds the {@link GliderUpgrade}s. Repairing with paper is the anvil's own doing. */
public final class GliderAnvil {

    private GliderAnvil() {
    }

    public static void onAnvilUpdate(AnvilUpdateEvent event) {
        ItemStack glider = event.getLeft();
        if (!(glider.getItem() instanceof GliderItem) || !Feature.GLIDER.isEnabled()) {
            return;
        }
        for (GliderUpgrade upgrade : GliderUpgrade.values()) {
            if (event.getRight().is(upgrade.material())) {
                if (!upgrade.isOn(glider) && event.getRight().getCount() >= GliderUpgrade.MATERIAL_COUNT) {
                    ItemStack result = glider.copy();
                    upgrade.addTo(result);
                    int renaming = rename(result, event.getName()) ? 1 : 0;
                    event.setOutput(result);
                    event.setMaterialCost(GliderUpgrade.MATERIAL_COUNT);
                    event.setCost(GliderUpgrade.LEVELS + renaming);
                }
                return;
            }
        }
    }

    /** As the anvil does: a blank name takes the custom one off. */
    private static boolean rename(ItemStack result, String name) {
        if (name == null || name.equals(result.getHoverName().getString())) {
            return false;
        }
        if (StringUtil.isBlank(name)) {
            return result.remove(DataComponents.CUSTOM_NAME) != null;
        }
        result.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return true;
    }
}
