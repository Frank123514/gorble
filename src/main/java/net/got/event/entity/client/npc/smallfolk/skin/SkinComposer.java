package net.got.event.entity.client.npc.smallfolk.skin;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Builds one NPC skin from cut-out parts: base body + boots + pants + shirt + face + beard + hair + eyes.
 * Java port of tools/skingen/combine.py -- same part layout, same draw order, same re-dye maths, same palettes.
 *
 * <p>This class has no Minecraft imports on purpose, so it can be unit-tested / run from a plain JVM.
 * It is thread-safe once constructed (part images are cached and never modified).
 */
public final class SkinComposer {

    public static final int W = 64, H = 128;

    /** bottom -> top, then the clean-shaven mouth last. */
    private static final String[] DRAW_ORDER = {"boots", "pants", "shirt", "face", "beard", "hair", "eyes"};

    // ---- palettes: {hue, sat, val[, weight]} -- identical to combine.py -------------------------------------------------
    private static final Map<String, double[]> HAIR = new LinkedHashMap<>();
    private static final Map<String, double[]> SHIRT = new LinkedHashMap<>();
    private static final Map<String, double[]> PANTS = new LinkedHashMap<>();
    private static final Map<String, double[]> LEATHER = new LinkedHashMap<>();
    private static final Map<String, double[]> IRIS = new LinkedHashMap<>();
    static {
        HAIR.put("black", d(.07,.20,.12, 3));      HAIR.put("dark_brown", d(.07,.50,.22, 4));
        HAIR.put("brown", d(.07,.55,.33, 4));      HAIR.put("chestnut", d(.06,.60,.42, 2));
        HAIR.put("auburn", d(.04,.70,.45, 1.5));   HAIR.put("ginger", d(.06,.75,.62, 1));
        HAIR.put("dark_blond", d(.11,.55,.52, 2)); HAIR.put("blond", d(.12,.48,.74, 1.5));
        HAIR.put("ash", d(.10,.12,.36, 1));        HAIR.put("grey", d(.10,.05,.56, 1));
        HAIR.put("white", d(.10,.03,.84, .5));

        // shirts: the current whites (kept as painted), burgundy, ashy black, dull tan brown, grey
        SHIRT.put("white", d(.11,.14,.89));
        SHIRT.put("burgundy", d(.97,.60,.34));
        SHIRT.put("ashy_black", d(.07,.07,.19));
        SHIRT.put("dull_tan_brown", d(.09,.32,.48));
        SHIRT.put("grey", d(.08,.08,.46));

        // pants: dark brown, richer lighter brown, tan, grey blue, burgundy
        PANTS.put("dark_brown", d(.07,.52,.22));
        PANTS.put("rich_brown", d(.07,.64,.44));
        PANTS.put("tan", d(.09,.38,.58));
        PANTS.put("grey_blue", d(.58,.18,.45));
        PANTS.put("burgundy", d(.97,.60,.30));

        LEATHER.put("brown", d(.07,.55,.36));  LEATHER.put("dark", d(.07,.55,.24));
        LEATHER.put("tan", d(.08,.45,.50));    LEATHER.put("black", d(.07,.35,.15));
        LEATHER.put("reddish", d(.05,.60,.34));

        IRIS.put("blue", d(.59,.60,.78));      IRIS.put("grey", d(.58,.12,.55));
        IRIS.put("grey_blue", d(.57,.35,.65)); IRIS.put("green", d(.33,.45,.45));
        IRIS.put("hazel", d(.12,.60,.45));     IRIS.put("brown", d(.07,.65,.40));
        IRIS.put("dark_brown", d(.07,.65,.25));
    }
    private static double[] d(double... v) { return v; }

    /** Under this age an NPC is a child: no beard, no greying / receding, and never one of the already-balding hairs. */
    public static final int CHILD_AGE = 16;

    /** male hair parts drawn already balding (bare top, side hair only) -- children never get these */
    private static final Set<String> BALDING_HAIR = Set.of("hair_male_01", "hair_male_08");

    /** chance that a part gets re-dyed (combine.py RECOLOR_*) */
    private static final double RECOLOR_HAIR = 0.85, RECOLOR_BOOTS = 0.55, RECOLOR_EYES = 0.6;
    private static final double MALE_CLEAN_SHAVEN = 0.18, MALE_NO_SHIRT = 0.10;

    private static final int MOUTH_ARGB = argb(255, 176, 112, 98);

    // ---- state ---------------------------------------------------------------------------------------------------------
    private final SkinPartSource source;
    private final Map<String, int[]> pixelCache = new HashMap<>();   // "gender/kind/name" -> ARGB[W*H]
    private final Map<String, List<String>> nameCache = new HashMap<>();
    private final Map<String, int[]> bodies = new HashMap<>();
    private final Set<Integer> skinPalette = new HashSet<>();        // RGB of every body pixel (never re-dyed)

    public SkinComposer(SkinPartSource source) throws IOException {
        this.source = source;
        for (String g : new String[]{"male", "female"}) {
            int[] body = toArgb(source.loadBody(g));
            bodies.put(g, body);
            for (int p : body) if ((p >>> 24) != 0) skinPalette.add(p & 0xFFFFFF);
        }
        // nose / mouth shades of the fixed face layer count as skin too
        skinPalette.add(rgb(235, 198, 183)); skinPalette.add(rgb(232, 190, 168));
        skinPalette.add(rgb(229, 182, 153)); skinPalette.add(rgb(230, 188, 165));
        // skin shades showing through the tears of the beggar shirt (never re-dyed)
        int[][] torn = {{233,196,180},{237,202,187},{231,184,156},{227,179,150},{236,203,192},{234,200,189},{234,192,171}};
        for (int[] t : torn) skinPalette.add(rgb(t[0], t[1], t[2]));
    }

    // ---- public API ----------------------------------------------------------------------------------------------------

    /** What was picked for one skin -- lets tests / debug output reproduce a skin exactly. */
    public static final class Choice {
        public String hair, beard /*null = clean shaven*/, hairColor /*null = original*/;
        public String eyes, iris /*null = original*/;
        public String shirt /*null = none*/, shirtColor;
        public String pants, pantsColor;
        public String boots, bootsColor;
        public String outer /*null = none; freefolk hood or mantle*/;
        public boolean freefolk;
        /** age look: (grey step 0..8) << 3 | receding level 0..4, see {@link #ageStage}; 0 = young */
        public int stage;
        /** the skin seed, so greying is stable for one NPC */
        public long seed;
    }

    /** Rolls a random look from {@code seed} and renders it (ARGB pixels, W*H, row-major). Same seed -> same skin. */
    public int[] generate(boolean female, boolean beggar, long seed) throws IOException {
        return generate(female, beggar, seed, 0);
    }

    /** Same, aged: {@code stage} comes from {@link #ageStage}. */
    public int[] generate(boolean female, boolean beggar, long seed, int stage) throws IOException {
        return generate(female, beggar, false, seed, stage, false);
    }

    /** Same, for a child ({@code child} = age < {@link #CHILD_AGE}): children ignore {@code stage} (no greying / receding). */
    public int[] generate(boolean female, boolean beggar, boolean child, long seed, int stage) throws IOException {
        return generate(female, beggar, child, seed, stage, false);
    }

    /** Same, optionally using the Free Folk clothes parts from {@code parts/<gender>/freefolk/}. */
    public int[] generate(boolean female, boolean beggar, boolean child, long seed, int stage, boolean freefolk) throws IOException {
        Choice c = roll(female, beggar, child, freefolk, new Random(seed));
        if (child) stage = 0;
        c.stage = stage;
        c.seed = seed;
        int[] skin = render(female, c);
        // boys are drawn with 4px arms but shown with slim ones (female skins are already slim)
        if (child && !female) slimArms(skin);
        return skin;
    }

    /** Refits the four 4px-wide arm blocks (both arms and sleeves) to the 3px slim layout. */
    private static void slimArms(int[] skin) {
        int[] src = skin.clone();
        for (int[] o : new int[][]{{40, 16}, {40, 32}, {32, 48}, {48, 48}}) {
            int u = o[0], v = o[1];
            for (int y = v; y < v + 16; y++) Arrays.fill(skin, y * W + u, y * W + u + 16, 0);
            for (int y = 0; y < 4; y++) {                       // top and bottom faces
                copyFace(src, skin, v + y, u + 4, u + 4, true);
                copyFace(src, skin, v + y, u + 8, u + 7, true);
            }
            for (int y = 4; y < 16; y++) {                      // outer, front, inner and back faces
                copyFace(src, skin, v + y, u, u, false);
                copyFace(src, skin, v + y, u + 4, u + 4, true);
                copyFace(src, skin, v + y, u + 8, u + 7, false);
                copyFace(src, skin, v + y, u + 12, u + 11, true);
            }
        }
    }

    /** Copies one 4px row of a face; a face running across the arm's width is narrowed by dropping its third column. */
    private static void copyFace(int[] src, int[] dst, int y, int from, int to, boolean narrow) {
        for (int i = 0, j = 0; i < 4; i++) {
            if (narrow && i == 2) continue;
            dst[y * W + to + j++] = src[y * W + from + i];
        }
    }

    // ---- ageing --------------------------------------------------------------------------------------------------------

    /**
     * How an NPC of this age looks: hair is tinted greyer from the late 20s-40s on (each NPC starts earlier or later), and men
     * recede (hairline pulls back, then bare forehead, then a horseshoe) -- some never, some badly. Everything is a pure
     * function of (age, gender, seed). Returns (grey step 0..8) << 3 | recede level 0..4.
     */
    public static int ageStage(int age, boolean female, long seed) {
        Random r = new Random(seed ^ 0x2545F4914F6CDD1DL);
        double greyOnset = 24 + r.nextInt(19);                                    // 24..42
        double susceptibility = r.nextDouble() < 0.30 ? 0.0 : 0.45 + 0.55 * r.nextDouble();
        double grey = Math.min(1, Math.max(0, (age - greyOnset) / 38.0));
        int greyStep = (int) Math.round(grey * 8);
        int recede = 0;
        if (!female) {
            double p = Math.min(1, Math.max(0, (age - 25) / 50.0)) * susceptibility;
            recede = (int) Math.floor(p * 4.99);
        }
        return (greyStep << 3) | recede;
    }

    /** Picks the parts and colours for one NPC. */
    public Choice roll(boolean female, boolean beggar, Random rng) {
        return roll(female, beggar, false, rng);
    }

    /** Same, for a child: hair is picked only from parts that are not already balding, no beard, always a shirt. */
    public Choice roll(boolean female, boolean beggar, boolean child, Random rng) {
        return roll(female, beggar, child, false, rng);
    }

    /** Same, optionally using the Free Folk clothes parts from {@code parts/<gender>/freefolk/}. */
    public Choice roll(boolean female, boolean beggar, boolean child, boolean freefolk, Random rng) {
        String g = female ? "female" : "male";
        Choice c = new Choice();
        c.freefolk = freefolk;
        if (child) {
            List<String> hairs = new ArrayList<>(names(g, "hair"));
            hairs.removeAll(BALDING_HAIR);
            if (hairs.isEmpty()) throw new IllegalStateException("no non-balding hair parts for " + g);
            c.hair = hairs.get(rng.nextInt(hairs.size()));
        } else {
            c.hair = pickName(rng, g, "hair");
        }
        if (!female && !child) {
            List<String> beards = names(g, "beard");
            if (rng.nextDouble() > MALE_CLEAN_SHAVEN && !beards.isEmpty()) c.beard = pickName(rng, g, "beard");
        }
        if (rng.nextDouble() < RECOLOR_HAIR) c.hairColor = weighted(rng, HAIR);
        c.eyes = pickName(rng, g, "eyes");
        if (rng.nextDouble() < RECOLOR_EYES) c.iris = uniform(rng, IRIS);
        if (freefolk) {
            List<String> coats = names(g, "coat");
            List<String> pants = names(g, "pants");
            List<String> boots = names(g, "boots");
            List<String> hoods = names(g, "hood");
            List<String> mantles = names(g, "mantle");
            if (!coats.isEmpty()) c.shirt = coats.get(rng.nextInt(coats.size()));
            if (!pants.isEmpty()) c.pants = pants.get(rng.nextInt(pants.size()));
            double outerRoll = rng.nextDouble();
            if (outerRoll < 0.45 && !hoods.isEmpty()) {
                c.outer = hoods.get(rng.nextInt(hoods.size()));
            } else if (outerRoll < 0.85 && !mantles.isEmpty()) {
                c.outer = mantles.get(rng.nextInt(mantles.size()));
            }
            return c;
        }
        double noShirt = (female || child) ? 0.0 : MALE_NO_SHIRT;
        if (!names(g, "shirt").isEmpty() && !(rng.nextDouble() < noShirt)) {
            c.shirt = pickName(rng, g, "shirt");
            c.shirtColor = uniform(rng, SHIRT);
        }
        if (!names(g, "pants").isEmpty()) {
            c.pants = pickName(rng, g, "pants");
            c.pantsColor = uniform(rng, PANTS);
        }
        if (!names(g, "boots").isEmpty()) {
            c.boots = pickName(rng, g, "boots");
            if (rng.nextDouble() < RECOLOR_BOOTS) c.bootsColor = uniform(rng, LEATHER);
        }
        // a beggar is just an ordinary NPC without shoes: the bare feet are part of the body texture
        if (beggar) c.boots = null;
        return c;
    }

    /** Renders an exact {@link Choice}. */
    public int[] render(boolean female, Choice c) throws IOException {
        String g = female ? "female" : "male";
        Map<String, int[]> layers = new HashMap<>();

        // ageing: hair is tinted greyer step by step (no extra textures), men's hairline recedes step by step
        int recede = c.stage & 7;
        double grey = (c.stage >> 3) / 8.0;
        double[] hairTarget = c.hairColor != null ? HAIR.get(c.hairColor) : null;
        int[] hairSrc = evenBackOfHead(part(g, "hair", c.hair));
        int[] hair = dyeHair(hairSrc, hairTarget, grey);
        if (!female && recede > 0) hair = recede(hair, recede);
        int[] beard = c.beard != null
                ? dyeHair(part(g, "beard", c.beard), hairTarget, Math.min(1, grey * 1.15)) : null;
        layers.put("hair", hair);
        if (beard != null) layers.put("beard", beard);

        int[] eyes = part(g, "eyes", c.eyes);
        if (c.iris != null) eyes = recolor(eyes, IRIS.get(c.iris), true);
        layers.put("eyes", eyes);

        List<String> faces = names(g, "face");
        if (!faces.isEmpty()) layers.put("face", part(g, "face", faces.get(0)));
        if (!female && beard == null) {                       // mouth one row higher when there's no beard
            int[] mouth = new int[W * H];
            mouth[14 * W + 11] = MOUTH_ARGB; mouth[14 * W + 12] = MOUTH_ARGB;
            layers.put("mouth", mouth);
        }

        if (c.freefolk) {
            if (c.shirt != null) layers.put("shirt", part(g, "coat", c.shirt));
            if (c.pants != null) layers.put("pants", part(g, "pants", c.pants));
            if (c.boots != null) layers.put("boots", part(g, "boots", c.boots));
            if (c.outer != null) {
                String outerKind = c.outer.startsWith("hood") ? "hood" : "mantle";
                layers.put("outer", part(g, outerKind, c.outer));
            }
        } else {
            if (c.shirt != null) layers.put("shirt", dyed(part(g, "shirt", c.shirt), c.shirtColor, SHIRT));
            if (c.pants != null) layers.put("pants", dyed(part(g, "pants", c.pants), c.pantsColor, PANTS));
            if (c.boots != null) layers.put("boots", dyed(part(g, "boots", c.boots), c.bootsColor, LEATHER));
        }

        int[] out = bodies.get(g).clone();
        for (String k : DRAW_ORDER) overlay(out, layers.get(k));
        overlay(out, layers.get("mouth"));
        overlay(out, layers.get("outer"));
        return out;
    }

    public static BufferedImage toImage(int[] argb) {
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        im.setRGB(0, 0, W, H, argb, 0, W);
        return im;
    }

    // ---- helpers -------------------------------------------------------------------------------------------------------

    /**
     * Dyes a hair / beard part to {@code target} (null = keep its painted colour), then tints it greyer by {@code grey}
     * (0..1): every hair pixel moves that share of the way toward a light grey of its own brightness, so the shading
     * of the hair stays and the whole head greys evenly, a little more each age step.
     */
    private int[] dyeHair(int[] src, double[] target, double grey) {
        int[] base = target != null ? recolor(src, target, false) : src;
        if (grey <= 0) return base;
        int[] out = base.clone();
        for (int i = 0; i < out.length; i++) {
            int p = src[i];
            if ((p >>> 24) == 0 || skinPalette.contains(p & 0xFFFFFF)) continue;
            int px = base[i];
            double r = (px >> 16) & 255, gr = (px >> 8) & 255, b = px & 255;
            double lum = (0.299 * r + 0.587 * gr + 0.114 * b) / 255.0;
            double t = (lum + (0.82 - lum) * 0.6) * 255.0;                 // light grey, keeps some of the pixel's shading
            int nr = (int) Math.rint(r + (t - r) * grey), ng = (int) Math.rint(gr + (t - gr) * grey), nb = (int) Math.rint(b + (t - b) * grey);
            out[i] = (px & 0xFF000000) | (nr << 16) | (ng << 8) | nb;
        }
        return out;
    }

    /**
     * Receding hairline: erases hair from the forehead back over the top of the head. Front face (x 8..15, y 8..15) and
     * top face (x 8..15, y 0..7) join at y=8, so {@code p = 8 - y} runs forward -> back across both. Everything with
     * {@code p <= limit} goes. Level 1 bites the temples (M shape), 2-3 push the line back, 4 leaves a horseshoe
     * (sides and back of the head only). Side hair (sideburns) and the back stay.
     */
    private static int[] recede(int[] hair, int level) {
        int[] base = {-1, -1, 1, 3, 5};                  // limit at the centre of the forehead, per level
        double[] bonus = {1.5, 1.0, 0.0, -1.0};          // extra at the temples (|x-3.5| = 3.5, 2.5, 1.5, 0.5)
        int[] out = hair.clone();
        for (int x = 8; x < 16; x++) {
            double dist = Math.abs((x - 8) - 3.5);
            double b = dist > 3 ? bonus[0] : dist > 2 ? bonus[1] : dist > 1 ? bonus[2] : bonus[3];
            double limit = level >= 4 ? 5 : base[level] + b * (4 - level) / 3.0;
            int lim = (int) Math.round(limit);
            for (int y = 0; y < 16; y++) {
                if (y <= 10 && 8 - y <= lim) out[y * W + x] = 0;   // y > 10 = eyebrows, always stay
            }
        }
        return out;
    }

    private int[] dyed(int[] px, String color, Map<String, double[]> table) {
        if (color == null) return px;
        // "white" keeps a shirt that is already painted white/cream exactly as drawn; brown-painted shirts get re-dyed to white
        if (table == SHIRT && color.equals("white") && isLight(px)) return px;
        return recolor(px, table.get(color), false);
    }

    /** true if the (non-skin) pixels of a part are light overall, i.e. it is already a white / cream cloth */
    private boolean isLight(int[] px) {
        List<Double> vs = new ArrayList<>();
        for (int p : px) {
            if ((p >>> 24) == 0 || skinPalette.contains(p & 0xFFFFFF)) continue;
            vs.add(Math.max(((p >> 16) & 255), Math.max((p >> 8) & 255, p & 255)) / 255.0);
        }
        if (vs.isEmpty()) return false;
        java.util.Collections.sort(vs);
        return vs.get(vs.size() / 2) >= 0.8;
    }

    /**
     * The back of the head must be exactly the colour of the rest of the hair. Some cut parts have it painted a touch
     * darker, which the re-dye turns into an obviously different colour (white / blond hair especially). So every hair
     * pixel on the back of the head takes the dominant colour of the rest of the head's hair, before any dyeing.
     */
    private static int[] evenBackOfHead(int[] hair) {
        Map<Integer, Integer> count = new HashMap<>();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 24; x++) {
            int p = hair[y * W + x];
            if ((p >>> 24) != 0) count.merge(p, 1, Integer::sum);
        }
        int best = 0, bestN = 0;
        for (Map.Entry<Integer, Integer> e : count.entrySet()) if (e.getValue() > bestN) { best = e.getKey(); bestN = e.getValue(); }
        if (bestN == 0) return hair;
        int[] out = hair.clone();
        for (int y = 8; y < 16; y++) for (int x = 24; x < 32; x++) if ((out[y * W + x] >>> 24) != 0) out[y * W + x] = best;
        return out;
    }

    private static void overlay(int[] dst, int[] src) {
        if (src == null) return;
        for (int i = 0; i < dst.length; i++) if ((src[i] >>> 24) != 0) dst[i] = src[i];   // parts are alpha 0 or 255
    }

    private List<String> names(String g, String kind) {
        return nameCache.computeIfAbsent(g + "/" + kind, k -> source.list(g, kind));
    }

    private String pickName(Random rng, String g, String kind) {
        List<String> n = names(g, kind);
        if (n.isEmpty()) throw new IllegalStateException("no skin parts for " + g + "/" + kind);
        return n.get(rng.nextInt(n.size()));
    }

    private int[] part(String g, String kind, String name) throws IOException {
        String key = g + "/" + kind + "/" + name;
        int[] px = pixelCache.get(key);
        if (px == null) { px = toArgb(source.loadPart(g, kind, name)); pixelCache.put(key, px); }
        return px;
    }

    private static String weighted(Random rng, Map<String, double[]> table) {
        double total = 0; for (double[] v : table.values()) total += v[3];
        double r = rng.nextDouble() * total;
        String last = null;
        for (Map.Entry<String, double[]> e : table.entrySet()) { last = e.getKey(); r -= e.getValue()[3]; if (r < 0) return last; }
        return last;
    }

    private static String uniform(Random rng, Map<String, double[]> table) {
        return new ArrayList<>(table.keySet()).get(rng.nextInt(table.size()));
    }

    private static int[] toArgb(BufferedImage im) {
        int[] out = new int[W * H];
        int w = Math.min(W, im.getWidth()), h = Math.min(H, im.getHeight());
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) out[y * W + x] = im.getRGB(x, y);
        return out;
    }

    private static int argb(int a, int r, int g, int b) { return (a << 24) | (r << 16) | (g << 8) | b; }
    private static int rgb(int r, int g, int b) { return (r << 16) | (g << 8) | b; }

    // ---- re-dye (port of combine.recolor) ------------------------------------------------------------------------------

    /** Hue-shift / rescale a part toward {@code target} HSV while keeping its internal shading and detail. */
    private int[] recolor(int[] src, double[] target, boolean keepWhite) {
        boolean[] mask = new boolean[src.length];
        int n = 0;
        for (int i = 0; i < src.length; i++) {
            int p = src[i];
            if ((p >>> 24) != 0 && !skinPalette.contains(p & 0xFFFFFF)) { mask[i] = true; n++; }
        }
        if (n == 0) return src;

        double[] hs = new double[n], ss = new double[n], vs = new double[n];
        int k = 0;
        for (int i = 0; i < src.length; i++) if (mask[i]) {
            double[] hsv = rgbToHsv(((src[i] >> 16) & 255) / 255.0, ((src[i] >> 8) & 255) / 255.0, (src[i] & 255) / 255.0);
            hs[k] = hsv[0]; ss[k] = hsv[1]; vs[k] = hsv[2]; k++;
        }
        double rs = median(ss), rh = median(hs), rv = median(vs);
        double th = target[0], ts = target[1], tv = target[2];

        int[] out = src.clone();
        for (int i = 0; i < src.length; i++) {
            if (!mask[i]) continue;
            double[] hsv = rgbToHsv(((src[i] >> 16) & 255) / 255.0, ((src[i] >> 8) & 255) / 255.0, (src[i] & 255) / 255.0);
            double h = hsv[0], s = hsv[1], v = hsv[2];
            if (keepWhite && s < 0.12 && v > 0.85) continue;           // eye whites stay white
            double nh, ns;
            if (s < 0.12) { nh = th; ns = ts * (v > 0.5 ? 0.55 : 0.8); }          // white trim / near-black lines
            else if (rs >= 0.12) { nh = floorMod1(th + (h - rh) * 0.5); ns = s * ts / Math.max(rs, .05); }
            else { nh = th; ns = ts * (0.75 + 0.5 * v); }                         // grey source
            double nv = v * tv / Math.max(rv, .05);
            double[] rgb = hsvToRgb(nh, Math.min(1, Math.max(0, ns)), Math.min(1, Math.max(0, nv)));
            out[i] = (src[i] & 0xFF000000)
                    | ((int) Math.rint(rgb[0] * 255) << 16) | ((int) Math.rint(rgb[1] * 255) << 8) | (int) Math.rint(rgb[2] * 255);
        }
        return out;
    }

    private static double floorMod1(double x) { return x - Math.floor(x); }

    private static double median(double[] a) {
        double[] s = a.clone(); Arrays.sort(s);
        int n = s.length;
        return n % 2 == 1 ? s[n / 2] : (s[n / 2 - 1] + s[n / 2]) / 2.0;
    }

    // python colorsys, so the output matches the .py tool
    private static double[] rgbToHsv(double r, double g, double b) {
        double maxc = Math.max(r, Math.max(g, b)), minc = Math.min(r, Math.min(g, b));
        double v = maxc;
        if (minc == maxc) return new double[]{0.0, 0.0, v};
        double s = (maxc - minc) / maxc;
        double rc = (maxc - r) / (maxc - minc), gc = (maxc - g) / (maxc - minc), bc = (maxc - b) / (maxc - minc);
        double h;
        if (r == maxc) h = bc - gc; else if (g == maxc) h = 2.0 + rc - bc; else h = 4.0 + gc - rc;
        h = floorMod1(h / 6.0);
        return new double[]{h, s, v};
    }

    private static double[] hsvToRgb(double h, double s, double v) {
        if (s == 0.0) return new double[]{v, v, v};
        int i = (int) (h * 6.0);
        double f = h * 6.0 - i, p = v * (1.0 - s), q = v * (1.0 - s * f), t = v * (1.0 - s * (1.0 - f));
        switch (i % 6) {
            case 0:  return new double[]{v, t, p};
            case 1:  return new double[]{q, v, p};
            case 2:  return new double[]{p, v, t};
            case 3:  return new double[]{p, q, v};
            case 4:  return new double[]{t, p, v};
            default: return new double[]{v, p, q};
        }
    }
}
