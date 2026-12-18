package net.got.event.entity.client.npc.smallfolk.skin;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Client side: turns an NPC's UUID into a freshly combined skin texture (see {@link SkinComposer}).
 *
 * <p>The look is a pure function of (UUID, gender), so nothing has to be stored or synced: every client rolls the
 * same hair / beard / eyes / shirt / pants / boots / colours (beggars too) for the same NPC, and it survives save and reload.
 * Each skin is built once, uploaded as a {@link DynamicTexture}, and kept in a small LRU cache.
 * Call this from the render thread only (the renderer's extractRenderState is).
 */
public final class GeneratedSkins {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String NS = "got";
    private static final String PARTS_DIR = "textures/parts";
    /** how many generated skins stay in memory / on the GPU (evicted oldest-unused first and released) */
    private static final int MAX_CACHED = 512;

    private static SkinComposer composer;
    private static boolean failed;

    private static final Map<Long, Identifier> CACHE = new LinkedHashMap<>(128, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Identifier> eldest) {
            if (size() <= MAX_CACHED) return false;
            Minecraft.getInstance().getTextureManager().release(eldest.getValue());
            return true;
        }
    };

    private GeneratedSkins() {}

    /** The combined skin for this NPC, or {@code null} if the parts could not be loaded (caller falls back). */
    public static Identifier get(UUID npc, boolean female, boolean beggar, int age) {
        long seed = npc.getMostSignificantBits() ^ Long.rotateLeft(npc.getLeastSignificantBits(), 32);
        seed = mix(seed ^ (female ? 0x9E3779B97F4A7C15L : 0L) ^ (beggar ? 0x632BE59BD9B4E019L : 0L));
        // how aged the hair looks (grey step + receding level); a new skin is only built when that changes
        boolean child = age < SkinComposer.CHILD_AGE;
        int stage = child ? 0 : SkinComposer.ageStage(age, female, seed);
        long key = mix(seed ^ (stage * 0x9E3779B97F4A7C15L) ^ (child ? 0x5851F42D4C957F2DL : 0L));
        Identifier cached = CACHE.get(key);
        if (cached != null) return cached;
        if (failed) return null;
        try {
            if (composer == null) composer = new SkinComposer(new ResourceSource(Minecraft.getInstance().getResourceManager()));
            BufferedImage img = SkinComposer.toImage(composer.generate(female, beggar, child, seed, stage));
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(img, "png", png);
            NativeImage ni = NativeImage.read(new ByteArrayInputStream(png.toByteArray()));
            Identifier id = Identifier.fromNamespaceAndPath(NS, "npc_skin/" + Long.toHexString(key));
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "got npc skin " + id, ni));
            CACHE.put(key, id);
            return id;
        } catch (Exception e) {
            failed = true;
            LOGGER.error("Could not combine an NPC skin from {}/{}; NPCs fall back to the plain body texture", NS, PARTS_DIR, e);
            return null;
        }
    }

    /** Forget everything (e.g. after a resource reload) so parts are re-read and skins rebuilt. */
    public static void clear() {
        Minecraft mc = Minecraft.getInstance();
        for (Identifier id : CACHE.values()) mc.getTextureManager().release(id);
        CACHE.clear();
        composer = null;
        failed = false;
    }

    /** splitmix64 finaliser: UUIDs of nearby entities are similar, this spreads them */
    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** Reads parts from assets/got/textures/parts/<gender>/<kind>/<name>.png and the bodies from assets/got/textures/parts/<gender>/body.png. */
    private static final class ResourceSource implements SkinPartSource {
        private final ResourceManager rm;
        ResourceSource(ResourceManager rm) { this.rm = rm; }

        @Override
        public List<String> list(String gender, String kind) {
            List<String> names = new ArrayList<>();
            for (Identifier id : rm.listResources(PARTS_DIR + "/" + gender + "/" + kind,
                    p -> p.getNamespace().equals(NS) && p.getPath().endsWith(".png")).keySet()) {
                String path = id.getPath();
                names.add(path.substring(path.lastIndexOf('/') + 1, path.length() - 4));
            }
            Collections.sort(names);
            return names;
        }

        @Override
        public BufferedImage loadPart(String gender, String kind, String name) throws IOException {
            return read(PARTS_DIR + "/" + gender + "/" + kind + "/" + name + ".png");
        }

        @Override
        public BufferedImage loadBody(String gender) throws IOException {
            return read(PARTS_DIR + "/" + gender + "/body.png");
        }

        private BufferedImage read(String path) throws IOException {
            Identifier id = Identifier.fromNamespaceAndPath(NS, path);
            Resource res = rm.getResource(id).orElseThrow(() -> new FileNotFoundException(id.toString()));
            try (InputStream in = res.open()) {
                return ImageIO.read(in);
            }
        }
    }
}
