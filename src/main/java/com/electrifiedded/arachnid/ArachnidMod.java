package com.electrifiedded.arachnid;

import com.electrifiedded.arachnid.command.ArachnidCommand;
import com.electrifiedded.arachnid.core.ArachnidConfig;
import com.electrifiedded.arachnid.dismember.DismemberHandler;
import com.electrifiedded.arachnid.dismember.SeveredLimbEntity;
import com.electrifiedded.arachnid.dismember.SeveredLimbItem;
import com.electrifiedded.arachnid.net.ArachnidNetwork;
import com.electrifiedded.arachnid.serpent.SwallowGuard;
import com.electrifiedded.arachnid.serpent.TitanoboaEntity;
import com.electrifiedded.arachnid.spawn.BurrowGenerator;
import com.electrifiedded.arachnid.spawn.DarknessSpawner;
import com.electrifiedded.arachnid.spawn.WaveDirector;
import com.electrifiedded.arachnid.spider.SpiderBreeds;
import com.electrifiedded.arachnid.spider.VenomProjectile;
import com.electrifiedded.archaiclib.legacy.sound.LegacyModSounds;
import com.electrifiedded.archaiclib.modern.world.ModernLoot;
import com.electrifiedded.archaiclib.original.OriginalModAssets;
import net.minecraftforge.common.MinecraftForge;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.Mod.EventHandler;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = Reference.MOD_ID, name = Reference.MOD_NAME, version = Reference.VERSION, acceptedMinecraftVersions = "[1.12.2]",
        dependencies = "required-after:archaiclib@[2.22.66,)")
public class ArachnidMod {
    public static final String MODID = Reference.MOD_ID;
    public static final String ORIGINAL_NAME = "ARACHNID-2.0.0.jar - ARACHNID 2.0.0 for 1.20.1 (by TheSmiley7)";
    public static final String ORIGINAL_URL = "https://www.curseforge.com/minecraft/mc-mods/arachnid";
    public static final Logger LOG = LogManager.getLogger(MODID);

    @Mod.Instance(MODID)
    public static ArachnidMod instance;

    @SidedProxy(clientSide = "com.electrifiedded.arachnid.client.ClientProxy", serverSide = "com.electrifiedded.arachnid.CommonProxy")
    public static CommonProxy proxy;

    public ArachnidMod() {
        // meshes, rigs, textures, sounds and loot tables come from the original jar (ARR) - never shipped in our jar
        OriginalModAssets.require(MODID, MODID, ORIGINAL_NAME, ORIGINAL_URL, MODID);
        com.electrifiedded.arachnid.core.OriginalLang.register(MODID);
        // the spider/snake brain, navigation and leg IK are the original's own classes, run from that same jar
        com.electrifiedded.archaiclib.original.OriginalCode.load(MODID, ArachnidMod.class.getResourceAsStream("/archaic_code/arachnid.json"),
                com.electrifiedded.arachnid.brain.OrigAnchor.class, com.electrifiedded.arachnid.nav.OrigAnchor.class,
                com.electrifiedded.arachnid.common.OrigAnchor.class, com.electrifiedded.arachnid.client.OrigAnchor.class,
                com.electrifiedded.arachnid.limbs.OrigAnchor.class);
    }

    @EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        ArachnidConfig.load(e.getSuggestedConfigurationFile());
        LegacyModSounds.autoRegister(MODID);
        ModernLoot.source(MODID, MODID);
        int id = 0;
        spider("giant_spider", SpiderBreeds.Giant.class, id++, 1447450, 11740702);
        spider("cellar_spider", SpiderBreeds.Cellar.class, id++, 13481612, 5981744);
        spider("black_widow", SpiderBreeds.Widow.class, id++, 789518, 12851738);
        spider("goliath_birdeater", SpiderBreeds.Birdeater.class, id++, 3875862, 11763786);
        spider("jumping_spider", SpiderBreeds.Jumper.class, id++, 4866104, 15261904);
        spider("wolf_spider", SpiderBreeds.Wolf.class, id++, 5194292, 11575428);
        // after the spiders and the dart, so ids 0-6 stay as in 1.0.x worlds
        EntityRegistry.registerModEntity(new ResourceLocation(MODID, "venom_dart"), VenomProjectile.class, MODID + ".venom_dart", id++, this, 96, 10, true);
        EntityRegistry.registerModEntity(new ResourceLocation(MODID, "titanoboa"), TitanoboaEntity.class, MODID + ".titanoboa", id++, this, 192, 1, false, 2896672, 10259026);
        EntityRegistry.registerModEntity(new ResourceLocation(MODID, "severed_limb"), com.electrifiedded.arachnid.dismember.SeveredLimbEntity.class, MODID + ".severed_limb", id++, this, 64, 1, false);
        ArachnidNetwork.init();
        MinecraftForge.EVENT_BUS.register(new com.electrifiedded.arachnid.dismember.DismemberHandler());
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new SwallowGuard());
        MinecraftForge.EVENT_BUS.register(TitanoboaEntity.class);
        MinecraftForge.EVENT_BUS.register(new com.electrifiedded.arachnid.spawn.WaveDirector());
        MinecraftForge.EVENT_BUS.register(new com.electrifiedded.arachnid.spawn.DarknessSpawner());
        proxy.preInit();
    }

    @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
    public void registerItems(net.minecraftforge.event.RegistryEvent.Register<net.minecraft.item.Item> e) {
        e.getRegistry().register(new com.electrifiedded.arachnid.dismember.SeveredLimbItem());
    }

    private void spider(String name, Class<? extends net.minecraft.entity.Entity> c, int id, int c1, int c2) {
        EntityRegistry.registerModEntity(new ResourceLocation(MODID, name), c, MODID + "." + name, id, this, 160, 1, false, c1, c2);
    }

    @EventHandler
    public void init(FMLInitializationEvent e) {
        proxy.init();
        com.electrifiedded.arachnid.spawn.BurrowGenerator.register();
    }

    @EventHandler
    public void postInit(net.minecraftforge.fml.common.event.FMLPostInitializationEvent e) {
        // after every mod registered its biomes
        com.electrifiedded.arachnid.spawn.DarknessSpawner.register();
    }

    @EventHandler
    public void serverStarting(FMLServerStartingEvent e) {
        e.registerServerCommand(new ArachnidCommand());
    }
}
