import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_BYTE;
import static java.lang.foreign.ValueLayout.JAVA_FLOAT;
import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.lang.foreign.ValueLayout.JAVA_SHORT;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.nio.file.Path;
import java.util.Arrays;

/** Calls the j2llvm library of the kernels from the JVM: the data, the repetitions and the printed checksums of KernelTile.main. */
public final class WhisperBench {
    private static final int KLEN = 256, COLS = 64, WIDTH = 29, HALVES = 16384, BLOCKS = 256, QROWS = 8, REPS = 9, CELLS = 32 * 512;
    private static Arena arena;
    private static SymbolLookup library;

    private WhisperBench() {
    }

    public static void main(String[] args) throws Throwable {
        arena = Arena.ofAuto();
        library = SymbolLookup.libraryLookup(Path.of(args[0]), arena);
        MemorySegment panel = memory(KLEN * 32 * 4), b = memory(COLS * KLEN * 4), c = memory(COLS * WIDTH * 4), acc = memory(32 * 4);
        MemorySegment halves = memory(HALVES * 2), up = memory(HALVES * 4), q = memory(QROWS * BLOCKS * 32), scale = memory(QROWS * BLOCKS * 2);
        MemorySegment x = memory(BLOCKS * 32 * 4), out = memory(QROWS * 4), in = memory(CELLS * 2), turned = memory(CELLS * 2);
        for (int i = 0; i < KLEN * 32; i++) {
            panel.setAtIndex(JAVA_FLOAT, i, (i % 7) * 0.25f);
        }
        for (int i = 0; i < COLS * KLEN; i++) {
            b.setAtIndex(JAVA_FLOAT, i, (i % 5) * 0.5f);
        }
        for (int i = 0; i < HALVES; i++) {
            halves.setAtIndex(JAVA_SHORT, i, (short) (0x3000 + i % 4096));
        }
        for (int i = 0; i < QROWS * BLOCKS * 32; i++) {
            q.set(JAVA_BYTE, i, (byte) (i % 251 - 125));
        }
        for (int i = 0; i < QROWS * BLOCKS; i++) {
            scale.setAtIndex(JAVA_SHORT, i, (short) (0x2000 + i % 512));
        }
        for (int i = 0; i < BLOCKS * 32; i++) {
            x.setAtIndex(JAVA_FLOAT, i, (i % 11) * 0.125f - 0.5f);
        }
        for (int i = 0; i < CELLS; i++) {
            in.setAtIndex(JAVA_SHORT, i, (short) (i * 7));
        }
        long us = best("transpose", 1000, in, turned);
        long check = 0;
        for (int i = 0; i < CELLS; i++) {
            check += (long) (turned.getAtIndex(JAVA_SHORT, i) & 0xffff) * (i % 13);
        }
        System.out.println("transpose us " + us + " check " + check);
        report("tile", best("tile", 50, panel, b, c, acc), c, COLS * WIDTH);
        report("tile-locals", best("tile_locals", 50, panel, b, c), c, COLS * WIDTH);
        report("tile-32-locals", best("tile_32_locals", 50, panel, b, c), c, COLS * WIDTH);
        report("upcast", best("upcast", 1000, halves, up), up, HALVES);
        report("q8dot", best("q8dot", 50, q, scale, x, out, acc), out, QROWS);
        report("upcast-two-pass", best("upcast_two_pass", 1000, halves, up), up, HALVES);
        report("q8dot-lanes", best("q8dot_lanes", 50, q, scale, x, out, acc), out, QROWS);
    }

    private static MemorySegment memory(long bytes) {
        return arena.allocate(bytes, 64);
    }

    private static long best(String name, int times, MemorySegment... memory) throws Throwable {
        MemoryLayout[] types = new MemoryLayout[memory.length + 1];
        Arrays.fill(types, ADDRESS);
        types[memory.length] = JAVA_INT;
        Object[] args = Arrays.copyOf(memory, memory.length + 1, Object[].class);
        args[memory.length] = times;
        var call = Linker.nativeLinker().downcallHandle(library.find(name).orElseThrow(), FunctionDescriptor.ofVoid(types));
        long best = Long.MAX_VALUE;
        for (int rep = 0; rep < REPS; rep++) {
            long start = System.nanoTime();
            call.invokeWithArguments(args);
            best = Math.min(best, System.nanoTime() - start);
        }
        return best / times / 1000;
    }

    private static void report(String name, long us, MemorySegment values, int n) {
        double sum = 0;
        for (int i = 0; i < n; i++) {
            sum += values.getAtIndex(JAVA_FLOAT, i);
        }
        System.out.println(name + " us " + us + " sum*1000 " + (long) (sum * 1000));
    }
}
