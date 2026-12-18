package com.sweetboy.client;

import com.sweetboy.network.OpenMenuPacket;
import net.minecraft.client.Minecraft;

/** Вызывается только на клиенте (через DistExecutor). */
public class ClientHooks {
    public static void handleOpen(OpenMenuPacket msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof SweetBoyScreen screen && screen.getEntityId() == msg.entityId) {
            screen.update(msg);
        } else {
            mc.setScreen(new SweetBoyScreen(msg));
        }
    }
}
