package dev.aether.module.impl;

import dev.aether.module.*;
import dev.aether.setting.*;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Extra tooltip info: shulker/container contents, exact durability, item id. */
public class TooltipPlus extends ClientModule {
    public static TooltipPlus INSTANCE;
    private final BoolSetting containers = add(new BoolSetting("Container Contents", true));
    private final BoolSetting durability = add(new BoolSetting("Exact Durability", true));
    private final BoolSetting itemId = add(new BoolSetting("Item ID", false));
    private final NumberSetting maxLines = add(new NumberSetting("Max Content Lines", 12, 3, 30, 1));

    public TooltipPlus() { super("TooltipPlus", "Shulker contents, durability numbers, item id in tooltips", Category.CLIENT); INSTANCE = this; }

    public static void tooltip(ItemStack stack, List<Text> lines) {
        TooltipPlus m = INSTANCE;
        if (m == null || !m.enabled || stack.isEmpty()) return;
        try {
            if (m.durability.get() && stack.isDamageable())
                lines.add(Text.literal("Durability: " + (stack.getMaxDamage() - stack.getDamage()) + " / " + stack.getMaxDamage()).formatted(Formatting.GRAY));
            if (m.itemId.get()) lines.add(Text.literal(Registries.ITEM.getId(stack.getItem()).toString()).formatted(Formatting.DARK_GRAY));
            if (m.containers.get()) {
                ContainerComponent c = stack.get(DataComponentTypes.CONTAINER);
                if (c == null) return;
                Map<String, Integer> sum = new LinkedHashMap<>();
                for (ItemStack s : c.iterateNonEmpty()) sum.merge(s.getName().getString(), s.getCount(), Integer::sum);
                if (sum.isEmpty()) { lines.add(Text.literal("Contents: empty").formatted(Formatting.DARK_GRAY)); return; }
                lines.add(Text.literal("Contents:").formatted(Formatting.AQUA));
                int n = 0;
                for (var e : sum.entrySet()) {
                    if (n++ >= m.maxLines.i()) { lines.add(Text.literal("  ... +" + (sum.size() - m.maxLines.i()) + " more").formatted(Formatting.DARK_GRAY)); break; }
                    lines.add(Text.literal("  " + e.getValue() + "x " + e.getKey()).formatted(Formatting.GRAY));
                }
            }
        } catch (Throwable ignored) {}
    }
}
