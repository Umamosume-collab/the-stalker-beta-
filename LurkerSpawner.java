package com.thestalker;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Hace aparecer al Lurker detrás de un árbol lejano: 3 veces de día y 5 veces de noche.
 * Cada fase se divide en tantos tramos como apariciones y hay una por tramo, a una hora
 * al azar dentro del tramo; así nunca salen todas juntas. Solo hay uno a la vez.
 */
@Mod.EventBusSubscriber(modid = TheStalker.MODID)
public class LurkerSpawner {
    private static final int APARICIONES_DIA = 3;
    private static final int APARICIONES_NOCHE = 5;
    private static final int FIN_DIA = 13000;        // el día dura 0-13000; la noche, 13000-24000
    private static final int REINTENTO = 20 * 30;    // sin árboles cerca: prueba en 30 s
    private static final int INTENTOS = 300;         // columnas que mira por jugador
    private static final int DISTANCIA_MIN = 18;     // el árbol está a esta distancia del jugador
    private static final int DISTANCIA_MAX = 30;

    private static long tramoActual = Long.MIN_VALUE;
    private static boolean hecho;
    private static int horaEnTramo;
    private static int reintento;

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        tramoActual = Long.MIN_VALUE;
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        if (level.dimension() != Level.OVERWORLD || level.players().isEmpty()) return;
        if (level.getDifficulty() == Difficulty.PEACEFUL) return;

        long tiempo = level.getDayTime();
        long dia = tiempo / 24000L;
        int t = (int) (tiempo % 24000L);
        boolean esDia = t < FIN_DIA;
        int inicio = esDia ? 0 : FIN_DIA;
        int duracion = esDia ? FIN_DIA : 24000 - FIN_DIA;
        int apariciones = esDia ? APARICIONES_DIA : APARICIONES_NOCHE;
        int largoTramo = duracion / apariciones;
        int tramo = Math.min((t - inicio) / largoTramo, apariciones - 1);

        long id = dia * 100L + (esDia ? 0 : 10) + tramo;
        if (id != tramoActual) {
            tramoActual = id;
            hecho = false;
            reintento = 0;
            // Hora al azar entre el 10 % y el 80 % del tramo.
            horaEnTramo = (int) (largoTramo * (0.1D + 0.7D * level.random.nextDouble()));
        }
        if (hecho) return;
        if (t - inicio - tramo * largoTramo < horaEnTramo) return;
        if (reintento > 0) {
            reintento--;
            return;
        }
        // Solo uno a la vez.
        if (!level.getEntities(TheStalker.LURKER.get(), Entity::isAlive).isEmpty()) {
            reintento = REINTENTO;
            return;
        }
        if (intentar(level)) {
            hecho = true;
        } else {
            reintento = REINTENTO;
        }
    }

    private static boolean intentar(ServerLevel level) {
        List<ServerPlayer> jugadores = new ArrayList<>(level.players());
        jugadores.removeIf(ServerPlayer::isSpectator);
        while (!jugadores.isEmpty()) {
            ServerPlayer jugador = jugadores.remove(level.random.nextInt(jugadores.size()));
            for (int i = 0; i < INTENTOS; i++) {
                double angulo = level.random.nextDouble() * Math.PI * 2.0D;
                double distancia = DISTANCIA_MIN + level.random.nextDouble() * (DISTANCIA_MAX - DISTANCIA_MIN);
                int x = (int) Math.floor(jugador.getX() + Math.cos(angulo) * distancia);
                int z = (int) Math.floor(jugador.getZ() + Math.sin(angulo) * distancia);
                BlockPos base = LurkerEntity.baseDelTronco(level, x, z);
                if (base == null) continue;

                LurkerEntity mob = TheStalker.LURKER.get().create(level);
                if (mob == null) return false;
                mob.setArbol(base);
                mob.moveTo(base.getX() + 0.5D, base.getY(), base.getZ() + 0.5D, 0.0F, 0.0F);
                return level.addFreshEntity(mob);
            }
        }
        return false;
    }
}
