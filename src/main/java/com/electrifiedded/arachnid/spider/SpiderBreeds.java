package com.electrifiedded.arachnid.spider;

import com.electrifiedded.arachnid.common.Species;
import net.minecraft.world.World;

/** One 1.12 entity class per species (1.12 maps class -> registry id). */
public final class SpiderBreeds {
    private SpiderBreeds() {}

    public static final class Giant extends AbstractArachnid {
        public Giant(World w) { super(w, Species.GIANT); }
        @Override protected Species declaredSpecies() { return Species.GIANT; }
    }

    public static final class Cellar extends AbstractArachnid {
        public Cellar(World w) { super(w, Species.CELLAR); }
        @Override protected Species declaredSpecies() { return Species.CELLAR; }
    }

    public static final class Widow extends AbstractArachnid {
        public Widow(World w) { super(w, Species.WIDOW); }
        @Override protected Species declaredSpecies() { return Species.WIDOW; }
    }

    public static final class Birdeater extends AbstractArachnid {
        public Birdeater(World w) { super(w, Species.BIRDEATER); }
        @Override protected Species declaredSpecies() { return Species.BIRDEATER; }
    }

    public static final class Jumper extends AbstractArachnid {
        public Jumper(World w) { super(w, Species.JUMPER); }
        @Override protected Species declaredSpecies() { return Species.JUMPER; }
    }

    public static final class Wolf extends AbstractArachnid {
        public Wolf(World w) { super(w, Species.WOLF); }
        @Override protected Species declaredSpecies() { return Species.WOLF; }
    }
}
