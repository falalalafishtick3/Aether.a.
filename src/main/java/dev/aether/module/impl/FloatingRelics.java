package dev.aether.module.impl;

import dev.aether.module.*;
import dev.aether.render.EspRenderer;
import dev.aether.setting.*;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.List;

/** Glowing orbs that orbit you and leave trails. Purely cosmetic (client side only). */
public class FloatingRelics extends ClientModule {
    private final ModeSetting style = add(new ModeSetting("Style", "Comet", "Fireball", "Rainbow", "Neon", "Electric", "Sakura", "Void", "Aurora"));
    private final NumberSetting count = add(new NumberSetting("Orbs", 3, 1, 8, 1));
    private final NumberSetting trail = add(new NumberSetting("Trail Length", 28, 5, 80, 1));
    private final NumberSetting radius = add(new NumberSetting("Radius", 1.6, 0.8, 3.5, 0.1));
    private final NumberSetting height = add(new NumberSetting("Height", 1.2, 0.2, 2.6, 0.1));
    private final NumberSetting speed = add(new NumberSetting("Speed", 1.0, 0.3, 3.0, 0.1));
    private final NumberSetting size = add(new NumberSetting("Orb Size", 0.12, 0.05, 0.3, 0.01));

    private final List<List<Vec3d>> trails = new ArrayList<>();
    private long tick;

    public FloatingRelics() { super("FloatingRelics", "Glowing orbs with trails around you", Category.RENDER); }

    @Override public void onDisable() { trails.clear(); }

    private int color(int orb, int seg, int n) {
        double t = tick * 0.05;
        return switch (style.get()) {
            case "Fireball" -> net.minecraft.util.math.ColorHelper.getArgb(255, 255, (int) (60 + 150 * seg / (double) Math.max(1, n)), 0) & 0xFFFFFF;
            case "Rainbow" -> MathHelper.hsvToRgb((float) ((seg * 0.03 + t * 0.2 + orb * 0.15) % 1.0), 0.8f, 1f);
            case "Neon" -> 0x39FF14;
            case "Electric" -> 0x4DEEEA;
            case "Sakura" -> 0xFFB7C5;
            case "Void" -> 0x9D4EDD;
            case "Aurora" -> MathHelper.hsvToRgb((float) (0.40 + 0.22 * (0.5 + 0.5 * Math.sin(seg * 0.15 + t))), 0.7f, 1f);
            default -> ClickGuiModule.accent() & 0xFFFFFF;
        };
    }

    @Override public void onTick(MinecraftClient mc) {
        tick++;
        int n = count.i();
        while (trails.size() < n) trails.add(new ArrayList<>());
        while (trails.size() > n) trails.remove(trails.size() - 1);
        var p = mc.player;
        for (int i = 0; i < n; i++) {
            double a = tick * 0.08 * speed.get() + i * (Math.PI * 2 / n);
            Vec3d pos = new Vec3d(p.getX() + Math.cos(a) * radius.get(), p.getY() + height.get() + Math.sin(tick * 0.06 * speed.get() + i) * 0.3, p.getZ() + Math.sin(a) * radius.get());
            List<Vec3d> tr = trails.get(i);
            tr.add(pos);
            while (tr.size() > trail.i()) tr.remove(0);
        }
    }

    @Override public void onRender(WorldRenderContext ctx, MinecraftClient mc) {
        Vec3d cam = ctx.worldState().cameraRenderState.pos;
        for (int i = 0; i < trails.size(); i++) {
            List<Vec3d> tr = trails.get(i);
            if (tr.isEmpty()) continue;
            List<Vec3d> rel = new ArrayList<>();
            for (Vec3d v : tr) rel.add(v.subtract(cam));
            final int orb = i, n = rel.size();
            EspRenderer.polylineFade(ctx.matrices(), ctx.consumers(), rel, seg -> color(orb, seg, n), 2.5f, true);
            Vec3d h = rel.get(rel.size() - 1);
            double s = size.get();
            List<EspRenderer.Item> it = new ArrayList<>();
            it.add(new EspRenderer.Item(new Box(h.x - s, h.y - s, h.z - s, h.x + s, h.y + s, h.z + s), color(orb, n, n), 255, 200));
            EspRenderer.fills(ctx.matrices(), ctx.consumers(), it, true);
        }
    }
}
