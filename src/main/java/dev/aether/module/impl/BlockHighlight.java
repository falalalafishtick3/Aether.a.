package dev.aether.module.impl;

import dev.aether.module.*;
import dev.aether.render.EspRenderer;
import dev.aether.setting.*;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.List;

/** Colored outline + fill on the block you are looking at (on top of the vanilla outline). */
public class BlockHighlight extends ClientModule {
    private final ModeSetting mode = add(new ModeSetting("Render Mode", "Both", "Outline", "Fill"));
    private final NumberSetting fillOp = add(new NumberSetting("Fill Opacity", 25, 0, 100, 1));
    private final NumberSetting width = add(new NumberSetting("Line Width", 2.5, 1, 6, 0.5));
    private final ModeSetting colorMode = add(new ModeSetting("Color Mode", "Theme", "Animated", "Custom"));
    private final ColorSetting color = add(new ColorSetting("Color", 0.55f, 0.55f, 1f));

    public BlockHighlight() {
        super("BlockHighlight", "Nicer outline on the block you aim at", Category.RENDER);
        color.visibleWhen(() -> colorMode.is("Custom"));
    }

    @Override public void onRender(WorldRenderContext ctx, MinecraftClient mc) {
        if (!(mc.crosshairTarget instanceof BlockHitResult h) || h.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = h.getBlockPos();
        var st = mc.world.getBlockState(pos);
        var shape = st.getOutlineShape(mc.world, pos);
        Box b = shape.isEmpty() ? new Box(pos) : shape.getBoundingBox().offset(pos);
        Vec3d cam = ctx.worldState().cameraRenderState.pos;
        int rgb = color.rgb();
        if (colorMode.is("Theme")) rgb = ClickGuiModule.accent() & 0xFFFFFF;
        else if (colorMode.is("Animated")) rgb = net.minecraft.util.math.MathHelper.hsvToRgb(
                (float) ((color.h + (net.minecraft.util.Util.getMeasuringTimeMs() % 4000L) / 4000.0 * 0.12) % 1.0), color.s, color.b) & 0xFFFFFF;
        List<EspRenderer.Item> items = new ArrayList<>();
        items.add(new EspRenderer.Item(b.expand(0.002).offset(-cam.x, -cam.y, -cam.z), rgb, 255, Math.round(fillOp.f() / 100f * 255f)));
        if (!mode.is("Outline")) EspRenderer.fills(ctx.matrices(), ctx.consumers(), items, false);
        if (!mode.is("Fill")) EspRenderer.outlines(ctx.matrices(), ctx.consumers(), items, false, width.f());
    }
}
