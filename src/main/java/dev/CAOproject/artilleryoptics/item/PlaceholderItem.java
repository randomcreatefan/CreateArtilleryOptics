// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.item;

import java.util.List;

import net.minecraft.client.item.TooltipContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;

/** A plain intermediate component with a tooltip saying how it is made and what uses it. It has no behaviour of its own; the recipes that use it are its use. */
public final class PlaceholderItem extends Item {
    private final String note;

    public PlaceholderItem(Settings settings, String note) {
        super(settings);
        this.note = note;
    }

    @Override
    public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
        tooltip.add(Text.literal(note).formatted(Formatting.DARK_GRAY));
    }
}
