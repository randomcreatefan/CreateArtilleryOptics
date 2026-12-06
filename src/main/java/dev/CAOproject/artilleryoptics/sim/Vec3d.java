package dev.CAOproject.artilleryoptics.sim;

/** Small immutable vector type so the simulation core can be tested without Minecraft classes. */
public record Vec3d(double x, double y, double z) {
    public static final Vec3d ZERO = new Vec3d(0, 0, 0);
    public static final Vec3d UP = new Vec3d(0, 1, 0);

    public Vec3d add(Vec3d other) {
        return new Vec3d(x + other.x, y + other.y, z + other.z);
    }

    public Vec3d subtract(Vec3d other) {
        return new Vec3d(x - other.x, y - other.y, z - other.z);
    }

    public Vec3d multiply(double scalar) {
        return new Vec3d(x * scalar, y * scalar, z * scalar);
    }

    public double dot(Vec3d other) {
        return x * other.x + y * other.y + z * other.z;
    }

    public Vec3d cross(Vec3d other) {
        return new Vec3d(
            y * other.z - z * other.y,
            z * other.x - x * other.z,
            x * other.y - y * other.x
        );
    }

    public double lengthSquared() {
        return dot(this);
    }

    public double length() {
        return Math.sqrt(lengthSquared());
    }

    public Vec3d normalize() {
        double length = length();
        return length < 1.0e-12 ? ZERO : multiply(1.0 / length);
    }

    public double distanceTo(Vec3d other) {
        return subtract(other).length();
    }

    /** Rodrigues' rotation formula. The axis must be normalized. */
    public Vec3d rotateAround(Vec3d normalizedAxis, double radians) {
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        return multiply(cos)
            .add(normalizedAxis.cross(this).multiply(sin))
            .add(normalizedAxis.multiply(normalizedAxis.dot(this) * (1.0 - cos)));
    }
}
