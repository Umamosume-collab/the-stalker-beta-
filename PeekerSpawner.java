package com.thestalker;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** De noche, a veces se asoma por fuera de una ventana de tu casa la cabeza con cuernos o el delgado azulado. */
@Mod.EventBusSubscriber(modid = TheStalker.MODID)
public class PeekerSpawner {
    private static final int MINIMO = 20 * 60 * 2;   // entre 2 y 4 minutos de noche
    private static final int MAXIMO = 20 * 60 * 4;
    private static final int REINTENTO = 20 * 20;    // si no hay ventana buena, prueba en 20 s
    private static final int RADIO = 12;             // ventanas a esta distancia de ti
    private static final double DIST_MIN = 4.0D;     // ni muy pegada (se iría al instante)...
    private static final double DIST_MAX = 13.0D;    // ...ni tan lejos que no la veas
    private static final int PRUEBAS = 40;

    private static int espera = -1;

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        espera = -1;
    }

    /** /asomar [cuernos|delgado]: lo hace aparecer ya en una ventana que veas (para probar). Necesita permisos y ser de noche. */
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("asomar")
                .requires(source -> source.hasPermission(2))
                .executes(ctx -> probar(ctx.getSource(), -1))
                .then(Commands.literal("cuernos").executes(ctx -> probar(ctx.getSource(), PeekerEntity.CUERNOS)))
                .then(Commands.literal("delgado").executes(ctx -> probar(ctx.getSource(), PeekerEntity.DELGADO))));
    }

    private static int probar(CommandSourceStack source, int variante) throws CommandSyntaxException {
        ServerPlayer jugador = source.getPlayerOrException();
        ServerLevel level = jugador.serverLevel();
        if (!level.isNight()) {
            source.sendFailure(Component.literal("Solo funciona de noche: /time set night"));
            return 0;
        }
        if (!level.getEntities(TheStalker.PEEKER.get(), Entity::isAlive).isEmpty()) {
            source.sendFailure(Component.literal("Ya hay una asomada."));
            return 0;
        }
        if (intentarCon(level, jugador, variante)) {
            source.sendSuccess(() -> Component.literal("Algo se ha asomado a una ventana."), false);
            return 1;
        }
        source.sendFailure(Component.literal("No hay ninguna ventana a la vista (a 4-13 bloques) estando tú bajo techo "
                + "y con el exterior al aire libre."));
        return 0;
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        if (level.dimension() != Level.OVERWORLD || level.players().isEmpty()) return;
        if (level.getDifficulty() == Difficulty.PEACEFUL || !level.isNight()) return;

        if (espera < 0) espera = nuevaEspera(level.random);
        if (espera > 0) {
            espera--;
            return;
        }
        // Solo una a la vez.
        if (!level.getEntities(TheStalker.PEEKER.get(), Entity::isAlive).isEmpty()) {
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
            if (intentarCon(level, jugador, -1)) return true;
        }
        return false;
    }

    private static boolean intentarCon(ServerLevel level, ServerPlayer jugador, int variante) {
        if (level.canSeeSky(jugador.blockPosition())) return false; // solo si estás bajo techo

        List<BlockPos> ventanas = new ArrayList<>();
        BlockPos origen = jugador.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(origen.offset(-RADIO, -2, -RADIO),
                origen.offset(RADIO, 4, RADIO))) {
            // Solo el cristal de más abajo de cada ventana.
            if (level.isLoaded(pos) && esCristal(level.getBlockState(pos))
                    && !esCristal(level.getBlockState(pos.below()))) {
                ventanas.add(pos.immutable());
            }
        }
        for (int i = 0; i < PRUEBAS && !ventanas.isEmpty(); i++) {
            BlockPos ventana = ventanas.remove(level.random.nextInt(ventanas.size()));
            if (colocar(level, jugador, ventana, variante)) return true;
        }
        return false;
    }

    /** La pone justo fuera del cristal, con el borde de abajo a la altura del alféizar. */
    private static boolean colocar(ServerLevel level, ServerPlayer jugador, BlockPos ventana, int variante) {
        Vec3 centro = Vec3.atCenterOf(ventana);
        double distancia = jugador.getEyePosition().distanceTo(centro);
        if (distancia < DIST_MIN || distancia > DIST_MAX) return false;

        // Tienes que ver esa ventana desde donde estás.
        BlockHitResult golpe = level.clip(new ClipContext(jugador.getEyePosition(), centro,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, jugador));
        if (!esCristal(level.getBlockState(golpe.getBlockPos())) || golpe.getBlockPos().distSqr(ventana) > 6.0D) {
            return false;
        }

        List<Direction> direcciones = new ArrayList<>(List.of(
                Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST));
        Collections.shuffle(direcciones, new java.util.Random(level.random.nextLong()));
        for (Direction dir : direcciones) { // dir = hacia fuera de la casa
            BlockPos dentro = ventana.relative(dir.getOpposite());
            BlockPos fuera = ventana.relative(dir);
            if (!libre(level, dentro) || !libre(level, fuera)) continue;
            if (level.canSeeSky(dentro) || !level.canSeeSky(fuera)) continue; // dentro techo, fuera cielo
            // Tú tienes que estar del lado de dentro.
            double lado = (jugador.getX() - centro.x) * dir.getStepX() + (jugador.getZ() - centro.z) * dir.getStepZ();
            if (lado >= 0.0D) continue;

            PeekerEntity mob = TheStalker.PEEKER.get().create(level);
            if (mob == null) return false;
            mob.moveTo(fuera.getX() + 0.5D - dir.getStepX() * 0.2D, ventana.getY(),
                    fuera.getZ() + 0.5D - dir.getStepZ() * 0.2D, dir.toYRot(), 0.0F);
            mob.setVariante(variante < 0 ? level.random.nextInt(2) : variante);
            mob.setVentana(ventana);
            return level.addFreshEntity(mob);
        }
        return false;
    }

    private static boolean libre(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getFluidState(pos).isEmpty();
    }

    public static boolean esCristal(BlockState state) {
        return state.is(Tags.Blocks.GLASS) || state.is(Tags.Blocks.GLASS_PANES);
    }
}
