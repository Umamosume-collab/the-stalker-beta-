package com.thestalker;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

public class Heridas {
    /** true = nunca te mata: como mínimo te deja con medio corazón. Ponlo en false para que pueda matarte. */
    public static final boolean NO_MATAR = true;

    /** Quita corazones enteros (cada corazón son 2 puntos de vida). El daño ignora la armadura. */
    public static void quitar(ServerPlayer jugador, LivingEntity fuente, float corazones) {
        float dano = corazones * 2.0F;
        if (NO_MATAR) dano = Math.min(dano, jugador.getHealth() - 1.0F);
        if (dano > 0.0F) jugador.hurt(fuente.damageSources().magic(), dano);
    }
}
