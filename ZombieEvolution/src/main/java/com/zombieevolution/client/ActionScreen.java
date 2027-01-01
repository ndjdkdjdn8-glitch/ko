package com.zombieevolution.client;

import com.zombieevolution.Network;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Touch-friendly action buttons for phone launchers. In edit mode each button can be
 * dragged anywhere and all buttons resized; the layout is saved in the config folder.
 */
public class ActionScreen extends MenuScreen {
    private static final String[] NAMES = {"use", "cycle", "grab", "dodge", "recruit", "command",
            "heavy", "sweep", "spin", "block", "rage"};
    private static final int[] ACTIONS = {Network.USE, Network.CYCLE, Network.GRAB, Network.DODGE, Network.RECRUIT,
            Network.COMMAND, Network.HEAVY, Network.SWEEP, Network.SPIN, Network.BLOCK, Network.RAGE};
    private static final Properties LAYOUT = new Properties();
    private static boolean loaded;

    private final Button[] buttons = new Button[NAMES.length];
    private boolean editing;
    private int dragged = -1;

    public ActionScreen() {
        super(0);
    }

    private static Path file() { return FMLPaths.CONFIGDIR.get().resolve("zombieevolution-buttons.properties"); }

    private static void load() {
        if (loaded) return;
        loaded = true;
        if (!Files.exists(file())) return;
        try (InputStream in = Files.newInputStream(file())) {
            LAYOUT.load(in);
        } catch (IOException | IllegalArgumentException ignored) {
            LAYOUT.clear(); // a broken file only means the default layout
        }
    }

    private static void save() {
        try (OutputStream out = Files.newOutputStream(file())) {
            LAYOUT.store(out, "Zombie Evolution button layout");
        } catch (IOException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Could not save the button layout", e);
        }
    }

    private static float number(String key, float fallback) {
        try {
            return Float.parseFloat(LAYOUT.getProperty(key, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    @Override
    protected void init() {
        super.init();
        load();
        float size = number("size", 1);
        int w = (int) (90 * size), h = (int) (20 * size);
        for (int i = 0; i < NAMES.length; i++) {
            int action = ACTIONS[i];
            // Positions are stored as screen fractions so they fit any screen size.
            float fx = number(NAMES[i] + ".x", 0.2f + (i % 3) * 0.3f);
            float fy = number(NAMES[i] + ".y", 0.22f + (i / 3) * 0.14f);
            int x = Math.max(0, Math.min(width - w, (int) (fx * width) - w / 2));
            int y = Math.max(TOP, Math.min(height - h, (int) (fy * height)));
            buttons[i] = addRenderableWidget(Button.builder(
                    Component.translatable("action.zombieevolution." + NAMES[i]), b -> {
                        Network.send(action);
                        if (action != Network.CYCLE) onClose();
                    }).bounds(x, y, w, h).build());
        }
        int row = height - 24, cell = width / 3;
        tool("edit", cell * 0, row, cell, () -> {
            editing = !editing;
            if (!editing) save();
        });
        tool("smaller", cell, row, cell, () -> resize(size - 0.1f));
        tool("bigger", cell * 2, row, cell, () -> resize(size + 0.1f));
    }

    private void tool(String name, int x, int y, int w, Runnable run) {
        addRenderableWidget(Button.builder(Component.translatable("action.zombieevolution." + name), b -> run.run())
                .bounds(x + 2, y, w - 4, 20).build());
    }

    private void resize(float size) {
        LAYOUT.setProperty("size", String.valueOf(Math.max(0.6f, Math.min(1.8f, size))));
        save();
        rebuildWidgets();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (editing) {
            for (int i = 0; i < buttons.length; i++) {
                if (buttons[i].isMouseOver(x, y)) {
                    dragged = i;
                    return true;
                }
            }
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (dragged < 0) return super.mouseDragged(x, y, button, dx, dy);
        Button b = buttons[dragged];
        b.setX((int) Math.max(0, Math.min(width - b.getWidth(), x - b.getWidth() / 2.0)));
        b.setY((int) Math.max(TOP, Math.min(height - b.getHeight(), y - b.getHeight() / 2.0)));
        LAYOUT.setProperty(NAMES[dragged] + ".x", String.valueOf((b.getX() + b.getWidth() / 2f) / width));
        LAYOUT.setProperty(NAMES[dragged] + ".y", String.valueOf(b.getY() / (float) height));
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (dragged >= 0) {
            dragged = -1;
            save();
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        if (editing) {
            g.drawCenteredString(font, Component.translatable("msg.zombieevolution.editing"), width / 2, TOP + 2, 0xFFFF55);
        }
    }

    static void resetLayout() {
        load();
        LAYOUT.clear();
        save();
    }
}
