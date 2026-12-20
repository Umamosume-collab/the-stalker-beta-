package com.thestalker;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.commands.Commands;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * La primera vez que pulsas "Un jugador", antes de elegir mundo, sale el menú de idioma.
 * Se acuerda de lo que elegiste (config/thestalker-idioma.txt). Con /idioma se puede volver a elegir.
 */
@Mod.EventBusSubscriber(modid = TheStalker.MODID, value = Dist.CLIENT)
public class Idioma {
    private static final String ARCHIVO = "thestalker-idioma.txt";
    private static Boolean elegido; // se lee del archivo la primera vez

    private static Path archivo() {
        return FMLPaths.CONFIGDIR.get().resolve(ARCHIVO);
    }

    private static boolean yaElegido() {
        if (elegido == null) elegido = Files.exists(archivo());
        return elegido;
    }

    static void guardar(String codigo) {
        elegido = true;
        try {
            Files.writeString(archivo(), codigo, StandardCharsets.UTF_8);
        } catch (IOException e) {
            // si no se puede guardar, simplemente se preguntará otra vez
        }
    }

    /** Lo mismo que hace la pantalla de idioma de Minecraft. */
    static void aplicar(String codigo) {
        Minecraft mc = Minecraft.getInstance();
        mc.getLanguageManager().setSelected(codigo);
        mc.options.languageCode = codigo;
        mc.reloadResourcePacks();
        mc.options.save();
    }

    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (!(event.getNewScreen() instanceof SelectWorldScreen mundos) || yaElegido()) return;
        // Aún no has elegido idioma: primero el menú y luego la lista de mundos.
        event.setNewScreen(new IdiomaScreen(() -> mundos));
    }

    @SubscribeEvent
    public static void onClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("idioma").executes(ctx -> {
            Minecraft mc = Minecraft.getInstance();
            mc.tell(() -> mc.setScreen(new IdiomaScreen(() -> null)));
            return 1;
        }));
    }
}
