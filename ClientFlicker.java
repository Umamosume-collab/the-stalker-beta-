package com.thestalker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** La vista se va a negro a destellos, cada vez más seguidos, hasta quedarse negra y volver. */
@Mod.EventBusSubscriber(modid = TheStalker.MODID, value = Dist.CLIENT)
public class ClientFlicker {
    private static final float FIN_PARPADEO = 40.0F;   // hasta aquí, destellos
    private static final float FIN_NEGRO = 58.0F;      // hasta aquí, negro del todo
    private static final float DESVANECER = 12.0F;     // al final, vuelve la vista
    private static final float DURACION_NORMAL = 70.0F; // con otra duración, todo se acelera o se alarga a escala

    private static int restante;
    private static int total;

    public static void start(int ticks) {
        restante = total = ticks;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || restante <= 0 || Minecraft.getInstance().isPaused()) return;
        restante--;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        restante = 0;
    }

    public static void render(GuiGraphics g, float partialTick, int ancho, int alto) {
        if (restante <= 0) return;
        float escala = DURACION_NORMAL / total;
        float t = (total - restante + partialTick) * escala;
        float opacidad;
        if (t < FIN_PARPADEO) {
            int periodo = Math.max(4, 9 - (int) (t / 8.0F)); // los destellos se aceleran
            opacidad = (((int) t) % periodo) < 3 ? 0.95F : 0.0F;
        } else if (t < FIN_NEGRO) {
            opacidad = 1.0F;
        } else {
            opacidad = Math.max(0.0F, Math.min(1.0F, restante * escala / DESVANECER));
        }
        if (opacidad > 0.0F) g.fill(0, 0, ancho, alto, ((int) (opacidad * 255.0F) << 24));
    }
}
