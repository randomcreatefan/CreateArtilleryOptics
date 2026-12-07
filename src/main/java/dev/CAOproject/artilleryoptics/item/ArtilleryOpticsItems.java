// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.item;

import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem;
import dev.CAOproject.artilleryoptics.designator.DesignatorTier;
import dev.CAOproject.artilleryoptics.designator.mc.DesignatorStack;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class ArtilleryOpticsItems {
    /** The Designator. Its tier (Mk I to Mk V, and Heaven's Fury = Mk VI) lives in the stack's NBT. */
    public static Item SIGHT;
    /** Placeholders: they exist for the creative menu and future recipes; their mechanics are not built yet. */
    public static Item COORDINATOR;
    public static Item SPOTTER;
    public static Item PUNCH_CARD;
    /** Intermediate components. Each has a sprite, a name and recipes: the three assemblies are built by Create sequenced assembly, the Ascension Core by mechanical crafting. */
    public static Item ASCENSION_CORE;
    public static Item CONTROL_ASSEMBLY;
    public static Item OPTICAL_ASSEMBLY;
    public static Item SURVEYING_MECHANISM;
    /** Transitional items of the Create sequenced assembly recipes that make the three assemblies. Not in the creative tab. */
    public static Item INCOMPLETE_OPTICAL_ASSEMBLY;
    public static Item INCOMPLETE_SURVEYING_MECHANISM;
    public static Item INCOMPLETE_CONTROL_ASSEMBLY;
    /** The mod's own creative tab. */
    public static ItemGroup GROUP;

    private ArtilleryOpticsItems() {}

    public static void register() {
        SIGHT = Registry.register(Registries.ITEM, new Identifier(ArtilleryOptics.MOD_ID, "artillery_sight"),
            new SightItem(new Item.Settings().maxCount(1)));
        COORDINATOR = Registry.register(Registries.ITEM, new Identifier(ArtilleryOptics.MOD_ID, "coordinator"),
            new CoordinatorItem(new Item.Settings().maxCount(1)));
        SPOTTER = Registry.register(Registries.ITEM, new Identifier(ArtilleryOptics.MOD_ID, "spotter"),
            new SpotterItem(new Item.Settings().maxCount(1)));

        PUNCH_CARD = Registry.register(Registries.ITEM, new Identifier(ArtilleryOptics.MOD_ID, "punch_card"),
            new PunchCardItem(new Item.Settings().maxCount(1)));

        ASCENSION_CORE = component("ascension_core", "Intermediate component. Made by mechanical crafting. Used to make Heaven's Fury.");
        CONTROL_ASSEMBLY = component("control_assembly", "Intermediate component. Made by sequenced assembly (deployers and press). Used in the Designator, Coordinator, upgrades and the Ascension Core.");
        OPTICAL_ASSEMBLY = component("optical_assembly", "Intermediate component. Made by sequenced assembly (deployers and press). Used in the Designator, Spotter, upgrades and the Ascension Core.");
        SURVEYING_MECHANISM = component("surveying_mechanism", "Intermediate component. Made by sequenced assembly (deployers and press). Used in the Designator, Coordinator, Spotter, upgrades and the Ascension Core.");
        INCOMPLETE_OPTICAL_ASSEMBLY = transitional("incomplete_optical_assembly");
        INCOMPLETE_SURVEYING_MECHANISM = transitional("incomplete_surveying_mechanism");
        INCOMPLETE_CONTROL_ASSEMBLY = transitional("incomplete_control_assembly");

        GROUP = Registry.register(Registries.ITEM_GROUP, new Identifier(ArtilleryOptics.MOD_ID, "main"),
            FabricItemGroup.builder()
                .icon(() -> {
                    ItemStack icon = new ItemStack(SIGHT);
                    DesignatorStack.setTier(icon, DesignatorTier.MK_VI);
                    return icon;
                })
                .displayName(Text.translatable("itemGroup.artillery_optics"))
                .entries((context, entries) -> {
                    for (DesignatorTier tier : DesignatorTier.values()) {
                        ItemStack stack = new ItemStack(SIGHT);
                        DesignatorStack.setTier(stack, tier);
                        entries.add(stack);
                    }
                    entries.add(COORDINATOR);
                    entries.add(SPOTTER);
                    entries.add(PUNCH_CARD);
                    entries.add(ASCENSION_CORE);
                    entries.add(CONTROL_ASSEMBLY);
                    entries.add(OPTICAL_ASSEMBLY);
                    entries.add(SURVEYING_MECHANISM);
                })
                .build());
    }

    private static Item component(String name, String note) {
        return Registry.register(Registries.ITEM, new Identifier(ArtilleryOptics.MOD_ID, name),
            new PlaceholderItem(new Item.Settings(), note));
    }

    /** A Create sequenced assembly transitional item: it carries the assembly's progress between machines. */
    private static Item transitional(String name) {
        return Registry.register(Registries.ITEM, new Identifier(ArtilleryOptics.MOD_ID, name),
            new SequencedAssemblyItem(new Item.Settings()));
    }
}
