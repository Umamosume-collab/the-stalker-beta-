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

/** Imagen plana que siempre mira a la cámara. */
public class VisitorRenderer extends EntityRenderer<VisitorEntity> {
    private static final ResourceLocation TEXTURA =
            new ResourceLocation(TheStalker.MODID, "textures/entity/visitor.png");

    private static final float BASE = -0.2F;   // un poco bajo tierra para que no se vea el corte de los pies
    private static final float ALTO = 3.6F;
    private static final float ANCHO = ALTO * 566F / 1100F;

    public VisitorRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(VisitorEntity entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - entityRenderDispatcher.camera.getYRot()));

        int luz = LightTexture.pack(Math.max(LightTexture.block(light), 3), LightTexture.sky(light));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(TEXTURA));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float x = ANCHO / 2.0F;
        vertice(vc, m, n, -x, BASE, 0.0F, 1.0F, luz);
        vertice(vc, m, n, x, BASE, 1.0F, 1.0F, luz);
        vertice(vc, m, n, x, BASE + ALTO, 1.0F, 0.0F, luz);
        vertice(vc, m, n, -x, BASE + ALTO, 0.0F, 0.0F, luz);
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
    public ResourceLocation getTextureLocation(VisitorEntity entity) {
        return TEXTURA;
    }
}
