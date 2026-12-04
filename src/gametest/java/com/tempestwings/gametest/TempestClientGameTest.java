package com.tempestwings.gametest;

import com.tempestwings.TempestWingsClient;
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
        }
    }
}
