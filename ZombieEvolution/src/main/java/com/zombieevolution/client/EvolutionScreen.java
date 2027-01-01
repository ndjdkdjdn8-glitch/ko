package com.zombieevolution.client;

import com.zombieevolution.Abilities;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Four branches with their abilities; unlocked ones are highlighted. */
public class EvolutionScreen extends MenuScreen {
    public EvolutionScreen() { super(1); }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        CompoundTag d = data();
        int branch = d.getInt("branch");
        int level = level(d);
        g.drawCenteredString(font, "Lv " + level + "   XP " + d.getInt("xp") + " / 400", width / 2, TOP + 2, 0xAAAAAA);
        String[] names = {"brute", "runner", "spitter", "alpha"};
        int[] colors = {0xD03030, 0x3070E0, 0x30C040, 0x9040D0};
        int column = Math.min(195, width / 2 - 2);
        for (int b = 0; b < 4; b++) {
            int x = width / 2 - column + (b % 2) * column + 4;
            int y = TOP + 16 + (b / 2) * 78;
            g.drawString(font, Component.translatable("item.zombieevolution." + names[b] + "_needle"), x, y, colors[b]);
            for (int i = 0; i < 5; i++) {
                Abilities.Ability a = Abilities.ALL[b][i];
                boolean open = branch == b + 1 && i < level;
                g.drawString(font, Component.literal((i + 1) + ". ")
                        .append(Component.translatable("ability.zombieevolution." + a.id()))
                        .append(" (" + a.energy() + ")"), x, y + 12 + i * 11, open ? 0xFFFFFF : 0x666666);
            }
        }
    }
}
