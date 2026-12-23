package com.electrifiedded.arachnid.spider;

import com.electrifiedded.arachnid.brain.Snapshot;

/** Client-only state of a spider: the last two synced snapshots and what the renderer keeps between frames. */
public final class SpiderView {
    public Snapshot prevSnap, curSnap;
    public Object clientVisual;
    public double lastRenderTime = -1.0;

    void push(Snapshot s) {
        prevSnap = curSnap == null ? s : curSnap;
        curSnap = s;
    }
}
