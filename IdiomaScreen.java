package com.thestalker;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Menú para elegir idioma: English, Español o Español (México). Cambia el idioma de todo el juego. */
public class IdiomaScreen extends Screen {
    private final Supplier<Screen> siguiente;

    /** @param siguiente la pantalla que se abre al elegir (por ejemplo, la lista de mundos) */
    public IdiomaScreen(Supplier<Screen> siguiente) {
        super(Component.literal("The Stalker"));
        this.siguiente = siguiente;
    }

    @Override
    protected void init() {
        int x = this.width / 2 - 100;
        int y = this.height / 2 - 30;
        addRenderableWidget(Button.builder(Component.literal("English"), b -> elegir("en_us"))
                .bounds(x, y, 200, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Español"), b -> elegir("es_es"))
                .bounds(x, y + 26, 200, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Español (México)"), b -> elegir("es_mx"))
                .bounds(x, y + 52, 200, 20).build());
    }

    private void elegir(String codigo) {
        Minecraft mc = Minecraft.getInstance();
        Idioma.guardar(codigo);
        Idioma.aplicar(codigo);
        mc.setScreen(siguiente.get());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.drawCenteredString(this.font, "Choose your language / Elige tu idioma", this.width / 2, this.height / 2 - 60, 0xFFFFFF);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true; // vuelve atrás sin elegir; se preguntará otra vez
    }
}
