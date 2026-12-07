// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.item;

import java.util.List;

import dev.CAOproject.artilleryoptics.punchcard.PunchCard;
import dev.CAOproject.artilleryoptics.punchcard.PunchCardCodec;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;

/**
 * The plan a punch card item carries, stored as the card's JSON text in the stack's NBT under "Card". The text is revalidated on every
 * read, so an edited or damaged stack cannot be used unchecked. An NBT string holds at most 32767 characters, so an item card is limited
 * to {@link #MAX_ENTRIES} entries; larger plans stay as files only. Game mechanics only.
 */
public final class PunchCardStack {
    public static final String KEY = "Card";
    public static final int MAX_ENTRIES = 64;
    private static final int MAX_JSON = 30_000;

    private PunchCardStack() {}

    public static boolean isBlank(ItemStack stack) {
        NbtCompound nbt = stack.getNbt();
        return nbt == null || !nbt.contains(KEY, NbtElement.STRING_TYPE);
    }

    /** The card on this stack, or the reasons it cannot be read. A blank card gives one reason. */
    public static PunchCardCodec.Result read(ItemStack stack) {
        if (isBlank(stack)) return new PunchCardCodec.Result(null, List.of("this punch card is blank"));
        return PunchCardCodec.fromJson(stack.getNbt().getString(KEY));
    }

    /** Writes the card onto the stack. Returns null on success, otherwise why not (the stack is left unchanged). */
    public static String write(ItemStack stack, PunchCard card) {
        List<String> problems = card.problems();
        if (!problems.isEmpty()) return "card is not valid: " + String.join("; ", problems);
        if (card.entries().size() > MAX_ENTRIES) return "a punch card item holds at most " + MAX_ENTRIES + " entries; this plan has " + card.entries().size();
        String json = PunchCardCodec.toJson(card);
        if (json.length() > MAX_JSON) return "that plan is too large for a punch card item";
        stack.getOrCreateNbt().putString(KEY, json);
        return null;
    }

    public static void clear(ItemStack stack) {
        NbtCompound nbt = stack.getNbt();
        if (nbt != null) nbt.remove(KEY);
    }
}
