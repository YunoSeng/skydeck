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
 * <p>相机不加入世界，玩家仍能正常移动并由原版同步位置与朝向。</p>
 *
 * @author YunoSeng
 */
@Mod(modid = SkyDeckMod.MODID, name = SkyDeckMod.NAME, version = SkyDeckMod.VERSION,
        acceptedMinecraftVersions = "[1.7.10]",
        acceptableRemoteVersions = "*",
        guiFactory = "com.yunoseng.skydeck.client.gui.SkyDeckGuiFactory")
public class SkyDeckMod {

    public static final String MODID = "skydeck";
    public static final String NAME = "云台 SkyDeck";
    public static final String VERSION = "@VERSION@";

    @EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        if (!event.getSide().isClient()) {
            return;
        }
        File configFile = new File(event.getModConfigurationDirectory(), MODID + ".cfg");
        SkyDeckConfig.init(configFile);
    }

    @EventHandler
    public void init(FMLInitializationEvent event) {
        if (!event.getSide().isClient()) {
            return;
        }
        registerClient();
    }

    @SideOnly(Side.CLIENT)
    private void registerClient() {
        ClientRegistry.registerKeyBinding(KeyBindings.toggle);
        ClientRegistry.registerKeyBinding(KeyBindings.cycleMode);
        ClientRegistry.registerKeyBinding(KeyBindings.recenter);

        // FML 在 init 之后还会加载 options.txt。由首个客户端 tick 恢复 cfg。
        InputHandler handler = new InputHandler();
        FMLCommonHandler.instance().bus().register(handler);      // 输入 / 渲染帧 / Tick
        MinecraftForge.EVENT_BUS.register(handler);              // 鼠标 / 手部渲染 / HUD
    }
}
