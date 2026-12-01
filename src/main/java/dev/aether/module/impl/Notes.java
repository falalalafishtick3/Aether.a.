package dev.aether.module.impl;

import com.google.gson.reflect.TypeToken;
import dev.aether.hud.HudUtil;
import dev.aether.module.*;
import dev.aether.setting.*;
import dev.aether.util.Store;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import java.util.ArrayList;
import java.util.List;

/** Sticky notes on your HUD. Manage with: .note add <text> | list | remove <n> | clear */
public class Notes extends ClientModule {
    private static List<String> notes;
    private final ModeSetting corner = add(new ModeSetting("Position", "Top Right", "Top Left", "Bottom Left", "Bottom Right"));
    private final NumberSetting offX = add(new NumberSetting("Offset X", 6, 0, 400, 1));
    private final NumberSetting offY = add(new NumberSetting("Offset Y", 190, 0, 400, 1));

    public Notes() { super("Notes", "Sticky notes (.note add <text>)", Category.HUD); }

    private static synchronized List<String> ensure() {
        if (notes == null) notes = new ArrayList<>(Store.load("notes.json", new TypeToken<List<String>>() {}.getType(), new ArrayList<String>()));
        return notes;
    }
    public static synchronized List<String> all() { return new ArrayList<>(ensure()); }
    public static synchronized void add(String t) { ensure().add(t); Store.save("notes.json", notes); }
    public static synchronized boolean remove(int n) { if (n < 1 || n > ensure().size()) return false; ensure().remove(n - 1); Store.save("notes.json", notes); return true; }
    public static synchronized void clear() { ensure().clear(); Store.save("notes.json", notes); }

    @Override public void onHud(DrawContext g, RenderTickCounter tc) {
        List<String> l = all();
        if (l.isEmpty()) return;
        var tr = MinecraftClient.getInstance().textRenderer;
        int w = 0; for (String s : l) w = Math.max(w, tr.getWidth(s));
        w = Math.min(w, 220);
        int h = l.size() * 10 + 6;
        int[] p = HudUtil.pos(corner.get(), offX.i(), offY.i(), w + 12, h, g.getScaledWindowWidth(), g.getScaledWindowHeight());
        HudUtil.card(g, p[0], p[1], w + 12, h, 0xFFFFC857);
        int y = p[1] + 4;
        for (String s : l) { g.drawText(tr, tr.trimToWidth(s, 220), p[0] + 7, y, 0xFFFFFFFF, true); y += 10; }
    }
}
