package com.denfop.utils;

import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;

/**
 * Safe wrapper around LWJGL {@link Keyboard} so that shared code (e.g. tile tooltips that are
 * also read by server side probe providers) does not blow up on a dedicated server.
 */
public final class KeyboardUtils {

    private KeyboardUtils() {
    }

    public static boolean isKeyDown(int key) {
        if (FMLCommonHandler.instance().getSide() != Side.CLIENT) {
            return false;
        }
        try {
            return Keyboard.isKeyDown(key);
        } catch (Throwable ignored) {
            return false;
        }
    }

}
