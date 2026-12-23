package com.electrifiedded.arachnid.command;

import com.electrifiedded.arachnid.spider.SpiderDiagnostics;
import com.electrifiedded.arachnid.serpent.SerpentDiagnostics;
import com.electrifiedded.arachnid.core.ArachnidConfig;
import com.electrifiedded.arachnid.dismember.Dismemberment;
import com.electrifiedded.arachnid.serpent.TitanoboaEntity;
import com.electrifiedded.arachnid.spawn.BurrowGenerator;
import com.electrifiedded.arachnid.spawn.WaveDirector;
import com.electrifiedded.arachnid.spawn.WaveSavedData;
import com.electrifiedded.arachnid.spider.AbstractArachnid;
import com.electrifiedded.arachnid.common.Species;
import java.util.*;
import java.util.stream.Collectors;
import net.minecraft.command.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.joml.Vector3d;

/** /arachnid - the 1.20 brigadier tree as a 1.12 command. */
public class ArachnidCommand extends CommandBase {
    static final List<String> ROOT = Arrays.asList("event", "limbs", "height", "goto", "worldgen", "burrow", "difficulty", "snake", "status", "hunting");

    @Override public String getName() { return "arachnid"; }

    @Override public String getUsage(ICommandSender s) {
        return "/arachnid event [players|info|reset|in <min>] | limbs restore|remove [players] | height <blocks> | goto <x y z> | worldgen <chunks> | burrow "
                + "| difficulty [balanced|nightmare] | snake status|remove|gulp|profile|goto <x y z>|hunt <bool> | status | hunting <bool>";
    }

    @Override public int getRequiredPermissionLevel() { return 2; }

    static void say(ICommandSender s, String m) { s.sendMessage(new TextComponentString(m)); }

    @Override
    public void execute(MinecraftServer server, ICommandSender s, String[] a) throws CommandException {
        if (a.length == 0) throw new WrongUsageException(getUsage(s));
        switch (a[0]) {
            case "event": event(server, s, a); return;
            case "limbs": limbs(server, s, a); return;
            case "height": {
                float h = (float) parseDouble(arg(a, 1), 0.5, 8.0);
                List<AbstractArachnid> list = near(s, 64.0);
                list.forEach(x -> x.resizeBody(h));
                notifyCommandListener(s, this, "Set " + list.size() + " spider(s) to " + h + " blocks tall");
                return;
            }
            case "goto": {
                Vec3d v = pos(s, a, 1);
                List<AbstractArachnid> list = s.getEntityWorld().getEntitiesWithinAABB(AbstractArachnid.class, new AxisAlignedBB(v.x, v.y, v.z, v.x, v.y, v.z).grow(96.0));
                list.forEach(x -> x.setDebugGoal(new Vector3d(v.x, v.y, v.z)));
                notifyCommandListener(s, this, "Sent " + list.size() + " spider(s) to " + v);
                return;
            }
            case "burrow": {
                boolean ok = com.electrifiedded.arachnid.spawn.BurrowGenerator.burrow(s.getEntityWorld(), new java.util.Random(), new BlockPos(s.getPositionVector()));
                say(s, ok ? "Burrow dug" : "No burrow fits here");
                return;
            }
            case "worldgen": worldgen(s, parseInt(arg(a, 1), 1, 64)); return;
            case "difficulty": {
                if (a.length == 1) { say(s, "ARACHNID difficulty: " + (ArachnidConfig.nightmare() ? "Nightmare" : "Balanced")); return; }
                ArachnidConfig.Mode m = "nightmare".equals(a[1]) ? ArachnidConfig.Mode.NIGHTMARE : "balanced".equals(a[1]) ? ArachnidConfig.Mode.BALANCED : null;
                if (m == null) throw new WrongUsageException("/arachnid difficulty [balanced|nightmare]");
                ArachnidConfig.setMode(m);
                WaveSavedData d = data(server);
                d.next = 0L;
                d.markDirty();
                notifyCommandListener(s, this, "ARACHNID difficulty set to " + (m == ArachnidConfig.Mode.NIGHTMARE ? "Nightmare" : "Balanced"));
                return;
            }
            case "snake": snake(s, a); return;
            case "status": {
                List<AbstractArachnid> list = near(s, 256.0);
                if (list.isEmpty()) say(s, "no spiders within 256 blocks");
                for (AbstractArachnid x : list) say(s, "[arachnid] " + SpiderDiagnostics.describe(x));
                return;
            }
            case "hunting": {
                boolean on = parseBoolean(arg(a, 1));
                List<AbstractArachnid> list = near(s, 64.0);
                list.forEach(x -> x.setHunting(on));
                notifyCommandListener(s, this, (on ? "Enabled" : "Disabled") + " hunting AI for " + list.size() + " spider(s)");
                return;
            }
            default: throw new WrongUsageException(getUsage(s));
        }
    }

    static String arg(String[] a, int i) throws CommandException {
        if (a.length <= i) throw new WrongUsageException("missing argument");
        return a[i];
    }

    static Vec3d pos(ICommandSender s, String[] a, int i) throws CommandException {
        if (a.length < i + 3) throw new WrongUsageException("missing x y z");
        Vec3d b = s.getPositionVector();
        return new Vec3d(parseDouble(b.x, a[i], true), parseDouble(b.y, a[i + 1], false), parseDouble(b.z, a[i + 2], true));
    }

    static WaveSavedData data(MinecraftServer server) { return WaveSavedData.get(server.getWorld(0)); }

    static List<AbstractArachnid> near(ICommandSender s, double r) {
        return s.getEntityWorld().getEntitiesWithinAABB(AbstractArachnid.class, new AxisAlignedBB(new BlockPos(s.getPositionVector())).grow(r));
    }

    static List<TitanoboaEntity> snakes(ICommandSender s) {
        return s.getEntityWorld().getEntitiesWithinAABB(TitanoboaEntity.class, new AxisAlignedBB(new BlockPos(s.getPositionVector())).grow(256.0));
    }

    List<EntityPlayerMP> players(MinecraftServer server, ICommandSender s, String[] a, int i, boolean selfDefault) throws CommandException {
        if (a.length > i) return getPlayers(server, s, a[i]);
        return selfDefault ? Collections.singletonList(getCommandSenderAsPlayer(s)) : WaveDirector.eligible(server);
    }

    void event(MinecraftServer server, ICommandSender s, String[] a) throws CommandException {
        String sub = a.length > 1 ? a[1] : "";
        if (sub.equals("info")) {
            WaveSavedData d = data(server);
            long t = WaveDirector.secondsUntilWave(server);
            StringBuilder sb = new StringBuilder(String.format(Locale.ROOT, "Spider events so far: %d, next in %d:%02d. Speed:", d.count, t / 60L, t % 60L));
            for (Species sp : Species.ALL) sb.append(String.format(Locale.ROOT, " %s x%.2f", sp.id, d.speedMult(sp.index)));
            sb.append(". ARACHNID difficulty: ").append(ArachnidConfig.nightmare() ? "Nightmare" : "Balanced");
            sb.append(". Next event brings ").append(describe(d.count + 1));
            say(s, sb.toString());
            return;
        }
        if (sub.equals("reset")) {
            WaveSavedData d = data(server);
            d.count = 0;
            d.next = 0L;
            Arrays.fill(d.spawned, 0);
            d.markDirty();
            notifyCommandListener(s, this, "Spider events reset to the start");
            return;
        }
        if (sub.equals("in")) {
            int m = parseInt(arg(a, 2), 0, 600);
            WaveSavedData d = data(server);
            d.next = server.getWorld(0).getTotalWorldTime() + Math.max(1L, m * 1200L);
            d.markDirty();
            notifyCommandListener(s, this, "Next spider event in " + m + " minute(s)");
            return;
        }
        List<EntityPlayerMP> ps = players(server, s, a, 1, false);
        if (ps.isEmpty()) throw new CommandException("No players to send spiders to (spectators, creative players and peaceful worlds are skipped; name a player to force it)");
        int n = data(server).count + 1;
        String what = describe(n);
        int spawned = WaveDirector.run(server, ps);
        notifyCommandListener(s, this, "Spider event #" + n + ": " + what + " for " + ps.size() + " player(s), " + spawned + " spawned");
    }

    static String describe(int n) {
        return WaveDirector.plan(n).stream().map(g -> g.count + " " + g.kind.id).collect(Collectors.joining(" + "));
    }

    void limbs(MinecraftServer server, ICommandSender s, String[] a) throws CommandException {
        boolean restore = "restore".equals(arg(a, 1));
        if (!restore && !"remove".equals(a[1])) throw new WrongUsageException("/arachnid limbs restore|remove [players]");
        int n = 0;
        for (EntityPlayerMP p : players(server, s, a, 2, true)) {
            if (restore) {
                Dismemberment.set(p, 0);
                n++;
            } else {
                Vec3d look = p.getLookVec();
                if (Dismemberment.dismember(p, new Vector3d(look.x, 0.0, look.z))) n++;
            }
        }
        notifyCommandListener(s, this, (restore ? "Restored limbs of " : "Tore a limb off ") + n + " player(s)");
    }

    void snake(ICommandSender s, String[] a) throws CommandException {
        List<TitanoboaEntity> list = snakes(s);
        switch (arg(a, 1)) {
            case "status":
                if (list.isEmpty()) say(s, "no titanoboas within 256 blocks");
                for (TitanoboaEntity x : list) if (x.isEntityAlive()) say(s, "[arachnid] " + SerpentDiagnostics.describe(x));
                return;
            case "remove":
                list.forEach(Entity::setDead);
                notifyCommandListener(s, this, "Removed " + list.size() + " titanoboa(s)");
                return;
            case "gulp": list.forEach(TitanoboaEntity::debugGulp); return;
            case "profile":
                for (TitanoboaEntity x : list) if (x.isEntityAlive()) say(s, "[arachnid] " + SerpentDiagnostics.profile(x));
                return;
            case "goto": {
                Vec3d v = pos(s, a, 2);
                list.forEach(x -> x.setDebugGoal(new Vector3d(v.x, v.y, v.z)));
                notifyCommandListener(s, this, "Sent " + list.size() + " titanoboa(s) to " + v);
                return;
            }
            case "hunt": {
                boolean on = parseBoolean(arg(a, 2));
                list.forEach(x -> x.setHunting(on));
                notifyCommandListener(s, this, (on ? "Enabled" : "Disabled") + " hunting for " + list.size() + " titanoboa(s)");
                return;
            }
            default: throw new WrongUsageException("/arachnid snake status|remove|gulp|profile|goto <x y z>|hunt <bool>");
        }
    }

    void worldgen(ICommandSender s, int rc) {
        World lvl = s.getEntityWorld();
        BlockPos at = new BlockPos(s.getPositionVector());
        int webs = 0, caveWebs = 0, chunks = 0, burrowCount = 0;
        StringBuilder burrows = new StringBuilder();
        for (Entity en : lvl.loadedEntityList) {
            if (en instanceof AbstractArachnid) {
                AbstractArachnid sp = (AbstractArachnid) en;
                if (sp.burrowHome() != null && sp.burrowHome().distanceSq(at) < (rc * 16 + 8) * (rc * 16 + 8) && ++burrowCount <= 6)
                    burrows.append(" ").append(sp.species().id).append("@").append(sp.burrowHome());
            }
        }
        BlockPos sample = null;
        int cx0 = at.getX() >> 4, cz0 = at.getZ() >> 4;
        for (int cz = cz0 - rc; cz <= cz0 + rc; cz++)
            for (int cx = cx0 - rc; cx <= cx0 + rc; cx++) {
                if (!lvl.isChunkGeneratedAt(cx, cz) || !lvl.getChunkProvider().isChunkGeneratedAt(cx, cz)) continue;
                Chunk ch = lvl.getChunkProvider().getLoadedChunk(cx, cz);
                if (ch == null) continue;
                chunks++;
                for (ExtendedBlockStorage sec : ch.getBlockStorageArray()) {
                    if (sec == Chunk.NULL_BLOCK_STORAGE || sec.isEmpty()) continue;
                    for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                        if (sec.get(x, y, z).getBlock() != Blocks.WEB) continue;
                        webs++;
                        BlockPos wp = new BlockPos(cx * 16 + x, sec.getYLocation() + y, cz * 16 + z);
                        if (!lvl.isAirBlock(wp.up()) && wp.getY() < ch.getHeightValue(x, z) - 10) {
                            caveWebs++;
                            if (sample == null && lvl.isAirBlock(wp.down()) && lvl.isAirBlock(wp.down(6))
                                    && lvl.isAirBlock(wp.down(6).east(4)) && lvl.isAirBlock(wp.down(6).west(4))) sample = wp;
                        }
                    }
                }
            }
        say(s, "chunks " + chunks + ", cobwebs " + webs + " (" + caveWebs + " under cave roofs"
                + (sample == null ? "" : ", a big cave's webs at " + sample) + "), burrows " + burrowCount + ":" + burrows);
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender s, String[] a, BlockPos target) {
        if (a.length == 1) return getListOfStringsMatchingLastWord(a, ROOT);
        if (a.length == 2) {
            switch (a[0]) {
                case "event": return getListOfStringsMatchingLastWord(a, concat(server.getOnlinePlayerNames(), "info", "reset", "in"));
                case "limbs": return getListOfStringsMatchingLastWord(a, "restore", "remove");
                case "difficulty": return getListOfStringsMatchingLastWord(a, "balanced", "nightmare");
                case "snake": return getListOfStringsMatchingLastWord(a, "status", "remove", "gulp", "profile", "goto", "hunt");
                case "hunting": return getListOfStringsMatchingLastWord(a, "true", "false");
                default: return Collections.emptyList();
            }
        }
        if (a.length == 3 && a[0].equals("limbs")) return getListOfStringsMatchingLastWord(a, server.getOnlinePlayerNames());
        if (a.length == 3 && a[0].equals("snake") && a[1].equals("hunt")) return getListOfStringsMatchingLastWord(a, "true", "false");
        return Collections.emptyList();
    }

    static String[] concat(String[] a, String... b) {
        String[] r = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, r, a.length, b.length);
        return r;
    }

    @Override public boolean isUsernameIndex(String[] a, int i) {
        return a.length > 0 && ((a[0].equals("event") && i == 1) || (a[0].equals("limbs") && i == 2));
    }
}
