package net.got.worldgen;

/**
 * Layered sand-dune height field for desert biomes.
 *
 * Follows the approach from Floris Groen's "Creating a sandy desert" write-up (itself based on a Terragen
 * dune tutorial):
 *  1. A single-dune profile: a smooth cosine-eased windward ramp up to the crest at XM, then a steeper
 *     quarter-cosine slip face dropping to the trough.
 *  2. Many dunes: the profile is repeated with a modulo along one axis, with an optional "gap" of flat
 *     trough between dunes.
 *  3. Not straight: the coordinate is shifted by simplex noise so the crest lines meander.
 *  4. Wind direction: the axis is rotated.
 *  5. Several layers (big, medium, small dunes), each with its own wavelength / gap / angle / height,
 *     are weighted by simplex noise and added together.
 *
 * {@link #offset(double, double)} returns blocks, roughly in [-4, +32]; callers scale it by the biome's
 * dune strength.
 */
public final class DuneNoise {

    /** Where the crest sits within one dune period (0..1). Windward ramp before it, slip face after. */
    private static final double XM = 0.72;

    /** Recentres the field so troughs sit just above the biome's base height (see biome_colors.json). */
    private static final double SHIFT = -4.0;

    private record Layer(double wavelength, double gap, double rotationDeg, double amplitude,
                         double shiftPeriods, double shiftScale, double weightScale, double weightMin) {
        double cos() { return Math.cos(Math.toRadians(rotationDeg)); }
        double sin() { return Math.sin(Math.toRadians(rotationDeg)); }
    }

    // Shift gradients (shiftPeriods * ~2.5 / shiftScale * wavelength) are kept under ~0.7 so crest
    // lines meander but never fold back into loops.
    private static final Layer[] LAYERS = {
            //    wavelength gap   rot   amp   shiftP shiftScale weightScale weightMin
            new Layer(170.0, 0.15, 30.0, 24.0, 0.60, 420.0, 380.0, 0.55), // big dunes, always present
            new Layer( 95.0, 0.20, 52.0, 10.0, 0.50, 240.0, 220.0, 0.00), // medium, patchy
            new Layer( 46.0, 0.10, 12.0,  4.0, 0.50, 130.0, 150.0, 0.00), // small, patchy
    };
    private static final double[] COS = new double[LAYERS.length];
    private static final double[] SIN = new double[LAYERS.length];
    static {
        for (int i = 0; i < LAYERS.length; i++) { COS[i] = LAYERS[i].cos(); SIN[i] = LAYERS[i].sin(); }
    }

    private static final double F2 = 0.5 * (Math.sqrt(3.0) - 1.0);
    private static final double G2 = (3.0 - Math.sqrt(3.0)) / 6.0;
    private static final double[][] GRAD2 = {
            { 1, 1}, {-1, 1}, { 1,-1}, {-1,-1},
            { 1, 0}, {-1, 0}, { 0, 1}, { 0,-1}
    };

    // one perm for each layer's crest shift, one for each layer's weight
    private static volatile short[][] permShift = buildPerms(0L, 0);
    private static volatile short[][] permWeight = buildPerms(0L, 100);

    private DuneNoise() {}

    public static void init(long worldSeed) {
        permShift  = buildPerms(worldSeed, 0);
        permWeight = buildPerms(worldSeed, 100);
    }

    private static short[][] buildPerms(long seed, int salt) {
        short[][] out = new short[LAYERS.length][];
        for (int i = 0; i < out.length; i++) {
            out[i] = buildPerm(seed ^ (0x9E3779B97F4A7C15L * (i + 1 + salt)) ^ 0x1D2E3F4A5B6C7D8EL);
        }
        return out;
    }

    /** Dune height offset in blocks at the given world position (before biome strength scaling). */
    public static float offset(double x, double z) {
        double total = SHIFT;
        for (int i = 0; i < LAYERS.length; i++) {
            Layer l = LAYERS[i];

            // rotate to the wind direction and bend with noise
            double across = x * COS[i] - z * SIN[i];
            double phase = across / l.wavelength()
                         + l.shiftPeriods() * simplex(permShift[i], x / l.shiftScale(), z / l.shiftScale());

            // position within this dune's period; the gap stretches the period so part of it is flat trough
            double f = (phase - Math.floor(phase)) * (1.0 + l.gap());
            if (f > 1.0) f = 1.0;

            double height = dune(f) + 1.0; // 0 (trough) .. 1 (crest)

            // simplex noise decides how strongly this layer shows up here
            double w = simplex(permWeight[i], x / l.weightScale() + 13.1 * i, z / l.weightScale()) * 0.5 + 0.5;
            w = smooth(clamp01(w));
            w = l.weightMin() + (1.0 - l.weightMin()) * w;

            total += height * l.amplitude() * w;
        }
        return (float) total;
    }

    /** Single dune, x in [0,1], returns [-1, 0]: eased windward ramp to XM, then a steeper slip face. */
    private static double dune(double x) {
        if (x < XM) {
            return 0.5 * (1.0 - Math.cos(Math.PI * x / XM)) - 1.0;
        }
        return 1.0 - Math.cos(Math.PI / 2.0 * (x - 1.0) / (XM - 1.0)) - 1.0;
    }

    private static double clamp01(double v) { return v < 0 ? 0 : (v > 1 ? 1 : v); }
    private static double smooth(double t) { return t * t * (3.0 - 2.0 * t); }

    private static short[] buildPerm(long seed) {
        short[] p = new short[256];
        for (short i = 0; i < 256; i++) p[i] = i;
        long rng = seed ^ 0x6C62272E07BB0142L;
        for (int i = 255; i > 0; i--) {
            rng = rng * 6364136223846793005L + 1442695040888963407L;
            int j = (int) ((rng >>> 33) % (i + 1));
            short tmp = p[i]; p[i] = p[j]; p[j] = tmp;
        }
        short[] perm = new short[512];
        for (int i = 0; i < 512; i++) perm[i] = p[i & 255];
        return perm;
    }

    private static double simplex(short[] perm, double xin, double yin) {
        double s  = (xin + yin) * F2;
        int i     = (int) Math.floor(xin + s);
        int j     = (int) Math.floor(yin + s);
        double t  = (i + j) * G2;
        double x0 = xin - (i - t), y0 = yin - (j - t);
        int i1 = x0 > y0 ? 1 : 0, j1 = x0 > y0 ? 0 : 1;
        double x1 = x0 - i1 + G2,        y1 = y0 - j1 + G2;
        double x2 = x0 - 1.0 + 2.0 * G2, y2 = y0 - 1.0 + 2.0 * G2;
        int gi0 = perm[(i      + perm[ j      & 255]) & 255] & 7;
        int gi1 = perm[(i + i1 + perm[(j + j1) & 255]) & 255] & 7;
        int gi2 = perm[(i + 1  + perm[(j + 1)  & 255]) & 255] & 7;
        double n0 = 0, n1 = 0, n2 = 0;
        double t0 = 0.5 - x0*x0 - y0*y0; if (t0 > 0) { t0*=t0; n0 = t0*t0*(GRAD2[gi0][0]*x0 + GRAD2[gi0][1]*y0); }
        double t1 = 0.5 - x1*x1 - y1*y1; if (t1 > 0) { t1*=t1; n1 = t1*t1*(GRAD2[gi1][0]*x1 + GRAD2[gi1][1]*y1); }
        double t2 = 0.5 - x2*x2 - y2*y2; if (t2 > 0) { t2*=t2; n2 = t2*t2*(GRAD2[gi2][0]*x2 + GRAD2[gi2][1]*y2); }
        return 70.0 * (n0 + n1 + n2);
    }
}
