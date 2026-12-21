package com.yunoseng.skydeck;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;

/**
 * 按键绑定（都可以在「选项 -> 控制 -> 云台」里改）：
 * <ul>
 *   <li>H  开关云台视角</li>
 *   <li>V  切换机位：斜视 / 俯视 / 反向斜视</li>
 *   <li>C  复位：镜头回到人物，距离回到默认值</li>
 * </ul>
 *
 * <p>Forge 在初始化末尾会再次读取 options.txt。首个客户端 tick 以已保存的
 * skydeck.cfg 为准，之后跟踪控制菜单里的改动。</p>
 */
@SideOnly(Side.CLIENT)
public class KeyBindings {

    public static final String CATEGORY = "云台";

    /** 开关云台视角，默认 H */
    public static final KeyBinding toggle = new KeyBinding("云台视角", Keyboard.KEY_H, CATEGORY);

    /** 切换机位，默认 V */
    public static final KeyBinding cycleMode = new KeyBinding("切换云台机位", Keyboard.KEY_V, CATEGORY);

    /** 复位镜头，默认 C */
    public static final KeyBinding recenter = new KeyBinding("云台复位", Keyboard.KEY_C, CATEGORY);

    public static boolean isCameraButton(int button) {
        int code = button - 100;
        return button >= 0 && (toggle.getKeyCode() == code || cycleMode.getKeyCode() == code
                || recenter.getKeyCode() == code);
    }

    /**
     * 把 cfg 里存的键位写回 KeyBinding。
     *
     * <p>{@code setKeyCode} 只改了字段，真正按键时查的是 KeyBinding 内部的
     * keyCode→KeyBinding 静态表，所以改完必须重建那张表，否则按新键毫无反应。</p>
     */
    public static void applyFromConfig() {
        toggle.setKeyCode(SkyDeckConfig.toggleKey);
        cycleMode.setKeyCode(SkyDeckConfig.cycleKey);
        recenter.setKeyCode(SkyDeckConfig.recenterKey);
        KeyBinding.resetKeyBindingArrayAndHash();
    }
}
