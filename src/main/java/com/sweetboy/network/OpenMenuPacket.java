package com.sweetboy.network;

import com.sweetboy.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Сервер -> клиент: открыть (или обновить) меню взаимодействия. */
public class OpenMenuPacket {
    public final int entityId;
    public final int affection;
    public final int mood;
    public final boolean following;
    public final boolean sitting;
    public final String line;

    public OpenMenuPacket(int entityId, int affection, int mood, boolean following, boolean sitting, String line) {
        this.entityId = entityId;
        this.affection = affection;
        this.mood = mood;
        this.following = following;
        this.sitting = sitting;
        this.line = line;
    }

    public static void encode(OpenMenuPacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.entityId);
        buf.writeVarInt(m.affection);
        buf.writeVarInt(m.mood);
        buf.writeBoolean(m.following);
        buf.writeBoolean(m.sitting);
        buf.writeUtf(m.line, 128);
    }

    public static OpenMenuPacket decode(FriendlyByteBuf buf) {
        return new OpenMenuPacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readBoolean(), buf.readBoolean(), buf.readUtf(128));
    }

    public static void handle(OpenMenuPacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.handleOpen(msg)));
        c.setPacketHandled(true);
    }
}
