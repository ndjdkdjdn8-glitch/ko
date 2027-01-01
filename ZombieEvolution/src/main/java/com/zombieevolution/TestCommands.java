package com.zombieevolution;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** /zevo: shortcuts for testing (operators / cheats only). */
public final class TestCommands {
    private TestCommands() {}

    private interface Change { void apply(CompoundTag d); }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("zevo").requires(s -> s.hasPermission(2))
                .then(Commands.literal("stage").then(Commands.argument("n", IntegerArgumentType.integer(0, 5))
                        .executes(c -> change(c.getSource(), d -> {
                            d.putInt("stage", IntegerArgumentType.getInteger(c, "n"));
                            d.putDouble("infection", 0);
                        }))))
                .then(Commands.literal("branch").then(Commands.argument("n", IntegerArgumentType.integer(0, 4))
                        .executes(c -> change(c.getSource(), d -> {
                            int n = IntegerArgumentType.getInteger(c, "n");
                            if (n > 0) d.putInt("stage", 5);
                            d.putInt("branch", n);
                            d.putInt("selected", 0);
                        }))))
                .then(Commands.literal("level").then(Commands.argument("n", IntegerArgumentType.integer(1, 5))
                        .executes(c -> change(c.getSource(),
                                d -> d.putInt("xp", (IntegerArgumentType.getInteger(c, "n") - 1) * 100)))))
                .then(Commands.literal("fill").executes(c -> change(c.getSource(), d -> {
                    d.putInt("energy", PlayerData.MAX_ENERGY);
                    d.putInt("stamina", PlayerData.MAX_STAMINA);
                    d.putInt("rage", 100);
                    d.putLong("rageReady", 0);
                    for (Abilities.Ability[] branch : Abilities.ALL) {
                        for (Abilities.Ability a : branch) d.remove("cd_" + a.id());
                    }
                })))
                .then(Commands.literal("reset").executes(c -> change(c.getSource(), d -> {
                    for (String key : d.getAllKeys().toArray(new String[0])) {
                        if (!key.equals("intro")) d.remove(key);
                    }
                }))));
    }

    private static int change(CommandSourceStack source, Change change) throws CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        change.apply(PlayerData.get(p));
        GameEvents.applyStats(p);
        Network.sync(p);
        source.sendSuccess(() -> Component.translatable("msg.zombieevolution.testdone"), false);
        return 1;
    }
}
