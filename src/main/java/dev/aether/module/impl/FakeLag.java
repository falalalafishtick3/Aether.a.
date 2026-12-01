package dev.aether.module.impl;

import dev.aether.module.*;
import dev.aether.setting.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Holds your movement packets for a moment, then releases them all at once (hook: ClientCommonNetworkHandlerMixin). */
public class FakeLag extends ClientModule {
    public static FakeLag INSTANCE;
    private static boolean flushing;
    private final ArrayDeque<Packet<?>> queue = new ArrayDeque<>();
    private long since;

    private final NumberSetting delay = add(new NumberSetting("Hold (ms)", 250, 50, 2000, 25));
    private final NumberSetting maxPackets = add(new NumberSetting("Max Held Packets", 80, 10, 400, 10));

    public FakeLag() { super("FakeLag", "Briefly holds back your movement packets", Category.COMBAT); INSTANCE = this; }

    /** @return true if the packet was captured (caller must cancel the send). */
    public static boolean hold(Packet<?> p) {
        FakeLag m = INSTANCE;
        if (m == null || !m.enabled || flushing || !(p instanceof PlayerMoveC2SPacket)) return false;
        synchronized (m.queue) {
            if (m.queue.isEmpty()) m.since = System.currentTimeMillis();
            m.queue.add(p);
        }
        return true;
    }

    private void flush(MinecraftClient mc) {
        List<Packet<?>> out;
        synchronized (queue) { out = new ArrayList<>(queue); queue.clear(); }
        if (out.isEmpty() || mc.getNetworkHandler() == null) return;
        flushing = true;
        try { for (Packet<?> p : out) mc.getNetworkHandler().sendPacket(p); } finally { flushing = false; }
    }

    @Override public void onDisable() { flush(MinecraftClient.getInstance()); }

    @Override public void onTick(MinecraftClient mc) {
        boolean due;
        synchronized (queue) { due = !queue.isEmpty() && (System.currentTimeMillis() - since >= delay.i() || queue.size() >= maxPackets.i()); }
        if (due) flush(mc);
    }
}
