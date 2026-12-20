package com.thestalker;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Se asoma por detrás de una esquina y va estirando un brazo larguísimo hacia ti, poco a poco.
 * Si el brazo te alcanza: susto y mueres. Si corres o pasas por una puerta, desaparece.
 * Mientras está (y un rato después) suena su canción en tu cliente (ver ClientArm).
 */
public class ReacherEntity extends Monster {
    /** Lo que avanza el brazo por tick (0,03 = 0,6 bloques por segundo). */
    public static final float VELOCIDAD = 0.03F;
    /** Cuánto brazo hay ya fuera al aparecer (como en la imagen: ya asoma). */
    public static final float ALCANCE_INICIAL = 1.4F;
    /** Altura de la cabeza sobre los pies y largo del dibujo de la mano (también lo usa el render). */
    public static final double ALTURA_CABEZA = 1.55D;
    public static final float LARGO_MANO = 0.95F;

    private static final int VIDA_MAX = 20 * 150;          // si no te alcanza ni te asustas, se va a los 2,5 min
    private static final double DISTANCIA_MAX = 30.0D;     // si te alejas tanto, se va
    private static final int TICKS_JUMPSCARE = 40;
    private static final int TICKS_HASTA_MATAR = 24;       // lo que dura la cara antes de morir

    private static final EntityDataAccessor<Float> ALCANCE =
            SynchedEntityData.defineId(ReacherEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> VICTIMA =
            SynchedEntityData.defineId(ReacherEntity.class, EntityDataSerializers.INT);

    private UUID victima;
    private int edad;
    private int matarEn = -1;
    private int paqueteFinal = 2; // 2 = la canción sigue un rato; 0 = para ya (si mueres)

    public ReacherEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ALCANCE, ALCANCE_INICIAL);
        entityData.define(VICTIMA, -1);
    }

    public float getAlcance() {
        return entityData.get(ALCANCE);
    }

    public int getVictimaId() {
        return entityData.get(VICTIMA);
    }

    /** A quién persigue el brazo. También le avisa de que empiece la canción. */
    public void preparar(ServerPlayer jugador) {
        victima = jugador.getUUID();
        entityData.set(VICTIMA, jugador.getId());
        Network.sendBrazo(jugador, 1, getX(), getY() + ALTURA_CABEZA, getZ());
    }

    private ServerPlayer victimaConectada() {
        if (victima == null || !(level() instanceof ServerLevel server)) return null;
        Player p = server.getPlayerByUUID(victima);
        return p instanceof ServerPlayer sp ? sp : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) return;

        ServerPlayer jugador = victimaConectada();
        if (matarEn >= 0) {
            if (--matarEn == 0) {
                paqueteFinal = 0; // al morir, la canción para ya
                if (jugador != null && jugador.isAlive()) jugador.kill();
                discard();
            }
            return;
        }
        if (jugador != null && (!jugador.isAlive() || jugador.isSpectator())) paqueteFinal = 0;
        if (jugador == null || !jugador.isAlive() || jugador.level() != level()
                || jugador.isSpectator() || ++edad > VIDA_MAX) {
            discard();
            return;
        }
        // Escapar: correr o estar pasando por una puerta.
        if (jugador.isSprinting() || enPuerta(jugador)) {
            irse();
            return;
        }

        Vec3 hombro = position().add(0.0D, ALTURA_CABEZA - 0.3D, 0.0D);
        Vec3 pecho = jugador.position().add(0.0D, jugador.getBbHeight() * 0.7D, 0.0D);
        double distancia = hombro.distanceTo(pecho);
        if (distancia > DISTANCIA_MAX) {
            irse();
            return;
        }
        float alcance = getAlcance() + VELOCIDAD;
        entityData.set(ALCANCE, alcance);
        if (distancia <= alcance + LARGO_MANO * 0.8D) atrapar(jugador);
    }

    private void atrapar(ServerPlayer jugador) {
        matarEn = TICKS_HASTA_MATAR;
        Network.sendJumpscare(jugador, TICKS_JUMPSCARE, 2);
        level().playSound(null, jugador.getX(), jugador.getY(), jugador.getZ(),
                SoundEvents.ENDERMAN_SCREAM, SoundSource.HOSTILE, 2.0F, 0.5F);
        level().playSound(null, jugador.getX(), jugador.getY(), jugador.getZ(),
                SoundEvents.GHAST_SCREAM, SoundSource.HOSTILE, 2.0F, 0.6F);
    }

    private void irse() {
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + ALTURA_CABEZA, getZ(),
                    20, 0.3D, 0.3D, 0.3D, 0.01D);
        }
        playSound(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.5F);
        discard();
    }

    /** Se está pasando por una puerta (o una valla con puerta) si sus pies o su cabeza están en ella. */
    private static boolean enPuerta(ServerPlayer jugador) {
        return esPuerta(jugador.level().getBlockState(jugador.blockPosition()))
                || esPuerta(jugador.level().getBlockState(jugador.blockPosition().above()));
    }

    public static boolean esPuerta(BlockState state) {
        return state.is(BlockTags.DOORS) || state.is(BlockTags.FENCE_GATES);
    }

    /** Sea por lo que sea que desaparezca, el jugador recibe el aviso para la canción. */
    @Override
    public void remove(Entity.RemovalReason reason) {
        if (!level().isClientSide) {
            ServerPlayer jugador = victimaConectada();
            if (jugador != null) {
                Network.sendBrazo(jugador, paqueteFinal, getX(), getY() + ALTURA_CABEZA, getZ());
            }
        }
        super.remove(reason);
    }

    @Override
    public boolean shouldBeSaved() {
        return false; // no tiene sentido guardarlo en el mundo
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
        return super.isInvulnerableTo(source);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(20.0D); // el brazo llega lejos: que no desaparezca al mirar a un lado
    }
}
