package com.yunoseng.skydeck.client;

import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.junit.Test;

import static org.junit.Assert.*;

public class CameraClipTest {
    private static final double EPS = 1.0e-6D;
    private double ceiling = Double.POSITIVE_INFINITY;
    private int calls;
    private final CameraClip clip = new CameraClip() {
        @Override
        MovingObjectPosition trace(Vec3 start, Vec3 end) {
            ++calls;
            assertTrue(start.distanceTo(end) <= 96.0D + EPS);
            if (start.yCoord > ceiling || end.yCoord < ceiling) {
                return null;
            }
            // 模拟 1.7.10 World 的方块遍历。返回时起点已经移动到碰撞面。
            start.yCoord = ceiling;
            return new MovingObjectPosition(0, 0, 0, 0, start);
        }
    };

    private double distance(double range) {
        return clip.resolve(17, 64, -28, 0, 1, 0, range, 2.5);
    }

    @Test
    public void measuresFromOriginalFocusAfterRayMarch() {
        ceiling = 73;
        assertEquals(8.6, distance(24), EPS);
    }

    @Test
    public void nearbyCeilingOverridesPreferredMinimum() {
        ceiling = 65;
        assertEquals(0.8, distance(24), EPS);
        clip.invalidate();
        ceiling = 64.05;
        assertEquals(0, distance(24), EPS);
    }

    @Test
    public void longRaysAreSplitAndUseFirstHit() {
        ceiling = 310;
        assertEquals(245.6, distance(512), EPS);
        assertEquals(3, calls);
    }

    @Test
    public void staticFramesReuseOneTracePerTickAndNoticeBlockChanges() {
        for (int tick = 0; tick < 20; tick++) {
            clip.invalidate();
            ceiling = tick % 2 == 0 ? 72 : Double.POSITIVE_INFINITY;
            for (int frame = 0; frame < 6; frame++) {
                assertEquals(tick % 2 == 0 ? 7.6 : 24, distance(24), EPS);
            }
        }
        assertEquals(20, calls);
    }

    @Test
    public void movingRotatingAndZoomingInvalidateImmediately() {
        distance(24);
        distance(25);
        clip.resolve(18, 64, -28, 0, 1, 0, 25, 2.5);
        clip.resolve(18, 64, -28, 1, 0, 0, 25, 2.5);
        assertEquals(4, calls);
    }

    @Test
    public void normalPlayerAlreadyIncludesEyeOffset() {
        assertEquals(65.62, OverviewCamera.eyeY(65.62, 1.62F), EPS);
        assertEquals(65.62, OverviewCamera.eyeY(65.0, 1F), EPS);
    }
}
