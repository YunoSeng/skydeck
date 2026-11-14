package com.yunoseng.skydeck;

import java.io.File;

import com.yunoseng.skydeck.client.InputHandler;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.Mod.EventHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraftforge.common.MinecraftForge;

/**
 * 云台 SkyDeck —— 纯客户端俯瞰视角模组，适用于 Minecraft 1.7.10 Forge。
 *
 * <p>它把镜头架到玩家上方的“云台”上：可以斜视、俯视、反向斜视，鼠标拖动平移取景，
 * 滚轮推拉远近，进出都带平滑过渡；人物走动时朝向自动跟着镜头，所以 W/A/S/D
 * 永远对应屏幕上的前/左/后/右。</p>
 *
 * <p>模组不写世界、不安实体、不发网络包，退出后世界与原版完全一致。</p>
 *
 * @author YunoSeng
 */
@Mod(modid = SkyDeckMod.MODID, name = SkyDeckMod.NAME, version = SkyDeckMod.VERSION,
        acceptedMinecraftVersions = "[1.7.10]",
        guiFactory = "com.yunoseng.skydeck.client.gui.SkyDeckGuiFactory")
public class SkyDeckMod {

    public static final String MODID = "skydeck";
    public static final String NAME = "云台 SkyDeck";
    public static final String VERSION = "1.1.0";

    @EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        File configFile = new File(event.getModConfigurationDirectory(), MODID + ".cfg");
        SkyDeckConfig.init(configFile);
    }

    @EventHandler
    public void init(FMLInitializationEvent event) {
        // 纯客户端模组：服务端只加载配置，不碰任何客户端类
        if (FMLCommonHandler.instance().getEffectiveSide() != Side.CLIENT) {
            return;
        }
        registerClient();
    }

    @SideOnly(Side.CLIENT)
    private void registerClient() {
        ClientRegistry.registerKeyBinding(KeyBindings.toggle);
        ClientRegistry.registerKeyBinding(KeyBindings.cycleMode);
        ClientRegistry.registerKeyBinding(KeyBindings.recenter);

        // 把 cfg 里存的键位恢复回来（1.7.10 原版不会保存模组键位）
        KeyBindings.applyFromConfig();

        InputHandler handler = new InputHandler();
        FMLCommonHandler.instance().bus().register(handler);      // 输入 / 渲染帧 / Tick
        MinecraftForge.EVENT_BUS.register(handler);              // 鼠标 / 手部渲染 / HUD
    }
}
