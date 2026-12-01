package dev.aether.module.impl;

import dev.aether.module.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.text.Text;

public class DeathCoords extends ClientModule {
    private boolean said;

    public DeathCoords() { super("DeathCoords", "Prints where you died", Category.WORLD); }

    @Override public void onTick(MinecraftClient mc) {
        if (mc.currentScreen instanceof DeathScreen) {
            if (!said) {
                said = true;
                var p = mc.player;
                for (dev.aether.util.WaypointStore.Entry old : dev.aether.util.WaypointStore.all()) if (old.name.equals("Death")) dev.aether.util.WaypointStore.remove(old);
                dev.aether.util.WaypointStore.Entry wp = new dev.aether.util.WaypointStore.Entry();
                wp.name = "Death"; wp.dim = mc.world.getRegistryKey().getValue().getPath();
                wp.x = (int) p.getX(); wp.y = (int) p.getY(); wp.z = (int) p.getZ(); wp.hue = 0f;
                dev.aether.util.WaypointStore.add(wp);
                p.sendMessage(Text.literal(String.format("[Aether] You died at %d, %d, %d (%s)", (int) p.getX(), (int) p.getY(), (int) p.getZ(),
                        mc.world.getRegistryKey().getValue().getPath())), false);
            }
        } else said = false;
    }
}
