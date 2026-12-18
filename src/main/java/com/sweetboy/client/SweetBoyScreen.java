package com.sweetboy.client;

import com.sweetboy.entity.SweetBoyAction;
import com.sweetboy.entity.SweetBoyEntity;
import com.sweetboy.network.ActionPacket;
import com.sweetboy.network.NetworkHandler;
import com.sweetboy.network.OpenMenuPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;

import java.util.List;

/** Меню действий, которое открывается по ПКМ на Сладком. */
public class SweetBoyScreen extends Screen {
    private static final int W = 220;
    private static final int H = 198;

    private final int entityId;
    private int affection;
    private int mood;
    private boolean following;
    private boolean sitting;
    private String line;

    private int left;
    private int top;

    public SweetBoyScreen(OpenMenuPacket msg) {
        super(Component.empty());
        this.entityId = msg.entityId;
        update(msg);
    }

    public int getEntityId() {
        return entityId;
    }

    /** Обновляет состояние после ответа сервера. */
    public void update(OpenMenuPacket msg) {
        this.affection = msg.affection;
        this.mood = msg.mood;
        this.following = msg.following;
        this.sitting = msg.sitting;
        this.line = msg.line;
        if (this.minecraft != null) {
            this.rebuildWidgets();
        }
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;

        int bw = 98;
        int bh = 20;
        int x1 = left + 8;
        int x2 = left + W - 8 - bw;
        int y = top + 96;

        addAction(SweetBoyAction.PAT, "sweetboy.action.pat", x1, y, bw, bh);
        addAction(SweetBoyAction.HUG, "sweetboy.action.hug", x2, y, bw, bh);
        y += 24;
        addAction(SweetBoyAction.KISS, "sweetboy.action.kiss", x1, y, bw, bh);
        addAction(SweetBoyAction.COMPLIMENT, "sweetboy.action.compliment", x2, y, bw, bh);
        y += 24;
        addAction(SweetBoyAction.GIFT, "sweetboy.action.gift", x1, y, bw, bh);
        addAction(SweetBoyAction.TALK, "sweetboy.action.talk", x2, y, bw, bh);
        y += 24;
        addAction(SweetBoyAction.FOLLOW,
                following ? "sweetboy.action.follow_off" : "sweetboy.action.follow_on", x1, y, bw, bh);
        addAction(SweetBoyAction.SIT,
                sitting ? "sweetboy.action.stand" : "sweetboy.action.sit", x2, y, bw, bh);
    }

    private void addAction(SweetBoyAction action, String labelKey, int x, int y, int w, int h) {
        addRenderableWidget(Button.builder(Component.translatable(labelKey),
                        b -> NetworkHandler.CHANNEL.sendToServer(new ActionPacket(entityId, action)))
                .bounds(x, y, w, h)
                .build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);

        g.fill(left, top, left + W, top + H, 0xE0201828);
        g.renderOutline(left, top, W, H, 0xFFFF8FC8);

        Component name = Component.translatable("entity.sweetboy.sweet_boy");
        Entity e = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getEntity(entityId) : null;
        if (e != null) name = e.getDisplayName();
        g.drawCenteredString(font, name, left + W / 2, top + 8, 0xFFB6D9);

        SweetBoyEntity.Mood[] moods = SweetBoyEntity.Mood.values();
        SweetBoyEntity.Mood m = moods[Math.max(0, Math.min(mood, moods.length - 1))];
        Component moodText = Component.translatable("sweetboy.gui.mood",
                Component.translatable("sweetboy.mood." + SweetBoyEntity.moodKey(m)));
        g.drawCenteredString(font, moodText, left + W / 2, top + 21, 0xD8C8FF);

        int bx = left + 10;
        int by = top + 33;
        int bw = W - 20;
        g.fill(bx, by, bx + bw, by + 8, 0xFF3A2A40);
        g.fill(bx, by, bx + bw * affection / 100, by + 8, 0xFFFF6FB5);
        g.renderOutline(bx - 1, by - 1, bw + 2, 10, 0xFF6A4A70);

        Component affText = Component.translatable("sweetboy.gui.affection", affection,
                Component.translatable("sweetboy.level." + SweetBoyEntity.levelKey(affection)));
        g.drawCenteredString(font, affText, left + W / 2, top + 45, 0xFFFFFF);

        if (line != null && !line.isEmpty()) {
            List<FormattedCharSequence> lines = font.split(Component.translatable(line), W - 20);
            int ty = top + 60;
            for (int i = 0; i < lines.size() && i < 4; i++) {
                g.drawString(font, lines.get(i), left + 10, ty, 0xFFE9F4, false);
                ty += 9;
            }
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
