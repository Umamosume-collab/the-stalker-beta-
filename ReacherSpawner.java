package com.thestalker;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Hace aparecer al Brazo a 9-16 bloques de ti, delante, asomando por detrás de una esquina:
 * un sitio desde el que ves un lado de la cabeza pero el otro lo tapa una pared cercana.
 */
@Mod.EventBusSubscriber(modid = TheStalker.MODID)
public class ReacherSpawner {
    private static final int MINIMO = 20 * 60 * 5;   // entre 5 y 9 minutos
    private static final int MAXIMO = 20 * 60 * 9;
    private static final int REINTENTO = 20 * 20;    // si no hay esquina buena, prueba en 20 s
    private static final int INTENTOS = 200;
    private static final double DIST_MIN = 9.0D;
    private static final double DIST_MAX = 16.0D;
    private static final double ANGULO_MAX = Math.toRadians(50.0D); // dentro de lo que ves, no a tu espalda
    private static final double LADO = 0.35D;        // cuánto se separan los dos rayos para ver si la cabeza está tapada a medias
    private static final double PARED_MAX = 4.0D;    // la pared que la tapa tiene que estar cerca de ella

    private static int espera = -1;

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        espera = -1;
    }

    /** /brazo: lo hace aparecer ya (para probar). Si no hay esquina, lo pone a la vista sin pared. Necesita permisos. */
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("brazo")
                .requires(source -> source.hasPermission(2))
                .executes(ctx -> probar(ctx.getSource())));
    }

    private static int probar(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer jugador = source.getPlayerOrException();
        ServerLevel level = jugador.serverLevel();
        if (!level.getEntities(TheStalker.REACHER.get(), Entity::isAlive).isEmpty()) {
            source.sendFailure(Component.literal("Ya hay un Brazo."));
            return 0;
        }
        if (intentarCon(level, jugador, true)) {
            source.sendSuccess(() -> Component.literal("Algo se asoma... (corre o cruza una puerta para librarte)"), false);
            return 1;
        }
        source.sendFailure(Component.literal("No hay sitio a 9-16 bloques delante de ti (mira hacia un pasillo o una pared)."));
        return 0;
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
        if (!level.getEntities(TheStalker.REACHER.get(), Entity::isAlive).isEmpty()) {
            espera = REINTENTO;
            return;
        }
        espera = intentar(level) ? nuevaEspera(level.random) : REINTENTO;
    }

    private static int nuevaEspera(RandomSource random) {
        return MINIMO + random.nextInt(MAXIMO - MINIMO + 1);
    }

    private static boolean intentar(ServerLevel level) {
        java.util.List<ServerPlayer> jugadores = new java.util.ArrayList<>(level.players());
        jugadores.removeIf(p -> p.isSpectator() || p.isSleeping());
        while (!jugadores.isEmpty()) {
            ServerPlayer jugador = jugadores.remove(level.random.nextInt(jugadores.size()));
            if (intentarCon(level, jugador, false)) return true;
        }
        return false;
    }

    private static boolean intentarCon(ServerLevel level, ServerPlayer jugador, boolean permitirAbierto) {
        if (jugador.isSprinting() || enPuertaCerca(level, jugador.blockPosition(), 1)) return false;
        Vec3 ojo = jugador.getEyePosition();
        Vec3 mirada = jugador.getViewVector(1.0F);
        double largo = Math.sqrt(mirada.x * mirada.x + mirada.z * mirada.z);
        if (largo < 0.2D) return false; // mirando casi recto arriba o abajo
        double hx = mirada.x / largo;
        double hz = mirada.z / largo;

        BlockPos abierto = null; // plan B: un sitio a la vista sin pared (solo para el comando)
        for (int i = 0; i < INTENTOS; i++) {
            double angulo = (level.random.nextDouble() * 2.0D - 1.0D) * ANGULO_MAX;
            double distancia = DIST_MIN + level.random.nextDouble() * (DIST_MAX - DIST_MIN);
            double cos = Math.cos(angulo);
            double sin = Math.sin(angulo);
            double dx = hx * cos - hz * sin;
            double dz = hx * sin + hz * cos;
            BlockPos base = buscarSuelo(level, (int) Math.floor(jugador.getX() + dx * distancia),
                    jugador.getBlockY(), (int) Math.floor(jugador.getZ() + dz * distancia));
            if (base == null || enPuertaCerca(level, base, 2)) continue;

            Vec3 cabeza = new Vec3(base.getX() + 0.5D, base.getY() + ReacherEntity.ALTURA_CABEZA, base.getZ() + 0.5D);
            Vec3 haciaCabeza = cabeza.subtract(ojo);
            double lh = Math.sqrt(haciaCabeza.x * haciaCabeza.x + haciaCabeza.z * haciaCabeza.z);
            if (lh < 0.1D) continue;
            Vec3 lat = new Vec3(-haciaCabeza.z / lh, 0.0D, haciaCabeza.x / lh).scale(LADO);
            BlockHitResult a = rayo(level, jugador, ojo, cabeza.add(lat));
            BlockHitResult b = rayo(level, jugador, ojo, cabeza.subtract(lat));
            boolean aLibre = a.getType() == HitResult.Type.MISS;
            boolean bLibre = b.getType() == HitResult.Type.MISS;

            if (aLibre != bLibre) { // un lado se ve y el otro lo tapa algo: asoma por una esquina
                BlockHitResult tapa = aLibre ? b : a;
                if (tapa.getLocation().distanceTo(cabeza) <= PARED_MAX) return colocar(level, jugador, base);
            } else if (aLibre && abierto == null) {
                abierto = base;
            }
        }
        return permitirAbierto && abierto != null && colocar(level, jugador, abierto);
    }

    private static boolean colocar(ServerLevel level, ServerPlayer jugador, BlockPos base) {
        ReacherEntity mob = TheStalker.REACHER.get().create(level);
        if (mob == null) return false;
        mob.moveTo(base.getX() + 0.5D, base.getY(), base.getZ() + 0.5D, 0.0F, 0.0F);
        if (!level.addFreshEntity(mob)) return false;
        mob.preparar(jugador);
        return true;
    }

    private static BlockHitResult rayo(ServerLevel level, Entity quien, Vec3 desde, Vec3 hasta) {
        return level.clip(new ClipContext(desde, hasta, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, quien));
    }

    /** Un sitio donde se puede estar de pie (suelo firme y dos de aire) cerca de esa altura. */
    private static BlockPos buscarSuelo(ServerLevel level, int x, int yBase, int z) {
        for (int dy = 3; dy >= -3; dy--) {
            BlockPos pos = new BlockPos(x, yBase + dy, z);
            if (!level.isLoaded(pos)) return null;
            BlockPos suelo = pos.below();
            if (level.getBlockState(suelo).isFaceSturdy(level, suelo, Direction.UP)
                    && libre(level, pos) && libre(level, pos.above())) {
                return pos;
            }
        }
        return null;
    }

    private static boolean libre(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getFluidState(pos).isEmpty();
    }

    private static boolean enPuertaCerca(ServerLevel level, BlockPos centro, int radio) {
        for (int x = -radio; x <= radio; x++) {
            for (int z = -radio; z <= radio; z++) {
                for (int y = 0; y <= 1; y++) {
                    if (ReacherEntity.esPuerta(level.getBlockState(centro.offset(x, y, z)))) return true;
                }
            }
        }
        return false;
    }
}
