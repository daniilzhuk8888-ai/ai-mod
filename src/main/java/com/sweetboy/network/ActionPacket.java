package com.sweetboy.network;

import com.sweetboy.entity.SweetBoyAction;
import com.sweetboy.entity.SweetBoyEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Клиент -> сервер: игрок нажал кнопку действия в меню. */
public class ActionPacket {
    private final int entityId;
    private final int action;

    public ActionPacket(int entityId, SweetBoyAction action) {
        this(entityId, action.ordinal());
    }

    private ActionPacket(int entityId, int action) {
        this.entityId = entityId;
        this.action = action;
    }

    public static void encode(ActionPacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.entityId);
        buf.writeVarInt(m.action);
    }

    public static ActionPacket decode(FriendlyByteBuf buf) {
        return new ActionPacket(buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(ActionPacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer player = c.getSender();
            if (player == null) return;
            SweetBoyAction[] actions = SweetBoyAction.values();
            if (msg.action < 0 || msg.action >= actions.length) return;
            Entity e = player.level().getEntity(msg.entityId);
            // проверка дистанции на сервере — клиенту не доверяем
            if (e instanceof SweetBoyEntity boy && boy.isAlive() && boy.distanceToSqr(player) <= 36.0D) {
                String line = boy.handleAction(player, actions[msg.action]);
                boy.sendState(player, line);
            }
        });
        c.setPacketHandled(true);
    }
}
