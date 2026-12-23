package com.electrifiedded.arachnid;

import com.electrifiedded.arachnid.serpent.TitanoboaEntity;

public class CommonProxy {
    public void preInit() {}

    public void init() {}

    /** client only: trail packet from the server */
    public void snakePacket(int id, byte kind, byte[] data) {}

    /** client only: slither sounds, belly dust, camera shake */
    public void snakeTick(TitanoboaEntity e) {}
}
