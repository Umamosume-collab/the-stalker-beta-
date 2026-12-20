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
 * Imagen plana mirando a la cámara, asomando por detrás del alféizar: la cabeza con cuernos
 * o el delgado azulado (solo se le ve la cara y un poco de los brazos por la ventana).
 */
public class PeekerRenderer extends EntityRenderer<PeekerEntity> {
    private static final ResourceLocation CUERNOS =
            new ResourceLocation(TheStalker.MODID, "textures/entity/intruder_cabeza.png");
    private static final ResourceLocation DELGADO =
            new ResourceLocation(TheStalker.MODID, "textures/entity/delgado.png");

    // Cabeza con cuernos: el corte de abajo queda escondido tras el alféizar.
    private static final float C_ALTO = 1.6F;
    private static final float C_ANCHO = C_ALTO * 831F / 777F;
    private static final float C_BASE = -0.1F;

    // Delgado: la cara está al 70 % de la altura de la imagen; se coloca para que quede a 0,72 sobre el alféizar.
    private static final float D_ALTO = 2.6F;
    private static final float D_ANCHO = D_ALTO * 736F / 974F;
    private static final float D_BASE = 0.72F - 0.70F * D_ALTO;

    public PeekerRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(PeekerEntity entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        boolean delgado = entity.getVariante() == PeekerEntity.DELGADO;
        float alto = delgado ? D_ALTO : C_ALTO;
        float ancho = delgado ? D_ANCHO : C_ANCHO;
        float base = delgado ? D_BASE : C_BASE;
        // El delgado se ve siempre (su cara pálida azulada, como a la luz de la luna); lo otro es negro.
        int luz = delgado ? LightTexture.FULL_BRIGHT
                : LightTexture.pack(Math.max(LightTexture.block(light), 3), LightTexture.sky(light));
        int r = delgado ? 215 : 255;
        int g = delgado ? 225 : 255;

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - entityRenderDispatcher.camera.getYRot()));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(getTextureLocation(entity)));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float x = ancho / 2.0F;
        vertice(vc, m, n, -x, base, 0.0F, 1.0F, luz, r, g);
        vertice(vc, m, n, x, base, 1.0F, 1.0F, luz, r, g);
        vertice(vc, m, n, x, base + alto, 1.0F, 0.0F, luz, r, g);
        vertice(vc, m, n, -x, base + alto, 0.0F, 0.0F, luz, r, g);
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    private static void vertice(VertexConsumer vc, Matrix4f m, Matrix3f n,
                                float x, float y, float u, float v, int light, int r, int g) {
        vc.vertex(m, x, y, 0.0F).color(r, g, 255, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(n, 0.0F, 1.0F, 0.0F).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(PeekerEntity entity) {
        return entity.getVariante() == PeekerEntity.DELGADO ? DELGADO : CUERNOS;
    }
}
