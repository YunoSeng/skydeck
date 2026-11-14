package com.yunoseng.skydeck;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

/**
 * 配置文件：<code>config/skydeck.cfg</code>。
 * 游戏内也可以从「Mods -> 云台 -> Config」直接改。
 */
public class SkyDeckConfig {

    public static final String CAT_GENERAL = "general";
    public static final String CAT_CAMERA = "camera";
    public static final String CAT_CONTROL = "control";

    public static Configuration config;
    private static File configFile;

    // ==================== 通用 ====================

    /** 在屏幕左上角显示机位 / 距离提示 */
    public static boolean showHud = true;
    /** 俯瞰时隐藏第一人称手臂（否则镜头前会浮着一只手） */
    public static boolean hideHand = true;
    /** 进出俯瞰的过渡时长（毫秒），越小切换越快 */
    public static int transitionMs = 550;
    /** 开关时在聊天栏提示一句 */
    public static boolean announceInChat = true;

    // ==================== 镜头 ====================

    /** 默认视距（格） */
    public static double defaultDistance = 24.0D;
    /** 最近视距（格） */
    public static double minDistance = 6.0D;
    /** 最远视距（格） */
    public static double maxDistance = 96.0D;
    /** 滚轮每格推拉的倍率 */
    public static double wheelStep = 1.15D;

    /** 斜视机位的俯角（度，正数表示往下看） */
    public static float obliquePitch = 45.0F;
    /** 反向斜视机位的俯角（度） */
    public static float reversePitch = 45.0F;
    /** 俯视机位的俯角（度），太接近 90 会导致万向锁，默认 89.5 */
    public static float topPitch = 89.5F;
    /** 鼠标可以调整到的俯角下限（度） */
    public static float minPitch = 3.0F;
    /** 鼠标可以调整到的俯角上限（度） */
    public static float maxPitch = 89.5F;

    /** 镜头被方块挡住时自动往前收，避免镜头埋进山体里 */
    public static boolean clipCamera = true;
    /** 自动收镜头时至少保留的距离（格），太小会让室内视角贴脸 */
    public static double minClipDistance = 2.5D;

    // ==================== 操作 ====================

    /** 拖动平移的灵敏度倍数 */
    public static double panSensitivity = 1.0D;
    /** 反向拖动：开启后拖动方向与画面移动方向相反 */
    public static boolean invertPan = false;
    /** 镜头最多可以从人物身边平移多远（格） */
    public static double maxPan = 128.0D;

    // ---- 键位 ----
    // 1.7.10 的 GameSettings 在构造时就把 options.txt 读完了，而那时模组还没注册键位，
    // 所以原版永远读不回模组的按键。这里自己把键码存一份在 cfg 里。
    /** 开关云台视角的按键码（LWJGL 键码，35 = H） */
    public static int toggleKey = 35;
    /** 切换机位的按键码（47 = V） */
    public static int cycleKey = 47;
    /** 复位的按键码（46 = C） */
    public static int recenterKey = 46;

    public static void init(File file) {
        configFile = file;
        if (config == null) {
            config = new Configuration(file);
            load();
        }
    }



    public static void load() {
        if (config == null) {
            return;
        }
        config.load();
        readValues();
        if (config.hasChanged()) {
            config.save();
        }
    }

    /** 配置界面改完值后同步到静态字段并落盘 */
    public static void syncFromConfig() {
        if (config == null) {
            return;
        }
        readValues();
        config.save();
    }

    /**
     * 游戏内改键后把新键码写进 cfg。
     * 只在真的变了的时候写盘，所以每 tick 调用也不会有 IO 负担。
     */
    public static void persistKeyCodes(int toggle, int cycle, int recenter) {
        if (toggle == toggleKey && cycle == cycleKey && recenter == recenterKey) {
            return;
        }
        toggleKey = toggle;
        cycleKey = cycle;
        recenterKey = recenter;
        if (config != null) {
            config.get(CAT_CONTROL, "toggleKey", 35).set(toggle);
            config.get(CAT_CONTROL, "cycleKey", 47).set(cycle);
            config.get(CAT_CONTROL, "recenterKey", 46).set(recenter);
            config.save();
        }
    }

    private static void readValues() {
        showHud = config.getBoolean("showHud", CAT_GENERAL, true,
                "在屏幕左上角显示当前机位与视距提示。");
        hideHand = config.getBoolean("hideHand", CAT_GENERAL, true,
                "俯瞰时隐藏第一人称手臂。");
        transitionMs = config.getInt("transitionMs", CAT_GENERAL, 550, 0, 5000,
                "进出俯瞰视角的过渡时长（毫秒）。0 表示瞬间切换。");
        announceInChat = config.getBoolean("announceInChat", CAT_GENERAL, true,
                "开关云台时在聊天栏提示一句。");

        defaultDistance = config.get(CAT_CAMERA, "defaultDistance", 24.0D,
                "默认视距（格）。俯视时就是镜头离地高度。", 1.0D, 512.0D).getDouble(24.0D);
        minDistance = config.get(CAT_CAMERA, "minDistance", 6.0D,
                "滚轮能推到的最近距离（格）。", 1.0D, 512.0D).getDouble(6.0D);
        maxDistance = config.get(CAT_CAMERA, "maxDistance", 96.0D,
                "滚轮能拉到的最远距离（格）。", 1.0D, 512.0D).getDouble(96.0D);
        wheelStep = config.get(CAT_CAMERA, "wheelStep", 1.15D,
                "滚轮每格的推拉倍率，1.15 表示每格改变 15%。", 1.01D, 3.0D).getDouble(1.15D);

        obliquePitch = (float) config.get(CAT_CAMERA, "obliquePitch", 45.0D,
                "斜视机位的俯角（度）。", 1.0D, 89.9D).getDouble(45.0D);
        reversePitch = (float) config.get(CAT_CAMERA, "reversePitch", 45.0D,
                "反向斜视机位的俯角（度）。", 1.0D, 89.9D).getDouble(45.0D);
        topPitch = (float) config.get(CAT_CAMERA, "topPitch", 89.5D,
                "俯视机位的俯角（度），建议不超过 89.9。", 45.0D, 89.9D).getDouble(89.5D);
        minPitch = (float) config.get(CAT_CAMERA, "minPitch", 3.0D,
                "鼠标能抬到的最小俯角（度）。", 0.0D, 89.0D).getDouble(3.0D);
        maxPitch = (float) config.get(CAT_CAMERA, "maxPitch", 89.5D,
                "鼠标能压到的最大俯角（度）。", 1.0D, 89.9D).getDouble(89.5D);

        clipCamera = config.getBoolean("clipCamera", CAT_CAMERA, true,
                "镜头被方块挡住时自动往前收，避免镜头钻进山体或建筑里。");
        minClipDistance = config.get(CAT_CAMERA, "minClipDistance", 2.5D,
                "自动收镜头时至少保留的距离（格）。", 0.5D, 32.0D).getDouble(2.5D);

        panSensitivity = config.get(CAT_CONTROL, "panSensitivity", 1.0D,
                "左键拖动平移的灵敏度倍数。", 0.05D, 10.0D).getDouble(1.0D);
        invertPan = config.getBoolean("invertPan", CAT_CONTROL, false,
                "反向拖动：开启后拖动方向与画面移动方向相反。");
        maxPan = config.get(CAT_CONTROL, "maxPan", 128.0D,
                "镜头最多可以从人物身边平移多远（格）。", 4.0D, 1024.0D).getDouble(128.0D);
        toggleKey = config.getInt("toggleKey", CAT_CONTROL, 35, 0, 255,
                "开关云台视角的按键码（LWJGL 键码，35 = H）。游戏内改键后会自动写回这里。");
        cycleKey = config.getInt("cycleKey", CAT_CONTROL, 47, 0, 255,
                "切换机位的按键码（47 = V）。");
        recenterKey = config.getInt("recenterKey", CAT_CONTROL, 46, 0, 255,
                "复位镜头的按键码（46 = C）。");

        // ---- 一致性校正 ----
        if (minDistance > maxDistance) {
            double t = minDistance;
            minDistance = maxDistance;
            maxDistance = t;
        }
        defaultDistance = clamp(defaultDistance, minDistance, maxDistance);
        minPitch = clamp(minPitch, 0.0F, 88.0F);
        maxPitch = clamp(maxPitch, minPitch + 1.0F, 89.9F);
        obliquePitch = clamp(obliquePitch, minPitch, maxPitch);
        reversePitch = clamp(reversePitch, minPitch, maxPitch);
        topPitch = clamp(topPitch, minPitch, 89.9F);
        transitionMs = Math.max(0, Math.min(5000, transitionMs));

        if (config.hasChanged()) {
            config.save();
        }
    }

    public static double clamp(double value, double min, double max) {
        return value < min ? min : (value > max ? max : value);
    }

    public static float clamp(float value, float min, float max) {
        return value < min ? min : (value > max ? max : value);
    }
}
