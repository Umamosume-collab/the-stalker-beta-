package com.thestalker;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * La pantalla tiembla mientras un Lurker corre hacia ti: poco al principio y cada vez más
 * fuerte según se acerca. Es solo visual (no cambia hacia dónde miras).
 */
@Mod.EventBusSubscriber(modid = TheStalker.MODID, value = Dist.CLIENT)
public class ClientShake {
    private static final double RADIO = 28.0D;      // desde esta distancia empieza a temblar
    private static final float GRADOS_MAX = 3.2F;   // inclinación máxima del temblor (cuando lo tienes encima)

    private static float intensidad;                // 0..1, suavizada para que no dé saltos

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        float objetivo = 0.0F;
        if (mc.level != null && mc.player != null && !mc.isPaused()) {
            double mejor = RADIO;
            for (LurkerEntity lurker : mc.level.getEntitiesOfClass(LurkerEntity.class,
                    mc.player.getBoundingBox().inflate(RADIO))) {
                if (lurker.isAlive() && lurker.getState() == LurkerEntity.CHARGING) {
                    mejor = Math.min(mejor, lurker.distanceTo(mc.player));
                }
            }
            if (mejor < RADIO) objetivo = 0.2F + 0.8F * (float) (1.0D - mejor / RADIO);
        }
        intensidad += (objetivo - intensidad) * 0.3F;
        if (intensidad < 0.01F) intensidad = 0.0F;
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        if (intensidad <= 0.0F) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float t = mc.level.getGameTime() + (float) event.getPartialTick();
        float a = intensidad * GRADOS_MAX;
        float paso = Mth.sin(t * 1.3F);   // sacudida al ritmo de las zancadas
        event.setPitch(event.getPitch() + a * (0.7F * paso + 0.4F * Mth.sin(t * 3.1F + 1.3F)));
        event.setYaw(event.getYaw() + a * 0.6F * Mth.sin(t * 2.3F + 0.7F));
        event.setRoll(event.getRoll() + a * 0.9F * Mth.sin(t * 1.7F + 2.1F));
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        intensidad = 0.0F;
    }
}
