package com.electrifiedded.arachnid.serpent;

import com.electrifiedded.arachnid.ArachnidMod;
import com.electrifiedded.arachnid.core.ModSounds;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import org.joml.Vector3d;

/** The prey inside a titanoboa: it rides the snake, moves down the body stop by stop and dies at the tail. */
public final class SwallowProcess {
    private static final int TICKS_PER_STOP = 20;
    private static final String DAMAGE_TYPE = ArachnidMod.MODID + ".swallowed";

    private final TitanoboaEntity snake;
    private UUID preyId;
    private int ticks;
    private boolean lettingGo;

    SwallowProcess(TitanoboaEntity snake) { this.snake = snake; }

    public static boolean isSwallowed(DamageSource s) { return s != null && DAMAGE_TYPE.equals(s.getDamageType()); }

    private DamageSource damage() {
        return new EntityDamageSource(DAMAGE_TYPE, snake).setDamageBypassesArmor().setDamageIsAbsolute().setDamageAllowedInCreativeMode();
    }

    boolean active() { return preyId != null; }

    int serverTicks() { return ticks; }

    public boolean holds(EntityPlayer p) {
        return snake.world.isRemote ? progress() >= 0 : p.getUniqueID().equals(preyId);
    }

    public boolean lettingGo() { return lettingGo; }

    /** synced; -1 when nobody is inside */
    public int progress() { return snake.getDataManager().get(TitanoboaEntity.D_DIGEST) - 1; }

    public int duration() { return stops() * TICKS_PER_STOP; }

    private int stops() { return 1 + snake.getParts().length; }

    private double stopArc(int i) {
        if (i < 0) return 0.6;
        return i == 0 ? snake.rig.headLen * 0.55
                : Math.min(snake.rig.bodyLen - 1.5, snake.rig.headLen + TitanoboaEntity.PART_LEN * (i - 0.5));
    }

    /** distance from the snout where the prey is after {@code t} ticks */
    public double arcAt(double t) {
        int i = (int) Math.floor(t / TICKS_PER_STOP);
        double f = (t - i * TICKS_PER_STOP) / TICKS_PER_STOP;
        double g = Math.min(1.0, f / 0.45);
        g = g * g * (3.0 - 2.0 * g);
        return stopArc(i - 1) + (stopArc(i) - stopArc(i - 1)) * g;
    }

    void begin(EntityPlayer p) {
        p.dismountRidingEntity();
        if (!p.startRiding(snake, true)) {
            p.attackEntityFrom(damage(), Float.MAX_VALUE);
        } else {
            preyId = p.getUniqueID();
            ticks = 0;
            publish(1);
        }
    }

    void tick() {
        EntityPlayer p = prey();
        if (p == null || p.getRidingEntity() != snake || !p.isEntityAlive()) {
            clear();
            return;
        }
        ticks++;
        publish(ticks + 1);
        if (ticks % 30 == 12) {
            Vector3d c = snake.spineCenter(arcAt(ticks), new Vector3d());
            sound(c, ModSounds.SNAKE_OOZE(), 1.6F, 0.7F + snake.getRNG().nextFloat() * 0.3F);
        }
        if (ticks == duration() / 2) tell(p, "arachnid.digest.mid", TextFormatting.DARK_RED, true);
        if (ticks == duration() - 50) tell(p, "arachnid.digest.end", TextFormatting.DARK_RED, true);
        if (ticks >= duration()) complete(p);
    }

    /** the prey reaches the tail and dies */
    public void complete(EntityPlayer p) {
        Vector3d c = snake.spineCenter(stopArc(stops() - 1), new Vector3d());
        eject(p, c.x, c.y - p.height * 0.5, c.z);
        clear();
        p.attackEntityFrom(damage(), Float.MAX_VALUE);
        snake.rest(200);
    }

    /** the snake died or vanished: the prey is cut free */
    void release() {
        if (preyId == null || snake.world.isRemote) return;
        EntityPlayer p = prey();
        int t = Math.max(0, ticks);
        clear();
        if (p == null) return;
        Vector3d c = snake.spineCenter(arcAt(t), new Vector3d());
        eject(p, c.x, c.y + 0.3, c.z);
        p.addPotionEffect(new PotionEffect(MobEffects.NAUSEA, 160, 0));
        p.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 100, 1));
        p.addPotionEffect(new PotionEffect(MobEffects.BLINDNESS, 30, 0));
        sound(c, ModSounds.SNAKE_OOZE(), 2.5F, 0.6F);
        tell(p, "arachnid.digest.free", TextFormatting.GREEN, false);
    }

    void read(NBTTagCompound tag) {
        if (tag.hasUniqueId("Digesting")) {
            preyId = tag.getUniqueId("Digesting");
            ticks = tag.getInteger("DigestT");
        }
    }

    private EntityPlayer prey() { return snake.world.getPlayerEntityByUUID(preyId); }

    private void publish(int value) { snake.getDataManager().set(TitanoboaEntity.D_DIGEST, value); }

    private void clear() {
        preyId = null;
        publish(0);
    }

    private void eject(EntityPlayer p, double x, double y, double z) {
        lettingGo = true;
        p.dismountRidingEntity();
        lettingGo = false;
        p.setPositionAndUpdate(x, y, z);
    }

    private void sound(Vector3d at, SoundEvent event, float volume, float pitch) {
        snake.world.playSound(null, at.x, at.y, at.z, event, SoundCategory.HOSTILE, volume, pitch);
    }

    private static void tell(EntityPlayer p, String key, TextFormatting color, boolean italic) {
        TextComponentTranslation text = new TextComponentTranslation(key);
        text.getStyle().setColor(color).setItalic(italic);
        p.sendStatusMessage(text, true);
    }
}
