package dev.eriksonn.aeronautics.content.blocks.hot_air.balloon;

import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Converts pressure-weighted lift and its moment into local impulses for one Rapier step. */
final class BalloonImpulse {
    private BalloonImpulse() {}

    static boolean compute(Vector3dc gravity, Vector3dc lever, Vector3dc pressureMoment,
                           double lift, double pressure, int volume, double dt,
                           Vector3d linear, Vector3d angular) {
        linear.zero();
        angular.zero();
        if (volume <= 0 || !(pressure >= 1e-5) || !(dt > 0) || gravity.lengthSquared() == 0)
            return false;
        linear.set(gravity).mul(-lift);
        angular.set(lever).mul(pressure).fma(1.0 / volume, pressureMoment).cross(linear).mul(dt);
        linear.mul(pressure).mul(dt);
        // A broken dimension or gas configuration must not poison the native simulation.
        if (linear.isFinite() && angular.isFinite()) return true;
        linear.zero();
        angular.zero();
        return false;
    }
}
