package com.yunoseng.skydeck.client;

import com.yunoseng.skydeck.KeyBindings;
import com.yunoseng.skydeck.SkyDeckConfig;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.FMLInjectionData;
import net.minecraft.client.settings.KeyBinding;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.lang.reflect.Field;

import static org.junit.Assert.*;

public class ControlsTest {
    @Rule public TemporaryFolder home = new TemporaryFolder();

    private Field minecraftHome;
    private Object oldHome;
    private File config;

    @Before
    public void setUp() throws Exception {
        // Forge Configuration(File) 根据 FML 启动目录计算配置路径。
        minecraftHome = FMLInjectionData.class.getDeclaredField("minecraftHome");
        minecraftHome.setAccessible(true);
        oldHome = minecraftHome.get(null);
        minecraftHome.set(null, home.getRoot());
        config = new File(home.getRoot(), "skydeck.cfg");
        SkyDeckConfig.init(config);
    }

    @After
    public void tearDown() throws Exception {
        minecraftHome.set(null, oldHome);
        SkyDeckConfig.config = null;
        KeyBinding.unPressAllKeys();
    }

    @Test
    public void savedMouseKeyWinsAfterOptionsReloadAndCanBeRebound() {
        SkyDeckConfig.persistKeyCodes(-97, 32, 0);
        SkyDeckConfig.config = null;
        SkyDeckConfig.init(config);
        KeyBindings.toggle.setKeyCode(35);
        KeyBinding.resetKeyBindingArrayAndHash();
        InputHandler handler = new InputHandler();
        handler.onClientTick(new TickEvent.ClientTickEvent(TickEvent.Phase.START));
        assertTrue(KeyBindings.isCameraButton(3));
        assertFalse(KeyBindings.isCameraButton(0));
        KeyBinding.onTick(-97);
        assertTrue(KeyBindings.toggle.isPressed());
        assertEquals(32, KeyBindings.cycleMode.getKeyCode());
        assertEquals(0, KeyBindings.recenter.getKeyCode());
        KeyBindings.toggle.setKeyCode(33);
        handler.onClientTick(new TickEvent.ClientTickEvent(TickEvent.Phase.END));
        handler.onClientTick(new TickEvent.ClientTickEvent(TickEvent.Phase.START));
        assertEquals(33, KeyBindings.toggle.getKeyCode());
        SkyDeckConfig.config = null;
        SkyDeckConfig.init(config);
        assertEquals(33, SkyDeckConfig.toggleKey);
    }

    @Test
    public void heldActionsAndQueuedPressesAreClearedIndependently() {
        KeyBinding action = new KeyBinding("test.action", -99, "test");
        KeyBinding side = new KeyBinding("test.side", -96, "test");
        KeyBinding.setKeyBindState(-99, true);
        KeyBinding.onTick(-99);
        KeyBinding.onTick(-99);
        KeyBinding.onTick(-96);
        InputHandler.release(action);
        assertFalse(action.getIsKeyPressed());
        assertFalse(action.isPressed());
        assertTrue(side.isPressed());
        KeyBinding.onTick(-99);
        assertTrue(action.isPressed());
    }

    @Test
    public void invalidNumbersCannotReachCamera() {
        SkyDeckConfig.config.get("camera", "wheelStep", 1.15D).set("NaN");
        SkyDeckConfig.config.get("camera", "maxDistance", 96D).set("Infinity");
        SkyDeckConfig.config.get("camera", "defaultDistance", 24D).set(-10D);
        SkyDeckConfig.config.get("control", "maxPan", 128D).set(1.0e10D);
        SkyDeckConfig.syncFromConfig();
        assertEquals(1.15, SkyDeckConfig.wheelStep, 0);
        assertEquals(96, SkyDeckConfig.maxDistance, 0);
        assertEquals(6, SkyDeckConfig.defaultDistance, 0);
        assertEquals(1024, SkyDeckConfig.maxPan, 0);
    }
}
