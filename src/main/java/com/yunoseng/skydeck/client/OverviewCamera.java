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
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;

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
    private final CameraClip clip = new CameraClip() {
        @Override
        MovingObjectPosition trace(Vec3 start, Vec3 end) {
            return mc.theWorld.rayTraceBlocks(start, end);
        }
    };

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
    private ViewMode hudMode;
    private int hudDistance;
    private String hudPosition, hudKeys, hudLanguage;
    private int hudToggle, hudCycle, hudRecenter;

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
        targetYaw = wrapDeg(entryYaw + mode.azimuthOffset);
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

    /** 方块、区块及世界状态均可在 tick 间变化。 */
    public void beginTick() {
        clip.invalidate();
        if (isActive()) {
            checkContext();
        }
    }

    private boolean checkContext() {
        if (mc.theWorld == null || mc.thePlayer == null || savedWorld != mc.theWorld
                || savedPlayer != mc.thePlayer || !mc.thePlayer.isEntityAlive()
                || (installed && mc.renderViewEntity != camera)) {
            uninstall();
            return false;
        }
        return true;
    }

    // ==================================================================
    // 进入 / 退出
    // ==================================================================

    private void requestEnter() {
        if (on || mc.thePlayer == null || mc.theWorld == null || !mc.thePlayer.isEntityAlive()) {
            return;
        }
        on = true;
        if (progress <= 0.0F) {
            EntityClientPlayerMP player = mc.thePlayer;
            savedPlayerPitch = player.rotationPitch;
            savedWorld = mc.theWorld;
            savedPlayer = player;
            camYaw = targetYaw = wrapDeg(player.rotationYaw);
            entryYaw = wrapDeg(camYaw - mode.azimuthOffset);
            camPitch = targetPitch = modePitch(mode);
            distance = targetDistance = SkyDeckConfig.clamp(SkyDeckConfig.defaultDistance,
                    SkyDeckConfig.minDistance, SkyDeckConfig.maxDistance);
            panX = 0.0D;
            panZ = 0.0D;
            clip.invalidate();
            lastFrameNanos = 0L;
        }
        if (SkyDeckConfig.announceInChat) {
            announce("§b[云台] §r开启 · " + mode.displayName + "  " + controlsText());
        }
    }

    private void requestExit() {
        if (!on) {
            return;
        }
        on = false;
        if (!installed) {
            uninstall();
        }
        announce("§b[云台] §r关闭");
    }

    private void setMode(ViewMode next) {
        if (next == null || next == mode) {
            return;
        }
        float delta = wrapDeg(next.azimuthOffset - mode.azimuthOffset);
        targetYaw = wrapDeg(targetYaw + delta);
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
            return;
        }
        if (!checkContext()) {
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

        float step = SkyDeckConfig.transitionMs == 0 ? 1.0F : dtMs / SkyDeckConfig.transitionMs;
        progress = on ? Math.min(1.0F, progress + step) : Math.max(0.0F, progress - step);

        if (progress <= 0.0F && !on) {
            uninstall();
            return;
        }
        install();

        // ---- 角度 / 视距缓动（换机位、滚轮都用同一套时间常数） ----
        float ease = (float) (1.0D - Math.exp(-dtMs / 110.0D));
        camYaw = wrapDeg(camYaw + wrapDeg(targetYaw - camYaw) * ease);
        camPitch += (targetPitch - camPitch) * ease;
        distance += (targetDistance - distance) * ease;
        if (Math.abs(targetDistance - distance) < 1.0e-5D) {
            distance = targetDistance;
        }

        EntityClientPlayerMP player = mc.thePlayer;

        // ---- 焦点：人物眼睛（插值）+ 平移量 ----
        double px = lerp(player.prevPosX, player.posX, partialTicks);
        double py = lerp(player.prevPosY, player.posY, partialTicks);
        double pz = lerp(player.prevPosZ, player.posZ, partialTicks);
        // 本地玩家 posY 已含 yOffset。与 EntityRenderer.orientCamera 使用同一原点。
        double eyeY = eyeY(py, player.yOffset);

        float blend = smooth(progress);
        double focusX = px + panX * blend;
        double focusY = eyeY;
        double focusZ = pz + panZ * blend;

        // ---- 视线方向（1.7.10 约定：pitch 为正表示低头） ----
        double yawRad = Math.toRadians(camYaw);
        double pitchRad = Math.toRadians(camPitch);
        double cosPitch = Math.cos(pitchRad);
        double dirX = -Math.sin(yawRad) * cosPitch;
        double dirY = -Math.sin(pitchRad);
        double dirZ = Math.cos(yawRad) * cosPitch;

        double dist = SkyDeckConfig.clipCamera
                ? clip.resolve(focusX, focusY, focusZ, -dirX, -dirY, -dirZ,
                        distance, SkyDeckConfig.minClipDistance)
                : distance;
        effectiveDistance = (float) dist;

        // 过渡中也沿本帧实际焦点的射线收镜。
        double viewX = focusX - dirX * dist * blend;
        double viewY = focusY - dirY * dist * blend;
        double viewZ = focusZ - dirZ * dist * blend;
        float viewPitch = (float) lerp(savedPlayerPitch, camPitch, blend);

        applyCamera(viewX, viewY, viewZ, camYaw, viewPitch);

        // ---- 锁定人物朝向，让移动方向跟着镜头走 ----
        alignPlayer(player);
        if (mc.gameSettings.thirdPersonView != 0) {
            mc.gameSettings.thirdPersonView = 0;
        }
    }

    private void applyCamera(double x, double y, double z, float yaw, float pitch) {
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
    public void onFrameEnd() {
        if (!installed || !checkContext()) {
            return;
        }
        EntityClientPlayerMP player = mc.thePlayer;

        // MouseEvent 按客户端 tick 派发，mouseHelper 的增量却逐帧刷新。
        // 和 EntityRenderer 使用相同的焦点条件，避免高帧率漏拖和失焦漂移。
        if (mc.currentScreen == null && mc.inGameHasFocus && Display.isActive()) {
            if (Mouse.isButtonDown(0) && !KeyBindings.isCameraButton(0)) {
                panByPixels(mc.mouseHelper.deltaX, mc.mouseHelper.deltaY);
            } else {
                float dYaw = wrapDeg(player.rotationYaw - camYaw);
                float dPitch = player.rotationPitch - savedPlayerPitch;
                // 原版 setAngles 在 ±90° 截断，不能让进场时的玩家俯角锁死镜头。
                if (!mc.gameSettings.smoothCamera && Math.abs(player.rotationPitch) >= 90.0F) {
                    float f = mc.gameSettings.mouseSensitivity * 0.6F + 0.2F;
                    dPitch = mc.mouseHelper.deltaY * f * f * f * 1.2F
                            * (mc.gameSettings.invertMouse ? 1.0F : -1.0F);
                }
                applyLook(dYaw, dPitch);
            }
        }
        // setAngles 同时改了 prevRotation*，两组值都要恢复。
        alignPlayer(player);
    }

    private void alignPlayer(EntityClientPlayerMP player) {
        player.rotationYaw = player.prevRotationYaw = camYaw;
        player.rotationYawHead = player.prevRotationYawHead = camYaw;
        player.rotationPitch = player.prevRotationPitch = savedPlayerPitch;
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
        double worldPerPixel = 2.0D * effectiveDistance * Math.tan(fovRad)
                / Math.max(1, mc.displayHeight);
        worldPerPixel *= SkyDeckConfig.panSensitivity;

        if (SkyDeckConfig.invertPan) {
            dx = -dx;
            dy = -dy;
        }

        double yawRad = Math.toRadians(camYaw);
        double cos = Math.cos(yawRad);
        double sin = Math.sin(yawRad);
        // LWJGL 向上拖时 dy 为正。焦点向拖动的反方向平移。
        panX += (cos * dx + sin * dy) * worldPerPixel;
        panZ += (sin * dx - cos * dy) * worldPerPixel;

        double maxPan = SkyDeckConfig.maxPan;
        double radiusSquared = panX * panX + panZ * panZ;
        if (radiusSquared > maxPan * maxPan) {
            double scale = maxPan / Math.sqrt(radiusSquared);
            panX *= scale;
            panZ *= scale;
        }
    }

    // ==================================================================
    // 挂载 / 卸载相机
    // ==================================================================

    private void install() {
        if (installed) {
            return;
        }
        camera = new CameraEntity(mc.theWorld);
        savedRenderView = mc.renderViewEntity;
        savedThirdPersonView = mc.gameSettings.thirdPersonView;
        mc.gameSettings.thirdPersonView = 0;
        mc.renderViewEntity = camera;
        installed = true;
    }

    private void uninstall() {
        boolean samePlayer = savedPlayer != null && mc.thePlayer == savedPlayer
                && mc.theWorld != null && mc.theWorld == savedWorld;
        if (installed && mc.renderViewEntity == camera) {
            if (samePlayer) {
                mc.renderViewEntity = savedRenderView != null ? savedRenderView : savedPlayer;
                alignPlayer(savedPlayer);
            } else {
                // 不把旧世界的实体挂回新世界。
                mc.renderViewEntity = mc.thePlayer != null && mc.thePlayer.worldObj == mc.theWorld
                        ? mc.thePlayer : null;
            }
        }
        if (installed && (mc.renderViewEntity == savedRenderView
                || mc.renderViewEntity == mc.thePlayer || mc.renderViewEntity == null)) {
            mc.gameSettings.thirdPersonView = savedThirdPersonView;
        }
        on = installed = false;
        camera = null;
        savedRenderView = null;
        savedWorld = null;
        savedPlayer = null;
        progress = effectiveDistance = 0.0F;
        lastFrameNanos = 0L;
        clip.invalidate();
    }

    // ==================================================================
    // HUD
    // ==================================================================

    public void drawHud() {
        if (!SkyDeckConfig.showHud || !on || progress < 0.15F || mc.fontRenderer == null) {
            return;
        }
        FontRenderer fr = mc.fontRenderer;
        int rounded = Math.round(effectiveDistance);
        if (mode != hudMode || rounded != hudDistance) {
            hudMode = mode;
            hudDistance = rounded;
            hudPosition = "云台 · " + mode.displayName + "  " + rounded + " 格";
        }
        fr.drawStringWithShadow(hudPosition, 8, 8, 0xFFFFFF);
        fr.drawStringWithShadow(controlsText(), 8, 19, 0xFFFFFF);
    }

    private String controlsText() {
        int toggle = KeyBindings.toggle.getKeyCode();
        int cycle = KeyBindings.cycleMode.getKeyCode();
        int recenter = KeyBindings.recenter.getKeyCode();
        String language = mc.gameSettings.language;
        if (hudKeys == null || toggle != hudToggle || cycle != hudCycle
                || recenter != hudRecenter || language != hudLanguage) {
            hudToggle = toggle;
            hudCycle = cycle;
            hudRecenter = recenter;
            hudLanguage = language;
            hudKeys = keyName(toggle) + " 退出  " + keyName(cycle) + " 机位  "
                    + keyName(recenter) + " 复位  "
                    + (KeyBindings.isCameraButton(0) ? "" : "左键平移  ") + "滚轮缩放";
        }
        return hudKeys;
    }

    private static String keyName(int keyCode) {
        if (keyCode == 0) {
            return "未绑定";
        }
        String name = net.minecraft.client.settings.GameSettings.getKeyDisplayString(keyCode);
        return name == null || name.length() == 0 ? "?" : name;
    }

    // ==================================================================
    // 小工具
    // ==================================================================

    static double eyeY(double posY, float yOffset) {
        return posY - (yOffset - 1.62F);
    }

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
