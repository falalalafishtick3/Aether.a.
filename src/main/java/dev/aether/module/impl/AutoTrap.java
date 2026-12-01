package dev.aether.module.impl;

import dev.aether.module.*;
import dev.aether.setting.*;
import dev.aether.util.Friends;
import dev.aether.util.InvUtil;
import dev.aether.util.PlaceUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import java.util.ArrayList;
import java.util.List;

/** Boxes in the nearest enemy player with blocks (floor, two rings, roof). */
public class AutoTrap extends ClientModule {
    private final NumberSetting range = add(new NumberSetting("Target Range", 5.0, 2, 6, 0.5));
    private final NumberSetting perTick = add(new NumberSetting("Blocks Per Tick", 2, 1, 4, 1));
    private final BoolSetting obsidianOnly = add(new BoolSetting("Obsidian Only", true));
    private final BoolSetting roof = add(new BoolSetting("Roof", true));
    private final BoolSetting floor = add(new BoolSetting("Floor", false));
    private int prev = -1;

    public AutoTrap() { super("AutoTrap", "Traps the nearest enemy in blocks", Category.COMBAT); }

    @Override public void onDisable() { if (prev >= 0 && MinecraftClient.getInstance().player != null) InvUtil.select(MinecraftClient.getInstance(), prev); prev = -1; }

    @Override public void onTick(MinecraftClient mc) {
        if (mc.currentScreen != null) return;
        var p = mc.player;
        PlayerEntity target = null; double best = range.get();
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof PlayerEntity o) || o == p || o.isSpectator() || Friends.is(o.getName().getString())) continue;
            double d = p.distanceTo(o);
            if (d <= best) { best = d; target = o; }
        }
        if (target == null) { onDisable(); return; }

        List<BlockPos> todo = new ArrayList<>();
        BlockPos feet = target.getBlockPos(), head = feet.up();
        if (floor.get()) todo.add(feet.down());
        for (Direction d : Direction.Type.HORIZONTAL) todo.add(feet.offset(d));
        for (Direction d : Direction.Type.HORIZONTAL) todo.add(head.offset(d));
        if (roof.get()) todo.add(head.up());

        int slot = InvUtil.find(mc, s -> obsidianOnly.get() ? s.isOf(Items.OBSIDIAN) : s.getItem() instanceof BlockItem);
        if (slot < 0) return;
        int placed = 0;
        for (BlockPos pos : todo) {
            if (placed >= perTick.i()) break;
            if (!mc.world.getBlockState(pos).isReplaceable()) continue;
            if (prev < 0) prev = InvUtil.selected(mc);
            InvUtil.select(mc, slot);
            if (PlaceUtil.place(mc, pos, true)) placed++;
        }
        if (placed == 0 && prev >= 0) { InvUtil.select(mc, prev); prev = -1; }
    }
}
