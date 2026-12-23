package com.electrifiedded.arachnid.serpent;

import com.electrifiedded.arachnid.ArachnidMod;
import com.electrifiedded.arachnid.brain.SnakeBrain;
import com.electrifiedded.arachnid.common.SnakeRig;
import com.electrifiedded.arachnid.common.SnakeTrail;
import com.electrifiedded.arachnid.core.ModSounds;
import com.electrifiedded.arachnid.core.SegmentedMob;
import com.electrifiedded.arachnid.world.WorldQuery;
import io.netty.buffer.Unpooled;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MultiPartEntityPart;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.joml.Vector3d;

/**
 * Titanoboa: a 1.12 shell around the original's SnakeBrain/SnakeTrail. The body is a trail of points; each
 * concern around it (mouth, prey choice, swallowing, smashing, client animation, sync) is a component.
 */
public class TitanoboaEntity extends SegmentedMob {
    static final DataParameter<Float> D_MOUTH = EntityDataManager.createKey(TitanoboaEntity.class, DataSerializers.FLOAT);
    static final DataParameter<Integer> D_GULP = EntityDataManager.createKey(TitanoboaEntity.class, DataSerializers.VARINT);
    static final DataParameter<Byte> D_FLAGS = EntityDataManager.createKey(TitanoboaEntity.class, DataSerializers.BYTE);
    static final DataParameter<Integer> D_DIGEST = EntityDataManager.createKey(TitanoboaEntity.class, DataSerializers.VARINT);
    private static final int CORPSE_TICKS = 300, DECAY_TICKS = 100;
    static final double PART_LEN = 3.0;

    public final SnakeRig rig = SnakeRig.INSTANCE;
    public final SnakeTrail trail = new SnakeTrail();
    public SnakeBrain brain;
    public final SwallowProcess swallow = new SwallowProcess(this);
    public final SerpentAnimation animation = new SerpentAnimation(this);
    public int slitherCd;

    private final TitanoboaSegment[] parts;
    private final SerpentJaw jaw = new SerpentJaw(this);
    private final PreySelector prey = new PreySelector(this);
    private final SerpentWander roam = new SerpentWander(this);
    private final ObstacleCrusher crusher = new ObstacleCrusher(this);
    private final TrailBroadcaster sync = new TrailBroadcaster(this);
    private Vector3d debugGoal;
    private boolean hunting = true;
    private boolean eventSnake;

    public TitanoboaEntity(World world) {
        super(world);
        this.experienceValue = 80;
        this.setSize(2.6F, 2.6F);
        int n = (int) Math.ceil((rig.bodyLen - rig.headLen) / PART_LEN);
        this.parts = new TitanoboaSegment[n];
        for (int i = 0; i < n; i++) parts[i] = new TitanoboaSegment(this, i);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(300.0);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(20.0);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(10.0);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(64.0);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.3);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(D_MOUTH, 0.0F);
        dataManager.register(D_GULP, 0);
        dataManager.register(D_FLAGS, (byte) 0);
        dataManager.register(D_DIGEST, 0);
    }

    float mouthTarget() { return dataManager.get(D_MOUTH); }

    double mouthOpenness() { return jaw.openness(); }

    boolean moving() { return (dataManager.get(D_FLAGS) & 1) != 0; }

    // ---- body ----

    @Override
    public Entity[] getParts() { return parts; }

    @Override
    public boolean attackEntityFromPart(MultiPartEntityPart part, DamageSource source, float amount) {
        return part instanceof TitanoboaSegment && damageThroughHitbox(source, amount);
    }

    boolean damageThroughHitbox(DamageSource source, float amount) { return attackEntityFrom(source, amount * 0.85F); }

    void alignHitboxes() {
        if (trail.size() < 2) return;
        Vector3d c = new Vector3d();
        Vector3d u = new Vector3d();
        for (int i = 0; i < parts.length; i++) {
            double s = rig.headLen + PART_LEN * (i + 0.5);
            double a = trail.avail(s);
            double rb = Math.min(a, rig.modelRadius(s));
            trail.pos(s, c).fma(-(a - rb), trail.up(s, u));
            TitanoboaSegment p = parts[i];
            p.resize((float) Math.max(0.8, 2.0 * rb));
            p.prevPosX = p.lastTickPosX = p.posX;
            p.prevPosY = p.lastTickPosY = p.posY;
            p.prevPosZ = p.lastTickPosZ = p.posZ;
            p.setPosition(c.x, c.y - rb, c.z);
            p.onUpdate();
        }
    }

    public Vector3d snout() {
        return trail.size() > 0 ? trail.lead().pos() : new Vector3d(posX, posY + 1.3, posZ);
    }

    Vector3d headDir() {
        return trail.size() > 1 ? trail.tangent(rig.headLen * 0.5, rig.headLen * 0.5, new Vector3d()) : new Vector3d(0.0, 0.0, 1.0);
    }

    /** middle of the body tube at distance {@code s} from the snout */
    public Vector3d spineCenter(double s, Vector3d out) {
        trail.pos(s, out);
        double a = trail.avail(s);
        double rb = Math.min(a, rig.modelRadius(s));
        return out.fma(-(a - rb), trail.up(s, new Vector3d()));
    }

    public Vector3d closestSpinePoint(double x, double y, double z) {
        Vector3d best = null;
        Vector3d c = new Vector3d();
        double bd = Double.POSITIVE_INFINITY;
        for (double s = 0.0; s <= rig.bodyLen; s += 2.0) {
            trail.pos(s, c);
            double d = c.distanceSquared(x, y, z);
            if (d < bd) {
                bd = d;
                if (best == null) best = new Vector3d();
                best.set(c);
            }
        }
        return best;
    }

    // ---- ticking ----

    @Override
    protected void updateOnServer() {
        if (brain == null) brain = new SnakeBrain(new WorldQuery(world), trail, rand.nextLong());
        if (trail.size() < 2) brain.layBody(new Vector3d(posX, posY + 1.5, posZ), rotationYaw);
        if (isDefeated()) {
            sync.tick();
            return;
        }
        boolean grief = ForgeEventFactory.getMobGriefingEvent(world, this);
        if (brain.breaks != grief) {
            brain.breaks = grief;
            brain.lastGridReset();
        }
        EntityPlayer target = think();
        if (brain.breaks && brain.moved) crusher.tick();
        alignHitboxes();
        sync.tick();
        if (SnakeBrain.DEBUG && ticksExisted % 20 == 0)
            ArachnidMod.LOG.info("[snake] {} target={}", SerpentDiagnostics.describe(this), target == null ? "-" : target.getName());
    }

    /** choose a target or a place to go, let the brain crawl, then work the mouth; returns the target */
    @Nullable
    private EntityPlayer think() {
        EntityPlayer target = hunting ? prey.pick() : null;
        boolean gaveUp = brain.gaveUp();
        if (gaveUp && target != null && snout().distance(target.posX, target.posY, target.posZ) > 6.0) target = null;
        if (gaveUp) roam.gaveUp(brain.giveUpUntil);
        Vector3d aim = target != null ? new Vector3d(target.posX, target.posY + target.height * 0.5, target.posZ) : null;
        Vector3d goal = roam.tick(target != null, gaveUp, jaw.gulping(), debugGoal);
        if (swallow.active()) {
            target = null;
            aim = null;
            goal = null;
            swallow.tick();
        }
        brain.tick(jaw.gulping() ? null : aim, jaw.gulping() ? null : goal);
        if (jaw.tick(target, aim)) attemptSwallow(target);
        dataManager.set(D_FLAGS, (byte) (brain.moved ? 1 : 0));
        followHead();
        return target;
    }

    private void followHead() {
        if (trail.size() <= 1) return;
        Vector3d head = trail.pos(rig.headLen * 0.45, new Vector3d());
        setPosition(head.x, head.y - 1.3 * brain.headScale(), head.z);
        Vector3d d = headDir();
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        rotationYaw = yaw;
        rotationYawHead = yaw;
        renderYawOffset = yaw;
        rotationPitch = (float) -Math.toDegrees(Math.asin(Math.max(-1.0, Math.min(1.0, d.y))));
    }

    private void attemptSwallow(EntityPlayer p) {
        Vector3d mouth = prey.mouthReach(p);
        if (mouth == null) return;
        world.playSound(null, mouth.x, mouth.y, mouth.z, ModSounds.SNAKE_SWALLOW(), SoundCategory.HOSTILE, 3.0F, 0.8F + rand.nextFloat() * 0.1F);
        world.playSound(null, mouth.x, mouth.y, mouth.z, ModSounds.SNAKE_OOZE(), SoundCategory.HOSTILE, 2.0F, 0.8F);
        jaw.startGulp();
        prey.forget();
        roam.forget();
        setRevengeTarget(null);
        swallow.begin(p);
    }

    void rest(int ticks) { roam.rest(ticks); }

    @Override
    protected void updateOnClient() { animation.tick(); }

    // ---- the swallowed player rides the snake ----

    @Override
    protected boolean canFitPassenger(Entity e) { return getPassengers().isEmpty() && e instanceof EntityPlayer; }

    @Override
    public void updatePassenger(Entity passenger) {
        if (!isPassenger(passenger)) return;
        if (trail.size() < 2) {
            super.updatePassenger(passenger);
            return;
        }
        int t = world.isRemote ? swallow.progress() : swallow.serverTicks();
        Vector3d c = spineCenter(swallow.arcAt(Math.max(0, t)), new Vector3d());
        passenger.setPosition(c.x, c.y - passenger.height * 0.5, c.z);
    }

    @Override
    public boolean shouldRiderSit() { return false; }

    /** The player does not steer the snake while inside it (1.12 makes the first passenger the controller). */
    @Override
    @Nullable
    public Entity getControllingPassenger() { return null; }

    // ---- sounds ----

    @Override
    protected SoundEvent getAmbientSound() { return rand.nextInt(3) == 0 ? ModSounds.SNAKE_HISS() : null; }

    @Override
    public int getTalkInterval() { return 160; }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) { return ModSounds.SNAKE_HISS(); }

    @Override
    protected SoundEvent getDeathSound() { return ModSounds.SNAKE_HISS(); }

    @Override
    protected float getSoundPitch() { return 0.55F + rand.nextFloat() * 0.15F; }

    @Override
    protected float getSoundVolume() { return 2.0F; }

    @Override
    public boolean canBreatheUnderwater() { return true; }

    // ---- rendering range ----

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        return animation.cullBox() != null ? animation.cullBox() : getEntityBoundingBox().grow(4.0);
    }

    @Override
    public boolean isInRangeToRenderDist(double d) { return d < 36864.0; }

    // ---- life cycle ----

    public void enlistSerpent() { eventSnake = true; }

    @Override
    protected boolean canDespawn() { return eventSnake && !swallow.active(); }

    @Override
    public void onDeath(DamageSource source) {
        swallow.release();
        super.onDeath(source);
    }

    @Override
    protected void onDeathUpdate() {
        deathTime++;
        if (deathTime == 20 && !world.isRemote) dropExperienceOrbs();
        if (deathTime >= CORPSE_TICKS + DECAY_TICKS && !world.isRemote && !isDead) setDead();
    }

    @Override
    public void setDead() {
        if (!world.isRemote) swallow.release();
        super.setDead();
    }

    @Override
    protected String lootTableId() { return ArachnidMod.MODID + ":entities/titanoboa"; }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof TitanoboaEntity && e.getEntityPlayer() instanceof EntityPlayerMP)
            ((TitanoboaEntity) e.getTarget()).sync.sendTo((EntityPlayerMP) e.getEntityPlayer());
    }

    // ---- save ----

    @Override
    public boolean writeToNBTOptional(NBTTagCompound c) { return !isDefeated() && super.writeToNBTOptional(c); }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        if (!hunting) tag.setBoolean("Passive", true);
        if (eventSnake) tag.setBoolean("ArachnidEvent", true);
        if (trail.size() > 1) tag.setByteArray("Trail", TrailBroadcaster.bytes(trail::writeFull));
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        hunting = !tag.getBoolean("Passive");
        eventSnake = tag.getBoolean("ArachnidEvent");
        swallow.read(tag);
        if (tag.hasKey("Trail")) {
            try {
                trail.readFull(new PacketBuffer(Unpooled.wrappedBuffer(tag.getByteArray("Trail"))));
            } catch (Exception ex) {
                trail.pts.clear();
            }
        }
    }

    // ---- commands ----

    public void debugGulp() {
        Vector3d mouth = snout();
        world.playSound(null, mouth.x, mouth.y, mouth.z, ModSounds.SNAKE_SWALLOW(), SoundCategory.HOSTILE, 3.0F, 0.85F);
        dataManager.set(D_GULP, dataManager.get(D_GULP) + 1);
        jaw.startGulp();
    }

    public void setHunting(boolean h) { hunting = h; }

    public void setDebugGoal(Vector3d g) {
        debugGoal = g;
        hunting = false;
    }
}
