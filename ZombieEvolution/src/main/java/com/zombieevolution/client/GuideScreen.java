package com.zombieevolution.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** In-game manual; the first page says what to do next. */
public class GuideScreen extends MenuScreen {
    private static final int PAGES = 6;
    private static int page;

    public GuideScreen() { super(3); }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Button.builder(Component.literal("<"), b -> page = (page + PAGES - 1) % PAGES)
                .bounds(width / 2 - 70, height - 24, 40, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> page = (page + 1) % PAGES)
                .bounds(width / 2 + 30, height - 24, 40, 20).build());
    }

    private Component next() {
        CompoundTag d = data();
        int stage = d.getInt("stage");
        String key = stage == 0 ? "infect" : stage < 5 ? "wait" : d.getInt("branch") == 0 ? "branch"
                : level(d) < 5 ? "level" : "boss";
        return Component.translatable("guide.zombieevolution.next_" + key);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int w = Math.min(320, width - 20), x = (width - w) / 2, y = TOP + 4;
        Component text = page == 0 ? next() : Component.translatable("guide.zombieevolution.page" + page);
        for (FormattedCharSequence line : font.split(text, w)) {
            g.drawString(font, line, x, y, 0xFFFFFF);
            y += 11;
        }
        g.drawCenteredString(font, (page + 1) + " / " + PAGES, width / 2, height - 18, 0xAAAAAA);
    }
}
