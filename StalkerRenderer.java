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

/** Dibuja el mob como una imagen plana que siempre mira a la cámara. */
public class StalkerRenderer extends EntityRenderer<StalkerEntity> {
    private static final ResourceLocation ALZADO =
            new ResourceLocation(TheStalker.MODID, "textures/entity/stalker_alzado.png");
    private static final ResourceLocation GOLPE =
            new ResourceLocation(TheStalker.MODID, "textures/entity/stalker_golpe.png");

    private static final float ALTO = 2.6F;
    private static final float ANCHO = ALTO * 1440.0F / 1109.0F;

    public StalkerRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.5F;
    }

    @Override
    public void render(StalkerEntity entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - entityRenderDispatcher.camera.getYRot()));
        if (entity.getFrame() == 1) pose.scale(1.12F, 1.06F, 1.0F); // embestida del golpe
        if (entity.hurtTime > 0) pose.translate((entity.tickCount % 2) * 0.08F - 0.04F, 0.0F, 0.0F);

        // Luz mínima para que se distinga un poco en la oscuridad.
        int luz = LightTexture.pack(Math.max(LightTexture.block(light), 6), LightTexture.sky(light));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity)));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float x = ANCHO / 2.0F;
        vertice(vc, m, n, -x, 0.0F, 0.0F, 1.0F, luz);
        vertice(vc, m, n, x, 0.0F, 1.0F, 1.0F, luz);
        vertice(vc, m, n, x, ALTO, 1.0F, 0.0F, luz);
        vertice(vc, m, n, -x, ALTO, 0.0F, 0.0F, luz);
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
    public ResourceLocation getTextureLocation(StalkerEntity entity) {
        return entity.getFrame() == 1 ? GOLPE : ALZADO;
    }
}
