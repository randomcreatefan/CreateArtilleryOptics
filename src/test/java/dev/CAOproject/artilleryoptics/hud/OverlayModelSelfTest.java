// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud;

public final class OverlayModelSelfTest {
    private OverlayModelSelfTest() {}

    public static void main(String[] args) {
        OverlayModel m = new OverlayModel();
        check(!m.isOpen(), "starts closed");
        check(!m.open(false) && !m.isOpen(), "cannot open without the Designator held");
        check(!m.onEscape(), "Escape on a closed overlay is not consumed (the pause menu opens as usual)");
        check(m.open(true) && m.isOpen(), "opens while held");
        check(!m.tick(true, true) && m.isOpen(), "stays open while held and alive");
        check(m.onEscape() && !m.isOpen(), "Escape closes it and is consumed");
        check(!m.onEscape(), "a second Escape is not consumed");
        m.open(true);
        check(m.tick(false, true) && !m.isOpen(), "closes when the Designator is put away");
        m.open(true);
        check(m.tick(true, false) && !m.isOpen(), "closes on death");
        m.open(true);
        m.close();
        check(!m.isOpen() && !m.tick(true, true), "the X button closes it, and a closed overlay stays closed");
        m.open(true);
        check(m.isOpen(), "damage is not an input: nothing but the listed events closes it");
        System.out.println("Overlay model: all self-tests passed.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
