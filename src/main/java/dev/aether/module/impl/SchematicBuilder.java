package dev.aether.module.impl;

import dev.aether.hud.HudUtil;
import dev.aether.module.*;
import dev.aether.render.EspRenderer;
import dev.aether.schem.Schematic;
import dev.aether.setting.*;
import dev.aether.util.InvUtil;
import dev.aether.util.PlaceUtil;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import java.util.*;

/**
 * Builds a loaded schematic (.litematic / .schem / .nbt in config/aether/schematics) block by block.
 * Commands: .schem list | load <file> | origin [x y z] | rotate <0|90|180|270> | info | start | stop | clear
 * Limits: it places the right BLOCK (rotated states are applied only when the block orients itself from the clicked face);
 * stairs/slabs/doors etc. may come out in the default orientation. Blocks must be in your hotbar.
 */
public class SchematicBuilder extends ClientModule {
    private record E(BlockPos pos, BlockState state) {}

    public static Schematic schem;
    public static BlockPos origin;
    public static int rotation;                 // 0..3 = 0/90/180/270 degrees clockwise
    private static boolean dirty = true;

    private final NumberSetting reach = add(new NumberSetting("Reach", 4.5, 2, 5, 0.1));
    private final NumberSetting delay = add(new NumberSetting("Delay (ticks)", 2, 1, 10, 1));
    private final NumberSetting perTick = add(new NumberSetting("Blocks Per Tick", 2, 1, 6, 1));
    private final BoolSetting preview = add(new BoolSetting("Show Preview", true));
    private final NumberSetting previewCount = add(new NumberSetting("Preview Blocks", 120, 20, 400, 10));
    private final ModeSetting hud = add(new ModeSetting("Progress HUD", "Top Left", "Top Right", "Bottom Left", "Bottom Right", "Off"));

    private final TreeMap<Integer, List<E>> layers = new TreeMap<>();
    private int total, doneCount, cursor, doneAcc, cd;
    private final List<BlockPos> missing = new ArrayList<>();
    private List<E> all = new ArrayList<>();
    private long lastMsg;

    public SchematicBuilder() { super("SchematicBuilder", "Build a schematic (.schem load <file>)", Category.WORLD); }

    public static void markDirty() { dirty = true; }

    // ---------------------------------------------------------------- geometry
    private void rebuild() {
        layers.clear(); all = new ArrayList<>(); total = 0; doneCount = 0; cursor = 0; doneAcc = 0;
        if (schem == null || origin == null) return;
        BlockRotation rot = BlockRotation.values()[rotation & 3];
        for (Schematic.Entry e : schem.blocks) {
            int x = e.x(), z = e.z();
            int rx, rz;
            switch (rotation & 3) { case 1 -> { rx = -z; rz = x; } case 2 -> { rx = -x; rz = -z; } case 3 -> { rx = z; rz = -x; } default -> { rx = x; rz = z; } }
            BlockPos pos = origin.add(rx, e.y(), rz);
            E en = new E(pos, e.state().rotate(rot));
            all.add(en);
            layers.computeIfAbsent(pos.getY(), k -> new ArrayList<>()).add(en);
        }
        total = all.size();
        dirty = false;
    }

    public String info(MinecraftClient mc) {
        if (schem == null) return "No schematic loaded. Use .schem list and .schem load <file>";
        return schem.name + ": " + schem.blocks.size() + " blocks, size " + schem.sx + "x" + schem.sy + "x" + schem.sz
                + (origin == null ? "  (set the origin with .schem origin)" : "  origin " + origin.toShortString() + " rot " + rotation * 90)
                + (total > 0 ? "  progress " + doneCount + "/" + total : "");
    }

    /** Materials still needed vs what you carry (printed by .schem info). */
    public List<String> materials(MinecraftClient mc) {
        Map<Item, Integer> need = new HashMap<>();
        for (E e : all) {
            if (mc.world.getBlockState(e.pos()).getBlock() == e.state().getBlock()) continue;
            Item it = e.state().getBlock().asItem();
            if (it != Items.AIR) need.merge(it, 1, Integer::sum);
        }
        List<String> out = new ArrayList<>();
        need.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(10).forEach(en -> {
            int have = 0;
            for (int i = 0; i < 36; i++) { var s = mc.player.getInventory().getStack(i); if (s.isOf(en.getKey())) have += s.getCount(); }
            out.add(en.getValue() + "x " + en.getKey().getName().getString() + "  (have " + have + ")");
        });
        return out;
    }

    // ---------------------------------------------------------------- building
    @Override public void onTick(MinecraftClient mc) {
        if (dirty) rebuild();
        if (all.isEmpty() || mc.currentScreen != null) return;
        var p = mc.player; var w = mc.world;

        // incremental progress count (5000 entries per tick)
        int end = Math.min(all.size(), cursor + 5000);
        for (int i = cursor; i < end; i++) { E e = all.get(i); if (w.getBlockState(e.pos()).getBlock() == e.state().getBlock()) doneAcc++; }
        cursor = end;
        if (cursor >= all.size()) { doneCount = doneAcc; doneAcc = 0; cursor = 0; }

        if (cd > 0) { cd--; }
        else {
            int py = p.getBlockPos().getY(), placed = 0, r = (int) Math.ceil(reach.get());
            double r2 = reach.get() * reach.get();
            Vec3d eye = p.getEyePos();
            Item lacking = null;
            int prev = InvUtil.selected(mc);
            outer:
            for (var layer : layers.subMap(py - r - 1, true, py + r + 2, true).values()) {
                for (E e : layer) {
                    BlockPos bp = e.pos();
                    if (eye.squaredDistanceTo(bp.getX() + 0.5, bp.getY() + 0.5, bp.getZ() + 0.5) > r2) continue;
                    BlockState cur = w.getBlockState(bp);
                    if (cur.getBlock() == e.state().getBlock() || !cur.isReplaceable()) continue;
                    Item item = e.state().getBlock().asItem();
                    if (item == Items.AIR) continue;
                    int slot = InvUtil.find(mc, s -> s.isOf(item));
                    if (slot < 0) { lacking = item; continue; }
                    InvUtil.select(mc, slot);
                    if (PlaceUtil.place(mc, bp, true) && ++placed >= perTick.i()) break outer;
                }
            }
            if (placed > 0) cd = delay.i();
            else if (prev != InvUtil.selected(mc)) InvUtil.select(mc, prev);
            if (placed == 0 && lacking != null && System.currentTimeMillis() - lastMsg > 6000) {
                lastMsg = System.currentTimeMillis();
                p.sendMessage(Text.literal("[Aether] SchematicBuilder: put " + lacking.getName().getString() + " in your hotbar"), false);
            }
        }

        // preview list (every 10 ticks)
        if (preview.get() && mc.player.age % 10 == 0) {
            List<BlockPos> list = new ArrayList<>();
            int py = p.getBlockPos().getY();
            double px = p.getX(), pz = p.getZ();
            for (var layer : layers.subMap(py - 12, true, py + 16, true).values())
                for (E e : layer) {
                    double dx = e.pos().getX() - px, dz = e.pos().getZ() - pz;
                    if (dx * dx + dz * dz > 28 * 28) continue;
                    if (w.getBlockState(e.pos()).getBlock() != e.state().getBlock()) list.add(e.pos());
                }
            list.sort(Comparator.comparingDouble(bp -> bp.getSquaredDistance(px, p.getY(), pz)));
            synchronized (missing) { missing.clear(); missing.addAll(list.subList(0, Math.min(list.size(), previewCount.i()))); }
        }
    }

    @Override public void onRender(WorldRenderContext ctx, MinecraftClient mc) {
        if (!preview.get()) return;
        Vec3d cam = ctx.worldState().cameraRenderState.pos;
        List<EspRenderer.Item> items = new ArrayList<>();
        int rgb = ClickGuiModule.accent() & 0xFFFFFF;
        synchronized (missing) {
            for (BlockPos bp : missing)
                items.add(new EspRenderer.Item(new Box(bp).offset(-cam.x, -cam.y, -cam.z).expand(-0.02), rgb, 200, 0));
        }
        if (!items.isEmpty()) EspRenderer.outlines(ctx.matrices(), ctx.consumers(), items, true, 1.5f);
    }

    @Override public void onHud(DrawContext g, RenderTickCounter tc) {
        if (hud.is("Off") || total == 0) return;
        var tr = MinecraftClient.getInstance().textRenderer;
        String t = "Schematic " + doneCount + " / " + total + "  (" + (total == 0 ? 0 : doneCount * 100 / total) + "%)";
        int w = tr.getWidth(t) + 12;
        int[] p = HudUtil.pos(hud.get(), 6, 230, w, 22, g.getScaledWindowWidth(), g.getScaledWindowHeight());
        HudUtil.card(g, p[0], p[1], w, 22, ClickGuiModule.accent());
        g.drawText(tr, t, p[0] + 7, p[1] + 3, 0xFFFFFFFF, true);
        float f = total == 0 ? 0 : doneCount / (float) total;
        dev.aether.gui.Ui.rrect(g, p[0] + 7, p[1] + 15, w - 14, 3, 1, 0x44FFFFFF);
        dev.aether.gui.Ui.rrect(g, p[0] + 7, p[1] + 15, Math.max(2, (int) ((w - 14) * f)), 3, 1, ClickGuiModule.accent2());
    }
}
