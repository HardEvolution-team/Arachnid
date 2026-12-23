package com.electrifiedded.arachnid.dismember;

import com.electrifiedded.arachnid.core.ModSounds;
import com.google.common.base.Optional;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;
import org.joml.Quaternionf;
import org.joml.Vector3d;

/** A torn-off player limb: the server simulates it as a {@link LimbBody}. */
public class SeveredLimbEntity extends Entity {
    static final DataParameter<Float> D_QX = EntityDataManager.createKey(SeveredLimbEntity.class, DataSerializers.FLOAT);
    static final DataParameter<Float> D_QY = EntityDataManager.createKey(SeveredLimbEntity.class, DataSerializers.FLOAT);
    static final DataParameter<Float> D_QZ = EntityDataManager.createKey(SeveredLimbEntity.class, DataSerializers.FLOAT);
    static final DataParameter<Float> D_QW = EntityDataManager.createKey(SeveredLimbEntity.class, DataSerializers.FLOAT);
    static final DataParameter<Byte> D_LIMB = EntityDataManager.createKey(SeveredLimbEntity.class, DataSerializers.BYTE);
    static final DataParameter<Optional<UUID>> D_OWNER = EntityDataManager.createKey(SeveredLimbEntity.class, DataSerializers.OPTIONAL_UNIQUE_ID);
    static final int BLOOD = Block.getStateId(Blocks.REDSTONE_BLOCK.getDefaultState());
    public static final double SCALE = 0.9375;
    public static final double HX = 0.1171875, HY = 0.3515625, HZ = 0.1171875;
    private static final int LIFETIME = 6000, SUBSTEPS = 10;

    private final LimbBody body = new LimbBody(HX, HY, HZ);
    private int age, restTicks;
    private boolean asleep, landed;
    public final Quaternionf prevRot = new Quaternionf();
    public final Quaternionf curRot = new Quaternionf();

    public SeveredLimbEntity(World w) {
        super(w);
        noClip = true;
        setSize(0.3F, 0.3F);
    }

    @Override
    protected void entityInit() {
        dataManager.register(D_QX, 0F);
        dataManager.register(D_QY, 0F);
        dataManager.register(D_QZ, 0F);
        dataManager.register(D_QW, 1F);
        dataManager.register(D_LIMB, (byte) 1);
        dataManager.register(D_OWNER, Optional.absent());
    }

    public int limb() { return dataManager.get(D_LIMB); }

    public UUID owner() { return dataManager.get(D_OWNER).orNull(); }

    public boolean isArm() { int l = limb(); return l == 1 || l == 2; }

    public Quaternionf rot(float pt) { return new Quaternionf(prevRot).slerp(curRot, pt); }

    public void tearFrom(EntityPlayerMP player, int limb, Vector3d away) {
        dataManager.set(D_LIMB, (byte) limb);
        dataManager.set(D_OWNER, Optional.of(player.getUniqueID()));
        boolean arm = isArm();
        double side = limb == 1 || limb == 4 ? -1.0 : 1.0;
        double yaw = Math.toRadians(player.renderYawOffset);
        double scale = player.height / 1.8;
        Vector3d forward = new Vector3d(-Math.sin(yaw), 0.0, Math.cos(yaw));
        Vector3d rightward = new Vector3d(-forward.z, 0.0, forward.x);

        body.position.set(player.posX, player.posY + scale * (arm ? 1.05 : 0.36), player.posZ)
                .fma(side * (arm ? 0.36 : 0.12), rightward);
        body.orientation.rotationY(-yaw);

        Vector3d flight = new Vector3d(away.x, 0.0, away.z);
        if (flight.lengthSquared() < 1.0E-6) forward.negate(flight);
        flight.normalize(2.2 + rand.nextDouble());
        body.velocity.set(flight).fma(1.4 * side, rightward);
        body.velocity.y += 3.2 + 1.5 * rand.nextDouble();
        rightward.mul(side * (6.0 + 6.0 * rand.nextDouble()), body.spin);
        body.spin.add(3.0 * rand.nextGaussian(), 4.0 * rand.nextGaussian(), 3.0 * rand.nextGaussian());

        setPosition(body.position.x, body.position.y, body.position.z);
        publishRotation();
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) {
            followServerRotation();
            drip();
        } else if (++age > LIFETIME || posY < -32) {
            setDead();
        } else if (asleep) {
            if (age % 10 == 0) wakeIfUnsupported();
        } else {
            simulate();
        }
    }

    private void followServerRotation() {
        prevRot.set(curRot);
        curRot.set(dataManager.get(D_QX), dataManager.get(D_QY), dataManager.get(D_QZ), dataManager.get(D_QW));
        if (ticksExisted == 1) prevRot.set(curRot);
    }

    /** blood from the torn end, often at first, rarer later, none after six seconds */
    private void drip() {
        int interval = ticksExisted < 30 ? 2 : 6;
        if (ticksExisted >= 120 || ticksExisted % interval != 0) return;
        org.joml.Vector3f stump = curRot.transform(new org.joml.Vector3f(0.0F, (float) HY, 0.0F));
        world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, posX + stump.x, posY + stump.y, posZ + stump.z,
                0.05 * (rand.nextDouble() - 0.5), -0.02, 0.05 * (rand.nextDouble() - 0.5), BLOOD);
    }

    private void wakeIfUnsupported() {
        body.position.set(posX, posY, posZ);
        if (!body.supported(world, 0.04)) {
            asleep = false;
            restTicks = 0;
        }
    }

    private void simulate() {
        body.position.set(posX, posY, posZ);
        boolean touched = false;
        for (int i = 0; i < SUBSTEPS; i++) touched |= body.advance(world, 0.05 / SUBSTEPS);
        setPosition(body.position.x, body.position.y, body.position.z);
        publishRotation();
        double speed = body.velocity.length();
        if (touched && !landed && speed > 0.5) {
            landed = true;
            world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_SMALL_SLIME_SQUISH, SoundCategory.NEUTRAL, 0.7F, 0.6F);
        }
        restTicks = touched && speed < 0.08 && body.spin.length() < 0.35 ? restTicks + 1 : 0;
        if (restTicks > 15) {
            asleep = true;
            body.velocity.zero();
            body.spin.zero();
        }
    }

    private void publishRotation() {
        dataManager.set(D_QX, (float) body.orientation.x);
        dataManager.set(D_QY, (float) body.orientation.y);
        dataManager.set(D_QZ, (float) body.orientation.z);
        dataManager.set(D_QW, (float) body.orientation.w);
    }

    @Override
    public boolean canBeCollidedWith() { return !isDead; }

    @Override
    public boolean canBePushed() { return false; }

    @Override
    public boolean processInitialInteract(EntityPlayer p, EnumHand hand) {
        if (Dismemberment.handMissing(p, hand) || p.isSpectator()) return false;
        if (world.isRemote) return true;
        UUID owner = owner();
        String name = null;
        if (owner != null && world.getMinecraftServer() != null) {
            EntityPlayerMP op = world.getMinecraftServer().getPlayerList().getPlayerByUUID(owner);
            if (op != null) name = op.getGameProfile().getName();
            else {
                GameProfile gp = world.getMinecraftServer().getPlayerProfileCache().getProfileByUUID(owner);
                if (gp != null) name = gp.getName();
            }
        }
        ItemStack stack = SeveredLimbItem.of(limb(), owner, name);
        if (p.getHeldItem(hand).isEmpty()) p.setHeldItem(hand, stack);
        else if (!p.inventory.addItemStackToInventory(stack)) return false;
        world.playSound(null, posX, posY, posZ, ModSounds.GORE_SPLAT(), SoundCategory.PLAYERS, 0.7F, 1.2F);
        setDead();
        return true;
    }

    @Override
    public boolean isInRangeToRenderDist(double d) { return d < 4096.0; }

    @Override
    protected void readEntityFromNBT(NBTTagCompound t) {
        if (t.hasKey("Limb")) dataManager.set(D_LIMB, t.getByte("Limb"));
        if (t.hasUniqueId("Owner")) dataManager.set(D_OWNER, Optional.of(t.getUniqueId("Owner")));
        body.orientation.set(t.getFloat("Qx"), t.getFloat("Qy"), t.getFloat("Qz"), t.hasKey("Qw") ? t.getFloat("Qw") : 1.0F).normalize();
        age = t.getInteger("Age");
        asleep = true;
        publishRotation();
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound t) {
        t.setByte("Limb", (byte) limb());
        UUID o = owner();
        if (o != null) t.setUniqueId("Owner", o);
        t.setFloat("Qx", (float) body.orientation.x);
        t.setFloat("Qy", (float) body.orientation.y);
        t.setFloat("Qz", (float) body.orientation.z);
        t.setFloat("Qw", (float) body.orientation.w);
        t.setInteger("Age", age);
    }
}
