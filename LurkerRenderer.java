package com.thestalker;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Imagen plana que siempre mira a la cámara.
 * Escondido: imagen 1 (asomando la cabeza). Corriendo: imagen 2 con 4 frames de carrera.
 */
public class LurkerRenderer extends EntityRenderer<LurkerEntity> {
    private static final ResourceLocation PEEK =
            new ResourceLocation(TheStalker.MODID, "textures/entity/lurker_peek.png");
    private static final ResourceLocation[] RUN = new ResourceLocation[4];

    static {
        for (int i = 0; i < RUN.length; i++) {
            RUN[i] = new ResourceLocation(TheStalker.MODID, "textures/entity/lurker_run_" + i + ".png");
        }
    }

    private static final int TICKS_POR_FRAME = 2;

    private static final float RUN_ALTO = 3.3F;
    private static final float RUN_ANCHO = RUN_ALTO * 461F / 721F;

    private static final float PEEK_ALTO = 2.9F;
    private static final float PEEK_ANCHO = PEEK_ALTO * 185F / 405F;
    /** Distancia desde el borde izquierdo hasta el centro del cuerpo: eso queda detrás del tronco. */
    private static final float PEEK_ANCLA = PEEK_ALTO / 405F * 22.31F;

    public LurkerRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(LurkerEntity entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        boolean oculto = entity.getState() == LurkerEntity.HIDDEN;
        shadowRadius = oculto ? 0.0F : 0.4F;
        float alto = oculto ? PEEK_ALTO : RUN_ALTO;
        float ancho = oculto ? PEEK_ANCHO : RUN_ANCHO;
        float izq = oculto ? -PEEK_ANCLA : -ancho / 2.0F;

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - entityRenderDispatcher.camera.getYRot()));

        int luz = LightTexture.pack(Math.max(LightTexture.block(light), 4), LightTexture.sky(light));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity)));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        vertice(vc, m, n, izq, 0.0F, 0.0F, 1.0F, luz);
        vertice(vc, m, n, izq + ancho, 0.0F, 1.0F, 1.0F, luz);
        vertice(vc, m, n, izq + ancho, alto, 1.0F, 0.0F, luz);
        vertice(vc, m, n, izq, alto, 0.0F, 0.0F, luz);
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    private static void vertice(VertexConsumer vc, Matrix4f m, Matrix3f n,
                                float x, float y, float u, float v, int light) {
        vc.vertex(m, x, y, 0.0F).color(255, 255, 255, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(n, 0.0F, 1.0F, 0.0F).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(LurkerEntity entity) {
        if (entity.getState() == LurkerEntity.HIDDEN) return PEEK;
        return RUN[(entity.tickCount / TICKS_POR_FRAME) % RUN.length];
    }
}
