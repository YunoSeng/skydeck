package com.yunoseng.skydeck.client;

import com.yunoseng.skydeck.KeyBindings;
import com.yunoseng.skydeck.SkyDeckConfig;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/**
 * 云台视角的全部状态机与几何计算。
 *
 * <p>镜头不是“围着人物转的第三人称”，而是架在人物上方的一个云台：
 * 位置 = 焦点（人物眼睛 + 平移量）沿着视线方向往回拉 {@code distance} 格。
 * 焦点始终盯着人物，所以人物走动时画面自然跟随；鼠标拖动只改焦点，不改角度，
 * 这就是“平移镜头”与“转向”的区别。</p>
 *
 * <p>进出场用 {@link #progress} 做 0→1 的缓动，配合位置/俯角插值，
 * 从第一人称平滑升到俯瞰，退出时再平滑落回。</p>
 */
@SideOnly(Side.CLIENT)
public class OverviewCamera {

    public static final OverviewCamera INSTANCE = new OverviewCamera();

    /** 三种机位。反向斜视就是从对面看回来（方位角 +180°）。 */
    public enum ViewMode {
        OBLIQUE("斜视", 0.0F),
        TOP("俯视", 0.0F),
        REVERSE("反向斜视", 180.0F);

        public final String displayName;
        public final float azimuthOffset;

        ViewMode(String displayName, float azimuthOffset) {
            this.displayName = displayName;
            this.azimuthOffset = azimuthOffset;
        }
    }

    private final Minecraft mc = Minecraft.getMinecraft();

    // ---- 相机实体与状态保存 ----
    private CameraEntity camera;
    private EntityLivingBase savedRenderView;
    private int savedThirdPersonView = 0;
    private float savedPlayerPitch = 0.0F;
    private World savedWorld;
    private EntityClientPlayerMP savedPlayer;

    // ---- 开关与过渡 ----
    private boolean on = false;        // 玩家是否要求进入俯瞰
    private boolean installed = false; // renderViewEntity 是否已经被换成相机
    private float progress = 0.0F;     // 0 = 原版第一人称，1 = 完全俯瞰
    private long lastFrameNanos = 0L;

    // ---- 机位参数 ----
    private ViewMode mode = ViewMode.OBLIQUE;
    private float camYaw = 0.0F;
    private float camPitch = 45.0F;
    private float targetYaw = 0.0F;
    private float targetPitch = 45.0F;
    private double distance = 24.0D;
    private double targetDistance = 24.0D;
    private double panX = 0.0D;
    private double panZ = 0.0D;
    private float entryYaw = 0.0F;
    private float effectiveDistance = 0.0F;
    /** 左键是否按住（由 InputHandler 从 MouseEvent 喂进来，避免依赖 LWJGL 轮询） */
    private boolean dragHeld = false;
    /** 本帧是否真的收到了鼠标位移事件（防止窗口失焦时用陈旧增量反复平移） */
    private boolean mouseMoved = false;

    private OverviewCamera() {
    }

    // ==================================================================
    // 对外接口
    // ==================================================================

    /** 是否处于云台状态（含进出场过渡） */
    public boolean isActive() {
        return on || progress > 0.0F;
    }

    public ViewMode getMode() {
        return mode;
    }

    public float getProgress() {
        return progress;
    }

    public double getEffectiveDistance() {
        return effectiveDistance;
    }

    public void toggle() {
        if (on) {
            requestExit();
        } else {
            requestEnter();
        }
    }

    public void cycleMode() {
        if (!on) {
            return;
        }
        ViewMode[] all = ViewMode.values();
        setMode(all[(mode.ordinal() + 1) % all.length]);
    }

    /** 复位：焦点回到人物、视距回到默认值、俯角回到当前机位的角度 */
    public void recenter() {
        if (!on) {
            return;
        }
        panX = 0.0D;
        panZ = 0.0D;
        targetDistance = SkyDeckConfig.defaultDistance;
        targetPitch = modePitch(mode);
        targetYaw = entryYaw;
    }

    /** 左键按下 / 抬起（由 InputHandler 在 MouseEvent 里同步） */
    public void setDragHeld(boolean held) {
        this.dragHeld = held;
    }

    /** 收到鼠标位移事件时打个标记，帧末消费掉 */
    public void markMouseMoved() {
        this.mouseMoved = true;
    }

    /** 滚轮推拉视距：dWheel > 0 表示向前滚（拉近） */
    public void onScroll(int dWheel) {
        if (!on || dWheel == 0) {
            return;
        }
        double factor = Math.pow(SkyDeckConfig.wheelStep, -dWheel / 120.0D);
        targetDistance = SkyDeckConfig.clamp(targetDistance * factor,
                SkyDeckConfig.minDistance, SkyDeckConfig.maxDistance);
    }

    /** 世界卸载 / 玩家消失时的兜底还原 */
    public void hardReset() {
        if (installed && mc.renderViewEntity == camera) {
            EntityLivingBase back = (savedRenderView != null && savedRenderView != camera)
                    ? savedRenderView : mc.thePlayer;
            mc.renderViewEntity = back;
        }
        if (installed) {
            mc.gameSettings.thirdPersonView = savedThirdPersonView;
        }
        installed = false;
        camera = null;
        savedRenderView = null;
        savedWorld = null;
        savedPlayer = null;
        progress = 0.0F;
        lastFrameNanos = 0L;
        on = false;
    }

    // ==================================================================
    // 进入 / 退出
    // ==================================================================

    private void requestEnter() {
        if (on || mc.thePlayer == null || mc.theWorld == null) {
            return;
        }
        on = true;
        if (progress <= 0.0F) {
            EntityClientPlayerMP player = mc.thePlayer;
            savedPlayerPitch = player.rotationPitch;
            savedWorld = mc.theWorld;
            savedPlayer = player;
            camYaw = targetYaw = player.rotationYaw;
            entryYaw = player.rotationYaw;
            camPitch = targetPitch = modePitch(mode);
            distance = targetDistance = SkyDeckConfig.clamp(SkyDeckConfig.defaultDistance,
                    SkyDeckConfig.minDistance, SkyDeckConfig.maxDistance);
            panX = 0.0D;
            panZ = 0.0D;
            dragHeld = false;
            mouseMoved = false;
            lastFrameNanos = 0L;
        }
        announce("§b[云台] §r开启 · " + mode.displayName
                + "　（左键拖动平移，滚轮推拉，V 换机位，H 退出）");
    }

    private void requestExit() {
        if (!on) {
            return;
        }
        on = false;
        announce("§b[云台] §r关闭");
    }

    private void setMode(ViewMode next) {
        if (next == null || next == mode) {
            return;
        }
        float delta = wrapDeg(next.azimuthOffset - mode.azimuthOffset);
        targetYaw = camYaw + delta;
        mode = next;
        targetPitch = modePitch(next);
        // 俯视时画面范围会比斜视小，顺手把视距抬一点点，观感更接近
        if (next == ViewMode.TOP) {
            double wanted = Math.max(targetDistance, SkyDeckConfig.defaultDistance * 0.8D);
            targetDistance = Math.min(SkyDeckConfig.maxDistance, wanted);
        }
        announce("§b[云台] §r机位：" + mode.displayName);
    }

    private float modePitch(ViewMode m) {
        float pitch;
        switch (m) {
            case TOP:
                pitch = SkyDeckConfig.topPitch;
                break;
            case REVERSE:
                pitch = SkyDeckConfig.reversePitch;
                break;
            default:
                pitch = SkyDeckConfig.obliquePitch;
                break;
        }
        return SkyDeckConfig.clamp(pitch, SkyDeckConfig.minPitch, SkyDeckConfig.maxPitch);
    }

    private void announce(String text) {
        if (!SkyDeckConfig.announceInChat || mc.thePlayer == null) {
            return;
        }
        mc.thePlayer.addChatMessage(new ChatComponentText(text));
    }

    // ==================================================================
    // 每帧：START（计算镜头）
    // ==================================================================

    public void onFrameStart(float partialTicks) {
        if (!on && progress <= 0.0F) {
            if (installed) {
                uninstall();
            }
            return;
        }
        if (mc.thePlayer == null || mc.theWorld == null
                || (savedWorld != null && savedWorld != mc.theWorld)
                || (savedPlayer != null && savedPlayer != mc.thePlayer)) {
            hardReset();
            return;
        }

        // ---- 过渡进度 ----
        long now = System.nanoTime();
        float dtMs = (lastFrameNanos == 0L) ? 16.0F : (now - lastFrameNanos) / 1.0e6F;
        lastFrameNanos = now;
        if (dtMs < 0.0F) {
            dtMs = 0.0F;
        } else if (dtMs > 250.0F) {
            dtMs = 250.0F;
        }

        float step = dtMs / Math.max(1.0F, (float) SkyDeckConfig.transitionMs);
        progress = on ? Math.min(1.0F, progress + step) : Math.max(0.0F, progress - step);

        if (progress <= 0.0F && !on) {
            uninstall();
            return;
        }
        install();

        // ---- 角度 / 视距缓动（换机位、滚轮都用同一套时间常数） ----
        float ease = (float) (1.0D - Math.exp(-dtMs / 110.0D));
        camYaw = wrapDeg(camYaw + wrapDeg(targetYaw - camYaw) * ease);
        targetYaw = wrapDeg(targetYaw);
        camPitch += (targetPitch - camPitch) * ease;
        distance += (targetDistance - distance) * ease;

        EntityClientPlayerMP player = mc.thePlayer;

        // ---- 焦点：人物眼睛（插值）+ 平移量 ----
        double px = lerp(player.prevPosX, player.posX, partialTicks);
        double py = lerp(player.prevPosY, player.posY, partialTicks);
        double pz = lerp(player.prevPosZ, player.posZ, partialTicks);
        double eyeY = py + 1.62D;

        double focusX = px + panX;
        double focusY = eyeY;
        double focusZ = pz + panZ;

        // ---- 视线方向（1.7.10 约定：pitch 为正表示低头） ----
        float yawRad = (float) Math.toRadians(camYaw);
        float pitchRad = (float) Math.toRadians(camPitch);
        double dirX = -Math.sin(yawRad) * Math.cos(pitchRad);
        double dirY = -Math.sin(pitchRad);
        double dirZ = Math.cos(yawRad) * Math.cos(pitchRad);

        // ---- 视距，并在被方块挡住时自动收镜头 ----
        double dist = distance;
        if (SkyDeckConfig.clipCamera && mc.theWorld != null) {
            Vec3 focusVec = Vec3.createVectorHelper(focusX, focusY, focusZ);
            Vec3 backVec = Vec3.createVectorHelper(
                    focusX - dirX * dist, focusY - dirY * dist, focusZ - dirZ * dist);
            MovingObjectPosition hit = mc.theWorld.rayTraceBlocks(focusVec, backVec);
            if (hit != null && hit.hitVec != null) {
                double hitDist = hit.hitVec.distanceTo(focusVec) - 0.4D;
                if (hitDist > SkyDeckConfig.minClipDistance && hitDist < dist) {
                    dist = hitDist;
                }
            }
        }
        effectiveDistance = (float) dist;

        double camX = focusX - dirX * dist;
        double camY = focusY - dirY * dist;
        double camZ = focusZ - dirZ * dist;

        // ---- 与原版第一人称做插值，得到最终镜头位姿 ----
        float blend = smooth(progress);
        double viewX = lerp(px, camX, blend);
        double viewY = lerp(eyeY, camY, blend);
        double viewZ = lerp(pz, camZ, blend);
        float viewPitch = (float) lerp(savedPlayerPitch, camPitch, blend);

        applyCamera(viewX, viewY, viewZ, camYaw, viewPitch);

        // ---- 锁定人物朝向，让移动方向跟着镜头走 ----
        player.rotationYaw = camYaw;
        player.prevRotationYaw = camYaw;
        player.rotationYawHead = camYaw;
        player.prevRotationYawHead = camYaw;
        player.rotationPitch = savedPlayerPitch;
        if (mc.gameSettings.thirdPersonView != 0) {
            mc.gameSettings.thirdPersonView = 0;
        }
    }

    private void applyCamera(double x, double y, double z, float yaw, float pitch) {
        if (camera == null) {
            return;
        }
        camera.setPosition(x, y, z);
        // 关掉插值：镜头位置已经是本帧算好的最终值，再插值会晚一帧
        camera.prevPosX = x;
        camera.prevPosY = y;
        camera.prevPosZ = z;
        camera.lastTickPosX = x;
        camera.lastTickPosY = y;
        camera.lastTickPosZ = z;
        camera.rotationYaw = yaw;
        camera.prevRotationYaw = yaw;
        camera.rotationPitch = pitch;
        camera.prevRotationPitch = pitch;
        camera.motionX = 0.0D;
        camera.motionY = 0.0D;
        camera.motionZ = 0.0D;
    }

    // ==================================================================
    // 每帧：END（吃掉鼠标增量）
    // ==================================================================

    /**
     * 原版在这一帧里已经把鼠标位移加到了玩家身上（EntityRenderer 里调用
     * {@code thePlayer.setAngles}）。我们在这里把这份位移“收走”：
     * 按住左键 → 当作平移；否则 → 当作云台转向。最后把玩家朝向复原成锁定值。
     */
    public void onFrameEnd(float partialTicks) {
        if (!installed || mc.thePlayer == null) {
            return;
        }
        EntityClientPlayerMP player = mc.thePlayer;

        float dYaw = wrapDeg(player.rotationYaw - camYaw);
        float dPitch = player.rotationPitch - savedPlayerPitch;

        if (mc.currentScreen != null) {
            dragHeld = false;
        }
        boolean hasFocus = mc.currentScreen == null && mc.inGameHasFocus;
        if (hasFocus) {
            if (dragHeld) {
                // 只有本帧真有位移才平移，避免窗口失焦后用陈旧增量一直飘
                if (mouseMoved) {
                    panByPixels(mc.mouseHelper.deltaX, mc.mouseHelper.deltaY);
                }
            } else {
                applyLook(dYaw, dPitch);
            }
        }
        mouseMoved = false;

        // 复原玩家朝向（否则下一帧 tick 里的移动方向会歪掉）
        player.rotationYaw = camYaw;
        player.rotationPitch = savedPlayerPitch;
    }

    private void applyLook(float dYaw, float dPitch) {
        // 过滤服务器位置/朝向修正造成的异常跳变
        if (Math.abs(dYaw) > 90.0F) {
            dYaw = 0.0F;
        }
        if (Math.abs(dPitch) > 90.0F) {
            dPitch = 0.0F;
        }
        camYaw = wrapDeg(camYaw + dYaw);
        targetYaw = wrapDeg(targetYaw + dYaw);
        camPitch = SkyDeckConfig.clamp(camPitch + dPitch, SkyDeckConfig.minPitch, SkyDeckConfig.maxPitch);
        targetPitch = SkyDeckConfig.clamp(targetPitch + dPitch, SkyDeckConfig.minPitch, SkyDeckConfig.maxPitch);
    }

    /**
     * 把屏幕像素位移换算成地面上的平移量。
     * 换算基准：焦点所在深度平面上，1 像素对应多少格。
     */
    private void panByPixels(int dx, int dy) {
        if (dx == 0 && dy == 0) {
            return;
        }
        double fovRad = Math.toRadians(mc.gameSettings.fovSetting * 0.5F);
        double worldPerPixel = 2.0D * distance * Math.tan(fovRad)
                / Math.max(1, mc.displayHeight);
        worldPerPixel *= SkyDeckConfig.panSensitivity;

        if (SkyDeckConfig.invertPan) {
            dx = -dx;
            dy = -dy;
        }

        float yawRad = (float) Math.toRadians(camYaw);
        // 屏幕右方向（水平面内）
        double rightX = -Math.cos(yawRad);
        double rightZ = -Math.sin(yawRad);
        // 屏幕上方向在水平面内的投影
        double forwardX = -Math.sin(yawRad);
        double forwardZ = Math.cos(yawRad);

        // “抓住画面拖动”：向右拖，画面跟着向右走，所以焦点往左移
        panX -= rightX * dx * worldPerPixel;
        panZ -= rightZ * dx * worldPerPixel;
        // 向下拖，画面往下走，焦点往远处走
        panX += forwardX * dy * worldPerPixel;
        panZ += forwardZ * dy * worldPerPixel;

        double maxPan = SkyDeckConfig.maxPan;
        panX = SkyDeckConfig.clamp(panX, -maxPan, maxPan);
        panZ = SkyDeckConfig.clamp(panZ, -maxPan, maxPan);
    }

    // ==================================================================
    // 挂载 / 卸载相机
    // ==================================================================

    private void install() {
        if (installed) {
            return;
        }
        if (camera == null) {
            camera = new CameraEntity(mc.theWorld);
            camera.yOffset = 1.62F;
        }
        savedRenderView = mc.renderViewEntity;
        savedThirdPersonView = mc.gameSettings.thirdPersonView;
        mc.gameSettings.thirdPersonView = 0;
        mc.renderViewEntity = camera;
        installed = true;
    }

    private void uninstall() {
        EntityClientPlayerMP player = mc.thePlayer;
        if (installed) {
            if (mc.renderViewEntity == camera) {
                EntityLivingBase back = (savedRenderView != null && savedRenderView != camera)
                        ? savedRenderView : player;
                mc.renderViewEntity = back;
            }
            mc.gameSettings.thirdPersonView = savedThirdPersonView;
        }
        if (player != null && camera != null) {
            player.rotationYaw = camYaw;
            player.prevRotationYaw = camYaw;
            player.rotationYawHead = camYaw;
            player.prevRotationYawHead = camYaw;
            player.rotationPitch = savedPlayerPitch;
            player.prevRotationPitch = savedPlayerPitch;
        }
        installed = false;
        camera = null;
        savedRenderView = null;
        savedWorld = null;
        savedPlayer = null;
        progress = 0.0F;
        lastFrameNanos = 0L;
    }

    // ==================================================================
    // HUD
    // ==================================================================

    public void drawHud() {
        if (!SkyDeckConfig.showHud || !on || progress < 0.15F || mc.fontRenderer == null) {
            return;
        }
        FontRenderer fr = mc.fontRenderer;
        String line1 = "云台 · " + mode.displayName + "　距离 " + Math.round(effectiveDistance) + " 格";
        String line2 = keyName(KeyBindings.toggle.getKeyCode()) + " 退出　"
                + keyName(KeyBindings.cycleMode.getKeyCode()) + " 换机位　"
                + keyName(KeyBindings.recenter.getKeyCode()) + " 复位　"
                + "左键拖动平移　滚轮推拉";

        int x = 8;
        int y = 8;
        fr.drawStringWithShadow(line1, x, y, 0xFFFFFF);
        fr.drawStringWithShadow(line2, x, y + 11, 0xAAAAAA);
    }

    private static String keyName(int keyCode) {
        String name = net.minecraft.client.settings.GameSettings.getKeyDisplayString(keyCode);
        return name == null || name.length() == 0 ? "?" : name;
    }

    // ==================================================================
    // 小工具
    // ==================================================================

    private static double lerp(double a, double b, float t) {
        return a + (b - a) * t;
    }

    private static float smooth(float x) {
        if (x <= 0.0F) {
            return 0.0F;
        }
        if (x >= 1.0F) {
            return 1.0F;
        }
        return x * x * (3.0F - 2.0F * x);
    }

    private static float wrapDeg(float angle) {
        angle = angle % 360.0F;
        if (angle >= 180.0F) {
            angle -= 360.0F;
        }
        if (angle < -180.0F) {
            angle += 360.0F;
        }
        return angle;
    }
}
