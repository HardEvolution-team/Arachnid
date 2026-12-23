package com.electrifiedded.arachnid.client;

import com.electrifiedded.arachnid.CommonProxy;
import com.electrifiedded.arachnid.dismember.SeveredLimbEntity;
import com.electrifiedded.arachnid.dismember.SeveredLimbItem;
import com.electrifiedded.arachnid.dismember.render.DismemberClient;
import com.electrifiedded.arachnid.dismember.render.SeveredLimbItemRenderer;
import com.electrifiedded.arachnid.dismember.render.SeveredLimbRenderer;
import com.electrifiedded.arachnid.serpent.TitanoboaEntity;
import com.electrifiedded.arachnid.serpent.render.BellyCamera;
import com.electrifiedded.arachnid.serpent.render.TitanoboaEffects;
import com.electrifiedded.arachnid.serpent.render.TitanoboaRenderer;
import com.electrifiedded.arachnid.spider.AbstractArachnid;
import com.electrifiedded.arachnid.spider.VenomProjectile;
import com.electrifiedded.arachnid.spider.render.ArachnidRenderer;
import com.electrifiedded.arachnid.ui.DifficultyButton;
import com.electrifiedded.arachnid.ui.MenuCrawlers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.RenderingRegistry;

public class ClientProxy extends CommonProxy {
    @Override
    public void preInit() {
        MinecraftForge.EVENT_BUS.register(new ClientEvents());
        MinecraftForge.EVENT_BUS.register(BellyCamera.class);
        MinecraftForge.EVENT_BUS.register(MenuCrawlers.class);
        MinecraftForge.EVENT_BUS.register(DifficultyButton.class);
        RenderingRegistry.registerEntityRenderingHandler(AbstractArachnid.class, ArachnidRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(TitanoboaEntity.class, TitanoboaRenderer::new);
        RenderingRegistry.registerEntityRenderingHandler(com.electrifiedded.arachnid.dismember.SeveredLimbEntity.class, SeveredLimbRenderer::new);
        MinecraftForge.EVENT_BUS.register(new DismemberClient());
        MinecraftForge.EVENT_BUS.register(this);
        RenderingRegistry.registerEntityRenderingHandler(VenomProjectile.class, m -> new Render<VenomProjectile>(m) {
            @Override public void doRender(VenomProjectile e, double x, double y, double z, float yaw, float pt) {}
            @Override protected ResourceLocation getEntityTexture(VenomProjectile e) { return null; }
        });
    }

    @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
    public void models(net.minecraftforge.client.event.ModelRegistryEvent e) {
        net.minecraft.item.Item it = com.electrifiedded.arachnid.dismember.SeveredLimbItem.INSTANCE;
        net.minecraftforge.client.model.ModelLoader.setCustomModelResourceLocation(it, 0,
                new net.minecraft.client.renderer.block.model.ModelResourceLocation("arachnid:severed_limb", "inventory"));
        it.setTileEntityItemStackRenderer(new SeveredLimbItemRenderer());
    }

    @Override
    public void init() { DismemberClient.addLayers(); }

    @Override
    public void snakePacket(int id, byte kind, byte[] data) {
        Minecraft.getMinecraft().addScheduledTask(() -> TitanoboaEffects.receive(id, kind, data));
    }

    @Override
    public void snakeTick(TitanoboaEntity e) { TitanoboaEffects.tick(e); }
}
