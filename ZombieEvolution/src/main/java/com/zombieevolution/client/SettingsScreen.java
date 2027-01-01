package com.zombieevolution.client;

import com.zombieevolution.ZombieEvolution;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;

/** The settings that are safe to change while playing. */
public class SettingsScreen extends MenuScreen {
    public SettingsScreen() { super(4); }

    @Override
    protected void init() {
        super.init();
        toggle("hud", ZombieEvolution.SHOW_HUD, TOP + 12);
        toggle("music", ZombieEvolution.BOSS_MUSIC, TOP + 36);
        addRenderableWidget(Button.builder(Component.translatable("menu.zombieevolution.reset_buttons"),
                b -> ActionScreen.resetLayout()).bounds(width / 2 - 90, TOP + 60, 180, 20).build());
    }

    private void toggle(String name, ForgeConfigSpec.BooleanValue value, int y) {
        addRenderableWidget(Button.builder(label(name, value.get()), b -> {
            value.set(!value.get());
            value.save();
            b.setMessage(label(name, value.get()));
        }).bounds(width / 2 - 90, y, 180, 20).build());
    }

    private static Component label(String name, boolean on) {
        return Component.translatable("menu.zombieevolution." + name).append(": ")
                .append(on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
    }
}
