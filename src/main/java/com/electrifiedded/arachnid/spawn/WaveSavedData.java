package com.electrifiedded.arachnid.spawn;

import com.electrifiedded.arachnid.common.Species;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;

/** Per-world event counter (data/arachnid_events.dat), as in 1.20. */
public class WaveSavedData extends WorldSavedData {
    static final String NAME = "arachnid_events";
    public int count;
    public final int[] spawned = new int[Species.ALL.length + 1];
    public long next;

    public WaveSavedData() { super(NAME); }

    public WaveSavedData(String name) { super(name); }

    public static WaveSavedData get(World overworld) {
        WaveSavedData d = (WaveSavedData) overworld.getMapStorage().getOrLoadData(WaveSavedData.class, NAME);
        if (d == null) {
            d = new WaveSavedData();
            overworld.getMapStorage().setData(NAME, d);
        }
        return d;
    }

    @Override
    public void readFromNBT(NBTTagCompound t) {
        count = t.getInteger("Count");
        next = t.getLong("Next");
        int[] s = t.getIntArray("Spawned");
        for (int i = 0; i < Math.min(s.length, spawned.length); i++) spawned[i] = s[i];
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound t) {
        t.setInteger("Count", count);
        t.setLong("Next", next);
        t.setIntArray("Spawned", spawned.clone());
        return t;
    }

    public double speedMult(int kind) { return Math.min(1.6, 1.0 + 0.05 * spawned[kind]); }
}
