package com.thestalker;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Hace aparecer al Stalker de noche, fuera, cerca de una ventana próxima a un jugador. */
@Mod.EventBusSubscriber(modid = TheStalker.MODID)
public class NaturalSpawner {
    private static final int MINIMO = 20 * 60 * 3;   // 3 minutos de noche
    private static final int MAXIMO = 20 * 60 * 3;   // 3 minutos de noche
    private static final int REINTENTO = 20 * 30;    // si no hay sitio, prueba en 30 s
    private static final int RADIO = 16;             // ventanas a esta distancia del jugador

    private static int espera = -1;

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        espera = -1;
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        if (level.dimension() != Level.OVERWORLD || !level.isNight()) return;
        if (level.getDifficulty() == Difficulty.PEACEFUL
                || !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;

        if (espera < 0) espera = nuevaEspera(level.random);
        if (espera > 0) {
            espera--;
            return;
        }
        // Solo uno a la vez.
        if (!level.getEntities(TheStalker.STALKER.get(), Entity::isAlive).isEmpty()) {
            espera = REINTENTO;
            return;
        }
        espera = intentar(level) ? nuevaEspera(level.random) : REINTENTO;
    }

    private static int nuevaEspera(RandomSource random) {
        return MINIMO + random.nextInt(MAXIMO - MINIMO + 1);
    }

    private static boolean intentar(ServerLevel level) {
        List<ServerPlayer> jugadores = new ArrayList<>(level.players());
        jugadores.removeIf(ServerPlayer::isSpectator);
        while (!jugadores.isEmpty()) {
            ServerPlayer jugador = jugadores.remove(level.random.nextInt(jugadores.size()));
            List<BlockPos> ventanas = new ArrayList<>();
            BlockPos origen = jugador.blockPosition();
            for (BlockPos pos : BlockPos.betweenClosed(origen.offset(-RADIO, -4, -RADIO),
                    origen.offset(RADIO, 4, RADIO))) {
                if (level.isLoaded(pos) && esCristal(level.getBlockState(pos))) ventanas.add(pos.immutable());
            }
            while (!ventanas.isEmpty()) {
                BlockPos ventana = ventanas.remove(level.random.nextInt(ventanas.size()));
                if (aparecerJuntoA(level, jugador, ventana)) return true;
            }
        }
        return false;
    }

    private static boolean aparecerJuntoA(ServerLevel level, ServerPlayer jugador, BlockPos ventana) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (int distancia = 4; distancia <= 10; distancia++) {
                for (int altura = 0; altura <= 2; altura++) {
                    BlockPos sitio = ventana.relative(dir, distancia).below(altura);
                    if (!level.isLoaded(sitio) || !level.canSeeSky(sitio)) continue; // solo al aire libre
                    BlockPos suelo = sitio.below();
                    if (!level.getBlockState(suelo).isFaceSturdy(level, suelo, Direction.UP)) continue;
                    double x = sitio.getX() + 0.5D;
                    double y = sitio.getY();
                    double z = sitio.getZ() + 0.5D;
                    if (jugador.distanceToSqr(x, y, z) < 36.0D) continue;
                    AABB caja = TheStalker.STALKER.get().getDimensions().makeBoundingBox(x, y, z);
                    if (!level.noCollision(caja) || level.containsAnyLiquid(caja)) continue;

                    StalkerEntity mob = TheStalker.STALKER.get().create(level);
                    if (mob == null) return false;
                    mob.moveTo(x, y, z, dir.getOpposite().toYRot(), 0.0F);
                    // Tiene que ver la ventana desde donde aparece.
                    BlockPos choque = level.clip(new ClipContext(mob.getEyePosition(), Vec3.atCenterOf(ventana),
                            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getBlockPos();
                    if (!esCristal(level.getBlockState(choque))) continue;
                    mob.setNatural();
                    return level.addFreshEntity(mob);
                }
            }
        }
        return false;
    }

    private static boolean esCristal(BlockState state) {
        return state.is(Tags.Blocks.GLASS) || state.is(Tags.Blocks.GLASS_PANES);
    }
}
