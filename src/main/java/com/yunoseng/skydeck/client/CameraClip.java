package com.yunoseng.skydeck.client;

import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

/** 同一客户端 tick 内只复用完全相同的镜头射线。 */
abstract class CameraClip {
    // 1.7.10 每条射线只走约 200 个方块。斜向 96 格最多跨过约 169 个方块面。
    private static final double SEGMENT = 96.0D;

    private boolean valid;
    private double x, y, z, dx, dy, dz, range, hitDistance;

    abstract MovingObjectPosition trace(Vec3 start, Vec3 end);

    void invalidate() {
        valid = false;
    }

    /** 方向为从焦点指向镜头的单位向量。 */
    double resolve(double x, double y, double z, double dx, double dy, double dz,
                   double range, double preferredMinimum) {
        if (!valid || this.x != x || this.y != y || this.z != z
                || this.dx != dx || this.dy != dy || this.dz != dz || this.range != range) {
            hitDistance = firstHit(x, y, z, dx, dy, dz, range);
            this.x = x;
            this.y = y;
            this.z = z;
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
            this.range = range;
            valid = true;
        }
        if (hitDistance > range) {
            return range;
        }
        // 通常预留 0.4 格。狭小空间可缩小余量，但不能为满足最小距离而穿过墙。
        double preferred = Math.max(preferredMinimum, hitDistance - 0.4D);
        return Math.max(0.0D, Math.min(preferred, hitDistance - 0.2D));
    }

    private double firstHit(double x, double y, double z, double dx, double dy, double dz,
                            double range) {
        for (double from = 0.0D; from < range; from += SEGMENT) {
            double to = Math.min(range, from + SEGMENT);
            Vec3 start = Vec3.createVectorHelper(x + dx * from, y + dy * from, z + dz * from);
            Vec3 end = Vec3.createVectorHelper(x + dx * to, y + dy * to, z + dz * to);
            MovingObjectPosition hit = trace(start, end);
            if (hit != null && hit.hitVec != null) {
                // World.rayTraceBlocks 会原地移动 start，必须从未改写的焦点计算距离。
                return Math.sqrt(hit.hitVec.squareDistanceTo(x, y, z));
            }
        }
        return Double.POSITIVE_INFINITY;
    }
}
