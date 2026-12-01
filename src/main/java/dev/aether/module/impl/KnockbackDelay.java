package dev.aether.module.impl;

import dev.aether.module.*;
import dev.aether.setting.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

/** Applies knockback a few ticks late (hook: ClientPlayNetworkHandlerMixin). */
public class KnockbackDelay extends ClientModule {
    public static KnockbackDelay INSTANCE;
    private final NumberSetting delay = add(new NumberSetting("Delay (ticks)", 4, 1, 20, 1));
    private final NumberSetting scale = add(new NumberSetting("Strength %", 100, 0, 100, 5));
    private Vec3d pending; private int left;

    public KnockbackDelay() { super("KnockbackDelay", "Delays the knockback you take", Category.COMBAT); INSTANCE = this; }

    public void schedule(Vec3d v) { pending = v.multiply(scale.get() / 100.0); left = delay.i(); }

    @Override public void onDisable() { pending = null; }

    @Override public void onTick(MinecraftClient mc) {
        if (pending != null && --left <= 0) { mc.player.setVelocity(pending); pending = null; }
    }
}
