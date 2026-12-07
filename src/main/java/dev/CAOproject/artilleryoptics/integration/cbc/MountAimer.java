// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.integration.cbc;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;

/**
 * Reads and writes a cannon mount's own yaw and pitch (CBC's stored angles). Found by reflection because the 5.8.2 jar has not been
 * inspected for these members yet: getters and setters named getYaw/getPitch/setYaw/setPitch on the mount, else float fields
 * cannonYaw/cannonPitch (then yaw/pitch). What was found is logged once. If nothing usable is found {@link #available} is false and
 * rotation refuses instead of guessing. Units are whatever CBC stores; the controller learns the sign (AxisCalibration) and assumes degrees.
 * NOT compiled or tested through Loom yet.
 */
public final class MountAimer {
    private static boolean resolved;
    private static Method getYaw, getPitch, setYaw, setPitch, notifyUpdate;
    private static Field fieldYaw, fieldPitch;

    private MountAimer() {}

    private static Method find(Class<?> type, String name, boolean setter) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name)) continue;
                Class<?>[] p = m.getParameterTypes();
                boolean ok = setter ? p.length == 1 && p[0] == float.class : (p.length == 0 || (p.length == 1 && p[0] == float.class))
                    && (m.getReturnType() == float.class || m.getReturnType() == double.class);
                if (!ok) continue;
                m.setAccessible(true);
                return m;
            }
        }
        return null;
    }

    private static Field findField(Class<?> type, String... names) {
        for (String name : names) {
            for (Class<?> c = type; c != null; c = c.getSuperclass()) {
                try {
                    Field f = c.getDeclaredField(name);
                    if (f.getType() == float.class) { f.setAccessible(true); return f; }
                } catch (NoSuchFieldException ignored) { }
            }
        }
        return null;
    }

    private static synchronized void resolve() {
        if (resolved) return;
        resolved = true;
        Class<?> c = CannonMountBlockEntity.class;
        getYaw = find(c, "getYaw", false);
        getPitch = find(c, "getPitch", false);
        setYaw = find(c, "setYaw", true);
        setPitch = find(c, "setPitch", true);
        fieldYaw = findField(c, "cannonYaw", "yaw");
        fieldPitch = findField(c, "cannonPitch", "pitch");
        try {
            notifyUpdate = c.getMethod("notifyUpdate");
        } catch (ReflectiveOperationException ignored) { }
        ArtilleryOptics.LOGGER.info("[rotation] mount angle access: getYaw={} getPitch={} setYaw={} setPitch={} fieldYaw={} fieldPitch={}",
            getYaw, getPitch, setYaw, setPitch, fieldYaw, fieldPitch);
    }

    public static boolean available() {
        resolve();
        return (getYaw != null || fieldYaw != null) && (getPitch != null || fieldPitch != null)
            && (setYaw != null || fieldYaw != null) && (setPitch != null || fieldPitch != null);
    }

    private static float read(CannonMountBlockEntity mount, Method getter, Field field) throws ReflectiveOperationException {
        if (getter != null) {
            Object v = getter.getParameterCount() == 0 ? getter.invoke(mount) : getter.invoke(mount, 1.0F);
            return ((Number) v).floatValue();
        }
        return field.getFloat(mount);
    }

    /** {yaw, pitch} as CBC stores them, or null when unreadable. */
    public static float[] read(CannonMountBlockEntity mount) {
        if (!available()) return null;
        try {
            return new float[] {read(mount, getYaw, fieldYaw), read(mount, getPitch, fieldPitch)};
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** Sets CBC's stored yaw and pitch. False when it could not. */
    public static boolean write(CannonMountBlockEntity mount, float yaw, float pitch) {
        if (!available()) return false;
        try {
            if (setYaw != null) setYaw.invoke(mount, yaw); else fieldYaw.setFloat(mount, yaw);
            if (setPitch != null) setPitch.invoke(mount, pitch); else fieldPitch.setFloat(mount, pitch);
            if (notifyUpdate != null) notifyUpdate.invoke(mount);
            mount.markDirty();
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }
}
