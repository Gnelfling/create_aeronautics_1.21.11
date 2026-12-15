package dev.eriksonn.aeronautics.content.blocks.hot_air.balloon;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BalloonImpulseTest {
    final Vector3d linear = new Vector3d(1), angular = new Vector3d(1);
    final Vector3d gravity = new Vector3d(0, -10, 0);

    @Test void producesUpwardImpulseWithCorrectMomentArm() {
        assertTrue(BalloonImpulse.compute(gravity, new Vector3d(2, 0, 0), new Vector3d(),
                4, .5, 10, .05, linear, angular));
        assertTrue(linear.equals(new Vector3d(0, 1, 0), 1e-10));
        assertTrue(linear.y > 0);
        assertTrue(angular.equals(new Vector3d(0, 0, 2), 1e-10));
    }

    @Test void pressureGradientAndCapacityAffectTorqueOnly() {
        assertTrue(BalloonImpulse.compute(gravity, new Vector3d(), new Vector3d(0, 0, 8),
                2, 1, 4, .05, linear, angular));
        assertEquals(1, linear.y, 1e-10);
        assertEquals(-2, angular.x, 1e-10);
    }

    @Test void invalidInputsClearReusedBuffers() {
        for (double p : new double[]{0, -1, 1e-6, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertFalse(BalloonImpulse.compute(gravity, new Vector3d(), new Vector3d(), 1, p, 1, .05,
                    linear.set(1), angular.set(1)));
            assertEquals(0, linear.lengthSquared() + angular.lengthSquared());
        }
        assertFalse(BalloonImpulse.compute(gravity, new Vector3d(), new Vector3d(),
                1, 1, 0, .05, linear, angular));
    }

    @Test void splittingTimeStepPreservesTotalImpulse() {
        var offset = new Vector3d(3, 1, -4);
        var moment = new Vector3d(2, 1, 0);
        assertTrue(BalloonImpulse.compute(gravity, offset, moment, 3.5, .85, 10, .05, linear, angular));
        var halfLinear = new Vector3d();
        var halfAngular = new Vector3d();
        assertTrue(BalloonImpulse.compute(gravity, offset, moment, 3.5, .85, 10, .025, halfLinear, halfAngular));
        assertTrue(linear.equals(halfLinear.mul(2), 1e-10));
        assertTrue(angular.equals(halfAngular.mul(2), 1e-10));
    }
}
