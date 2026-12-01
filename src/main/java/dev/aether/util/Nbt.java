package dev.aether.util;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** Tiny NBT reader (gzip or raw). Compounds -> Map, lists -> List, arrays -> byte[]/int[]/long[], numbers -> boxed. */
public final class Nbt {
    public static Object read(Path file) throws IOException {
        byte[] raw = Files.readAllBytes(file);
        InputStream in = new ByteArrayInputStream(raw);
        if (raw.length > 2 && (raw[0] & 0xFF) == 0x1f && (raw[1] & 0xFF) == 0x8b) in = new GZIPInputStream(in);
        DataInputStream d = new DataInputStream(new BufferedInputStream(in));
        int type = d.readByte();
        if (type != 10) throw new IOException("not an NBT compound file");
        d.readUTF();
        return tag(d, 10);
    }

    private static Object tag(DataInputStream d, int type) throws IOException {
        switch (type) {
            case 1: return d.readByte();
            case 2: return d.readShort();
            case 3: return d.readInt();
            case 4: return d.readLong();
            case 5: return d.readFloat();
            case 6: return d.readDouble();
            case 7: { byte[] a = new byte[d.readInt()]; d.readFully(a); return a; }
            case 8: return d.readUTF();
            case 9: {
                int t = d.readByte(), n = d.readInt();
                List<Object> l = new ArrayList<>(Math.max(0, Math.min(n, 1 << 20)));
                for (int i = 0; i < n; i++) l.add(tag(d, t));
                return l;
            }
            case 10: {
                Map<String, Object> m = new LinkedHashMap<>();
                while (true) {
                    int t = d.readByte();
                    if (t == 0) break;
                    String name = d.readUTF();
                    m.put(name, tag(d, t));
                }
                return m;
            }
            case 11: { int[] a = new int[d.readInt()]; for (int i = 0; i < a.length; i++) a[i] = d.readInt(); return a; }
            case 12: { long[] a = new long[d.readInt()]; for (int i = 0; i < a.length; i++) a[i] = d.readLong(); return a; }
            default: throw new IOException("bad NBT tag " + type);
        }
    }

    @SuppressWarnings("unchecked") public static Map<String, Object> map(Object o) { return o instanceof Map ? (Map<String, Object>) o : null; }
    @SuppressWarnings("unchecked") public static List<Object> list(Object o) { return o instanceof List ? (List<Object>) o : null; }
    public static int num(Object o) { return o instanceof Number n ? n.intValue() : 0; }
}
