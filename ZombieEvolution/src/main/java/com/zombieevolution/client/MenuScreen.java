package com.zombieevolution.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Supplier;

/** Base of every mod menu: the same tab bar on top links all the pages. */
public abstract class MenuScreen extends Screen {
    private static final String[] TABS = {"actions", "tree", "army", "guide", "settings"};
    private static final List<Supplier<Screen>> PAGES =
            List.of(ActionScreen::new, EvolutionScreen::new, ArmyScreen::new, GuideScreen::new, SettingsScreen::new);
    /** First free line under the tab bar. */
    protected static final int TOP = 28;
    private final int tab;

    protected MenuScreen(int tab) {
        super(Component.translatable("tab.zombieevolution." + TABS[tab]));
        this.tab = tab;
    }

    @Override
    protected void init() {
        int w = Math.min(80, (width - 4) / TABS.length);
        int left = (width - w * TABS.length) / 2;
        for (int i = 0; i < TABS.length; i++) {
            int page = i;
            Button b = addRenderableWidget(Button.builder(Component.translatable("tab.zombieevolution." + TABS[i]),
                    x -> minecraft.setScreen(PAGES.get(page).get())).bounds(left + i * w, 4, w - 2, 20).build());
            b.active = i != tab;
        }
    }

    protected CompoundTag data() {
        return minecraft.player == null ? new CompoundTag() : ClientState.get(minecraft.player.getUUID());
    }

    protected static int level(CompoundTag d) {
        return d.getInt("branch") == 0 ? 0 : Math.min(5, 1 + d.getInt("xp") / 100);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partial);
    }

    @Override public boolean isPauseScreen() { return false; }
}
