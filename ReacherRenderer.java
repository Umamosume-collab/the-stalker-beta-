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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Dibuja la cabeza pálida, una silueta negra, y el brazo: dos tramos negros (con un codo) desde el hombro
 * hasta la muñeca, que se estira hacia el jugador, y la mano de dedos largos al final.
 */
public class ReacherRenderer extends EntityRenderer<ReacherEntity> {
    private static final ResourceLocation CABEZA =
            new ResourceLocation(TheStalker.MODID, "textures/entity/reacher_cabeza.png");
    private static final ResourceLocation MANO =
            new ResourceLocation(TheStalker.MODID, "textures/entity/reacher_mano.png");
    private static final ResourceLocation NEGRO =
            new ResourceLocation(TheStalker.MODID, "textures/entity/negro.png");

    private static final float CABEZA_ALTO = 0.78F;
    private static final float CABEZA_ANCHO = CABEZA_ALTO * 216F / 257F;
    private static final float CUERPO_ANCHO = 0.3F;
    private static final float MANO_ANCHO = ReacherEntity.LARGO_MANO;
    private static final float MANO_ALTO = MANO_ANCHO * 204F / 516F;
    private static final float GROSOR_HOMBRO = 0.13F;
    private static final float GROSOR_CODO = 0.10F;
    private static final float GROSOR_MUNECA = 0.075F;

    public ReacherRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(ReacherEntity e, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        float camaraYaw = entityRenderDispatcher.camera.getYRot();
        Vec3 pos = e.getPosition(partialTick);
        Vec3 camara = entityRenderDispatcher.camera.getPosition();
        int luz = LightTexture.pack(Math.max(LightTexture.block(light), 6), LightTexture.sky(light));
        float cuerpoAlto = (float) ReacherEntity.ALTURA_CABEZA - 0.3F;

        // Silueta negra y cabeza pálida (la cabeza más cerca de la cámara para que tape el cuerpo).
        billboard(pose, buffers, NEGRO, luz, camaraYaw, 0.0D, 0.0D, CUERPO_ANCHO, cuerpoAlto);
        billboard(pose, buffers, CABEZA, luz, camaraYaw, ReacherEntity.ALTURA_CABEZA - CABEZA_ALTO / 2.0D,
                0.01D, CABEZA_ANCHO, CABEZA_ALTO);

        Entity victima = e.level().getEntity(e.getVictimaId());
        if (victima != null) {
            Vec3 hombro = new Vec3(0.0D, ReacherEntity.ALTURA_CABEZA - 0.3D, 0.0D);
            Vec3 objetivo = victima.getPosition(partialTick)
                    .add(0.0D, victima.getBbHeight() * 0.7D, 0.0D).subtract(pos);
            Vec3 dir = objetivo.subtract(hombro);
            double distancia = dir.length();
            if (distancia > 0.05D) {
                dir = dir.scale(1.0D / distancia);
                float alcance = (float) Math.min(e.getAlcance() + ReacherEntity.VELOCIDAD * partialTick, distancia);
                Vec3 muneca = hombro.add(dir.scale(alcance));
                // El codo se hunde un poco: el brazo cuelga como en la imagen.
                Vec3 codo = hombro.add(dir.scale(alcance * 0.5D)).add(0.0D, -Math.min(0.5D, alcance * 0.08D), 0.0D);
                cinta(pose, buffers, luz, pos, camara, hombro, codo, GROSOR_HOMBRO, GROSOR_CODO);
                cinta(pose, buffers, luz, pos, camara, codo, muneca, GROSOR_CODO, GROSOR_MUNECA);
                mano(pose, buffers, luz, camaraYaw, muneca, dir);
            }
        }
        super.render(e, yaw, partialTick, pose, buffers, light);
    }

    /** Imagen plana mirando a la cámara; dy es la altura de su base y dz cuánto se adelanta hacia la cámara. */
    private void billboard(PoseStack pose, MultiBufferSource buffers, ResourceLocation textura, int luz,
                           float camaraYaw, double dy, double dz, float ancho, float alto) {
        pose.pushPose();
        pose.translate(0.0D, dy, 0.0D);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - camaraYaw));
        pose.translate(0.0D, 0.0D, dz); // +z local = hacia la cámara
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

    /** La mano: la muñeca en el punto dado y los dedos apuntando hacia donde apunta el brazo (visto desde la cámara). */
    private void mano(PoseStack pose, MultiBufferSource buffers, int luz, float camaraYaw, Vec3 muneca, Vec3 dir) {
        double rad = Math.toRadians(camaraYaw);
        double derechaX = -Math.cos(rad);
        double derechaZ = -Math.sin(rad); // hacia la derecha de la pantalla
        double lx = dir.x * derechaX + dir.z * derechaZ;
        double ly = dir.y;
        float angulo = (lx * lx + ly * ly > 0.03D) ? (float) Math.atan2(ly, lx) : (float) (-Math.PI / 2.0D);

        pose.pushPose();
        pose.translate(muneca.x, muneca.y, muneca.z);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - camaraYaw));
        pose.mulPose(Axis.ZP.rotation(angulo));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(MANO));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float y = MANO_ALTO / 2.0F;
        float x0 = -0.03F; // un poquito dentro del brazo para que no se vea el corte
        vertice(vc, m, n, x0, -y, 0.0F, 1.0F, luz);
        vertice(vc, m, n, MANO_ANCHO, -y, 1.0F, 1.0F, luz);
        vertice(vc, m, n, MANO_ANCHO, y, 1.0F, 0.0F, luz);
        vertice(vc, m, n, x0, y, 0.0F, 0.0F, luz);
        pose.popPose();
    }

    /** Un tramo del brazo: una tira negra que siempre se ve de lado desde la cámara. */
    private void cinta(PoseStack pose, MultiBufferSource buffers, int luz, Vec3 pos, Vec3 camara,
                       Vec3 a, Vec3 b, float grosorA, float grosorB) {
        Vec3 d = b.subtract(a);
        if (d.lengthSqr() < 1.0E-6D) return;
        Vec3 haciaMedio = a.add(b).scale(0.5D).add(pos).subtract(camara);
        Vec3 lado = d.cross(haciaMedio);
        if (lado.lengthSqr() < 1.0E-8D) return;
        lado = lado.normalize();

        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(NEGRO));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        Vec3 a1 = a.add(lado.scale(-grosorA / 2.0D));
        Vec3 a2 = a.add(lado.scale(grosorA / 2.0D));
        Vec3 b1 = b.add(lado.scale(-grosorB / 2.0D));
        Vec3 b2 = b.add(lado.scale(grosorB / 2.0D));
        vertice(vc, m, n, a1, 0.0F, 0.0F, luz);
        vertice(vc, m, n, a2, 1.0F, 0.0F, luz);
        vertice(vc, m, n, b2, 1.0F, 1.0F, luz);
        vertice(vc, m, n, b1, 0.0F, 1.0F, luz);
    }

    private static void vertice(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 p, float u, float v, int light) {
        vertice(vc, m, n, p.x, p.y, p.z, u, v, light);
    }

    private static void vertice(VertexConsumer vc, Matrix4f m, Matrix3f n,
                                float x, float y, float u, float v, int light) {
        vertice(vc, m, n, x, y, 0.0D, u, v, light);
    }

    private static void vertice(VertexConsumer vc, Matrix4f m, Matrix3f n,
                                double x, double y, double z, float u, float v, int light) {
        vc.vertex(m, (float) x, (float) y, (float) z).color(255, 255, 255, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(n, 0.0F, 1.0F, 0.0F).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(ReacherEntity entity) {
        return CABEZA;
    }
}
