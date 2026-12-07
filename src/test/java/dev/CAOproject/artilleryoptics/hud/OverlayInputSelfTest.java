// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud;

public final class OverlayInputSelfTest {
    private OverlayInputSelfTest() {}

    public static void main(String[] args) {
        testPolicy();
        testZoom();
        testLayout();
        testCursor();
        System.out.println("Overlay input: all self-tests passed.");
    }

    private static void testPolicy() {
        for (String walking : new String[] {"key.forward", "key.back", "key.left", "key.right", "key.jump"}) {
            check(InputPolicy.passesThrough(walking), walking + " keeps working");
        }
        check(InputPolicy.passesThrough("key.screenshot"), "F2 keeps working");
        check(InputPolicy.passesThrough("key.artillery_optics.probe") && InputPolicy.passesThrough("key.artillery_optics.cursor"),
            "the mod's own keys keep working");
        for (String taken : new String[] {"key.sneak", "key.sprint", "key.inventory", "key.drop", "key.chat", "key.attack",
            "key.use", "key.hotbar.1", "key.swapOffhand", "key.togglePerspective", "key.pickItem", "key.command",
            "key.create.toolmenu", "key.createbigcannons.fire"}) {
            check(!InputPolicy.passesThrough(taken), taken + " is taken by the overlay");
        }
        check(!InputPolicy.passesThrough("key.artillery_optics") && !InputPolicy.passesThrough(""), "lookalikes are not ours");
    }

    private static void testZoom() {
        ZoomModel zoom = new ZoomModel();
        check(zoom.magnification() == 1 && !zoom.zoomOut(), "starts at 1x and cannot zoom out further");
        int steps = 0;
        while (zoom.zoomIn()) steps++;
        check(steps == ZoomModel.LEVELS.length - 1 && zoom.magnification() == 10, "stops at the top");
        check(!zoom.zoomIn() && zoom.magnification() == 10, "no wrap at the top");
        check(zoom.zoomOut() && zoom.magnification() == 8, "steps back through the levels");
        zoom.reset();
        check(zoom.magnification() == 1, "reset");
        for (int i = 1; i < ZoomModel.LEVELS.length; i++) check(ZoomModel.LEVELS[i] > ZoomModel.LEVELS[i - 1], "levels ascend");

        check(ZoomModel.effectiveFov(70.0, 1) == 70.0, "1x leaves the field of view alone");
        double fov = 70.0;
        for (int mag : ZoomModel.LEVELS) {
            double eff = ZoomModel.effectiveFov(fov, mag);
            check(eff <= fov + 1.0e-9, "zoom never widens the view");
            // Lens law: tan(half angle) divides by the magnification.
            double ratio = Math.tan(Math.toRadians(fov / 2.0)) / Math.tan(Math.toRadians(eff / 2.0));
            check(Math.abs(ratio - mag) < 1.0e-9, "magnification " + mag + " is exact (got " + ratio + ")");
        }
        check(ZoomModel.effectiveFov(110.0, 10) > 0.0 && ZoomModel.effectiveFov(110.0, 10) < 20.0, "a wide view still narrows sensibly");
    }

    private static void testLayout() {
        int[] b = OverlayLayout.closeButton(480);
        check(b[2] == 472 && b[0] == 458 && b[1] == 18 && b[3] == 32, "close button sits in the top right below the top bar");
        check(b[1] > 15, "it does not overlap the top bar (y 3 to 15)");
        check(OverlayLayout.hitsCloseButton(480, 460, 20) && OverlayLayout.hitsCloseButton(480, 458, 18), "inside hits");
        check(!OverlayLayout.hitsCloseButton(480, 472, 20) && !OverlayLayout.hitsCloseButton(480, 460, 32), "the far edges are exclusive");
        check(!OverlayLayout.hitsCloseButton(480, 457.9, 20) && !OverlayLayout.hitsCloseButton(480, 460, 17.9), "outside misses");
        check(OverlayLayout.closeButton(854)[0] == 854 - 8 - 14, "it follows the window width");
    }

    private static void testCursor() {
        OverlayModel m = new OverlayModel();
        check(!m.toggleCursor() && !m.cursorFree(), "no cursor toggle while closed");
        m.open(true);
        check(!m.cursorFree(), "mouse-look is the default");
        check(m.toggleCursor() && m.cursorFree(), "toggle frees the cursor");
        check(!m.toggleCursor() && !m.cursorFree(), "toggle again grabs it back");
        m.toggleCursor();
        m.close();
        check(!m.cursorFree(), "closing always returns to mouse-look");
        m.open(true);
        check(!m.cursorFree(), "and reopening starts in mouse-look");
        m.toggleCursor();
        check(m.onEscape() && !m.cursorFree(), "Escape also drops the free cursor");
        m.open(true);
        m.toggleCursor();
        check(m.tick(false, true) && !m.cursorFree(), "putting the Designator away drops the free cursor");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
