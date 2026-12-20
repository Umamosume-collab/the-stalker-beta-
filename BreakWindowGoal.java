package com.thestalker;

import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.ForgeEventFactory;

/** Busca un cristal, camina hasta él, lo golpea y lo rompe. */
public class BreakWindowGoal extends Goal {
    private static final int RADIO = 16;           // bloques de búsqueda
    private static final int GOLPES = 5;           // golpes antes de romper
    private static final int TICKS_GOLPE = 16;     // duración de un golpe (20 = 1 s)
    private static final int ESPERA = 600;         // descanso tras romper (30 s)
    private static final int DURACION_NIEBLA = 200; // 10 s
    private static final int MAX_CRISTALES = 12;   // tamaño máximo de ventana

    private final StalkerEntity mob;
    private BlockPos objetivo;
    private int proximaBusqueda;
    private int tiempoCaminando;
    private int tickGolpe;
    private int golpes;
    private boolean golpeando;
    private boolean terminado;
    private final Set<BlockPos> inalcanzables = new HashSet<>();

    public BreakWindowGoal(StalkerEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (mob.tickCount < proximaBusqueda) return false;
        proximaBusqueda = mob.tickCount + 40;
        if (!ForgeEventFactory.getMobGriefingEvent(mob.level(), mob)) return false;
        objetivo = buscarVentana();
        return objetivo != null;
    }

    @Override
    public boolean canContinueToUse() {
        return !terminado && objetivo != null && esCristal(objetivo);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        tiempoCaminando = 0;
        tickGolpe = 0;
        golpes = 0;
        golpeando = false;
        terminado = false;
    }

    @Override
    public void stop() {
        if (objetivo != null) mob.level().destroyBlockProgress(mob.getId(), objetivo, -1);
        mob.setFrame(0);
        mob.getNavigation().stop();
        objetivo = null;
    }

    @Override
    public void tick() {
        Vec3 centro = Vec3.atCenterOf(objetivo);
        mob.getLookControl().setLookAt(centro.x, centro.y, centro.z);

        if (!alAlcance()) {
            golpeando = false;
            mob.setFrame(0);
            if (tiempoCaminando % 20 == 0) {
                Path camino = mob.getNavigation().createPath(objetivo, 1);
                mob.getNavigation().moveTo(camino, 1.0D);
            }
            if (++tiempoCaminando > 200) {
                inalcanzables.add(objetivo);
                terminado = true;
            }
            return;
        }

        if (!golpeando) {
            golpeando = true;
            tickGolpe = 0;
            mob.getNavigation().stop();
        }

        int fase = tickGolpe % TICKS_GOLPE;
        if (fase == 0) mob.setFrame(0);
        if (fase == TICKS_GOLPE / 2) golpear();
        tickGolpe++;
    }

    private void golpear() {
        mob.setFrame(1);
        golpes++;
        mob.playSound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.8F, 1.4F);
        mob.playSound(SoundEvents.GLASS_HIT, 2.0F, 0.7F);
        if (golpes < GOLPES) {
            mob.level().destroyBlockProgress(mob.getId(), objetivo, golpes * 9 / GOLPES);
        } else {
            romperVentana();
        }
    }

    private void romperVentana() {
        ServerLevel level = (ServerLevel) mob.level();
        level.destroyBlockProgress(mob.getId(), objetivo, -1);

        // Rompe todos los cristales pegados al golpeado (la ventana entera).
        ArrayDeque<BlockPos> cola = new ArrayDeque<>();
        Set<BlockPos> ventana = new HashSet<>();
        cola.add(objetivo);
        ventana.add(objetivo);
        while (!cola.isEmpty()) {
            BlockPos actual = cola.poll();
            for (Direction dir : Direction.values()) {
                BlockPos vecino = actual.relative(dir);
                if (ventana.size() < MAX_CRISTALES && !ventana.contains(vecino) && esCristal(vecino)) {
                    ventana.add(vecino);
                    cola.add(vecino);
                }
            }
        }
        for (BlockPos pos : ventana) {
            level.destroyBlock(pos, false, mob);
        }

        for (ServerPlayer jugador : level.players()) {
            if (jugador.distanceToSqr(Vec3.atCenterOf(objetivo)) <= 32 * 32) {
                Network.sendFog(jugador, DURACION_NIEBLA);
            }
        }
        proximaBusqueda = mob.tickCount + ESPERA;
        mob.ventanaRota();
        terminado = true;
    }

    private boolean esCristal(BlockPos pos) {
        BlockState state = mob.level().getBlockState(pos);
        return state.is(Tags.Blocks.GLASS) || state.is(Tags.Blocks.GLASS_PANES);
    }

    private boolean alAlcance() {
        Vec3 centro = Vec3.atCenterOf(objetivo);
        double dx = centro.x - mob.getX();
        double dz = centro.z - mob.getZ();
        double dy = centro.y - mob.getY();
        return dx * dx + dz * dz <= 2.3D * 2.3D && dy > -1.0D && dy < 3.5D && seVe(objetivo);
    }

    /** Evita golpear a través de las paredes. */
    private boolean seVe(BlockPos pos) {
        BlockPos choque = mob.level().clip(new ClipContext(mob.getEyePosition(), Vec3.atCenterOf(pos),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getBlockPos();
        return choque.equals(pos) || esCristal(choque);
    }

    private BlockPos buscarVentana() {
        BlockPos origen = mob.blockPosition();
        BlockPos mejor = null;
        double mejorDistancia = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(origen.offset(-RADIO, -1, -RADIO),
                origen.offset(RADIO, 3, RADIO))) {
            double distancia = pos.distSqr(origen);
            if (distancia < mejorDistancia && mob.level().isLoaded(pos) && esCristal(pos)
                    && !inalcanzables.contains(pos)) {
                mejor = pos.immutable();
                mejorDistancia = distancia;
            }
        }
        if (mejor == null) inalcanzables.clear();
        return mejor;
    }
}
