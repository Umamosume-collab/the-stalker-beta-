package com.thestalker;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Silueta quieta que aparece fuera de una ventana o puerta de tu casa.
 * Al acercarte suenan susurros; si te quedas cerca un buen rato te parpadea la vista y desaparece.
 */
public class VisitorEntity extends Monster {
    private static final int VIDA_MAX = 20 * 240;          // si nadie se acerca, se va a los 4 min
    private static final double RANGO_SUSURROS = 14.0D;    // desde aquí empiezan los susurros
    private static final double RANGO_CERCA = 8.0D;        // "cerca" para el temporizador
    private static final int TIEMPO_CERCA = 20 * 60;       // tiempo cerca antes del parpadeo (60 s)
    private static final int DURACION_SUSURRO = 100;       // el audio dura 5 s
    private static final int TICKS_PARPADEO = 70;          // lo que dura el parpadeo en pantalla
    private static final int TICKS_HASTA_DESAPARECER = 50; // desaparece cuando la pantalla está negra

    private int edad;
    private int enfriamiento;
    private int cerca;
    private int desaparecerEn = -1;

    public VisitorEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setNoAi(true); // se queda quieto donde aparece
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) return;

        if (desaparecerEn >= 0) {
            if (--desaparecerEn == 0) desvanecer();
            return;
        }
        if (++edad > VIDA_MAX) {
            desvanecer();
            return;
        }
        Player jugador = level().getNearestPlayer(this, 40.0D);
        if (jugador == null) return;

        double distancia = distanceTo(jugador);
        if (enfriamiento > 0) {
            enfriamiento--;
        } else if (distancia <= RANGO_SUSURROS) {
            susurrar();
            enfriamiento = DURACION_SUSURRO - 10; // los susurros se solapan un poco
        }

        if (distancia <= RANGO_CERCA) {
            cerca++;
        } else if (cerca > 0) {
            cerca--;
        }
        if (cerca >= TIEMPO_CERCA) empezarAParpadear();
    }

    private void susurrar() {
        level().playSound(null, getX(), getY() + 1.6D, getZ(), TheStalker.SUSURROS.get(),
                SoundSource.AMBIENT, 1.6F, 0.9F + random.nextFloat() * 0.2F);
    }

    private void empezarAParpadear() {
        for (ServerPlayer p : ((ServerLevel) level()).players()) {
            if (distanceToSqr(p) <= RANGO_SUSURROS * RANGO_SUSURROS) {
                Network.sendFlicker(p, TICKS_PARPADEO);
            }
        }
        desaparecerEn = TICKS_HASTA_DESAPARECER;
    }

    private void desvanecer() {
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.5D, getZ(),
                    25, 0.3D, 1.2D, 0.3D, 0.01D);
        }
        playSound(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.5F);
        discard();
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
        return getBoundingBox().inflate(1.5D, 0.5D, 1.5D);
    }
}
