package dev.aether.module.impl;

import com.google.gson.reflect.TypeToken;
import dev.aether.module.*;
import dev.aether.setting.*;
import dev.aether.util.Store;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import java.util.ArrayList;
import java.util.List;

/**
 * Clicks a slot for you when a server menu opens (RTP menus, shop menus, lobby selectors).
 * Add rules with: .menu add <slot> <part of the menu title>   (slot numbers start at 0, left-to-right, top-to-bottom)
 * With "Print Menu Info" on, every menu you open prints its title and slot numbers so you can write the rule.
 */
public class MenuClicker extends ClientModule {
    public static class Rule { public String title = ""; public int slot; }
    private static List<Rule> rules;

    private final NumberSetting delay = add(new NumberSetting("Delay (ticks)", 6, 1, 40, 1));
    private final BoolSetting printInfo = add(new BoolSetting("Print Menu Info", true));
    private final BoolSetting closeAfter = add(new BoolSetting("Close After Click", false));

    private Screen last;
    private int wait, giveUp;
    private boolean done, printed;

    public MenuClicker() { super("MenuClicker", "Auto-click server menus (.menu add <slot> <title>)", Category.WORLD); }

    private static synchronized List<Rule> ensure() {
        if (rules == null) rules = new ArrayList<>(Store.load("menu_rules.json", new TypeToken<List<Rule>>() {}.getType(), new ArrayList<Rule>()));
        return rules;
    }
    public static synchronized List<Rule> all() { return new ArrayList<>(ensure()); }
    public static synchronized void add(int slot, String title) { Rule r = new Rule(); r.slot = slot; r.title = title; ensure().add(r); Store.save("menu_rules.json", rules); }
    public static synchronized boolean remove(int n) { if (n < 1 || n > ensure().size()) return false; ensure().remove(n - 1); Store.save("menu_rules.json", rules); return true; }
    public static synchronized void clear() { ensure().clear(); Store.save("menu_rules.json", rules); }

    @Override public void onTick(MinecraftClient mc) {
        Screen s = mc.currentScreen;
        if (!(s instanceof HandledScreen<?>)) { last = null; return; }
        if (s != last) { last = s; wait = delay.i(); giveUp = 80; done = false; printed = false; }
        if (wait-- > 0) return;
        String title = s.getTitle().getString();
        ScreenHandler h = mc.player.currentScreenHandler;

        if (printInfo.get() && !printed) {
            printed = true;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < h.slots.size() && i < 54; i++) {
                var st = h.getSlot(i).getStack();
                if (!st.isEmpty()) sb.append(i).append("=").append(st.getName().getString()).append("  ");
            }
            mc.player.sendMessage(Text.literal("[Aether] Menu \"" + title + "\": " + (sb.length() == 0 ? "(no items yet)" : sb)), false);
        }
        if (done) return;
        String lt = title.toLowerCase();
        for (Rule r : all()) {
            if (r.title.isEmpty() || !lt.contains(r.title.toLowerCase())) continue;
            if (r.slot >= 0 && r.slot < h.slots.size() && !h.getSlot(r.slot).getStack().isEmpty()) {
                mc.interactionManager.clickSlot(h.syncId, r.slot, 0, SlotActionType.PICKUP, mc.player);
                done = true;
                if (closeAfter.get()) mc.player.closeHandledScreen();
            } else if (--giveUp <= 0) done = true;
            break;
        }
    }
}
