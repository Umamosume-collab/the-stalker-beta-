package com.thestalker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Parte de pantalla de los retos: la ventana de error (vídeo en cuadros) con el texto, después el texto
 * y la cuenta atrás arriba, y la canción de fondo, que suena más rápida cuanto menos tiempo te queda.
 */
@Mod.EventBusSubscriber(modid = TheStalker.MODID, value = Dist.CLIENT)
public class ClientChallenge {
    private static final int CUADROS = 51;     // 51 cuadros a 10 por segundo = 5,1 s
    private static final int VIDEO_W = 560;
    private static final int VIDEO_H = 240;
    private static final ResourceLocation[] VIDEO = new ResourceLocation[CUADROS];
    static {
        for (int i = 0; i < CUADROS; i++) {
            VIDEO[i] = new ResourceLocation(TheStalker.MODID, String.format("textures/gui/error/f%02d.png", i));
        }
    }

    // Velocidad de la canción (tono 1,0 = normal, 2,0 = el doble de rápida).
    private static final float ACELERACION_RELATIVA = 0.7F; // lo que acelera según el % de tiempo gastado
    private static final float SEGUNDOS_URGENTE = 60.0F;    // en los últimos 60 s acelera hasta el máximo

    private static boolean activo;
    private static String texto = "";
    private static int popup;        // ticks que le quedan a la ventana de error
    private static int popupTotal;
    private static int restante;     // ticks que te quedan para conseguirlo (cuenta tras la ventana)
    private static int total;
    private static Cancion cancion;

    public static void start(String frase, int ticksPopup, int ticks) {
        parar();
        if (ticks <= 0) return;
        texto = frase;
        popup = popupTotal = ticksPopup;
        restante = total = ticks;
        activo = true;
        Minecraft.getInstance().getSoundManager()
                .play(SimpleSoundInstance.forUI(TheStalker.ERROR.get(), 1.0F, 1.0F));
    }

    public static void parar() {
        activo = false;
        if (cancion != null) {
            Minecraft.getInstance().getSoundManager().stop(cancion);
            cancion = null;
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !activo || Minecraft.getInstance().isPaused()) return;
        if (popup > 0) {
            if (--popup == 0) {
                cancion = new Cancion();
                Minecraft.getInstance().getSoundManager().play(cancion);
            }
            return;
        }
        if (restante > 0) restante--;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        parar();
    }

    private static float tonoActual() {
        float gastado = 1.0F - (total <= 0 ? 0.0F : (float) restante / total);
        float relativo = ACELERACION_RELATIVA * gastado * gastado;
        float segundos = restante / 20.0F;
        float urgente = (float) Math.pow(Mth.clamp(1.0F - segundos / SEGUNDOS_URGENTE, 0.0F, 1.0F), 1.2D);
        return 1.0F + Math.max(relativo, urgente);
    }

    /** La canción en bucle; cada tick actualiza su velocidad. */
    private static class Cancion extends AbstractTickableSoundInstance {
        Cancion() {
            super(TheStalker.RETO.get(), SoundSource.HOSTILE, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.9F;
            this.pitch = 1.0F;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override
        public void tick() {
            if (!activo) {
                stop();
                return;
            }
            this.pitch = tonoActual();
        }
    }

    // ------------------------------------------------------------- pantalla

    /** Se dibuja encima del juego (ver ClientSetup). */
    public static void render(GuiGraphics g, float partialTick, int ancho, int alto) {
        if (!activo) return;
        Minecraft mc = Minecraft.getInstance();
        if (popup > 0) {
            renderPopup(g, mc, partialTick, ancho, alto);
        } else {
            renderReloj(g, mc, partialTick, ancho, alto);
        }
    }

    private static void renderPopup(GuiGraphics g, Minecraft mc, float partialTick, int ancho, int alto) {
        float t = popupTotal - popup + partialTick;
        g.fill(0, 0, ancho, alto, 0xB0000000);

        int w = Math.min((int) (ancho * 0.62F), 640);
        int h = w * VIDEO_H / VIDEO_W;
        int dx = (int) (Math.sin(t * 3.7F) * 3.0F);
        int dy = (int) (Math.cos(t * 4.9F) * 3.0F);
        int x = (ancho - w) / 2 + dx;
        int y = (alto - h) / 2 - alto / 12 + dy;
        int cuadro = Mth.clamp((int) (t / 2.0F), 0, CUADROS - 1);
        g.blit(VIDEO[cuadro], x, y, w, h, 0.0F, 0.0F, VIDEO_W, VIDEO_H, VIDEO_W, VIDEO_H);

        // El texto del reto, parpadeando, debajo de la ventana.
        boolean visible = t < 10.0F || ((int) (t / 4.0F)) % 3 != 0;
        if (visible) texto(g, mc, texto, ancho / 2, y + h + alto / 14, 3.0F, 0xFFFF2A2A);
    }

    private static void renderReloj(GuiGraphics g, Minecraft mc, float partialTick, int ancho, int alto) {
        float segundos = Math.max(0.0F, (restante - partialTick) / 20.0F);
        int s = (int) Math.ceil(segundos);

        // Cuando queda poco, un destello rojo en pantalla cada vez más seguido.
        if (segundos < 30.0F) {
            float ritmo = 0.25F + (30.0F - segundos) / 30.0F * 0.9F;
            float latido = (float) (0.5D + 0.5D * Math.sin(mc.level == null ? 0 : (mc.level.getGameTime() + partialTick) * ritmo));
            int a = (int) (latido * 60.0F * (1.0F - segundos / 30.0F));
            if (a > 0) g.fill(0, 0, ancho, alto, (a << 24) | 0x00FF0000);
        }

        texto(g, mc, texto, ancho / 2, 14, 2.5F, 0xFFFF2A2A);
        boolean urgente = segundos < 30.0F;
        boolean parpadeo = urgente && ((int) (segundos * 4.0F)) % 2 == 0;
        int color = urgente ? (parpadeo ? 0xFFFF2A2A : 0xFFFFFFFF) : 0xFFE0E0E0;
        texto(g, mc, String.format("%d:%02d", s / 60, s % 60), ancho / 2, 14 + 30, 2.0F, color);
    }

    private static void texto(GuiGraphics g, Minecraft mc, String frase, int cx, int y, float escala, int color) {
        g.pose().pushPose();
        g.pose().scale(escala, escala, 1.0F);
        g.drawCenteredString(mc.font, frase, (int) (cx / escala), (int) (y / escala), color);
        g.pose().popPose();
    }
}
