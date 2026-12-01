package dev.aether.module.impl;

import dev.aether.gui.Ui;
import dev.aether.hud.HudUtil;
import dev.aether.module.*;
import dev.aether.setting.*;
import dev.aether.util.FoundBases;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.math.ChunkPos;
import java.util.HashSet;
import java.util.Set;

/** Chunk grid around you: loaded chunks, new/old chunks (NewChunks) and found bases. Dashed lines mark 512x512 region borders. */
public class RegionMap extends ClientModule {
    private final ModeSetting corner = add(new ModeSetting("Position", "Top Right", "Top Left", "Bottom Left", "Bottom Right"));
    private final NumberSetting offX = add(new NumberSetting("Offset X", 6, 0, 400, 1));
    private final NumberSetting offY = add(new NumberSetting("Offset Y", 60, 0, 400, 1));
    private final NumberSetting radius = add(new NumberSetting("Chunk Radius", 14, 6, 24, 1));
    private final NumberSetting cell = add(new NumberSetting("Cell Size", 4, 2, 6, 1));

    public RegionMap() { super("RegionMap", "Chunk/region map with bases and new chunks", Category.HUD); }

    @Override public void onHud(DrawContext g, RenderTickCounter tc) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int r = radius.i(), c = cell.i(), n = r * 2 + 1, size = n * c + 4;
        int[] p = HudUtil.pos(corner.get(), offX.i(), offY.i(), size, size, g.getScaledWindowWidth(), g.getScaledWindowHeight());
        Ui.shadow(g, p[0], p[1], size, size, 5, 34);
        Ui.rrect(g, p[0] - 1, p[1] - 1, size + 2, size + 2, 6, 0x22FFFFFF);
        Ui.rrect(g, p[0], p[1], size, size, 5, 0xCC0D1015);

        ChunkPos pc = mc.player.getChunkPos();
        String dim = mc.world.getRegistryKey().getValue().getPath();
        String server = mc.getCurrentServerEntry() != null ? mc.getCurrentServerEntry().address : "singleplayer";
        Set<Long> bases = new HashSet<>();
        for (FoundBases.Entry e : FoundBases.all()) if (e.dim.equals(dim) && e.server.equals(server)) bases.add(new ChunkPos(e.x >> 4, e.z >> 4).toLong());

        for (int dz = -r; dz <= r; dz++) {
            int runStart = -1, runCol = 0;
            for (int dx = -r; dx <= r + 1; dx++) {
                int col = 0;
                if (dx <= r) {
                    int cx = pc.x + dx, cz = pc.z + dz;
                    long key = new ChunkPos(cx, cz).toLong();
                    if (bases.contains(key)) col = 0xFFFFC857;
                    else {
                        int st = NewChunks.state(key);
                        if (st == 1) col = 0xB0FF7A2F;
                        else if (st == 2) col = 0x904DA3FF;
                        else if (mc.world.getChunkManager().isChunkLoaded(cx, cz)) col = 0x40FFFFFF;
                    }
                }
                if (col != runCol) {
                    if (runCol != 0 && runStart >= 0) g.fill(p[0] + 2 + (runStart + r) * c, p[1] + 2 + (dz + r) * c, p[0] + 2 + (dx + r) * c, p[1] + 2 + (dz + r + 1) * c, runCol);
                    runStart = dx; runCol = col;
                }
            }
        }
        // region borders (every 32 chunks)
        for (int d = -r; d <= r + 1; d++) {
            if (Math.floorMod(pc.x + d, 32) == 0) g.fill(p[0] + 2 + (d + r) * c, p[1] + 2, p[0] + 3 + (d + r) * c, p[1] + size - 2, 0x66FFFFFF);
            if (Math.floorMod(pc.z + d, 32) == 0) g.fill(p[0] + 2, p[1] + 2 + (d + r) * c, p[0] + size - 2, p[1] + 3 + (d + r) * c, 0x66FFFFFF);
        }
        int cx0 = p[0] + 2 + r * c, cy0 = p[1] + 2 + r * c;
        g.fill(cx0, cy0, cx0 + c, cy0 + c, 0xFFFFFFFF);
    }
}
