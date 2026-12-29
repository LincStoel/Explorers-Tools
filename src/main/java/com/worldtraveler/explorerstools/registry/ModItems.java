package com.worldtraveler.explorerstools.registry;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.cairn.SmallStoneItem;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.glider.GliderItem;
import com.worldtraveler.explorerstools.item.CryingPortalRodItem;
import com.worldtraveler.explorerstools.item.FortressFinderItem;
import com.worldtraveler.explorerstools.item.MossyAmethystItem;
import com.worldtraveler.explorerstools.item.PortalRodItem;
import com.worldtraveler.explorerstools.item.SurfaceWarperItem;
import com.worldtraveler.explorerstools.picket.PicketLineItem;
import com.worldtraveler.explorerstools.picket.PicketPinItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

public final class ModItems {

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExplorersTools.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ExplorersTools.MOD_ID);

    public static final DeferredItem<MossyAmethystItem> MOSSY_AMETHYST = ITEMS.registerItem(
            "mossy_amethyst", MossyAmethystItem::new, new Item.Properties());
    // durability() also caps the stack at 1; setNoRepair() stops two warpers combining in a crafting grid or anvil.
    // The real use count comes from a data map (see SurfaceWarperItem.getMaxDamage).
    public static final DeferredItem<SurfaceWarperItem> SURFACE_WARPER = ITEMS.registerItem("surface_warper",
            SurfaceWarperItem::new, new Item.Properties().durability(SurfaceWarperItem.DEFAULT_USES).setNoRepair());
    public static final DeferredItem<FortressFinderItem> FORTRESS_FINDER = ITEMS.registerItem(
            "fortress_finder", FortressFinderItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<PortalRodItem> PORTAL_ROD = ITEMS.registerItem(
            "portal_rod", PortalRodItem::new, new Item.Properties());
    public static final DeferredItem<CryingPortalRodItem> CRYING_PORTAL_ROD = ITEMS.registerItem(
            "crying_portal_rod", CryingPortalRodItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> WITHER_SKULL_FRAGMENT = ITEMS.registerSimpleItem("wither_skull_fragment");

    public static final DeferredItem<BlockItem> RETURN_ALTAR = ITEMS.registerSimpleBlockItem(ModBlocks.RETURN_ALTAR, new Item.Properties().rarity(Rarity.UNCOMMON));

    public static final DeferredItem<SmallStoneItem> SMALL_STONE = ITEMS.registerItem("small_stone",
            properties -> new SmallStoneItem(ModBlocks.CAIRN.get(), properties));

    // setNoRepair() only stops two gliders combining in a crafting grid, which would lose their upgrades. Anvils still mend it.
    public static final DeferredItem<GliderItem> GLIDER = ITEMS.registerItem("glider",
            GliderItem::new, new Item.Properties().durability(GliderItem.DURABILITY).setNoRepair());

    public static final DeferredItem<PicketPinItem> PICKET_PIN = ITEMS.registerItem("picket_pin", PicketPinItem::new, new Item.Properties());
    // One to a slot, as each one in use belongs to an animal of its own.
    public static final DeferredItem<PicketLineItem> PICKET_LINE = ITEMS.registerItem("picket_line", PicketLineItem::new, new Item.Properties().stacksTo(1));

    /** Every item with the feature that owns it, in creative-tab order. A disabled feature's items leave the tab (and so JEI). */
    private static final List<Entry> TAB_ENTRIES = List.of(
            new Entry(MOSSY_AMETHYST, Feature.SURFACE_WARPER),
            new Entry(SURFACE_WARPER, Feature.SURFACE_WARPER),
            new Entry(PORTAL_ROD, Feature.PORTAL_RODS),
            new Entry(CRYING_PORTAL_ROD, Feature.PORTAL_RODS),
            new Entry(FORTRESS_FINDER, Feature.COMPASS_ATTUNEMENT),
            new Entry(WITHER_SKULL_FRAGMENT, Feature.WITHER_SKULL_FRAGMENT),
            new Entry(RETURN_ALTAR, Feature.RETURN_ALTAR),
            new Entry(SMALL_STONE, Feature.CAIRNS),
            new Entry(GLIDER, Feature.GLIDER),
            new Entry(PICKET_PIN, Feature.PICKET_LINE),
            new Entry(PICKET_LINE, Feature.PICKET_LINE));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CREATIVE_TAB =
            CREATIVE_TABS.register(ExplorersTools.MOD_ID, () -> CreativeModeTab.builder()
                    .title(Component.translatable(ModLang.CREATIVE_TAB))
                    .icon(() -> SURFACE_WARPER.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        for (Entry entry : TAB_ENTRIES) {
                            if (entry.feature().isEnabled()) {
                                output.accept(entry.item());
                            }
                        }
                    })
                    .build());

    private record Entry(DeferredItem<?> item, Feature feature) {
    }

    private ModItems() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        CREATIVE_TABS.register(modBus);
    }
}
