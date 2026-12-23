package com.electrifiedded.arachnid.core;

import com.electrifiedded.archaiclib.modern.world.ModernLoot;
import io.netty.buffer.ByteBuf;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.IEntityMultiPart;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.LootTable;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData;

/**
 * A mob whose body is made of hitbox parts and is moved by its own brain: vanilla physics is switched off,
 * part ids come from the server, loot comes from the original jar.
 */
public abstract class SegmentedMob extends EntityMob implements IEntityMultiPart, IEntityAdditionalSpawnData {
    protected SegmentedMob(World world) {
        super(world);
        this.noClip = true;
        this.setNoGravity(true);
    }

    /** null while the superclass constructor runs */
    @Override
    public abstract Entity[] getParts();

    /** loot table of the original jar */
    protected abstract String lootTableId();

    protected abstract void updateOnServer();

    protected abstract void updateOnClient();

    @Override
    public void onUpdate() {
        super.onUpdate();
        motionX = motionY = motionZ = 0;
        if (!world.isRemote) updateOnServer(); else updateOnClient();
    }

    @Override
    public World getWorld() { return world; }

    public boolean isDefeated() { return this.getHealth() <= 0.0F || this.isDead; }

    // ---- part ids ----

    /** Real part ids from the server: the vanilla "id + i + 1" guess drifts when other entities are created in between,
     *  and then hitting a part sends a wrong id (kick: "attempted to attack an invalid entity"). */
    @Override
    public void writeSpawnData(ByteBuf b) {
        Entity[] parts = getParts();
        b.writeShort(parts.length);
        for (Entity p : parts) b.writeInt(p.getEntityId());
    }

    @Override
    public void readSpawnData(ByteBuf b) {
        Entity[] parts = getParts();
        int n = b.readShort();
        for (int i = 0; i < n; i++) {
            int id = b.readInt();
            if (i < parts.length) parts[i].setEntityId(id);
        }
    }

    @Override
    public void setEntityId(int id) {
        super.setEntityId(id);
        Entity[] parts = getParts();
        if (parts != null) for (int i = 0; i < parts.length; i++) parts[i].setEntityId(id + i + 1);
    }

    // ---- no vanilla physics ----

    @Override
    public void travel(float strafe, float vertical, float forward) { motionX = motionY = motionZ = 0; }

    @Override
    public boolean canBePushed() { return false; }

    @Override
    protected void collideWithNearbyEntities() {}

    @Override
    public void knockBack(Entity e, float strength, double x, double z) {}

    @Override
    public void fall(float distance, float mult) {}

    @Override
    protected void updateFallState(double y, boolean onGround, IBlockState state, BlockPos pos) {}

    @Override
    public boolean isOnLadder() { return false; }

    @Override
    public boolean isEntityInsideOpaqueBlock() { return false; }

    @Override
    protected void playStepSound(BlockPos pos, Block block) {}

    // ---- death rewards ----

    /** the bosses keep their corpse, so experience is handed out from their own death timers */
    protected void dropExperienceOrbs() {
        if ((recentlyHit > 0 || isPlayer()) && canDropLoot() && world.getGameRules().getBoolean("doMobLoot")) {
            int xp = ForgeEventFactory.getExperienceDrop(this, attackingPlayer, getExperiencePoints(attackingPlayer));
            while (xp > 0) {
                int j = EntityXPOrb.getXPSplit(xp);
                xp -= j;
                world.spawnEntity(new EntityXPOrb(world, posX, posY, posZ, j));
            }
        }
    }

    @Override
    protected void dropLoot(boolean wasRecentlyHit, int looting, net.minecraft.util.DamageSource source) {
        if (!(world instanceof WorldServer)) return;
        LootTable table = ModernLoot.get(world, lootTableId());
        if (table == null) return;
        LootContext.Builder b = new LootContext.Builder((WorldServer) world).withLootedEntity(this).withDamageSource(source);
        if (wasRecentlyHit && attackingPlayer != null) b = b.withPlayer(attackingPlayer).withLuck(attackingPlayer.getLuck());
        for (ItemStack stack : table.generateLootForPools(rand, b.build())) entityDropItem(stack, 0.0F);
    }

    @Override
    @Nullable
    protected ResourceLocation getLootTable() { return null; }
}
