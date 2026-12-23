package com.electrifiedded.arachnid.core;

import com.electrifiedded.arachnid.ArachnidMod;
import com.electrifiedded.archaiclib.original.OriginalModAssets;
import java.io.ByteArrayInputStream;
import java.io.InputStream;

/** Raw data files (rigs, meshes, crawl paths) of the ARR original jar, read from archaic_originals. */
public final class OriginalFiles {
    private OriginalFiles() {}

    /** @param resource classpath-style path like {@code /assets/arachnid/rig/spider.iksm}; null when missing */
    public static InputStream open(String resource) {
        String p = resource.startsWith("/") ? resource.substring(1) : resource;
        byte[] b = OriginalModAssets.readOriginal(ArachnidMod.MODID, p);
        return b == null ? null : new ByteArrayInputStream(b);
    }
}
