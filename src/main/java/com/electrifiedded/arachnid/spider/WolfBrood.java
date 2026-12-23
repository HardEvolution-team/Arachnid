package com.electrifiedded.arachnid.spider;

import com.electrifiedded.arachnid.core.ModSounds;
import com.electrifiedded.arachnid.dismember.BloodEffects;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import org.joml.Vector3d;

/** A dying wolf spider releases the young it carried. */
final class WolfBrood {
    private static final int FIRST = 30, EVERY = 8;

    private final AbstractArachnid mother;
    private int left;

    WolfBrood(AbstractArachnid mother) { this.mother = mother; }

    void tickDeath(int deathTime) {
        if (mother.world.isRemote || !mother.species().wolf || mother.isBabySpider()) return;
        if (deathTime == FIRST) left = 3 + mother.getRNG().nextInt(3);
        if (left > 0 && deathTime >= FIRST && (deathTime - FIRST) % EVERY == 0) {
            hatch();
            left--;
        }
    }

    private void hatch() {
        AbstractArachnid child = new SpiderBreeds.Wolf(mother.world);
        Vector3d p = mother.center();
        double a = mother.getRNG().nextDouble() * Math.PI * 2.0;
        double r = 0.4 + mother.getRNG().nextDouble() * 0.8;
        child.setLocationAndAngles(p.x + Math.cos(a) * r, p.y - 0.5, p.z + Math.sin(a) * r, (float) Math.toDegrees(a) - 90.0F, 0.0F);
        child.turnIntoHatchling();
        child.inheritOrigin(mother);
        mother.world.spawnEntity(child);
        if (mother.world instanceof WorldServer)
            BloodEffects.spatter((WorldServer) mother.world, p.x, p.y, p.z, new Vec3d(Math.cos(a) * 0.3, 0.4, Math.sin(a) * 0.3), 18, 0.35);
        mother.playSound(ModSounds.GORE_SPLAT(), 0.9F, 0.9F + mother.getRNG().nextFloat() * 0.3F);
        mother.playSound(ModSounds.SPIDER_CHITTER(), 0.6F, 1.7F + mother.getRNG().nextFloat() * 0.2F);
    }
}
