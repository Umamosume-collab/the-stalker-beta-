package com.thestalker;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TheStalker.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(TheStalker.STALKER.get(), StalkerRenderer::new);
        event.registerEntityRenderer(TheStalker.LURKER.get(), LurkerRenderer::new);
        event.registerEntityRenderer(TheStalker.VISITOR.get(), VisitorRenderer::new);
        event.registerEntityRenderer(TheStalker.INTRUDER.get(), IntruderRenderer::new);
        event.registerEntityRenderer(TheStalker.PEEKER.get(), PeekerRenderer::new);
        event.registerEntityRenderer(TheStalker.REACHER.get(), ReacherRenderer::new);
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("reto",
                (gui, graphics, partialTick, width, height) ->
                        ClientChallenge.render(graphics, partialTick, width, height));
        event.registerAboveAll("jumpscare",
                (gui, graphics, partialTick, width, height) ->
                        ClientJumpscare.render(graphics, partialTick, width, height));
        event.registerAboveAll("parpadeo",
                (gui, graphics, partialTick, width, height) ->
                        ClientFlicker.render(graphics, partialTick, width, height));
    }
}
