package com.zombieevolution.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.zombieevolution.Abilities;
import com.zombieevolution.Network;
import com.zombieevolution.PlayerData;
import com.zombieevolution.ZombieEvolution;
import com.zombieevolution.entity.EvoZombie;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;
import org.lwjgl.glfw.GLFW;

public final class ClientSetup {
    private static final KeyMapping MENU = key("menu", GLFW.GLFW_KEY_V);
    private static final KeyMapping CYCLE = key("cycle", GLFW.GLFW_KEY_R);
    private static final KeyMapping USE = key("use", GLFW.GLFW_KEY_Z);
    private static final KeyMapping GRAB = key("grab", GLFW.GLFW_KEY_G);
    private static final KeyMapping DODGE = key("dodge", GLFW.GLFW_KEY_X);

    private static final KeyMapping HEAVY = key("heavy", GLFW.GLFW_KEY_H);
    private static final KeyMapping SWEEP = key("sweep", GLFW.GLFW_KEY_N);
    private static final KeyMapping SPIN = key("spin", GLFW.GLFW_KEY_C);
    private static final KeyMapping BLOCK = key("block", GLFW.GLFW_KEY_B);
    private static final KeyMapping RAGE = key("rage", GLFW.GLFW_KEY_Y);

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.zombieevolution." + name, InputConstants.Type.KEYSYM, code,
                "key.categories.zombieevolution");
    }

    @Mod.EventBusSubscriber(modid = ZombieEvolution.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            e.register(MENU);
            e.register(CYCLE);
            e.register(USE);
            e.register(GRAB);
            e.register(DODGE);
            e.register(HEAVY);
            e.register(SWEEP);
            e.register(SPIN);
            e.register(BLOCK);
            e.register(RAGE);
        }

        @SubscribeEvent
        public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
            for (ZombieShape s : ZombieShape.values()) e.registerLayerDefinition(s.layer, s::create);
            e.registerLayerDefinition(TransformLayer.PARTS, TransformLayer::createParts);
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(ZombieEvolution.ACID_GLOB.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
            bind(e, ZombieEvolution.ALIEN_CREATURE, ZombieShape.ALIEN_CREATURE);
            bind(e, ZombieEvolution.ALIEN_HUNTER, ZombieShape.ALIEN_HUNTER);
            bind(e, ZombieEvolution.ALIEN_BRUTE, ZombieShape.ALIEN_BRUTE);
            bind(e, ZombieEvolution.ALIEN_ELITE, ZombieShape.ALIEN_ELITE);
            bind(e, ZombieEvolution.ALIEN_BOSS, ZombieShape.ALIEN_BOSS);
            bind(e, ZombieEvolution.BRUTE, ZombieShape.BRUTE);
            bind(e, ZombieEvolution.RUNNER, ZombieShape.RUNNER);
            bind(e, ZombieEvolution.SPITTER, ZombieShape.SPITTER);
            bind(e, ZombieEvolution.ALPHA, ZombieShape.ALPHA);
            bind(e, ZombieEvolution.BUTCHER, ZombieShape.BUTCHER);
            bind(e, ZombieEvolution.PLAGUE_MOTHER, ZombieShape.PLAGUE_MOTHER);
            bind(e, ZombieEvolution.RAVAGER, ZombieShape.RAVAGER);
            bind(e, ZombieEvolution.ALPHA_KING, ZombieShape.ALPHA_KING);
        }

        private static <T extends EvoZombie> void bind(EntityRenderersEvent.RegisterRenderers e,
                                                       RegistryObject<EntityType<T>> type, ZombieShape shape) {
            e.registerEntityRenderer(type.get(), ctx -> new EvoRenderer<T>(ctx, shape));
        }

        @SubscribeEvent
        public static void playerLayers(EntityRenderersEvent.AddLayers e) {
            for (String skin : e.getSkins()) {
                PlayerRenderer r = e.getSkin(skin);
                if (r != null) r.addLayer(new TransformLayer(r, e.getEntityModels()));
            }
        }

        @SubscribeEvent
        public static void hud(RegisterGuiOverlaysEvent e) {
            e.registerAboveAll("hud", (gui, g, partial, width, height) -> drawHud(g));
        }
    }

    @Mod.EventBusSubscriber(modid = ZombieEvolution.ID, value = Dist.CLIENT)
    public static final class GameBus {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            Minecraft mc = Minecraft.getInstance();
            if (e.phase != TickEvent.Phase.END || mc.player == null) return;
            while (MENU.consumeClick()) mc.setScreen(new ActionScreen());
            while (CYCLE.consumeClick()) Network.send(Network.CYCLE);
            while (USE.consumeClick()) Network.send(Network.USE);
            while (GRAB.consumeClick()) Network.send(Network.GRAB);
            while (DODGE.consumeClick()) {
                Network.send(Network.DODGE, mc.player.input.leftImpulse, mc.player.input.forwardImpulse);
            }
            while (HEAVY.consumeClick()) Network.send(Network.HEAVY);
            while (SWEEP.consumeClick()) Network.send(Network.SWEEP);
            while (SPIN.consumeClick()) Network.send(Network.SPIN);
            while (BLOCK.consumeClick()) Network.send(Network.BLOCK);
            while (RAGE.consumeClick()) Network.send(Network.RAGE);
        }
    }

    private static void drawHud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !ZombieEvolution.SHOW_HUD.get()) return;
        CompoundTag d = ClientState.get(mc.player.getUUID());
        int stage = d.getInt("stage");
        if (stage == 0) return;
        int branch = d.getInt("branch");
        bar(g, 112, 16, d.getInt("rage") / 100f, 0xFFFF5020);
        int[] colors = {0xFF808080, 0xFFD03030, 0xFF3070E0, 0xFF30C040, 0xFF9040D0};
        int color = colors[Math.max(0, Math.min(4, branch))];
        bar(g, 6, 6, d.getInt("energy") / (float) PlayerData.MAX_ENERGY, color);
        g.drawString(mc.font, d.getInt("energy") + " / " + PlayerData.MAX_ENERGY, 112, 5, 0xFFFFFF);
        bar(g, 6, 16, d.getInt("stamina") / (float) PlayerData.MAX_STAMINA, 0xFFE0C030);
        g.drawString(mc.font, Component.translatable("hud.zombieevolution.stage", stage), 6, 26, 0xFFFFFF);
        // Progress to the next stage, and the combo being typed.
        if (stage < 5) {
            bar(g, 112, 27, (float) (d.getDouble("infection") / ZombieEvolution.STAGE_POINTS.get()), 0xFF70B030);
        }
        if (mc.player.level().getGameTime() - d.getLong("keysTime") <= 30) {
            g.drawString(mc.font, d.getString("keys"), 112, 38 + (branch == 0 ? 0 : 12), 0xFFFF55);
        }
        if (branch == 0) return;
        int level = Math.min(5, 1 + d.getInt("xp") / 100);
        int slot = Math.min(d.getInt("selected"), level - 1);
        Abilities.Ability ab = Abilities.ALL[branch - 1][slot];
        long left = Math.max(0, d.getLong("cd_" + ab.id()) - mc.player.level().getGameTime());
        g.drawString(mc.font, Component.translatable("ability.zombieevolution." + ab.id())
                .append(" (" + ab.energy() + ")" + (left > 0 ? "  " + (left / 20 + 1) + "s" : "")), 6, 38, color);
        g.drawString(mc.font, "Lv " + level + "  XP " + d.getInt("xp"), 6, 50, 0xAAAAAA);
        // The five ability slots; a shade shows what is left of the cooldown.
        for (int i = 0; i < 5; i++) {
            Abilities.Ability a = Abilities.ALL[branch - 1][i];
            int x = 6 + i * 20;
            g.fill(x - 1, 61, x + 17, 79, i == slot ? 0xFFFFFFFF : 0xC0000000);
            g.fill(x, 62, x + 16, 78, i < level ? color : 0xFF303030);
            long wait = Math.max(0, d.getLong("cd_" + a.id()) - mc.player.level().getGameTime());
            if (wait > 0) {
                int h = (int) Math.min(16, 16 * wait / Math.max(1, a.cooldown()));
                g.fill(x, 78 - h, x + 16, 78, 0xB0000000);
            }
            g.drawString(mc.font, String.valueOf(i + 1), x + 5, 66, 0xFFFFFF);
        }
    }

    private static void bar(GuiGraphics g, int x, int y, float fill, int color) {
        g.fill(x - 1, y - 1, x + 101, y + 7, 0xC0000000);
        g.fill(x, y, x + (int) (100 * Math.max(0, Math.min(1, fill))), y + 6, color);
    }
}
