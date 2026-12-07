// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import dev.CAOproject.artilleryoptics.coordinator.Coordinator;
import dev.CAOproject.artilleryoptics.coordinator.Registration;
import dev.CAOproject.artilleryoptics.item.PunchCardStack;
import dev.CAOproject.artilleryoptics.punchcard.PunchCard;
import dev.CAOproject.artilleryoptics.punchcard.PunchCardCodec;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Using and recording punch cards against a Coordinator. A card grants nothing: the player must be authorized on the Coordinator, each
 * cannon must be registered on it with the same identity, and every order goes through the normal rotation checks. Game mechanics only.
 */
public final class PunchCardService {
    private PunchCardService() {}

    /** The Coordinator behind this stack if the player may use it, otherwise null. */
    private static Coordinator authorized(ServerPlayerEntity player, ItemStack coordinatorStack) {
        CoordinatorService.Resolved resolved = CoordinatorService.resolve(player, coordinatorStack);
        Coordinator coordinator = resolved.coordinator();
        if (coordinator == null) return null;
        return CoordinatorStore.get(player.getServer()).registry().canUse(coordinator.id(), player.getUuid(), CoordinatorService.operator(player))
            ? coordinator : null;
    }

    public static String summary(ItemStack card) {
        PunchCardCodec.Result r = PunchCardStack.read(card);
        if (!r.ok()) return String.join("; ", r.problems()) + ".";
        return r.card().name() + ": " + r.card().entries().size() + " cannon(s), timing " + r.card().timing() + ". Hold a Coordinator in the other hand to use it.";
    }

    /** Records the Coordinator's current aim orders onto the card. */
    public static String record(ServerPlayerEntity player, ItemStack card, ItemStack coordinatorStack) {
        Coordinator coordinator = authorized(player, coordinatorStack);
        if (coordinator == null) return "You are not authorized on that Coordinator.";
        List<PunchCard.Entry> entries = RotationService.ordersOf(coordinator.id());
        if (entries.isEmpty()) return "No active aim orders on that Coordinator to record. Order some with coordinator aim first.";
        String name = card.hasCustomName() ? card.getName().getString() : "Card";
        if (name.length() > PunchCard.MAX_NAME) name = name.substring(0, PunchCard.MAX_NAME);
        PunchCard plan = new PunchCard(PunchCard.SCHEMA, name, Instant.now().toString(), PunchCard.Timing.SIMULTANEOUS_FIRE, entries);
        String why = PunchCardStack.write(card, plan);
        return why != null ? "Not recorded: " + why : "Recorded " + entries.size() + " cannon(s) onto the card as \"" + name + "\".";
    }

    /** Orders every cannon on the card that is registered on this Coordinator; with fire, each fires once in position. */
    public static String apply(ServerPlayerEntity player, ItemStack card, ItemStack coordinatorStack, boolean fire) {
        PunchCardCodec.Result r = PunchCardStack.read(card);
        if (!r.ok()) return String.join("; ", r.problems()) + ".";
        Coordinator coordinator = authorized(player, coordinatorStack);
        if (coordinator == null) return "You are not authorized on that Coordinator.";
        int ordered = 0;
        List<String> skipped = new ArrayList<>();
        for (PunchCard.Entry e : r.card().entries()) {
            Registration match = null;
            for (Registration reg : coordinator.registrations()) {
                var c = reg.cannon();
                if (c.dimension().equals(e.cannon().dimension()) && c.x() == e.cannon().x() && c.y() == e.cannon().y() && c.z() == e.cannon().z()) {
                    match = reg;
                    break;
                }
            }
            if (match == null) { skipped.add(e.cannon().format() + " (not registered here)"); continue; }
            if (match.cannon().generation() != e.cannon().generation()) { skipped.add(e.cannon().format() + " (rebuilt since: now generation " + match.cannon().generation() + ")"); continue; }
            String result = RotationService.order(player, coordinator, match.cannon(), e.x(), e.y(), e.z(), e.branch() == PunchCard.Branch.HIGH, fire);
            if (result.startsWith(match.cannon().format())) ordered++;
            else skipped.add(e.cannon().format() + " (" + result + ")");
        }
        String head = "Card \"" + r.card().name() + "\": " + ordered + " of " + r.card().entries().size() + " cannon(s) ordered"
            + (fire ? ", each fires once in position" : ", not firing")
            + ". Timing " + r.card().timing() + " is not applied yet: orders start now.";
        return skipped.isEmpty() ? head : head + " Skipped: " + String.join("; ", skipped) + ".";
    }
}
