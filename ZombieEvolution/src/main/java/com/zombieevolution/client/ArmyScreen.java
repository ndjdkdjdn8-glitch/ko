package com.zombieevolution.client;

import com.zombieevolution.Abilities;
import com.zombieevolution.Network;
import com.zombieevolution.PlayerData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Recruit and give orders to the followers. */
public class ArmyScreen extends MenuScreen {
    public ArmyScreen() { super(2); }

    @Override
    protected void init() {
        super.init();
        int x = width / 2 - 75;
        addRenderableWidget(Button.builder(Component.translatable("action.zombieevolution.recruit"),
                b -> Network.send(Network.RECRUIT)).bounds(x, TOP + 40, 150, 20).build());
        for (int mode = 0; mode < 5; mode++) {
            int order = mode;
            addRenderableWidget(Button.builder(Component.translatable("msg.zombieevolution.army" + mode),
                    b -> Network.send(Network.SET_ARMY + order)).bounds(x, TOP + 64 + mode * 22, 150, 20).build());
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        CompoundTag d = data();
        boolean alpha = d.getInt("branch") == PlayerData.ALPHA;
        Component info = alpha
                ? Component.translatable("menu.zombieevolution.army_info", Abilities.armyLimit(level(d)))
                : Component.translatable("msg.zombieevolution.alphaonly");
        g.drawCenteredString(font, info, width / 2, TOP + 8, alpha ? 0xFFFFFF : 0xFF7070);
        g.drawCenteredString(font, Component.translatable("msg.zombieevolution.army" + d.getInt("armyMode")),
                width / 2, TOP + 24, 0xC080FF);
    }
}
