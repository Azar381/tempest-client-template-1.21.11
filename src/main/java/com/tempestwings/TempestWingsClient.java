package com.tempestwings;

import java.util.List;

import org.lwjgl.glfw.GLFW;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;

/**
 * TEMPEST CLIENT (client-side only, needs nothing but Fabric API).
 *
 * <p>Right Ctrl = menu, R = summon / dismiss the wings (they burst out of your back), V = next style,
 * G = replay the reveal. All four keys can be changed in the menu (Keybinds page) or in vanilla Controls.
 */
public class TempestWingsClient implements ClientModInitializer {
    public static final String MOD_ID = "tempestwings";

    private static KeyBinding guiKey;
    private static KeyBinding wingsKey;
    private static KeyBinding cycleKey;
    private static KeyBinding revealKey;
    private static KeyBinding takeoffKey;
    private static KeyBinding orbitKey;
    private static KeyBinding sequenceKey;
    private static KeyBinding lowAngleKey;
    private static KeyBinding zoomKey;

    /** The rebindable keys, in the order the menu lists them. */
    public static List<KeyBinding> keys() {
        return List.of(wingsKey, guiKey, cycleKey, revealKey, takeoffKey, orbitKey, sequenceKey, lowAngleKey, zoomKey);
    }

    public static KeyBinding guiKey() {
        return guiKey;
    }

    @Override
    public void onInitializeClient() {
        WingConfig.load();
        TexturePacks.registerAll();

        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(MOD_ID, "main"));
        wingsKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.tempestwings.wings", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, category));
        guiKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.tempestwings.gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_CONTROL, category));
        cycleKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.tempestwings.cycle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, category));
        revealKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.tempestwings.reveal", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, category));

        takeoffKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.tempestwings.takeoff", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, category));
        orbitKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.tempestwings.orbit", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F6, category));
        sequenceKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.tempestwings.sequence", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F7, category));
        lowAngleKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.tempestwings.lowangle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F8, category));

        zoomKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.tempestwings.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_Z, category));

        PlayStats.load();
        PracticeBot.register();
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> PlayStats.save());
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient()) {
                VisualFx.onAttack(entity);
            }
            return ActionResult.PASS;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (guiKey.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new WingsScreen());
                }
            }
            while (wingsKey.wasPressed()) {
                setWings(client, !WingConfig.wingsActive);
            }
            while (revealKey.wasPressed()) {
                if (client.player != null && client.currentScreen == null) {
                    if (!WingConfig.wingsActive) {
                        setWings(client, true);
                    } else {
                        WingAnimator.INSTANCE.trigger(client.player.getId());
                    }
                }
            }
            while (takeoffKey.wasPressed()) {
                if (client.player != null && client.currentScreen == null && WingConfig.wingsActive) {
                    WingAnimator.INSTANCE.takeoff(client.player.getId());
                }
            }
            while (orbitKey.wasPressed()) {
                CinematicCamera.toggle(client, CinematicCamera.Mode.ORBIT);
            }
            while (sequenceKey.wasPressed()) {
                CinematicCamera.toggle(client, CinematicCamera.Mode.SEQUENCE);
            }
            while (lowAngleKey.wasPressed()) {
                CinematicCamera.toggleLowAngle(client);
            }
            while (cycleKey.wasPressed()) {
                WingConfig.style = WingConfig.style.next();
                WingConfig.save();
                if (client.player != null) {
                    client.player.sendMessage(Text.literal("Wings: " + WingConfig.style.displayName), true);
                }
            }
            WingParticles.tick(client);
            TempestParticles.tick(client);
            MotionBlurHud.tick(client);
            HudOverlay.tick(client);
            CinematicCamera.tick(client);
            VisualFx.tick(client);
            Zoom.tick(client, zoomKey);
            WorldFx.tick(client);
            PlayStats.tick();
        });

        // the motion-blur streaks are drawn as the last HUD layer
        HudElementRegistry.addLast(Identifier.of(MOD_ID, "motion_blur"), (context, tickCounter) -> MotionBlurHud.render(context));
        WorldRenderEvents.END_MAIN.register(TempestParticles::render);
        HudElementRegistry.addLast(Identifier.of(MOD_ID, "info_boxes"), (context, tickCounter) -> HudOverlay.render(context));
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (context, tickCounter) -> {
            if (CrosshairHud.active()) {
                CrosshairHud.render(context);
            } else {
                original.render(context, tickCounter);
            }
        });

        // add our wings layer to every player renderer (normal + slim arms); it only ever draws for you
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
            if (entityRenderer instanceof PlayerEntityRenderer<?> playerRenderer) {
                helper.register(new WingsFeatureRenderer(playerRenderer));
            }
        });
    }

    /** Summons or dismisses the wings (the reveal plays when they come out). */
    public static void setWings(MinecraftClient client, boolean on) {
        if (client.player == null) {
            return;
        }
        WingConfig.wingsActive = on;
        if (on && WingConfig.reveal) {
            WingAnimator.INSTANCE.trigger(client.player.getId());
        }
        client.player.sendMessage(Text.literal(on ? "Wings summoned" : "Wings dismissed"), true);
    }
}
