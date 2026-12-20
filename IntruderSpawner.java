package com.thestalker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Cuando te metes en la cama de noche, a veces viene el Intruso. */
@Mod.EventBusSubscriber(modid = TheStalker.MODID)
public class IntruderSpawner {
    /** Probabilidad de que venga cada vez que te acuestas de noche (0.4 = 40 %). */
    private static final float PROBABILIDAD = 0.4F;
    /** Tick de sueño en el que empieza (debe ser pequeño: a los 100 la noche se salta). */
    private static final int TICK_INICIO = 2;

    private static boolean forzar;

    /** /intruso: la próxima vez que duermas vendrá seguro (para probarlo). Solo con permisos. */
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("intruso")
                .requires(source -> source.hasPermission(2))
                .executes(ctx -> {
                    forzar = true;
                    ctx.getSource().sendSuccess(
                            () -> Component.literal("La próxima vez que duermas de noche, vendrá."), false);
                    return 1;
                }));
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer jugador)) return;
        if (!jugador.isSleeping() || jugador.getSleepTimer() != TICK_INICIO) return;

        ServerLevel level = jugador.serverLevel();
        if (!level.isNight() || level.getDifficulty() == Difficulty.PEACEFUL) return;
        if (!level.getEntities(TheStalker.INTRUDER.get(), Entity::isAlive).isEmpty()) return;
        if (!forzar && level.random.nextFloat() >= PROBABILIDAD) return;

        if (aparecer(level, jugador)) forzar = false;
    }

    private static boolean aparecer(ServerLevel level, ServerPlayer jugador) {
        Optional<BlockPos> dormido = jugador.getSleepingPos();
        if (dormido.isEmpty()) return false;
        BlockPos cama = dormido.get();
        BlockState estado = level.getBlockState(cama);
        if (!(estado.getBlock() instanceof BedBlock)) return false;

        Direction haciaCabecera = estado.getValue(BedBlock.FACING); // de los pies a la almohada
        BlockPos cabecera = estado.getValue(BedBlock.PART) == BedPart.HEAD ? cama : cama.relative(haciaCabecera);
        BlockPos pie = cabecera.relative(haciaCabecera.getOpposite());

        // Primero por los pies de la cama; si hay un bloque, por un lado libre.
        List<BlockPos> sitios = new ArrayList<>();
        sitios.add(pie.relative(haciaCabecera.getOpposite()));
        List<BlockPos> lados = new ArrayList<>();
        lados.add(pie.relative(haciaCabecera.getClockWise()));
        lados.add(pie.relative(haciaCabecera.getCounterClockWise()));
        Collections.shuffle(lados, new java.util.Random(level.random.nextLong()));
        sitios.addAll(lados);
        sitios.add(cabecera.relative(haciaCabecera.getClockWise())); // último recurso
        sitios.add(cabecera.relative(haciaCabecera.getCounterClockWise()));

        for (BlockPos sitio : sitios) {
            double x = sitio.getX() + 0.5D;
            double y = sitio.getY();
            double z = sitio.getZ() + 0.5D;
            AABB caja = TheStalker.INTRUDER.get().getDimensions().makeBoundingBox(x, y, z);
            if (!level.noCollision(caja) || level.containsAnyLiquid(caja)) continue;

            IntruderEntity mob = TheStalker.INTRUDER.get().create(level);
            if (mob == null) return false;
            mob.moveTo(x, y, z, 0.0F, 0.0F);
            mob.preparar(jugador.getUUID(), pie, haciaCabecera);
            return level.addFreshEntity(mob);
        }
        return false;
    }
}
