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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Dibuja la mano (sube y se arrastra por la cama) y después la cabeza que se asoma. */
public class IntruderRenderer extends EntityRenderer<IntruderEntity> {
    private static final ResourceLocation MANO =
            new ResourceLocation(TheStalker.MODID, "textures/entity/intruder_mano.png");
    private static final ResourceLocation CABEZA =
            new ResourceLocation(TheStalker.MODID, "textures/entity/intruder_cabeza.png");

    private static final float ALTURA_COLCHON = 0.5625F;

    private static final float MANO_ALTO = 0.9F;
    private static final float MANO_ANCHO = MANO_ALTO * 1052F / 788F;
    private static final float ARRASTRE = 1.35F;       // cuánto avanza la mano hacia ti (bloques)

    private static final float CABEZA_ALTO = 1.9F;
    private static final float CABEZA_ANCHO = CABEZA_ALTO * 831F / 777F;
    private static final float CABEZA_ESCONDIDA = -1.5F; // altura de la base al empezar (bajo la cama)
    private static final float CABEZA_ASOMADA = 0.6F;    // altura de la base cuando se asoma

    public IntruderRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    private static float suave(float k) {
        k = Mth.clamp(k, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    @Override
    public void render(IntruderEntity e, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        float t = Math.min(e.getTiempo() + partialTick, IntruderEntity.T_SUSTO);
        BlockPos pie = e.getPie();
        Direction dir = e.getHaciaCabecera();
        int luz = LightTexture.pack(Math.max(LightTexture.block(light), 5), LightTexture.sky(light));

        if (t < IntruderEntity.T_MANO_BAJA) {
            float hy;
            float avance;
            if (t < IntruderEntity.T_MANO_SUBE) {
                hy = -1.0F + suave(t / IntruderEntity.T_MANO_SUBE);
                avance = 0.0F;
            } else if (t < IntruderEntity.T_ARRASTRE_FIN) {
                hy = 0.02F * Mth.sin(t * 1.7F);
                avance = ARRASTRE * suave((t - IntruderEntity.T_MANO_SUBE)
                        / (float) (IntruderEntity.T_ARRASTRE_FIN - IntruderEntity.T_MANO_SUBE));
            } else {
                hy = -(t - IntruderEntity.T_ARRASTRE_FIN)
                        / (float) (IntruderEntity.T_MANO_BAJA - IntruderEntity.T_ARRASTRE_FIN);
                avance = ARRASTRE;
            }
            double x = pie.getX() + 0.5D + dir.getStepX() * avance;
            double y = pie.getY() + ALTURA_COLCHON + hy;
            double z = pie.getZ() + 0.5D + dir.getStepZ() * avance;
            dibujar(pose, buffers, MANO, luz, x - e.getX(), y - e.getY(), z - e.getZ(), MANO_ANCHO, MANO_ALTO);
        }

        if (t >= IntruderEntity.T_MANO_BAJA) {
            float k = (t - IntruderEntity.T_MANO_BAJA)
                    / (float) (IntruderEntity.T_CABEZA_SUBE - IntruderEntity.T_MANO_BAJA);
            float base = Mth.lerp(suave(k), CABEZA_ESCONDIDA, CABEZA_ASOMADA);
            float temblor = t > IntruderEntity.T_CABEZA_SUBE ? Mth.sin(t * 9.0F) * 0.015F : 0.0F;
            dibujar(pose, buffers, CABEZA, luz, temblor, base, 0.0D, CABEZA_ANCHO, CABEZA_ALTO);
        }
        super.render(e, yaw, partialTick, pose, buffers, light);
    }

    /** Imagen plana mirando a la cámara; (dx, dy, dz) es el centro de su base respecto al mob. */
    private void dibujar(PoseStack pose, MultiBufferSource buffers, ResourceLocation textura, int luz,
                         double dx, double dy, double dz, float ancho, float alto) {
        pose.pushPose();
        pose.translate(dx, dy, dz);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - entityRenderDispatcher.camera.getYRot()));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(textura));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float x = ancho / 2.0F;
        vertice(vc, m, n, -x, 0.0F, 0.0F, 1.0F, luz);
        vertice(vc, m, n, x, 0.0F, 1.0F, 1.0F, luz);
        vertice(vc, m, n, x, alto, 1.0F, 0.0F, luz);
        vertice(vc, m, n, -x, alto, 0.0F, 0.0F, luz);
        pose.popPose();
    }

    private static void vertice(VertexConsumer vc, Matrix4f m, Matrix3f n,
                                float x, float y, float u, float v, int light) {
        vc.vertex(m, x, y, 0.0F).color(255, 255, 255, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(n, 0.0F, 1.0F, 0.0F).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(IntruderEntity entity) {
        return CABEZA;
    }
}
