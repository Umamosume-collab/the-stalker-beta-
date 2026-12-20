package com.thestalker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TheStalker.MODID, value = Dist.CLIENT)
public class ClientFog {
    private static final float DISTANCIA = 10.0F; // hasta dónde se ve (bloques)
    private static final float TRANSICION = 20.0F; // ticks para aparecer y desaparecer

    private static int restante;
    private static int total;
    private static SoundInstance cancion;

    public static void start(int ticks) {
        // Si ya está activa, no reinicia la canción a medias.
        if (restante > 0) return;
        restante = total = ticks;
        cancion = new SimpleSoundInstance(TheStalker.CANCION.get().getLocation(), SoundSource.HOSTILE,
                1.0F, 1.0F, SoundInstance.createUnseededRandom(), false, 0,
                SoundInstance.Attenuation.NONE, 0.0D, 0.0D, 0.0D, true);
        Minecraft.getInstance().getMusicManager().stopPlaying();
        Minecraft.getInstance().getSoundManager().play(cancion);
    }

    private static void stop() {
        restante = 0;
        if (cancion != null) Minecraft.getInstance().getSoundManager().stop(cancion);
        cancion = null;
    }

    private static float fuerza() {
        float pasado = total - restante;
        return Mth.clamp(Math.min(pasado, restante) / TRANSICION, 0.0F, 1.0F);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || restante <= 0 || mc.isPaused()) return;
        mc.getMusicManager().stopPlaying();
        if (--restante == 0) stop();
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (restante <= 0 || event.getType() != FogType.NONE) return;
        float f = fuerza();
        event.setNearPlaneDistance(Mth.lerp(f, event.getNearPlaneDistance(), 0.0F));
        event.setFarPlaneDistance(Mth.lerp(f, event.getFarPlaneDistance(), DISTANCIA));
        event.setCanceled(true); // necesario para que Forge aplique los cambios
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (restante <= 0) return;
        float f = fuerza();
        event.setRed(Mth.lerp(f, event.getRed(), 0.22F));
        event.setGreen(Mth.lerp(f, event.getGreen(), 0.23F));
        event.setBlue(Mth.lerp(f, event.getBlue(), 0.25F));
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        stop();
    }
}
