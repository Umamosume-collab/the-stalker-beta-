package com.thestalker;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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
 * Aparece mientras duermes. Primero sube una mano por los pies de la cama y la arrastra hacia ti,
 * luego asoma la cabeza, y al final te da un susto, te quita 3 corazones y te levanta de la cama.
 * Toda la secuencia dura menos de lo que hace falta para que Minecraft pase la noche (100 ticks),
 * así que cuando te levantas sigue siendo de noche.
 */
public class IntruderEntity extends Monster {
    // Momentos de la secuencia, en ticks (20 ticks = 1 segundo).
    public static final int T_MANO_SUBE = 14;      // la mano sube desde el colchón
    public static final int T_ARRASTRE_FIN = 44;   // la mano se arrastra por la cama hacia ti
    public static final int T_MANO_BAJA = 50;      // la mano se esconde
    public static final int T_CABEZA_SUBE = 70;    // la cabeza se asoma por los pies de la cama
    public static final int T_SUSTO = 76;          // jumpscare

    private static final float CORAZONES = 3.0F;
    private static final int TICKS_JUMPSCARE = 70;

    private static final EntityDataAccessor<Integer> TIEMPO =
            SynchedEntityData.defineId(IntruderEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> PIE =
            SynchedEntityData.defineId(IntruderEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Direction> HACIA_CABECERA =
            SynchedEntityData.defineId(IntruderEntity.class, EntityDataSerializers.DIRECTION);

    private UUID victima;
    private int tiempo;

    public IntruderEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(TIEMPO, 0);
        entityData.define(PIE, BlockPos.ZERO);
        entityData.define(HACIA_CABECERA, Direction.NORTH);
    }

    /** pie = bloque de la cama donde van los pies; haciaCabecera = hacia dónde está la almohada. */
    public void preparar(UUID jugador, BlockPos pie, Direction haciaCabecera) {
        victima = jugador;
        entityData.set(PIE, pie);
        entityData.set(HACIA_CABECERA, haciaCabecera);
    }

    public int getTiempo() {
        return entityData.get(TIEMPO);
    }

    public BlockPos getPie() {
        return entityData.get(PIE);
    }

    public Direction getHaciaCabecera() {
        return entityData.get(HACIA_CABECERA);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;

        Player p = victima == null ? null : level().getPlayerByUUID(victima);
        if (!(p instanceof ServerPlayer jugador) || !jugador.isSleeping()) {
            discard(); // te levantaste antes de tiempo
            return;
        }
        tiempo++;
        entityData.set(TIEMPO, tiempo);
        sonidos();
        if (tiempo >= T_SUSTO) asustar(jugador);
    }

    private void sonidos() {
        BlockPos pie = getPie();
        if (tiempo == 1) {
            level().playSound(null, pie, SoundEvents.ENDERMAN_AMBIENT, SoundSource.HOSTILE, 1.5F, 0.3F);
        }
        if (tiempo > T_MANO_SUBE && tiempo < T_ARRASTRE_FIN && tiempo % 5 == 0) {
            level().playSound(null, pie, SoundEvents.WOOL_STEP, SoundSource.HOSTILE, 1.4F, 0.5F);
        }
        if (tiempo == T_MANO_BAJA) {
            level().playSound(null, blockPosition(), SoundEvents.ENDERMAN_STARE, SoundSource.HOSTILE, 1.0F, 0.5F);
        }
    }

    private void asustar(ServerPlayer jugador) {
        Network.sendJumpscare(jugador, TICKS_JUMPSCARE, 1);
        jugador.stopSleepInBed(true, true); // te levanta de la cama; sigue siendo de noche
        Heridas.quitar(jugador, this, CORAZONES);
        level().playSound(null, jugador.getX(), jugador.getY(), jugador.getZ(),
                SoundEvents.ENDERMAN_SCREAM, SoundSource.HOSTILE, 2.0F, 0.5F);
        level().playSound(null, jugador.getX(), jugador.getY(), jugador.getZ(),
                SoundEvents.GHAST_SCREAM, SoundSource.HOSTILE, 2.0F, 0.6F);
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
        return getBoundingBox().inflate(4.0D, 3.0D, 4.0D);
    }
}
