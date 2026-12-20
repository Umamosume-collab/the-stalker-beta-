package com.thestalker;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Cada vez que consigues ciertos logros (piedra, hierro...) aparece la ventana de error y te piden
 * algo ("give me iron") con una cuenta atrás y la canción de fondo. Cuanto más difícil es lo que
 * piden, más tiempo te dan; cuanto menos tiempo te queda, más rápido suena la canción.
 * Si se acaba el tiempo sin tenerlo en el inventario: mueres al instante.
 */
@Mod.EventBusSubscriber(modid = TheStalker.MODID)
public class Retos {
    /** Lo que dura la ventana de error al empezar (51 cuadros del vídeo, 2 ticks cada uno). */
    public static final int TICKS_POPUP = 102;

    /** true = fallar el reto te mata al instante. false = solo susto, ceguera y quita CORAZONES_CASTIGO. */
    private static final boolean MORIR_AL_FALLAR = true;
    private static final float CORAZONES_CASTIGO = 3.0F; // solo si MORIR_AL_FALLAR = false
    private static final int TICKS_SUSTO = 100;
    private static final int TICKS_CEGUERA = 100;

    /** Qué piden, cómo sale escrito en pantalla y cuántos segundos te dan. */
    private record Reto(String objeto, String texto, int segundos) {}

    /**
     * Logro que lo dispara -> reto. El tiempo crece con lo difícil que es conseguirlo.
     * Para añadir o cambiar uno: la id del logro, el objeto, el texto y los segundos.
     */
    private static final Map<String, Reto> RETOS = new LinkedHashMap<>();
    static {
        RETOS.put("minecraft:story/upgrade_tools", new Reto("minecraft:coal", "give me coal", 120));
        RETOS.put("minecraft:story/mine_stone", new Reto("minecraft:iron_ingot", "give me iron", 300));
        RETOS.put("minecraft:story/obtain_armor", new Reto("minecraft:gold_ingot", "give me gold", 420));
        RETOS.put("minecraft:story/smelt_iron", new Reto("minecraft:diamond", "give me diamonds", 600));
        RETOS.put("minecraft:story/mine_diamond", new Reto("minecraft:obsidian", "give me obsidian", 420));
        RETOS.put("minecraft:story/form_obsidian", new Reto("minecraft:blaze_rod", "give me a blaze rod", 900));
        RETOS.put("minecraft:nether/obtain_blaze_rod", new Reto("minecraft:ender_pearl", "give me an ender pearl", 1200));
    }

    private static class Activo {
        final Item objeto;
        final long fin; // tick del mundo en el que se acaba el tiempo

        Activo(Item objeto, long fin) {
            this.objeto = objeto;
            this.fin = fin;
        }
    }

    private static final Map<UUID, Activo> ACTIVOS = new HashMap<>();

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        ACTIVOS.clear();
    }

    @SubscribeEvent
    public static void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer jugador)) return;
        Reto reto = RETOS.get(event.getAdvancement().getId().toString());
        if (reto == null) return;
        comprobar(jugador); // si este logro ya cumple el reto anterior, ese se da por hecho antes de empezar otro
        empezar(jugador, reto);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer jugador)) return;
        if (jugador.tickCount % 10 != 0 || !ACTIVOS.containsKey(jugador.getUUID())) return;
        if (!jugador.isAlive()) {
            cancelar(jugador);
            return;
        }
        comprobar(jugador);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer jugador) cancelar(jugador);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ACTIVOS.remove(event.getEntity().getUUID());
    }

    /** /reto: empieza uno ya (para probar). /reto parar: lo cancela. Solo con permisos. */
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("reto")
                .requires(source -> source.hasPermission(2))
                .executes(ctx -> probar(ctx.getSource()))
                .then(Commands.literal("parar").executes(ctx -> {
                    cancelar(ctx.getSource().getPlayerOrException());
                    return 1;
                })));
    }

    private static int probar(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer jugador = source.getPlayerOrException();
        if (ACTIVOS.containsKey(jugador.getUUID())) {
            source.sendFailure(Component.literal("Ya tienes un reto en marcha (/reto parar para cancelarlo)."));
            return 0;
        }
        List<Reto> lista = new ArrayList<>(RETOS.values());
        Collections.shuffle(lista, new java.util.Random(jugador.getRandom().nextLong()));
        for (Reto reto : lista) {
            if (empezar(jugador, reto)) {
                source.sendSuccess(() -> Component.literal("Reto: " + reto.texto()), false);
                return 1;
            }
        }
        source.sendFailure(Component.literal("Ya tienes en el inventario todo lo que piden los retos."));
        return 0;
    }

    private static boolean empezar(ServerPlayer jugador, Reto reto) {
        if (ACTIVOS.containsKey(jugador.getUUID())) return false;
        Item objeto = ForgeRegistries.ITEMS.getValue(new ResourceLocation(reto.objeto()));
        if (objeto == null || objeto == Items.AIR || tiene(jugador, objeto)) return false; // ya lo tienes: no hay reto
        int ticks = reto.segundos() * 20;
        long fin = jugador.level().getGameTime() + TICKS_POPUP + ticks;
        ACTIVOS.put(jugador.getUUID(), new Activo(objeto, fin));
        Network.sendReto(jugador, reto.texto(), TICKS_POPUP, ticks);
        return true;
    }

    /** Si ya tienes el objeto, ganas; si se acabó el tiempo, pierdes. */
    private static void comprobar(ServerPlayer jugador) {
        Activo activo = ACTIVOS.get(jugador.getUUID());
        if (activo == null) return;
        if (tiene(jugador, activo.objeto)) {
            cancelar(jugador);
        } else if (jugador.level().getGameTime() >= activo.fin) {
            cancelar(jugador);
            castigar(jugador);
        }
    }

    private static void cancelar(ServerPlayer jugador) {
        if (ACTIVOS.remove(jugador.getUUID()) != null) Network.sendReto(jugador, "", 0, 0);
    }

    private static void castigar(ServerPlayer jugador) {
        jugador.level().playSound(null, jugador.getX(), jugador.getY(), jugador.getZ(),
                SoundEvents.ENDERMAN_SCREAM, SoundSource.HOSTILE, 2.0F, 0.5F);
        if (MORIR_AL_FALLAR) {
            jugador.kill(); // ignora armadura, tótem e incluso el modo creativo
            return;
        }
        Network.sendJumpscare(jugador, TICKS_SUSTO, 0);
        jugador.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, TICKS_CEGUERA, 0, false, false));
        if (CORAZONES_CASTIGO > 0.0F) Heridas.quitar(jugador, jugador, CORAZONES_CASTIGO);
    }

    private static boolean tiene(ServerPlayer jugador, Item objeto) {
        for (ItemStack pila : jugador.getInventory().items) {
            if (pila.is(objeto)) return true;
        }
        return jugador.getInventory().offhand.get(0).is(objeto);
    }
}
