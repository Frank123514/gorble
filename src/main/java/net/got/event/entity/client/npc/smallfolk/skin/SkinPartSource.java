package net.got.event.entity.client.npc.smallfolk.skin;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;

/** Where the combiner gets its cut-out skin parts and base bodies from (game resources, or a folder in tests). */
public interface SkinPartSource {

    /** Names (no extension, sorted) of every part of {@code kind} for {@code gender}, e.g. ("male", "hair"). */
    List<String> list(String gender, String kind);

    /** A 64x128 part PNG. */
    BufferedImage loadPart(String gender, String kind, String name) throws IOException;

    /** The naked base body of {@code gender} ("male" / "female"), 64x128. */
    BufferedImage loadBody(String gender) throws IOException;
}
