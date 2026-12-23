package com.electrifiedded.arachnid.spider;

import com.electrifiedded.archaiclib.modern.entity.ModernSerializers;
import com.electrifiedded.arachnid.ArachnidMod;
import com.electrifiedded.arachnid.brain.Snapshot;
import com.electrifiedded.arachnid.brain.SpiderBrain;
import com.electrifiedded.arachnid.common.Species;
import com.electrifiedded.arachnid.core.ModSounds;
import com.electrifiedded.arachnid.core.SegmentedMob;
import com.electrifiedded.arachnid.spawn.DarknessSpawner;
import com.electrifiedded.arachnid.world.WorldQuery;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MultiPartEntityPart;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.ForgeEventFactory;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * 1.12 shell around the original's SpiderBrain: the brain runs its own physics, the entity mirrors the result into
 * the data manager. What is special about a breed lives in {@link Breed} and the components held here.
 */
public abstract class AbstractArachnid extends SegmentedMob {
    /** synced to clients through {@link ArachnidDataSync}; vectors travel exact (vanilla ROTATIONS wraps % 360) */
    static final DataParameter<Vec3d> D_BODY = EntityDataManager.createKey(AbstractArachnid.class, ModernSerializers.VEC3D);
    static final DataParameter<Vec3d> D_QUAT = EntityDataManager.createKey(AbstractArachnid.class, ModernSerializers.VEC3D);
    static final DataParameter<Float> D_QUATW = EntityDataManager.createKey(AbstractArachnid.class, DataSerializers.FLOAT);
    static final DataParameter<Vec3d> D_VEL = EntityDataManager.createKey(AbstractArachnid.class, ModernSerializers.VEC3D);
    static final DataParameter<Vec3d> D_SILK = EntityDataManager.createKey(AbstractArachnid.class, ModernSerializers.VEC3D);
    static final DataParameter<Float> D_HEIGHT = EntityDataManager.createKey(AbstractArachnid.class, DataSerializers.FLOAT);
    static final DataParameter<Float> D_CROUCH = EntityDataManager.createKey(AbstractArachnid.class, DataSerializers.FLOAT);
    static final DataParameter<Float> D_THREAT = EntityDataManager.createKey(AbstractArachnid.class, DataSerializers.FLOAT);
    static final DataParameter<Float> D_LUNGE = EntityDataManager.createKey(AbstractArachnid.class, DataSerializers.FLOAT);
    static final DataParameter<Float> D_TURN = EntityDataManager.createKey(AbstractArachnid.class, DataSerializers.FLOAT);
    static final DataParameter<Float> D_MODET = EntityDataManager.createKey(AbstractArachnid.class, DataSerializers.FLOAT);
    static final DataParameter<Float> D_SILKFADE = EntityDataManager.createKey(AbstractArachnid.class, DataSerializers.FLOAT);
    static final DataParameter<Float> D_LAND = EntityDataManager.createKey(AbstractArachnid.class, DataSerializers.FLOAT);
    static final DataParameter<Byte> D_MODE = EntityDataManager.createKey(AbstractArachnid.class, DataSerializers.BYTE);
    static final DataParameter<Byte> D_FLAGS = EntityDataManager.createKey(AbstractArachnid.class, DataSerializers.BYTE);
    static final DataParameter<Byte> D_BEHAVIOR = EntityDataManager.createKey(AbstractArachnid.class, DataSerializers.BYTE);
    static final DataParameter<Float> D_WHIRL = EntityDataManager.createKey(AbstractArachnid.class, DataSerializers.FLOAT);
    static final DataParameter<Vec3d> D_WRAP = EntityDataManager.createKey(AbstractArachnid.class, ModernSerializers.VEC3D);
    static final DataParameter<Float> D_SPEED = EntityDataManager.createKey(AbstractArachnid.class, DataSerializers.FLOAT);
    static final DataParameter<Float> D_CAMO = EntityDataManager.createKey(AbstractArachnid.class, DataSerializers.FLOAT);

    private static final int CORPSE_TICKS = 300;

    private final Species species;
    private final ArachnidHitbox[] parts;
    private final SpiderVoice voice = new SpiderVoice(this);
    private final JumperInflation inflation = new JumperInflation(this);
    private final WolfBrood brood = new WolfBrood(this);
    private final BurrowGuard burrow = new BurrowGuard(this);
    private final SilkKeeper webs;
    private final BlockWrecker demolition = new BlockWrecker(this);
    private final PreyTracker targets = new PreyTracker(this);
    public final SpiderView view = new SpiderView();
    private SpiderBrain brain;
    private Vector3d debugGoal;
    private boolean eventSpider;
    private boolean naturalSpawn;
    private boolean huntingFlag = true;
    private boolean immuneFlip;
    private boolean baby;

    protected AbstractArachnid(World world, Species species) {
        super(world);
        this.species = species;
        this.webs = new SilkKeeper(world);
        this.experienceValue = breed().experience;
        List<SpiderBrain.Part> layout = SpiderBrain.partLayout(species, this.scale(), new Vector3d(), new Quaterniond(), 0.0);
        this.parts = new ArachnidHitbox[layout.size()];
        for (int i = 0; i < parts.length; i++) {
            SpiderBrain.Part p = layout.get(i);
            parts[i] = new ArachnidHitbox(this, p.name(), (float) (2.0 * p.halfW()), (float) (2.0 * p.halfH()));
        }
        this.refreshSize();
    }

    // ---- identity ----

    /** applyEntityAttributes runs inside the super constructor, before {@link #species} is set */
    protected abstract Species declaredSpecies();

    public Species species() { return species; }

    Breed breed() { return Breed.of(species != null ? species : declaredSpecies()); }

    SilkKeeper webs() { return webs; }

    public SpiderBrain brain() { return brain; }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        Breed b = breed();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(b.health);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(b.damage);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(b.armor);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(b.followRange);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(b.knockbackResistance);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(b.speed);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        ArachnidDataSync.register(dataManager);
    }

    // ---- size ----

    public float bodyHeight() {
        Species sp = species != null ? species : declaredSpecies();
        float h = dataManager == null ? 0.0F : dataManager.get(D_HEIGHT);
        return h > 0.0F ? h : (float) sp.defaultHeight;
    }

    public double scale() {
        Species sp = species != null ? species : declaredSpecies();
        return bodyHeight() / sp.kneeTop;
    }

    public void resizeBody(float h) {
        h = Math.max(0.5F, Math.min(8.0F, h));
        publishHeight(h);
        if (brain != null) {
            brain.setHeight(h);
            brain.place(new Vector3d(brain.pos), new Vector3d(brain.up));
        }
    }

    void publishHeight(float h) {
        dataManager.set(D_HEIGHT, h);
        refreshSize();
    }

    @Override
    public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);
        if (D_HEIGHT.equals(key)) refreshSize();
    }

    private void refreshSize() {
        if (species == null) return;
        double s = scale();
        double w = breed().width * s, h = breed().height * s;
        if (Math.abs(this.width - w) > 0.01 || Math.abs(this.height - h) > 0.01) {
            double x = posX, y = posY, z = posZ;
            this.setSize((float) w, (float) h);
            this.setPosition(x, y, z);
        }
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() { return getEntityBoundingBox().grow(0.45 * scale() + 1.0); }

    @Override
    public boolean isInRangeToRenderDist(double d) {
        double r = 64.0 * Math.max(1.0, scale() / 4.0) * getRenderDistanceWeight();
        return d < r * r;
    }

    // ---- hitboxes and damage ----

    @Override
    public Entity[] getParts() { return parts; }

    private void alignHitboxes(Vector3d body, Quaterniond q, double crouch) {
        List<SpiderBrain.Part> layout = SpiderBrain.partLayout(species, scale(), body, q, species.foldForward ? crouch : 0.0);
        for (int i = 0; i < parts.length && i < layout.size(); i++) {
            SpiderBrain.Part p = layout.get(i);
            ArachnidHitbox e = parts[i];
            e.resize((float) (2.0 * p.halfW()), (float) (2.0 * p.halfH()));
            Vector3d c = p.center();
            e.prevPosX = e.lastTickPosX = e.posX;
            e.prevPosY = e.lastTickPosY = e.posY;
            e.prevPosZ = e.lastTickPosZ = e.posZ;
            e.setPosition(c.x, c.y - p.halfH(), c.z);
            e.onUpdate();
        }
    }

    @Override
    public boolean attackEntityFromPart(MultiPartEntityPart part, DamageSource source, float amount) {
        return part instanceof ArachnidHitbox && damageThroughHitbox((ArachnidHitbox) part, source, amount);
    }

    boolean damageThroughHitbox(ArachnidHitbox part, DamageSource source, float amount) {
        if (part.name.startsWith("leg_")) amount *= breed().legDamage;
        return attackEntityFrom(source, amount);
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (brain != null && !world.isRemote) amount *= (float) brain.damageFactor();
        boolean fresh = this.hurtResistantTime <= 10;
        boolean provoke = species.jumper && !inflation.provoked() && !inflation.growing() && !world.isRemote
                && source.getTrueSource() instanceof EntityPlayer && !isDefeated();
        if (provoke) amount = Math.min(amount, getHealth() - 1.0F);
        boolean ok = super.attackEntityFrom(source, amount);
        if (provoke && fresh && isEntityAlive()) inflate();
        if (ok && fresh) {
            immuneFlip = !immuneFlip;
            hurtResistantTime = 10 + (immuneFlip ? 13 : 12);
        }
        if (ok && brain != null && !world.isRemote) {
            brain.hpFrac = getHealth() / getMaxHealth();
            Entity attacker = source.getTrueSource();
            if (species.widow && attacker instanceof EntityPlayer) enrageColony();
            brain.onHit(attacker != null ? new Vector3d(posX - attacker.posX, 0.0, posZ - attacker.posZ) : new Vector3d(1.0, 0.0, 0.0));
        }
        return ok;
    }

    private void enrageColony() {
        for (AbstractArachnid o : world.getEntitiesWithinAABB(AbstractArachnid.class, getEntityBoundingBox().grow(16.0),
                x -> x.species.widow && x.brain != null))
            o.brain.rage = 6.0;
    }

    // ---- breed specials ----

    public void inflate() {
        if (!inflation.start() || brain == null) return;
        brain.hostile = true;
        brain.growing = true;
        brain.hunting = true;
        huntingFlag = true;
    }

    boolean isSmallJumper() { return inflation.small(); }

    boolean isBabySpider() { return baby; }

    public float camo() { return species.wolf ? dataManager.get(D_CAMO) : 0.0F; }

    public void turnIntoHatchling() {
        baby = true;
        experienceValue = 3;
        resizeBody(1.0F);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(8.0);
        setHealth(8.0F);
        dataManager.set(D_SPEED, 1.9F);
        if (brain != null) {
            brain.baby = true;
            brain.speedMult = 1.9;
        }
    }

    /** a hatchling despawns like its mother */
    void inheritOrigin(AbstractArachnid mother) {
        eventSpider = mother.eventSpider;
        naturalSpawn = mother.naturalSpawn;
    }

    // ---- sounds ----

    @Override
    protected SoundEvent getAmbientSound() { return voice.ambient(); }

    @Override
    public int getTalkInterval() { return voice.talkInterval(); }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) { return rand.nextBoolean() ? ModSounds.SPIDER_HISS() : SoundEvents.ENTITY_SPIDER_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_SPIDER_DEATH; }

    @Override
    protected float getSoundPitch() { return voice.pitch(); }

    @Override
    protected float getSoundVolume() { return voice.volume(); }

    // ---- spawning ----

    @Override
    protected boolean canDespawn() { return naturalSpawn || eventSpider; }

    /** natural spawner only: pitch dark + room for the body */
    @Override
    public boolean getCanSpawnHere() {
        if (!DarknessSpawner.canSpawn(this)) return false;
        naturalSpawn = true;
        return true;
    }

    public void enlistSpider(double speedMult) {
        eventSpider = true;
        dataManager.set(D_SPEED, (float) speedMult);
        if (brain != null) brain.speedMult = speedMult;
    }

    boolean isWaveMember() { return eventSpider; }

    public double speedMult() { return dataManager.get(D_SPEED); }

    // ---- ticking ----

    public void initBrain() {
        if (brain != null) return;
        brain = new SpiderBrain(new WorldQuery(world), species);
        brain.hunting = huntingFlag;
        brain.speedMult = speedMult();
        brain.hostile = inflation.provoked();
        brain.baby = baby;
        brain.setHeight(bodyHeight());
        brain.fwd.set(-Math.sin(Math.toRadians(rotationYaw)), 0.0, Math.cos(Math.toRadians(rotationYaw)));
        brain.place(new Vector3d(posX, posY + height / 2.0F, posZ), null);
    }

    Vector3d center() {
        return brain != null ? new Vector3d(brain.pos) : new Vector3d(posX, posY + height / 2.0F, posZ);
    }

    @Override
    protected void updateOnServer() {
        initBrain();
        if (species.doorBreaker) brain.mayBreakDoors = ForgeEventFactory.getMobGriefingEvent(world, this);
        if (species.jumper && !isDefeated()) inflation.tick(brain, voice);
        think();
        voice.onBrainTick(brain);
        if (webs.tick(brain.newWebs)) playSound(ModSounds.WOOL_PLACE, 0.8F, 1.4F);
        performBrainActions();
        followBrain();
    }

    /** choose a target (or a place to go) and let the brain move */
    private void think() {
        EntityPlayer target = burrow.filter(isDefeated() ? null : targets.nearest());
        Vector3d home = burrow.returnPoint();
        SpiderBrain.Target goal = target != null ? targets.player(target)
                : (debugGoal != null ? PreyTracker.point(debugGoal) : (home != null ? PreyTracker.point(home) : null));
        brain.hpFrac = getHealth() / getMaxHealth();
        brain.tick(goal);
        if (brain.healFrac > 0.0) {
            if (isEntityAlive()) heal((float) (brain.healFrac * getMaxHealth()));
            brain.healFrac = 0.0;
        }
    }

    /** things the brain only asks for: ramming, spitting, biting doors, and the sounds that go with them */
    private void performBrainActions() {
        if (brain.ramImpact) demolition.ram(brain);
        if (brain.spitNow) {
            brain.spitNow = false;
            if (isEntityAlive()) launchVenom(brain.spitFrom, brain.spitTarget);
        }
        if (brain.doorHit) demolition.gnawDoor(brain);
        if (brain.revealed) {
            brain.revealed = false;
            playSound(ModSounds.SPIDER_HISS(), 1.6F, 0.75F);
            playSound(ModSounds.SPIDER_CALL(), 1.4F, 0.85F);
        }
        demolition.expireCracks();
        if (brain.mode == 2 && brain.phase == 4 && brain.modeT < 0.06) playSound(ModSounds.WOOL_PLACE, 1.2F, 0.5F);
        if (brain.landImpact > 0.0) playSound(ModSounds.RAVAGER_STEP, 1.5F, 0.7F);
    }

    private void followBrain() {
        Vector3d b = brain.pos;
        setPosition(b.x, b.y - height / 2.0F, b.z);
        float yaw = (float) Math.toDegrees(Math.atan2(-brain.fwd.x, brain.fwd.z));
        rotationYaw = yaw;
        rotationYawHead = yaw;
        renderYawOffset = yaw;
        alignHitboxes(b, brain.quat, brain.crouch);
        ArachnidDataSync.write(dataManager, brain, isDefeated(), inflation.provoked());
        brain.landImpact = 0.0;
    }

    private void launchVenom(Vector3d from, Vector3d at) {
        VenomProjectile dart = new VenomProjectile(world, this);
        dart.setPosition(from.x, from.y, from.z);
        double dx = at.x - from.x, dy = at.y - from.y, dz = at.z - from.z;
        double ticks = Math.sqrt(dx * dx + dz * dz) / 2.0;
        dy += 0.0125 * ticks * ticks;
        dart.shoot(dx, dy, dz, 2.0F, 1.0F);
        world.spawnEntity(dart);
        playSound(SoundEvents.ENTITY_LLAMA_SPIT, 1.8F, 0.55F + rand.nextFloat() * 0.15F);
        voice.hiss(1.2F);
        if (world instanceof WorldServer)
            ((WorldServer) world).spawnParticle(EnumParticleTypes.SLIME, from.x, from.y, from.z, 6, 0.2, 0.2, 0.2, 0.05);
    }

    @Override
    protected void updateOnClient() {
        Snapshot s = captureSnapshot();
        view.push(s);
        alignHitboxes(s.pos, s.quat, s.crouch);
    }

    public Snapshot captureSnapshot() { return ArachnidDataSync.read(this); }

    // ---- death ----

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (brain != null) brain.die();
        if (!world.isRemote) playSound(ModSounds.SPIDER_CALL(), getSoundVolume(), getSoundPitch() * 0.6F);
    }

    @Override
    protected void onDeathUpdate() {
        deathTime++;
        brood.tickDeath(deathTime);
        if (deathTime == 20 && !world.isRemote) dropExperienceOrbs();
        if (deathTime >= CORPSE_TICKS && !world.isRemote && !isDead) setDead();
    }

    @Override
    public void setDead() {
        if (!world.isRemote) {
            webs.clearWraps();
            demolition.clearCracks();
        }
        super.setDead();
    }

    @Override
    protected String lootTableId() { return ArachnidMod.MODID + ":entities/" + (baby ? "wolf_spider_baby" : species.id); }

    // ---- save ----

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setFloat("Height", bodyHeight());
        tag.setBoolean("Hunting", brain == null || brain.hunting);
        tag.setBoolean("ArachnidEvent", eventSpider);
        tag.setFloat("SpeedMult", (float) speedMult());
        if (naturalSpawn) tag.setBoolean("ArachnidNatural", true);
        burrow.write(tag);
        if (baby) tag.setBoolean("Baby", true);
        if (species.jumper) tag.setBoolean("Provoked", inflation.provoked() || inflation.growing());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if (tag.getBoolean("ArachnidNatural")) naturalSpawn = true;
        burrow.read(tag);
        if (tag.getBoolean("Baby") && species.wolf) {
            baby = true;
            experienceValue = 3;
            dataManager.set(D_SPEED, 1.9F);
        }
        if (tag.getBoolean("Provoked")) inflation.restore();
        if (tag.hasKey("SpeedMult")) dataManager.set(D_SPEED, Math.max(0.2F, Math.min(4.0F, tag.getFloat("SpeedMult"))));
        if (tag.getBoolean("ArachnidEvent")) eventSpider = true;
        if (tag.hasKey("Height")) resizeBody(tag.getFloat("Height"));
        if (tag.hasKey("Hunting")) huntingFlag = tag.getBoolean("Hunting");
        if (inflation.provoked() && bodyHeight() < 3.0) resizeBody(3.0F);
    }

    /** NBT "Height" from /summon, like the original's finalizeSpawn tag */
    public void applySummonTag(@Nullable NBTTagCompound tag) {
        if (tag != null && tag.hasKey("Height")) resizeBody(tag.getFloat("Height"));
    }

    // ---- state for others ----

    public boolean isThreatening() {
        if (!isEntityAlive() || isDefeated()) return false;
        if (species.jumper && !inflation.hostile()) return false;
        if (camo() > 0.5) return false;
        SpiderBrain.Behavior b = behavior();
        return b != SpiderBrain.Behavior.IDLE && b != SpiderBrain.Behavior.DEAD;
    }

    public SpiderBrain.Behavior behavior() {
        int b = dataManager.get(D_BEHAVIOR);
        SpiderBrain.Behavior[] v = SpiderBrain.Behavior.values();
        return v[Math.max(0, Math.min(v.length - 1, b))];
    }

    public void setBurrowHome(BlockPos p) { burrow.setHome(p); }

    public BlockPos burrowHome() { return burrow.home(); }

    public void setDebugGoal(Vector3d g) {
        debugGoal = g;
        setHunting(false);
    }

    public void setHunting(boolean h) {
        huntingFlag = h;
        if (brain != null) brain.hunting = h;
    }
}
