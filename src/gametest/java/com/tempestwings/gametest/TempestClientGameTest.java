package com.tempestwings.gametest;

import com.tempestwings.TempestParticles;
import com.tempestwings.TempestWingsClient;
import com.tempestwings.WingConfig;
import com.tempestwings.WingsScreen;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.option.Perspective;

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
        }
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }
}
