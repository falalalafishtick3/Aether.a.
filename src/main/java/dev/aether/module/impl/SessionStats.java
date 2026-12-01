package dev.aether.module.impl;

import dev.aether.hud.HudUtil;
import dev.aether.module.*;
import dev.aether.setting.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

/** Playtime and distance travelled this session. */
public class SessionStats extends ClientModule {
    private final ModeSetting corner = add(new ModeSetting("Position", "Bottom Right", "Top Left", "Top Right", "Bottom Left"));
    private final NumberSetting offX = add(new NumberSetting("Offset X", 6, 0, 400, 1));
    private final NumberSetting offY = add(new NumberSetting("Offset Y", 170, 0, 400, 1));

    private long start;
    private double dist, px, pz;
    private boolean have;

    public SessionStats() { super("SessionStats", "Session time + distance travelled", Category.HUD); }

    @Override public void onEnable() { start = System.currentTimeMillis(); dist = 0; have = false; }

    @Override public void onTick(MinecraftClient mc) {
        if (start == 0) start = System.currentTimeMillis();
        double x = mc.player.getX(), z = mc.player.getZ();
        if (have) { double d = Math.hypot(x - px, z - pz); if (d < 50) dist += d; }   // ignore teleports
        px = x; pz = z; have = true;
    }

    @Override public void onHud(DrawContext g, RenderTickCounter tc) {
        var tr = MinecraftClient.getInstance().textRenderer;
        long s = (System.currentTimeMillis() - start) / 1000;
        String[] lines = {String.format("Session: %d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60),
                String.format("Travelled: %.0f blocks", dist)};
        int w = 0; for (String l : lines) w = Math.max(w, tr.getWidth(l));
        int[] p = HudUtil.pos(corner.get(), offX.i(), offY.i(), w + 10, 24, g.getScaledWindowWidth(), g.getScaledWindowHeight());
        HudUtil.card(g, p[0], p[1], w + 10, 24, ClickGuiModule.accent());
        g.drawText(tr, lines[0], p[0] + 6, p[1] + 3, 0xFFFFFFFF, true);
        g.drawText(tr, lines[1], p[0] + 6, p[1] + 13, 0xFFB8C2CF, false);
    }
}
