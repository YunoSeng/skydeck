package com.yunoseng.skydeck.client;

import com.yunoseng.skydeck.KeyBindings;
import com.yunoseng.skydeck.SkyDeckConfig;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import org.lwjgl.input.Mouse;

/**
 * 所有 Forge 事件入口，逻辑都在 {@link OverviewCamera} 里。
 */
@SideOnly(Side.CLIENT)
public class InputHandler {

    private final Minecraft mc = Minecraft.getMinecraft();

    private boolean keysRestored;

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        handleBindings();
    }

    @SubscribeEvent
    public void onMouseInput(InputEvent.MouseInputEvent event) {
        if (Mouse.getEventButtonState() && KeyBindings.isCameraButton(Mouse.getEventButton())) {
            handleBindings();
        }
    }

    private void handleBindings() {
        // 先消费按键，避免在界面中按下的快捷键延迟到关界面后触发。
        boolean toggle = KeyBindings.toggle.isPressed();
        boolean cycle = KeyBindings.cycleMode.isPressed();
        boolean recenter = KeyBindings.recenter.isPressed();

        if (mc.thePlayer == null || mc.currentScreen != null || !mc.inGameHasFocus) {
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
        // 输入事件位于原版设置按键状态之后、执行攻击/使用之前。
        if (OverviewCamera.INSTANCE.isActive()) {
            suppressActions(mc.gameSettings);
        }
    }

    private static void suppressActions(GameSettings settings) {
        release(settings.keyBindAttack);
        release(settings.keyBindUseItem);
        release(settings.keyBindPickBlock);
    }

    static void release(KeyBinding binding) {
        if (binding.getIsKeyPressed()) {
            KeyBinding.setKeyBindState(binding.getKeyCode(), false);
        }
        // 同时清掉进入云台前已排队的点击，长按状态和按下次数彼此独立。
        while (binding.isPressed()) {
            // drain
        }
    }

    /** 滚轮不切换物品。放行松键、模组改绑键和无关侧键。 */
    @SubscribeEvent
    public void onMouse(MouseEvent event) {
        if ((event.dwheel == 0 && !event.buttonstate) || mc.currentScreen != null
                || !mc.inGameHasFocus || !OverviewCamera.INSTANCE.isActive()) {
            return;
        }
        if (event.dwheel != 0) {
            OverviewCamera.INSTANCE.onScroll(event.dwheel);
            event.setCanceled(true);
        } else if (event.button >= 0 && !KeyBindings.isCameraButton(event.button)) {
            int code = event.button - 100;
            GameSettings settings = mc.gameSettings;
            if (event.button == 0 || code == settings.keyBindAttack.getKeyCode()
                    || code == settings.keyBindUseItem.getKeyCode()
                    || code == settings.keyBindPickBlock.getKeyCode()) {
                event.setCanceled(true);
            }
        }
    }

    // ---------------- 渲染帧 ----------------

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            OverviewCamera.INSTANCE.onFrameStart(event.renderTickTime);
        } else {
            OverviewCamera.INSTANCE.onFrameEnd();
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            if (!keysRestored) {
                KeyBindings.applyFromConfig();
                keysRestored = true;
            }
            OverviewCamera.INSTANCE.beginTick();
            if (OverviewCamera.INSTANCE.isActive() && mc.currentScreen == null) {
                suppressActions(mc.gameSettings);
            }
        } else if (keysRestored) {
            SkyDeckConfig.persistKeyCodes(
                    KeyBindings.toggle.getKeyCode(),
                    KeyBindings.cycleMode.getKeyCode(),
                    KeyBindings.recenter.getKeyCode());
        }
    }

    /** 俯瞰时隐藏第一人称手臂 */
    @SubscribeEvent
    public void onRenderHand(RenderHandEvent event) {
        if (SkyDeckConfig.hideHand && OverviewCamera.INSTANCE.isActive()) {
            event.setCanceled(true);
        }
    }

    /** 云台禁止交互，屏幕中心的准星会遮住正在跟随的玩家。 */
    @SubscribeEvent
    public void onCrosshair(RenderGameOverlayEvent.Pre event) {
        if (event.type == RenderGameOverlayEvent.ElementType.CROSSHAIRS
                && OverviewCamera.INSTANCE.isActive()) {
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
