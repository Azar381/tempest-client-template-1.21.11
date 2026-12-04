package com.tempestwings;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

/**
 * Sparring bot for practice. It is a vanilla zombie in armour summoned with the game's own /summon command,
 * so it needs a singleplayer world with cheats allowed. It is refused on any server.
 */
public final class PvpBot {
    private PvpBot() {}

    // shortcut: not saved between launches, add to WingConfig if you want it remembered
    public static int level = 1;
    public static int kit = 0;

    public static void summon(MinecraftClient mc) {
        if (allowed(mc)) {
            mc.player.networkHandler.sendChatCommand(BotCommand.summon(level, kit));
            mc.player.sendMessage(Text.literal("Practice bot requested (" + BotCommand.LEVELS.get(level) + ")"), true);
        }
    }

    public static void remove(MinecraftClient mc) {
        if (allowed(mc)) {
            mc.player.networkHandler.sendChatCommand(BotCommand.remove());
            mc.player.sendMessage(Text.literal("Practice bots removed"), true);
        }
    }

    private static boolean allowed(MinecraftClient mc) {
        if (mc.player == null) {
            return false;
        }
        if (!mc.isInSingleplayer()) {
            mc.player.sendMessage(Text.literal("Practice bot works in singleplayer only"), true);
            return false;
        }
        return true;
    }
}
