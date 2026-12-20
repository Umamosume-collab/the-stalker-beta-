package com.thestalker;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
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
 * La cabeza con cuernos o el delgado azulado, asomados a una ventana, fuera, de noche.
 * No hacen nada: se quedan mirando.
 * Si te pones justo delante de la ventana, la vista parpadea en negro y desaparece.
 */
public class PeekerEntity extends Monster {
    public static final int CUERNOS = 0;
    public static final int DELGADO = 1;

    private static final EntityDataAccessor<Integer> VARIANTE =
            SynchedEntityData.defineId(PeekerEntity.class, EntityDataSerializers.INT);

    private static final int VIDA_MAX = 20 * 180;          // si nadie se acerca, se va a los 3 min
    private static final double RANGO_ENFRENTE = 2.6D;     // "justo delante de la ventana"
    private static final int TICKS_PARPADEO = 40;          // lo que dura el parpadeo en pantalla
    private static final int TICKS_HASTA_DESAPARECER = 26; // desaparece con la pantalla en negro

    private BlockPos ventana;   // el cristal (el más bajo) donde se asoma; null si salió de un huevo
    private int edad;
    private int desaparecerEn = -1;

    public PeekerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        noPhysics = true;
        entityData.set(VARIANTE, random.nextInt(2)); // con huevo sale una al azar
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(VARIANTE, CUERNOS);
    }

    public int getVariante() {
        return entityData.get(VARIANTE);
    }

    public void setVariante(int variante) {
        entityData.set(VARIANTE, variante);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }

    public void setVentana(BlockPos pos) {
        ventana = pos;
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
        // Si salió sola: solo de noche y mientras la ventana siga ahí.
        if (ventana != null && (!level().isNight() || !PeekerSpawner.esCristal(level().getBlockState(ventana)))) {
            discard();
            return;
        }
        for (Player p : level().players()) {
            if (!p.isSpectator() && estaEnfrente(p)) {
                empezarAParpadear();
                return;
            }
        }
    }

    private boolean estaEnfrente(Player p) {
        double dx = p.getX() - getX();
        double dz = p.getZ() - getZ();
        return dx * dx + dz * dz <= RANGO_ENFRENTE * RANGO_ENFRENTE
                && Math.abs(p.getEyeY() - (getY() + 1.0D)) <= 2.5D;
    }

    private void empezarAParpadear() {
        for (ServerPlayer p : ((ServerLevel) level()).players()) {
            if (distanceToSqr(p) <= 100.0D) Network.sendFlicker(p, TICKS_PARPADEO);
        }
        desaparecerEn = TICKS_HASTA_DESAPARECER;
    }

    private void desvanecer() {
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.8D, getZ(),
                    20, 0.3D, 0.6D, 0.3D, 0.01D);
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
        return getBoundingBox().inflate(1.5D, 2.0D, 1.5D);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Variante", getVariante());
        if (ventana != null) tag.putLong("Ventana", ventana.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Variante")) setVariante(tag.getInt("Variante"));
        if (tag.contains("Ventana")) ventana = BlockPos.of(tag.getLong("Ventana"));
    }
}
