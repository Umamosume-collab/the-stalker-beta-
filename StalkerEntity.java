package com.thestalker;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

public class StalkerEntity extends Monster {
    /** 0 = mano alzada, 1 = golpe contra el cristal. */
    private static final EntityDataAccessor<Integer> FRAME =
            SynchedEntityData.defineId(StalkerEntity.class, EntityDataSerializers.INT);

    /** true si apareció solo: se marcha después de atacar. Los de huevo se quedan. */
    private boolean natural;
    private int ticksParaIrse = -1;
    private int edadNatural;

    public StalkerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new BreakWindowGoal(this));
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 24.0F));
        goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.8D));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(FRAME, 0);
    }

    public int getFrame() {
        return entityData.get(FRAME);
    }

    public void setFrame(int frame) {
        entityData.set(FRAME, frame);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
        return 1.6F;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return natural && distance > 64.0D * 64.0D;
    }

    public void setNatural() {
        natural = true;
    }

    /** Lo llama la IA al romper una ventana. */
    public void ventanaRota() {
        if (natural) ticksParaIrse = 200; // desaparece cuando acaba la niebla
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || !natural) return;
        if (ticksParaIrse > 0) ticksParaIrse--;
        // También se va al amanecer o si pasa 2 minutos sin romper nada.
        if (ticksParaIrse == 0 || level().isDay() || ++edadNatural > 2400) discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Natural", natural);
        tag.putInt("TicksParaIrse", ticksParaIrse);
        tag.putInt("EdadNatural", edadNatural);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        natural = tag.getBoolean("Natural");
        ticksParaIrse = natural && tag.contains("TicksParaIrse") ? tag.getInt("TicksParaIrse") : -1;
        edadNatural = tag.getInt("EdadNatural");
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.5D, 0.5D, 1.5D);
    }
}
