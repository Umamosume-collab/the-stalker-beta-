package com.thestalker;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Se esconde detrás de un árbol, dice "come here" y, cuando te acercas, sale corriendo
 * hacia ti. Al alcanzarte te da un jumpscare y te deja sin vista unos segundos.
 */
public class LurkerEntity extends Monster {
    public static final int HIDDEN = 0;
    public static final int CHARGING = 1;

    private static final EntityDataAccessor<Integer> STATE =
            SynchedEntityData.defineId(LurkerEntity.class, EntityDataSerializers.INT);

    private static final String FRASE = "<Lurker> come here";
    private static final int ESCONDIDO_MAX = 20 * 180;   // si nadie se acerca en 3 min, se va
    private static final int CORRIENDO_MAX = 20 * 20;    // si no te alcanza en 20 s, se va
    private static final int REPETIR_FRASE = 20 * 10;    // repite la frase cada 10 s
    private static final double DISTANCIA_FRASE = 24.0D; // la dice si estás a menos de esto
    private static final int TICKS_JUMPSCARE = 140;      // 7 s de pantalla negra (con desvanecido)
    private static final int TICKS_CEGUERA = 160;
    private static final float CORAZONES = 5.0F;         // lo que te quita al alcanzarte

    private BlockPos arbol;
    private boolean arbolBuscado;
    /** A qué distancia del mob sales de detrás del árbol: entre 3 y 5 bloques. */
    private double distanciaSalida;
    private int ticksEscondido;
    private int ticksCorriendo;
    private int ticksFrase;

    public LurkerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        distanciaSalida = 3.0D + random.nextDouble() * 2.0D;
        noPhysics = true;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.36D)
                .add(Attributes.FOLLOW_RANGE, 48.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STATE, HIDDEN);
    }

    public int getState() {
        return entityData.get(STATE);
    }

    public void setArbol(BlockPos base) {
        arbol = base;
        arbolBuscado = true;
    }

    // ---------------------------------------------------------------- lógica

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) return;
        if (getState() == HIDDEN) {
            tickEscondido();
        } else {
            tickCorriendo();
        }
    }

    private void tickEscondido() {
        if (++ticksEscondido > ESCONDIDO_MAX) {
            discard();
            return;
        }
        Player jugador = level().getNearestPlayer(this, 64.0D);
        if (jugador == null) return;

        if (!arbolBuscado) {
            arbolBuscado = true;
            arbol = buscarArbolCerca(level(), blockPosition(), 20); // huevo o /summon
        }
        if (arbol != null) {
            if (!level().getBlockState(arbol).is(BlockTags.LOGS)) { // talaron el árbol
                discard();
                return;
            }
            // Se coloca siempre al otro lado del tronco respecto a ti.
            Vec3 centro = Vec3.atBottomCenterOf(arbol);
            double dx = centro.x - jugador.getX();
            double dz = centro.z - jugador.getZ();
            double largo = Math.sqrt(dx * dx + dz * dz);
            if (largo > 0.001D) {
                dx /= largo;
                dz /= largo;
            } else {
                dx = 1.0D;
                dz = 0.0D;
            }
            setPos(centro.x + dx * 0.95D, centro.y, centro.z + dz * 0.95D);
            setDeltaMovement(Vec3.ZERO);
        }

        double distancia = distanceTo(jugador);
        if (ticksFrase > 0) {
            ticksFrase--;
        } else if (distancia <= DISTANCIA_FRASE) {
            decirFrase();
            ticksFrase = REPETIR_FRASE;
        }
        if (distancia <= distanciaSalida) empezarACorrer();
    }

    private void decirFrase() {
        playSound(SoundEvents.ENDERMAN_AMBIENT, 2.0F, 0.4F);
        for (ServerPlayer p : ((ServerLevel) level()).players()) {
            if (distanceToSqr(p) <= DISTANCIA_FRASE * DISTANCIA_FRASE) {
                p.sendSystemMessage(Component.literal(FRASE));
            }
        }
    }

    private void empezarACorrer() {
        entityData.set(STATE, CHARGING);
        noPhysics = false;
        setNoGravity(false);
        setDeltaMovement(Vec3.ZERO);
        playSound(SoundEvents.ENDERMAN_STARE, 2.5F, 0.6F);
    }

    private void tickCorriendo() {
        Player jugador = level().getNearestPlayer(this, 48.0D);
        if (jugador == null || ++ticksCorriendo > CORRIENDO_MAX) {
            discard();
            return;
        }
        getLookControl().setLookAt(jugador, 30.0F, 30.0F);
        if (ticksCorriendo % 4 == 1) getNavigation().moveTo(jugador, 1.0D);
        if (getNavigation().isDone()) {
            getMoveControl().setWantedPosition(jugador.getX(), jugador.getY(), jugador.getZ(), 1.0D);
        }
        if (distanceToSqr(jugador) < 4.0D
                || getBoundingBox().inflate(0.5D, 0.0D, 0.5D).intersects(jugador.getBoundingBox())) {
            jumpscare(jugador);
        }
    }

    private void jumpscare(Player jugador) {
        if (jugador instanceof ServerPlayer sp) {
            Network.sendJumpscare(sp, TICKS_JUMPSCARE, 0);
            Heridas.quitar(sp, this, CORAZONES);
            sp.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, TICKS_CEGUERA, 0, false, false));
            level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.ENDERMAN_SCREAM, SoundSource.HOSTILE, 2.0F, 0.5F);
            level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.GHAST_SCREAM, SoundSource.HOSTILE, 2.0F, 0.6F);
        }
        discard();
    }

    // ------------------------------------------------------------- árboles

    /** Base del tronco (el tronco más bajo) en esa columna, o null si ahí no hay un árbol. */
    public static BlockPos baseDelTronco(Level level, int x, int z) {
        if (!level.isLoaded(new BlockPos(x, 64, z))) return null;
        BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        if (!level.getBlockState(pos).is(BlockTags.LOGS)) return null;
        while (level.getBlockState(pos.below()).is(BlockTags.LOGS)) pos = pos.below();
        return pos;
    }

    /** El tronco más cercano dentro del radio, o null. */
    public static BlockPos buscarArbolCerca(Level level, BlockPos centro, int radio) {
        BlockPos mejor = null;
        double mejorDistancia = Double.MAX_VALUE;
        for (int x = centro.getX() - radio; x <= centro.getX() + radio; x++) {
            for (int z = centro.getZ() - radio; z <= centro.getZ() + radio; z++) {
                BlockPos base = baseDelTronco(level, x, z);
                if (base != null && base.distSqr(centro) < mejorDistancia) {
                    mejor = base;
                    mejorDistancia = base.distSqr(centro);
                }
            }
        }
        return mejor;
    }

    // ------------------------------------------------------------- ajustes

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (getState() == HIDDEN && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
        return super.isInvulnerableTo(source);
    }

    @Override
    public boolean isPushable() {
        return getState() != HIDDEN && super.isPushable();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false; // se encarga él solo de irse
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.5D, 0.5D, 1.5D);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Estado", getState());
        tag.putDouble("DistanciaSalida", distanciaSalida);
        if (arbol != null) tag.putLong("Arbol", arbol.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(STATE, tag.getInt("Estado"));
        if (tag.contains("DistanciaSalida")) distanciaSalida = tag.getDouble("DistanciaSalida");
        if (tag.contains("Arbol")) {
            arbol = BlockPos.of(tag.getLong("Arbol"));
            arbolBuscado = true;
        }
        boolean escondido = getState() == HIDDEN;
        noPhysics = escondido;
        setNoGravity(escondido);
    }
}
