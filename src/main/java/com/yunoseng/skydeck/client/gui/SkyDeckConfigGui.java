package com.yunoseng.skydeck.client.gui;

import java.util.ArrayList;
import java.util.List;

import com.yunoseng.skydeck.KeyBindings;
import com.yunoseng.skydeck.SkyDeckConfig;
import com.yunoseng.skydeck.SkyDeckMod;

import cpw.mods.fml.client.config.GuiConfig;
import cpw.mods.fml.client.config.IConfigElement;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Configuration;

/**
 * 用 Forge 自带的配置界面渲染 skydeck.cfg，不自己画控件。
 */
@SideOnly(Side.CLIENT)
public class SkyDeckConfigGui extends GuiConfig {

    public SkyDeckConfigGui(GuiScreen parentScreen) {
        super(parentScreen, buildElements(), SkyDeckMod.MODID, false, false, "云台 设置");
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private static List<IConfigElement> buildElements() {
        List<IConfigElement> elements = new ArrayList<IConfigElement>();
        Configuration cfg = SkyDeckConfig.config;
        if (cfg != null) {
            elements.add(new ConfigElement(cfg.getCategory(SkyDeckConfig.CAT_GENERAL)));
            elements.add(new ConfigElement(cfg.getCategory(SkyDeckConfig.CAT_CAMERA)));
            elements.add(new ConfigElement(cfg.getCategory(SkyDeckConfig.CAT_CONTROL)));
        }
        return elements;
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        SkyDeckConfig.syncFromConfig();
        // 如果是在配置界面里改了键位数字，立刻生效（否则 tick 轮询会把旧值写回去）
        KeyBindings.applyFromConfig();
    }
}
