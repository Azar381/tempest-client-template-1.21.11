package com.tempestwings;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Drag the HUD boxes where you want them. Esc or Done goes back to the menu. */
public class HudEditScreen extends Screen {
    private final Screen parent;
    private int dragging = -1;
    private int dx;
    private int dy;

    public HudEditScreen(Screen parent) {
        super(Text.literal("HUD editor"));
        this.parent = parent;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        WingConfig.save();
        MinecraftClient.getInstance().setScreen(parent);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float deltaTicks) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ctx.fill(0, 0, width, height, 0x66000000);
        boolean any = false;
        for (int i = 0; i < HudOverlay.NAMES.length; i++) {
            if (WingConfig.hudOn[i]) {
                any = true;
                HudOverlay.draw(ctx, mc, i, i == dragging);
            }
        }
        String hint = any ? "Drag the boxes. Esc or Done to finish." : "Turn on a HUD element first (HUD page).";
        ctx.drawText(textRenderer, hint, (width - textRenderer.getWidth(hint)) / 2, height / 2 - 4, 0xFFFFFFFF, true);
        int bw = textRenderer.getWidth("Done") + 24;
        int bx = (width - bw) / 2;
        int by = height / 2 + 12;
        boolean hover = mouseX >= bx && mouseX < bx + bw && mouseY >= by && mouseY < by + 18;
        ctx.fill(bx, by, bx + bw, by + 18, hover ? 0xFF8B7CFF : 0xFF5E52B8);
        ctx.drawText(textRenderer, "Done", bx + 12, by + 5, 0xFFFFFFFF, true);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        MinecraftClient mc = MinecraftClient.getInstance();
        double mx = click.x();
        double my = click.y();
        int bw = textRenderer.getWidth("Done") + 24;
        int bx = (width - bw) / 2;
        int by = height / 2 + 12;
        if (mx >= bx && mx < bx + bw && my >= by && my < by + 18) {
            close();
            return true;
        }
        for (int i = HudOverlay.NAMES.length - 1; i >= 0; i--) {
            int x = WingConfig.hudX[i];
            int y = WingConfig.hudY[i];
            if (WingConfig.hudOn[i] && mx >= x && mx < x + HudOverlay.width(mc, i)
                    && my >= y && my < y + HudOverlay.height()) {
                dragging = i;
                dx = (int) mx - x;
                dy = (int) my - y;
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (dragging >= 0) {
            MinecraftClient mc = MinecraftClient.getInstance();
            int maxX = Math.max(0, width - HudOverlay.width(mc, dragging));
            int maxY = Math.max(0, height - HudOverlay.height());
            WingConfig.hudX[dragging] = Math.max(0, Math.min(maxX, (int) click.x() - dx));
            WingConfig.hudY[dragging] = Math.max(0, Math.min(maxY, (int) click.y() - dy));
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging >= 0) {
            dragging = -1;
            WingConfig.save();
            return true;
        }
        return super.mouseReleased(click);
    }
}
