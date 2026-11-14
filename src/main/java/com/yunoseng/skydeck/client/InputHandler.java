package com.yunoseng.skydeck.client;

import com.yunoseng.skydeck.KeyBindings;
import com.yunoseng.skydeck.SkyDeckConfig;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;

/**
 * 所有 Forge 事件入口，逻辑都在 {@link OverviewCamera} 里。
 */
@SideOnly(Side.CLIENT)
public class InputHandler {

    private final Minecraft mc = Minecraft.getMinecraft();

    // ---------------- 键盘 ----------------

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        // 先把三个键的按下状态都取走（isPressed 会清标志），
        // 否则在界面里按下的键会残留到下次打开背包后才触发。
        boolean toggle = KeyBindings.toggle.isPressed();
        boolean cycle = KeyBindings.cycleMode.isPressed();
        boolean recenter = KeyBindings.recenter.isPressed();

        if (mc.thePlayer == null || mc.currentScreen != null) {
            return;
        }
        if (toggle) {
            OverviewCamera.INSTANCE.toggle();
        }
        if (cycle) {
            OverviewCamera.INSTANCE.cycleMode();
        }
        if (recenter) {
            OverviewCamera.INSTANCE.recenter();
        }
    }

    // ---------------- 鼠标 ----------------

    /**
     * 云台状态下吃掉所有鼠标按键与滚轮：
     * 一来避免在俯瞰画面里误挖方块 / 误点实体，二来防止滚轮把快捷栏切走。
     */
    @SubscribeEvent
    public void onMouse(MouseEvent event) {
        // 左键的按下/抬起要始终同步，否则退出界面后会残留“一直在拖动”
        if (event.button == 0) {
            OverviewCamera.INSTANCE.setDragHeld(mc.currentScreen == null && event.buttonstate);
        }
        if (event.dx != 0 || event.dy != 0) {
            OverviewCamera.INSTANCE.markMouseMoved();
        }
        if (mc.currentScreen != null) {
            return;
        }
        if (!OverviewCamera.INSTANCE.isActive()) {
            return;
        }
        if (event.button >= 0 || event.dwheel != 0) {
            event.setCanceled(true);
        }
        if (event.dwheel != 0) {
            OverviewCamera.INSTANCE.onScroll(event.dwheel);
        }
    }

    // ---------------- 渲染帧 ----------------

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            OverviewCamera.INSTANCE.onFrameStart(event.renderTickTime);
        } else {
            OverviewCamera.INSTANCE.onFrameEnd(event.renderTickTime);
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        // 游戏内改键后立刻把新键码落到 cfg（1.7.10 原版只保存它自己的键位）
        SkyDeckConfig.persistKeyCodes(
                KeyBindings.toggle.getKeyCode(),
                KeyBindings.cycleMode.getKeyCode(),
                KeyBindings.recenter.getKeyCode());

        if (mc.thePlayer == null || mc.theWorld == null) {
            OverviewCamera.INSTANCE.hardReset();
        }
    }

    /** 俯瞰时隐藏第一人称手臂 */
    @SubscribeEvent
    public void onRenderHand(RenderHandEvent event) {
        if (SkyDeckConfig.hideHand && OverviewCamera.INSTANCE.isActive()) {
            event.setCanceled(true);
        }
    }

    /** 左上角的机位提示 */
    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type == RenderGameOverlayEvent.ElementType.TEXT) {
            OverviewCamera.INSTANCE.drawHud();
        }
    }
}
