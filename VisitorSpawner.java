package com.thestalker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Hace aparecer al Visitor fuera de una ventana o puerta de un edificio donde estás tú. */
@Mod.EventBusSubscriber(modid = TheStalker.MODID)
public class VisitorSpawner {
    private static final int MINIMO = 20 * 60 * 6;   // entre 6 y 10 minutos
    private static final int MAXIMO = 20 * 60 * 10;
    private static final int REINTENTO = 20 * 20;    // si no hay sitio, prueba en 20 s
    private static final int RADIO = 10;             // ventanas y puertas a esta distancia de ti
    private static final int PRUEBAS = 40;           // ventanas que prueba por jugador

    private static int espera = -1;

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        espera = -1;
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        if (level.dimension() != Level.OVERWORLD || level.players().isEmpty()) return;
        if (level.getDifficulty() == Difficulty.PEACEFUL) return;

        if (espera < 0) espera = nuevaEspera(level.random);
        if (espera > 0) {
            espera--;
            return;
        }
        // Solo uno a la vez.
        if (!level.getEntities(TheStalker.VISITOR.get(), Entity::isAlive).isEmpty()) {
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
            if (level.canSeeSky(jugador.blockPosition())) continue; // solo si estás bajo techo

            List<BlockPos> aberturas = new ArrayList<>();
            BlockPos origen = jugador.blockPosition();
            for (BlockPos pos : BlockPos.betweenClosed(origen.offset(-RADIO, -2, -RADIO),
                    origen.offset(RADIO, 3, RADIO))) {
                if (level.isLoaded(pos) && esAbertura(level.getBlockState(pos))) aberturas.add(pos.immutable());
            }
            for (int i = 0; i < PRUEBAS && !aberturas.isEmpty(); i++) {
                BlockPos abertura = aberturas.remove(level.random.nextInt(aberturas.size()));
                if (colocar(level, jugador, abertura)) return true;
            }
        }
        return false;
    }

    /** Lo pone 2 bloques fuera de la abertura, en el suelo y al aire libre. */
    private static boolean colocar(ServerLevel level, ServerPlayer jugador, BlockPos abertura) {
        List<Direction> direcciones = new ArrayList<>(List.of(
                Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST));
        Collections.shuffle(direcciones, new java.util.Random(level.random.nextLong()));
        for (Direction dir : direcciones) {
            BlockPos dentro = abertura.relative(dir.getOpposite());
            BlockPos fuera = abertura.relative(dir, 2);
            if (level.canSeeSky(dentro) || !level.canSeeSky(fuera)) continue; // dentro techo, fuera cielo

            for (int bajar = 0; bajar <= 2; bajar++) {
                BlockPos sitio = fuera.below(bajar);
                BlockPos suelo = sitio.below();
                if (!level.getBlockState(suelo).isFaceSturdy(level, suelo, Direction.UP)) continue;
                double x = sitio.getX() + 0.5D;
                double y = sitio.getY();
                double z = sitio.getZ() + 0.5D;
                if (jugador.distanceToSqr(x, y, z) < 16.0D) continue; // no te aparece encima
                AABB caja = TheStalker.VISITOR.get().getDimensions().makeBoundingBox(x, y, z);
                if (!level.noCollision(caja) || level.containsAnyLiquid(caja)) continue;

                VisitorEntity mob = TheStalker.VISITOR.get().create(level);
                if (mob == null) return false;
                mob.moveTo(x, y, z, dir.toYRot(), 0.0F);
                return level.addFreshEntity(mob);
            }
        }
        return false;
    }

    private static boolean esAbertura(BlockState state) {
        return state.is(Tags.Blocks.GLASS) || state.is(Tags.Blocks.GLASS_PANES) || state.is(BlockTags.DOORS);
    }
}
