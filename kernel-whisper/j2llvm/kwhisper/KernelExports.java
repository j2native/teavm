package kwhisper;

import org.teavm.interop.Address;
import org.teavm.interop.Export;

/** The kernels of KernelTile as C functions, each repeated {@code times} times, for the library that j2llvm builds. */
public final class KernelExports {
    private KernelExports() {
    }

    @Export(name = "tile")
    public static void tile(Address panel, Address b, Address c, Address acc, int times) {
        for (int n = 0; n < times; n++) {
            KernelTile.tile(panel, b, c, acc);
        }
    }

    @Export(name = "tile_locals")
    public static void tileLocals(Address panel, Address b, Address c, int times) {
        for (int n = 0; n < times; n++) {
            KernelTile.tileLocals(panel, b, c);
        }
    }

    @Export(name = "tile_32_locals")
    public static void tile32(Address panel, Address b, Address c, int times) {
        for (int n = 0; n < times; n++) {
            KernelTile.tile32(panel, b, c);
        }
    }

    @Export(name = "upcast")
    public static void upcast(Address in, Address out, int times) {
        for (int n = 0; n < times; n++) {
            KernelTile.upcast(in, out);
        }
    }

    @Export(name = "upcast_two_pass")
    public static void upcastTwoPass(Address in, Address out, int times) {
        for (int n = 0; n < times; n++) {
            KernelTile.upcastTwoPass(in, out);
        }
    }

    @Export(name = "q8dot")
    public static void q8dot(Address q, Address scale, Address x, Address out, Address tmp, int times) {
        for (int n = 0; n < times; n++) {
            KernelTile.q8dot(q, scale, x, out, tmp);
        }
    }

    @Export(name = "q8dot_lanes")
    public static void q8dotLanes(Address q, Address scale, Address x, Address out, Address tmp, int times) {
        for (int n = 0; n < times; n++) {
            KernelTile.q8dotLanes(q, scale, x, out, tmp);
        }
    }

    @Export(name = "transpose")
    public static void transpose(Address in, Address out, int times) {
        for (int n = 0; n < times; n++) {
            KernelTile.transpose(in, out);
            Address p = in.add(n * 2);
            p.putShort((short) (p.getShort() + (out.add(n * 2).getShort() & 1)));
        }
    }
}
