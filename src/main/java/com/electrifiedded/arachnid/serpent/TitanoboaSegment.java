package com.electrifiedded.arachnid.serpent;

import net.minecraft.entity.Entity;
import net.minecraft.entity.MultiPartEntityPart;
import net.minecraft.util.DamageSource;

/** A body segment hit box of the titanoboa (ender-dragon style part, id = snake id + index + 1). */
public class TitanoboaSegment extends MultiPartEntityPart {
    public final TitanoboaEntity snake;
    public final int index;

    public TitanoboaSegment(TitanoboaEntity parent, int index) {
        super(parent, "body" + index, 3.0F, 3.0F);
        this.snake = parent;
        this.index = index;
    }

    public void resize(float s) {
        if (Math.abs(this.width - s) > 0.05F) this.setSize(s, s);
    }

    @Override
    public boolean canBeCollidedWith() { return !snake.isDefeated(); }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        return !this.isEntityInvulnerable(source) && snake.damageThroughHitbox(source, amount);
    }

    @Override
    public boolean isEntityEqual(Entity e) { return this == e || snake == e; }

    @Override
    public boolean writeToNBTOptional(net.minecraft.nbt.NBTTagCompound c) { return false; }
}
