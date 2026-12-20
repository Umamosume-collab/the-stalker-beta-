# The Stalker (Forge 1.20.1)

## Compilar
Necesitas **JDK 17** (Temurin) e internet. La primera vez tarda varios minutos.

1. Descomprime la carpeta.
2. Abre una terminal dentro de `thestalker`.
3. Windows: `gradlew.bat build` · Mac/Linux: `./gradlew build`
4. Copia `build/libs/thestalker-1.20.1-1.9.0.jar` a la carpeta `mods` de tu Minecraft con Forge 1.20.1 (47.x).

Sin instalar nada: sube el contenido de la carpeta (incluida `.github`) a un repositorio de GitHub,
entra en *Actions* > *compilar* y descarga el `.jar` desde la ejecución terminada.

## Probar
- Huevo en la pestaña creativa de huevos generadores, o `/summon thestalker:stalker`.
- Colócalo fuera de una casa con ventana de cristal, a menos de 16 bloques, con la parte baja
  de la ventana a poca altura del suelo.
- Dificultad distinta de Pacífico y `/gamerule mobGriefing true`.
- 5 golpes, se rompe la ventana, 10 s de niebla y canción (jugadores a menos de 32 bloques).
- Después descansa 30 s. El volumen de la canción usa el control "Criaturas hostiles".

## Aparición automática
Solo de noche, en la superficie del mundo principal: cada 3 minutos de noche, al aire libre,
cerca de una ventana a menos de 16 bloques de un jugador. Si no hay sitio válido, reintenta cada 30 s.
Solo uno a la vez. Se va al acabar la niebla, al amanecer o tras 2 minutos sin romper nada.

## Lurker (el que sale de detrás del árbol)
- Aparece solo 3 veces de día y 5 de noche, detrás de un árbol a 18-30 bloques de un jugador.
- Cada fase se reparte en tramos (1 aparición por tramo, a hora al azar), así que nunca salen todas juntas.
- Dice `<Lurker> come here` (en el chat) cuando estás a menos de 24 bloques, y lo repite cada 10 s.
- Se queda detrás del tronco (imagen 1, asomando la cabeza) y se coloca siempre al lado contrario al tuyo.
- Cuando te acercas a 3-5 bloques (al azar cada vez) sale corriendo con la imagen 2 y 4 frames de carrera.
- Al alcanzarte: cara a pantalla completa 1,4 s, gritos, pantalla negra y ceguera unos 7 s. No hace daño.
- Si no te alcanza en 20 s, nadie se acerca en 3 min o talan el árbol, desaparece.
- Probar: huevo "Lurker" o `/summon thestalker:lurker` cerca de un árbol (busca uno a menos de 20 bloques).
- Ajustes: apariciones por día/noche en `LurkerSpawner.java`; distancia de salida, velocidad y tiempos en `LurkerEntity.java`.

## Visitor (la silueta fuera de la ventana)
- Aparece solo cada 6 a 10 minutos, si estás dentro de un edificio con ventana o puerta, a 2 bloques fuera de ella y en el suelo.
- Se queda quieto y mirando (imagen plana). No ataca ni hace daño.
- Cuando estás a menos de 14 bloques suenan susurros (audio `susurros.ogg`, 5 s, se repite mientras sigas cerca).
- Si pasas cerca (menos de 8 bloques) un total de 60 s, la vista te parpadea en negro y desaparece.
  Si te alejas, el contador baja poco a poco. Si nadie se acerca, se va solo a los 4 minutos.
- Probar: huevo "Visitante" o `/summon thestalker:visitor` (se queda donde lo pongas).
- Ajustes: tiempos y distancias arriba en `VisitorEntity.java`; frecuencia en `VisitorSpawner.java`.
- Para cambiar los susurros, sustituye `src/main/resources/assets/thestalker/sounds/susurros.ogg`
  por tu audio (ogg, **mono**, unos 5 s).

## Intruso (el de los pies de la cama)
- Cuando te acuestas de noche, el 40 % de las veces viene. Solo viene uno a la vez.
- Secuencia (unos 4 s): sube una mano del colchón por los pies de la cama, la arrastra hacia ti,
  la esconde, y asoma la cabeza con cuernos por los pies de la cama.
- Si hay un bloque detrás de los pies, se asoma por un lado libre de los pies.
- Después: jumpscare (fogonazo blanco con la cara), te quita 3 corazones y te levanta de la cama.
  Sigue siendo de noche porque todo pasa antes de que Minecraft salte la noche (100 ticks durmiendo).
- Si te levantas antes de que acabe, no pasa nada y se va.
- Para probarlo: `/intruso` (necesita permisos / trucos) y luego duerme de noche (`/time set night`).
- Ajustes: probabilidad en `IntruderSpawner.java`; tiempos y corazones en `IntruderEntity.java`;
  posiciones de la mano y la cabeza en `IntruderRenderer.java`.

## Temblor al correr (Lurker)
- Mientras un Lurker corre hacia ti, la pantalla tiembla: suave a 28 bloques y cada vez más fuerte según se acerca.
- Solo es visual (no mueve hacia dónde miras). Ajustes en `ClientShake.java`: `RADIO` y `GRADOS_MAX`.

## Asomado (en la ventana: la cabeza con cuernos y el delgado azulado)
- Solo de noche, cada 2-4 minutos de noche, si estás dentro de un edificio: aparece **uno de los dos** (al azar)
  fuera de una ventana que veas (a 4-13 bloques), asomando por detrás del alféizar. No hace nada.
  - Cabeza con cuernos: negra (la misma del Intruso).
  - Delgado: la imagen con la máscara y los dedos largos, en tonos azules de noche (cuerpo azul marino casi negro,
    cara pálida azulada). Se ve la cara y un poco de los brazos por la ventana.
- Si te pones justo delante de la ventana (menos de 2,6 bloques), la vista parpadea en negro y desaparece.
  Si nadie se acerca, se va a los 3 minutos, al amanecer o si rompen la ventana.
- En la cama sigue siendo el Intruso: su cabeza con cuernos asoma por los pies de la cama (solo de noche).
- Probar: `/time set night`, ponte dentro de una casa mirando una ventana y escribe `/asomar`
  (o `/asomar delgado` / `/asomar cuernos`). También hay huevo "Asomado" (variante al azar; con huevo no depende
  de la noche ni de la ventana).
- Ajustes: frecuencia y distancias en `PeekerSpawner.java`; tiempos y distancia de parpadeo en `PeekerEntity.java`;
  tamaño, altura y colores en `PeekerRenderer.java`. La textura azul es `textures/entity/delgado.png`.

## Retos (la ventana de error con la sonrisa)
- Al conseguir ciertos logros aparece la ventana de error (el vídeo, con su sonido) y te piden algo con texto en pantalla,
  por ejemplo `give me iron`. Después queda el texto arriba con la cuenta atrás y suena la canción de fondo (en bucle).
- Cuanto más difícil es lo que piden, más tiempo te dan. Cuanto menos tiempo te queda, más rápida suena la canción
  (hasta el doble en los últimos segundos) y en los últimos 30 s la pantalla late en rojo.
- Si tienes el objeto en el inventario antes de que acabe el tiempo, el reto termina y la canción para.
  Si no: **mueres al instante** (grito y pantalla de muerte; también en creativo y aunque lleves tótem). Si ya tienes el objeto al empezar, no hay reto.
- Solo hay un reto a la vez. Se cancela si mueres o sales del mundo.

| Logro (Stone Age, etc.) | Te piden | Tiempo |
|---|---|---|
| Getting an Upgrade (pico de piedra) | `give me coal` (carbón) | 2 min |
| Stone Age (picar piedra) | `give me iron` (lingote de hierro) | 5 min |
| Suit Up (armadura de hierro) | `give me gold` (lingote de oro) | 7 min |
| Acquire Hardware (fundir hierro) | `give me diamonds` (diamante) | 10 min |
| Diamonds! | `give me obsidian` (obsidiana) | 7 min |
| Ice Bucket Challenge (obsidiana) | `give me a blaze rod` (vara de blaze) | 15 min |
| Into Fire (vara de blaze) | `give me an ender pearl` (perla de ender) | 20 min |

- Probar: `/reto` empieza uno ya (al azar entre los que aún no tienes) y `/reto parar` lo cancela. Necesitan permisos.
  Para probar con un logro de verdad: `/advancement revoke @s only minecraft:story/mine_stone` y vuelve a picar piedra.
- Ajustes: la tabla de logros, objetos, textos y segundos está arriba en `Retos.java` (`RETOS`); `MORIR_AL_FALLAR = false` en `Retos.java`
  cambia la muerte por susto + ceguera + `CORAZONES_CASTIGO` corazones. La velocidad de la canción en `ClientChallenge.java`.
- Para cambiar la canción: sustituye `sounds/reto.ogg`. El vídeo está como 51 imágenes en `textures/gui/error/` (10 por segundo)
  y su sonido en `sounds/error.ogg`.

## Brazo (el de la esquina con el brazo largo)
- Cada 5-9 minutos, de día o de noche, aparece a 9-16 bloques delante de ti, asomando la cabeza por detrás de una esquina
  (un lado de la cabeza se ve y una pared cercana tapa el otro). Va estirando un brazo larguísimo hacia ti, 0,6 bloques por segundo.
- Si el brazo te alcanza: susto con la máscara a pantalla completa y **mueres** (1,2 s después, para que se vea la cara).
- Para librarte: **corre** o **pasa por una puerta** (o una valla con puerta) y desaparece. Si te alejas más de 30 bloques o pasan
  2,5 minutos, también se va. Solo hay uno a la vez.
- Canción (`sounds/brazo.ogg`): suena en bucle desde que aparece, también después de que desaparezca. Una vez desaparecido,
  se apaga con un fundido en cuanto te das la vuelta y miras hacia donde estaba (después de haber apartado la vista),
  o 30 segundos después de que desapareciera si no lo haces. Si mueres, para al momento. El volumen usa "Criaturas hostiles".
- Probar: `/brazo` lo hace aparecer ya delante de ti (si no hay esquina buena, lo pone a la vista sin pared). Necesita permisos.
  Mejor en un pasillo, una cueva o junto a una casa. `/kill @e[type=thestalker:reacher]` lo quita.
- Ajustes: frecuencia, distancias y búsqueda de esquina en `ReacherSpawner.java`; velocidad del brazo (`VELOCIDAD`), cuándo se escapa
  y el tiempo hasta morir en `ReacherEntity.java`; la canción en `ClientArm.java` (`TICKS_COLA`, `MIRA_AHI`).
- Las texturas (cabeza, mano, cara del susto) salen de la imagen del delgado; se pueden cambiar en `textures/entity/reacher_*.png`
  y `textures/gui/jumpscare_reacher.png`.

## Menú de idioma
- La primera vez que pulsas "Un jugador" (antes de elegir mundo) sale un menú con **English / Español / Español (México)**.
  Cambia el idioma de todo el juego (es el idioma de Minecraft) y se acuerda de lo que elegiste
  (`config/thestalker-idioma.txt`; bórralo para que vuelva a preguntar).
- En cualquier momento: `/idioma` vuelve a abrir el menú.
- Los textos del mod están en inglés, español y español de México. El texto de los retos (`give me iron`...) siempre sale en inglés.

## Daño
- Lurker (el del árbol): 5 corazones. Intruso: 3 corazones. El daño ignora la armadura.
- Por seguridad nunca te mata: te deja como mínimo con medio corazón. Para cambiarlo, pon
  `NO_MATAR = false` en `Heridas.java`.

## Ajustes
- Frecuencia: `MINIMO` y `MAXIMO` en `NaturalSpawner.java`.
- Golpes, radio y espera: arriba en `BreakWindowGoal.java`.
- Densidad de la niebla: `DISTANCIA` en `ClientFog.java`.
- Tamaño: `ALTO` en `StalkerRenderer.java`.
- Canción: `src/main/resources/assets/thestalker/sounds/cancion.ogg`.
