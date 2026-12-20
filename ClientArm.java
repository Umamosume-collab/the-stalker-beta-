package com.thestalker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * La canción del Brazo. Suena en bucle mientras está el Brazo y sigue sonando cuando desaparece.
 * Después de que desaparezca, se apaga (con un fundido) en cuanto te das la vuelta a mirar
 * hacia donde estaba, o 30 segundos después si no lo haces.
 */
@Mod.EventBusSubscriber(modid = TheStalker.MODID, value = Dist.CLIENT)
public class ClientArm {
    private static final int TICKS_COLA = 20 * 30;       // 30 s tras desaparecer
    private static final double MIRA_OTRO_LADO = 0.3D;   // coseno: más de ~72° apartado = estás de espaldas/de lado
    private static final double MIRA_AHI = 0.8D;         // coseno: a menos de ~37° = estás mirando hacia allí
    private static final float FUNDIDO = 0.04F;          // volumen que baja por tick al apagarse (~1 s)

    private static int fase;               // 0 = nada, 1 = el Brazo está, 2 = ya desapareció
    private static Vec3 ultima = Vec3.ZERO; // dónde estaba la cabeza al desaparecer
    private static int ticksCola;
    private static boolean miroOtroLado;   // desde que desapareció, ya has apartado la vista
    private static Cancion cancion;

    /** 1 = empieza, 2 = desapareció en (x,y,z), 0 = para ya (por ejemplo, si mueres). */
    public static void recibir(int accion, double x, double y, double z) {
        switch (accion) {
            case 1 -> empezar();
            case 2 -> desaparecido(new Vec3(x, y, z));
            default -> pararYa();
        }
    }

    private static void empezar() {
        fase = 1;
        if (cancion == null || cancion.isStopped() || cancion.apagando) {
            if (cancion != null) Minecraft.getInstance().getSoundManager().stop(cancion);
            cancion = new Cancion();
            Minecraft.getInstance().getSoundManager().play(cancion);
        }
    }

    private static void desaparecido(Vec3 donde) {
        if (cancion == null || cancion.isStopped()) {
            fase = 0;
            return;
        }
        fase = 2;
        ultima = donde;
        ticksCola = 0;
        miroOtroLado = false;
    }

    private static void apagar() {
        fase = 0;
        if (cancion != null) cancion.apagando = true;
    }

    private static void pararYa() {
        fase = 0;
        if (cancion != null) {
            Minecraft.getInstance().getSoundManager().stop(cancion);
            cancion = null;
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (cancion != null && cancion.isStopped()) cancion = null;
        Minecraft mc = Minecraft.getInstance();
        if (fase != 2 || mc.player == null || mc.isPaused()) return;

        if (++ticksCola >= TICKS_COLA) {
            apagar();
            return;
        }
        Vec3 haciaAlli = ultima.subtract(mc.player.getEyePosition());
        double largo = haciaAlli.length();
        if (largo < 0.01D) return;
        double cos = mc.player.getViewVector(1.0F).dot(haciaAlli) / largo;
        if (cos < MIRA_OTRO_LADO) {
            miroOtroLado = true;
        } else if (cos > MIRA_AHI && miroOtroLado) {
            apagar(); // te has dado la vuelta y has mirado: ya no hay nada
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        pararYa();
    }

    /** La canción en bucle; al apagarse baja el volumen poco a poco hasta pararse. */
    private static class Cancion extends AbstractTickableSoundInstance {
        boolean apagando;

        Cancion() {
            super(TheStalker.BRAZO.get(), SoundSource.HOSTILE, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 1.0F;
            this.pitch = 1.0F;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override
        public void tick() {
            if (apagando) {
                this.volume -= FUNDIDO;
                if (this.volume <= 0.0F) stop();
            }
        }
    }
}
