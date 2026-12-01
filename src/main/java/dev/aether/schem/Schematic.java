package dev.aether.schem;

import dev.aether.util.Nbt;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A loaded build: list of (local x,y,z, block state). Supports .litematic, Sponge .schem (v2/v3) and vanilla structure .nbt. */
public final class Schematic {
    public record Entry(int x, int y, int z, BlockState state) {}

    public String name = "";
    public int sx, sy, sz;
    public final List<Entry> blocks = new ArrayList<>();

    // ------------------------------------------------------------------ state parsing
    private static BlockState parseState(String name, Map<String, Object> props) {
        String base = name; 
        int br = name.indexOf('[');
        Map<String, Object> p = props;
        if (br >= 0 && name.endsWith("]")) {
            base = name.substring(0, br);
            p = new java.util.LinkedHashMap<>();
            for (String kv : name.substring(br + 1, name.length() - 1).split(",")) {
                int eq = kv.indexOf('=');
                if (eq > 0) p.put(kv.substring(0, eq), kv.substring(eq + 1));
            }
        }
        Identifier id = Identifier.tryParse(base);
        if (id == null || !Registries.BLOCK.containsId(id)) return null;
        Block block = Registries.BLOCK.get(id);
        BlockState s = block.getDefaultState();
        if (p != null) for (var e : p.entrySet()) {
            Property<?> pr = block.getStateManager().getProperty(e.getKey());
            if (pr != null) s = with(s, pr, String.valueOf(e.getValue()));
        }
        return s;
    }

    private static <T extends Comparable<T>> BlockState with(BlockState s, Property<T> p, String v) {
        Optional<T> o = p.parse(v);
        return o.isPresent() ? s.with(p, o.get()) : s;
    }

    private void add(int x, int y, int z, BlockState st) {
        if (st == null || st.isAir()) return;
        blocks.add(new Entry(x, y, z, st));
        sx = Math.max(sx, x + 1); sy = Math.max(sy, y + 1); sz = Math.max(sz, z + 1);
    }

    // ------------------------------------------------------------------ entry point
    public static Schematic load(Path file) throws Exception {
        Object root = Nbt.read(file);
        Map<String, Object> m = Nbt.map(root);
        Schematic s = new Schematic();
        s.name = file.getFileName().toString();
        if (m.containsKey("Regions")) s.litematic(m);
        else if (m.containsKey("Schematic") || m.containsKey("BlockData") || m.containsKey("Blocks")) s.sponge(m);
        else if (m.containsKey("palette") && m.containsKey("blocks")) s.structure(m);
        else throw new IllegalArgumentException("unknown schematic format");
        if (s.blocks.isEmpty()) throw new IllegalArgumentException("no blocks found (unknown block names?)");
        return s;
    }

    // ------------------------------------------------------------------ Litematica (.litematic)
    private void litematic(Map<String, Object> root) {
        Map<String, Object> regions = Nbt.map(root.get("Regions"));
        List<int[]> origin = new ArrayList<>();
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        List<Map<String, Object>> list = new ArrayList<>();
        List<int[]> mins = new ArrayList<>();
        for (Object r : regions.values()) {
            Map<String, Object> reg = Nbt.map(r);
            Map<String, Object> size = Nbt.map(reg.get("Size")), pos = Nbt.map(reg.get("Position"));
            int szx = Nbt.num(size.get("x")), szy = Nbt.num(size.get("y")), szz = Nbt.num(size.get("z"));
            int mx = Nbt.num(pos.get("x")) + (szx < 0 ? szx + 1 : 0), my = Nbt.num(pos.get("y")) + (szy < 0 ? szy + 1 : 0), mz = Nbt.num(pos.get("z")) + (szz < 0 ? szz + 1 : 0);
            list.add(reg); mins.add(new int[]{mx, my, mz});
            minX = Math.min(minX, mx); minY = Math.min(minY, my); minZ = Math.min(minZ, mz);
        }
        for (int ri = 0; ri < list.size(); ri++) {
            Map<String, Object> reg = list.get(ri);
            Map<String, Object> size = Nbt.map(reg.get("Size"));
            int ax = Math.abs(Nbt.num(size.get("x"))), ay = Math.abs(Nbt.num(size.get("y"))), az = Math.abs(Nbt.num(size.get("z")));
            List<Object> pal = Nbt.list(reg.get("BlockStatePalette"));
            long[] data = (long[]) reg.get("BlockStates");
            BlockState[] states = new BlockState[pal.size()];
            for (int i = 0; i < states.length; i++) {
                Map<String, Object> e = Nbt.map(pal.get(i));
                states[i] = parseState((String) e.get("Name"), Nbt.map(e.get("Properties")));
            }
            int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(Math.max(1, pal.size() - 1)));
            long mask = (1L << bits) - 1;
            long total = (long) ax * ay * az;
            int[] mn = mins.get(ri);
            int ox = mn[0] - minX, oy = mn[1] - minY, oz = mn[2] - minZ;
            for (long idx = 0; idx < total; idx++) {
                long start = idx * bits;
                int si = (int) (start >> 6), ei = (int) (((idx + 1) * bits - 1) >> 6), off = (int) (start & 63);
                long v = si == ei ? (data[si] >>> off) & mask : ((data[si] >>> off) | (data[ei] << (64 - off))) & mask;
                int x = (int) (idx % ax), z = (int) ((idx / ax) % az), y = (int) (idx / ((long) ax * az));
                if (v < states.length) add(ox + x, oy + y, oz + z, states[(int) v]);
            }
        }
    }

    // ------------------------------------------------------------------ Sponge (.schem v2 / v3)
    private void sponge(Map<String, Object> root) {
        Map<String, Object> s = root.containsKey("Schematic") ? Nbt.map(root.get("Schematic")) : root;
        int w = Nbt.num(s.get("Width")), l = Nbt.num(s.get("Length"));
        Map<String, Object> pal; byte[] data;
        if (s.containsKey("Blocks")) { Map<String, Object> bl = Nbt.map(s.get("Blocks")); pal = Nbt.map(bl.get("Palette")); data = (byte[]) bl.get("Data"); }
        else { pal = Nbt.map(s.get("Palette")); data = (byte[]) s.get("BlockData"); }
        int max = 0;
        for (Object v : pal.values()) max = Math.max(max, Nbt.num(v));
        BlockState[] states = new BlockState[max + 1];
        for (var e : pal.entrySet()) states[Nbt.num(e.getValue())] = parseState(e.getKey(), null);
        int i = 0, idx = 0;
        while (i < data.length) {
            int val = 0, shift = 0; byte bt;
            do { bt = data[i++]; val |= (bt & 0x7F) << shift; shift += 7; } while ((bt & 0x80) != 0 && i < data.length);
            int x = idx % w, z = (idx / w) % l, y = idx / (w * l);
            if (val >= 0 && val < states.length) add(x, y, z, states[val]);
            idx++;
        }
    }

    // ------------------------------------------------------------------ vanilla structure (.nbt)
    private void structure(Map<String, Object> root) {
        List<Object> pal = Nbt.list(root.get("palette"));
        BlockState[] states = new BlockState[pal.size()];
        for (int i = 0; i < states.length; i++) {
            Map<String, Object> e = Nbt.map(pal.get(i));
            states[i] = parseState((String) e.get("Name"), Nbt.map(e.get("Properties")));
        }
        for (Object o : Nbt.list(root.get("blocks"))) {
            Map<String, Object> e = Nbt.map(o);
            List<Object> p = Nbt.list(e.get("pos"));
            int st = Nbt.num(e.get("state"));
            if (st >= 0 && st < states.length) add(Nbt.num(p.get(0)), Nbt.num(p.get(1)), Nbt.num(p.get(2)), states[st]);
        }
    }
}
