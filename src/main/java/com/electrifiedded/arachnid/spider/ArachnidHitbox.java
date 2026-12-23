package com.electrifiedded.arachnid.spider;

import net.minecraft.entity.Entity;
import net.minecraft.entity.MultiPartEntityPart;
import net.minecraft.util.DamageSource;

/** A hit box of a spider (cephalothorax, abdomen, legs); same id scheme as the ender dragon's parts. */
public class ArachnidHitbox extends MultiPartEntityPart {
    public final AbstractArachnid parentMob;
    public final String name;

    public ArachnidHitbox(AbstractArachnid parent, String name, float w, float h) {
        super(parent, name, w, h);
        this.parentMob = parent;
        this.name = name;
    }

    public void resize(float w, float h) {
        if (Math.abs(this.width - w) > 0.05F || Math.abs(this.height - h) > 0.05F) this.setSize(w, h);
    }

    @Override
    public boolean canBeCollidedWith() { return !parentMob.isDefeated(); }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        return !this.isEntityInvulnerable(source) && parentMob.damageThroughHitbox(this, source, amount);
    }

    @Override
    public boolean isEntityEqual(Entity e) { return this == e || parentMob == e; }

    @Override
    public boolean writeToNBTOptional(net.minecraft.nbt.NBTTagCompound c) { return false; }
}
