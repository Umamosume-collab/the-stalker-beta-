package com.thestalker;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Cara a pantalla completa un momento y luego pantalla negra que se va desvaneciendo.
 * cara 0 = la del Lurker (sobre negro); cara 1 = la del Intruso (sobre un fogonazo blanco);
 * cara 2 = la máscara del Brazo (sobre negro).
 */
@Mod.EventBusSubscriber(modid = TheStalker.MODID, value = Dist.CLIENT)
public class ClientJumpscare {
    private static final ResourceLocation CARA_LURKER =
            new ResourceLocation(TheStalker.MODID, "textures/gui/jumpscare.png");
    private static final int LURKER_W = 560;
    private static final int LURKER_H = 628;
    private static final ResourceLocation CARA_INTRUSO =
            new ResourceLocation(TheStalker.MODID, "textures/gui/jumpscare_intruder.png");
    private static final int INTRUSO_W = 960;
    private static final int INTRUSO_H = 540;

    private static final ResourceLocation CARA_BRAZO =
            new ResourceLocation(TheStalker.MODID, "textures/gui/jumpscare_reacher.png");
    private static final int BRAZO_W = 432;
    private static final int BRAZO_H = 514;

    private static final int TICKS_CARA = 28;      // lo que dura la cara (1,4 s)
    private static final float TICKS_DESVANECER = 40.0F;

    private static int restante;
    private static int total;
    private static int cara;

    public static void start(int ticks, int tipoCara) {
        restante = total = ticks;
        cara = tipoCara;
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

    /** Se dibuja encima de todo (ver ClientSetup). */
    public static void render(GuiGraphics g, float partialTick, int ancho, int alto) {
        if (restante <= 0) return;
        float t = total - restante + partialTick;
        int temblor = 14;
        int dx = (int) (Math.sin(t * 3.7F) * temblor);
        int dy = (int) (Math.cos(t * 4.9F) * temblor);

        if (cara == 1 && t < TICKS_CARA) {
            g.fill(0, 0, ancho, alto, 0xFFFFFFFF);
            float zoom = 1.08F + t * 0.02F;
            int w = (int) (ancho * zoom);
            int h = (int) (alto * zoom);
            g.blit(CARA_INTRUSO, (ancho - w) / 2 + dx, (alto - h) / 2 + dy, w, h,
                    0.0F, 0.0F, INTRUSO_W, INTRUSO_H, INTRUSO_W, INTRUSO_H);
            return;
        }

        float opacidad = Math.min(1.0F, restante / TICKS_DESVANECER);
        g.fill(0, 0, ancho, alto, ((int) (opacidad * 255.0F) << 24));

        if ((cara == 0 || cara == 2) && t < TICKS_CARA) {
            ResourceLocation textura = cara == 2 ? CARA_BRAZO : CARA_LURKER;
            int tw = cara == 2 ? BRAZO_W : LURKER_W;
            int th = cara == 2 ? BRAZO_H : LURKER_H;
            float zoom = 1.05F + t * 0.025F;
            int h = (int) (alto * zoom);
            int w = (int) (h * (float) tw / th);
            RenderSystem.enableBlend();
            g.blit(textura, (ancho - w) / 2 + dx, (alto - h) / 2 + dy, w, h,
                    0.0F, 0.0F, tw, th, tw, th);
            RenderSystem.disableBlend();
        }
    }
}
