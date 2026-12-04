package com.tempestwings.gametest;

import java.util.ArrayList;
import java.util.List;

import com.tempestwings.MotionBlur;
import com.tempestwings.PracticeBot;
import com.tempestwings.TempestParticles;
import com.tempestwings.TempestWingsClient;
import com.tempestwings.WingConfig;
import com.tempestwings.WingStyle;
import com.tempestwings.WingsScreen;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;

public class TempestClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getClientWorld().waitForChunksRender();
            world.getServer().runCommand("time set noon");
            context.waitTicks(40);
            context.takeScreenshot("01-hud");

            context.runOnClient(mc -> mc.setScreen(new WingsScreen()));
            context.waitTicks(20);
            context.takeScreenshot("02-menu-home");
            context.runOnClient(mc -> mc.setScreen(null));

            context.runOnClient(mc -> {
                mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                TempestWingsClient.setWings(mc, true);
            });
            context.waitTicks(100);
            context.takeScreenshot("03-wings");

            // 3D Wings, feathered and membrane style, then back to the flat ones
            context.runOnClient(mc -> WingConfig.wings3d = true);
            context.waitTicks(30);
            context.takeScreenshot("03b-wings3d-feather");
            context.runOnClient(mc -> WingConfig.style = WingStyle.DRAGON);
            context.waitTicks(30);
            context.takeScreenshot("03c-wings3d-membrane");
            context.runOnClient(mc -> {
                WingConfig.style = WingStyle.VOID;
                WingConfig.wings3d = false;
            });
            context.waitTicks(10);

            // with Sodium Extra installed, switch its particles off: Tempest's own must still be there
            context.runOnClient(mc -> sodiumExtraParticlesOff());
            world.getServer().runCommand("particle minecraft:flame ~ ~1 ~2 0.4 0.4 0.4 0.01 60 force");
            context.runOnClient(mc -> {
                mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
                WingConfig.driftFx = true;
                WingConfig.driftAmount = 8;
                WingConfig.jumpFx = true;
                TempestParticles.shockwave(mc.player.getX(), mc.player.getY() + 0.05, mc.player.getZ(), 0xE3263A, 2f);
            });
            context.waitTicks(6);
            check(context.computeOnClient(mc -> TempestParticles.count()) > 20, "Tempest particles were not spawned");
            context.takeScreenshot("04-particles");

            // motion blur: same view sharp, then as if the camera had turned 4 degrees that frame
            context.runOnClient(mc -> {
                mc.options.setPerspective(Perspective.FIRST_PERSON);
                WingConfig.driftFx = false;
                WingConfig.motionBlur = false;
            });
            world.getServer().runCommand("fill -6 -60 6 -2 -57 6 red_wool");
            world.getServer().runCommand("fill 2 -60 6 6 -57 6 white_wool");
            world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
            context.waitTicks(30);
            context.takeScreenshot("08-blur-off");
            int before = context.computeOnClient(mc -> MotionBlur.passes());
            context.runOnClient(mc -> {
                WingConfig.motionBlur = true;
                WingConfig.blurStrength = 1f;
                WingConfig.blurQuality = 2;
                MotionBlur.testTurn = 4f;
            });
            context.waitTicks(10);
            context.takeScreenshot("09-blur-on");
            check(context.computeOnClient(mc -> MotionBlur.passes()) > before, "motion blur pass never ran");
            context.runOnClient(mc -> {
                MotionBlur.testTurn = 0f;
                WingConfig.blurStrength = 0.4f;
                WingConfig.blurQuality = 1;
            });
            world.getServer().runCommand("fill -6 -60 6 6 -57 6 air");

            // practice bot on Peaceful: spawn, no duplicates, follow around a wall, remove
            world.getServer().runCommand("difficulty peaceful");
            world.getServer().runCommand("gamemode creative @a");
            world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
            context.runOnClient(mc -> {
                mc.options.setPerspective(Perspective.FIRST_PERSON);
                WingConfig.driftFx = false;
                WingConfig.botMode = 1;
            });
            context.waitTicks(40);
            context.runOnClient(PracticeBot::summon);
            context.waitTicks(10);
            context.runOnClient(PracticeBot::summon);
            context.waitTicks(40);
            check(world.getServer().computeOnServer(server -> bots(server).size()) == 1, "expected exactly one practice bot");
            context.takeScreenshot("05-bot");

            world.getServer().runCommand("fill -3 -60 7 3 -59 7 stone");
            world.getServer().runCommand("tp @a 0.5 -60 12.5 180 0");
            context.runOnClient(mc -> WingConfig.botMode = 0);
            context.waitTicks(160);
            double gap = world.getServer().computeOnServer(server ->
                    (double) bots(server).get(0).distanceTo(server.getPlayerManager().getPlayerList().get(0)));
            check(gap < 4.5, "bot did not follow around the wall, distance " + gap);
            context.takeScreenshot("06-bot-follow");

            context.runOnClient(mc -> WingConfig.botMode = 3);
            context.waitTicks(40);
            context.takeScreenshot("07-bot-strafe");
            context.runOnClient(PracticeBot::remove);
            context.waitTicks(10);
            check(world.getServer().computeOnServer(server -> bots(server).size()) == 0, "practice bot was not removed");
        }
    }

    private static void sodiumExtraParticlesOff() {
        if (!FabricLoader.getInstance().isModLoaded("sodium-extra")) {
            return;
        }
        try {
            Class<?> mod = Class.forName("me.flashyreese.mods.sodiumextra.client.SodiumExtraClientMod");
            Object options = mod.getMethod("options").invoke(null);
            Object particles = options.getClass().getField("particleSettings").get(options);
            particles.getClass().getField("particles").setBoolean(particles, false);
            System.out.println("TEMPEST-TEST: Sodium Extra particles switched off");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("could not reach Sodium Extra options", e);
        }
    }

    private static List<Entity> bots(MinecraftServer server) {
        List<Entity> found = new ArrayList<>();
        for (Entity e : server.getOverworld().iterateEntities()) {
            if (!e.isRemoved() && e.getCommandTags().contains(PracticeBot.TAG)) {
                found.add(e);
            }
        }
        return found;
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }
}
