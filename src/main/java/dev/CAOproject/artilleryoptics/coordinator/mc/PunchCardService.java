// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import dev.CAOproject.artilleryoptics.coordinator.Coordinator;
import dev.CAOproject.artilleryoptics.coordinator.Registration;
import dev.CAOproject.artilleryoptics.identity.CannonIdentity;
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

    /**
     * Uses the card on this Coordinator. Each entry is checked against known terrain now and a blocked arc is flagged in the reply, never
     * silently replaced. Without fire the registered cannons only turn (a card replaces any rotation order a cannon already has). With fire
     * (the caller has taken the explicit confirmation) the cannons go to the volley service with the card's timing, flags or not: the
     * volley turns them, waits up to a few seconds for unready ones, checks each again and fires on its schedule.
     */
    public static String apply(ServerPlayerEntity player, ItemStack card, ItemStack coordinatorStack, boolean fire) {
        PunchCardCodec.Result r = PunchCardStack.read(card);
        if (!r.ok()) return String.join("; ", r.problems()) + ".";
        Coordinator coordinator = authorized(player, coordinatorStack);
        if (coordinator == null) return "You are not authorized on that Coordinator.";
        List<String> skipped = new ArrayList<>();
        List<String> flags = new ArrayList<>();
        List<CannonIdentity> cannons = new ArrayList<>();
        List<TargetService.Plan> targets = new ArrayList<>();
        int ordered = 0;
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
            CannonIdentity cannon = match.cannon();
            boolean high = e.branch() == PunchCard.Branch.HIGH;
            TargetService.Exact exact = TargetService.planFor(player.getServer(), coordinator, cannon, e.x(), e.y(), e.z(), high);
            if (exact.warning() != null) flags.add(cannon.format() + ": " + exact.warning());
            if (fire) {
                if (!exact.plan().ok()) { skipped.add(cannon.format() + " (" + exact.plan().message() + ")"); continue; }
                cannons.add(cannon);
                targets.add(exact.plan());
            } else {
                String result = RotationService.order(player, coordinator, cannon, e.x(), e.y(), e.z(), high, false);
                if (result.startsWith(cannon.format())) ordered++;
                else skipped.add(cannon.format() + " (" + result + ")");
            }
        }
        String head;
        if (fire) {
            if (cannons.isEmpty()) {
                head = "Card \"" + r.card().name() + "\": no cannon on it could be ordered.";
            } else {
                head = "Card \"" + r.card().name() + "\": fire confirmed, " + cannons.size() + " of " + r.card().entries().size()
                    + " cannon(s) handed to the volley (" + r.card().timing() + "). "
                    + VolleyService.startFromTargets(player, coordinator, cannons, targets, r.card().timing(), true);
            }
        } else {
            head = "Card \"" + r.card().name() + "\": " + ordered + " of " + r.card().entries().size() + " cannon(s) turning, not firing.";
        }
        StringBuilder out = new StringBuilder(head);
        if (!flags.isEmpty()) {
            out.append(" FLAGGED: ").append(String.join("; ", flags)).append(".");
            if (!fire) out.append(" Fire confirm would go ahead regardless.");
        }
        if (!skipped.isEmpty()) out.append(" Skipped: ").append(String.join("; ", skipped)).append(".");
        return out.toString();
    }
}
