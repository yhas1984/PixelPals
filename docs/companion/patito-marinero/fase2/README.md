# Patito Marinero · Fase 2

[Vídeo a velocidad normal](normal.mp4) · [Selección al 25 %](lento.mp4) · [Comparativa de las edades](previa.png) · [Inicio](inicio.png) · [Escritorio](escritorio.png) · [Mediciones](medidas.csv)

El estudio contiene 40 dibujos completos. Cada [hoja de bebé](atlas-bebe.png) y [de adulto](atlas-adulto.png) tiene 4 columnas y 5 filas de 256 px. Las cuatro primeras filas corresponden a M0–M15 del banco de movimiento. La quinta reúne C16–C19 del banco de cuidados. El dibujo M5 se conserva por compatibilidad y no se incluye en el vuelo habitual. Para la integración futura habrá que separar los dos bancos y completar los cuidados. No se ha modificado la aplicación ni el catálogo.

## Decisiones de dibujo

- La pata adelantada del adulto muestra la membrana y los dedos en M11 y M14. La camiseta termina por encima de las patas y deja libres las alas.
- El adulto pasa de tres botones a dos para que el inferior no se confunda con el dobladillo. Pueden quedar ocultos por el agua, el ala o la postura de descanso.
- El gorro del bebé conserva la inclinación y el mechón. En marcha quedan 17 px por encima del gorro. La fase 1 utilizaba celdas provisionales de 288 px. Estas pruebas ya entran en la cámara de 256 px.
- Durante el aleteo M4 ↔ M9 el bebé mantiene ambos ojos abiertos. Se retiró el parpadeo que se repetía en cada batida y se mantiene la expresión con ojos cerrados de M6. El adulto conserva el guiño.
- La altura de pie se estima en 109 y 146 px en Inicio y 127 y 169 px en el escritorio para bebé y adulto respectivamente. Se aplican las escalas del juego a un actor de 290 unidades y un sprite de referencia de 240 px.

## Qué se comprobó

| Secuencia | Referencia y resultado |
|---|---|
| Marcha | M10–M15. La distancia de una vuelta equivale a media talla. Se utiliza `DuckGait` con una cadencia de prueba de 130 ms por dibujo. En cada edad el ancla bordada mantiene su posición durante los seis pasos. |
| Vuelo | M8 → M4 ↔ M9. El centro del ancla se mantiene entre ambas posiciones de ala. La escala de reproducción es fija. |
| Aterrizaje | M6 → M7 → M8. Se comparó el recorrido de `DuckHop` en ambos sentidos con 0, 32 y 260 px de altura libre. Llegada al suelo sin altura residual, con la misma sucesión de fotogramas. |
| Nado | M0–M3 a 250 ms. Se revisó el paso del agua delante de la camiseta y se preservaron las gotas separadas. Es el ciclo de nado del atlas. La marcha ordinaria en tierra usa los seis pasos. |
| Descanso | C16 → C17 → C18 → C19 a 500 ms por entrada del clip, con sus repeticiones. Inicio usa C16–C18. El último dibujo corresponde al descanso de cuidados. |

El borde inferior exclusivo de apoyo es 239 en bebé y 235 en adulto durante la marcha y la llegada al suelo, y 238 en descanso. Las 40 celdas mantienen al menos 9 px transparentes de margen. Las mediciones de apoyo usan alfa superior a 12 y el margen final cuenta cualquier píxel visible de la muestra. El ancla se estima por el color dorado en la parte alta del gorro. Se verifican expresamente el paso, la postura de pie y el batido de alas.

## Reproducción

Los vídeos son pruebas locales ampliadas y sin audio. El comparador usa las clases Kotlin compiladas de [marcha](../../../../app/src/main/java/com/pixelpals/app/core/motion/DuckGait.kt), [salto](../../../../app/src/main/java/com/pixelpals/app/core/motion/SpeciesInstinct.kt) y [escala](../../../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt). La cámara acompaña parte del desplazamiento para mantener ambas edades dentro del encuadre. El vídeo lento contiene menos vueltas y una pausa de sueño más breve. Se revisaron las láminas y fotogramas extraídos de los dos vídeos. La superposición de Android, el servicio y los límites reales de la ventana táctil quedan para la integración.

Desde la raíz, con JDK 17, Lato, FFmpeg, Gradle 8.13 y una compilación debug actual. El [script](../../../../tools/patito_marinero/fase2/revisar.sh) utiliza la compilación aislada local si existe y contrasta sus fuentes de movimiento con el proyecto. También se puede elegir la raíz de la compilación con `DEBUG_ROOT=.`. El [comparador](../../../../tools/patito_marinero/fase2/Marinero.java) reconstruye las hojas y las pruebas desde las [seis láminas fuente](fuentes/).

```sh
bash tools/patito_marinero/fase2/revisar.sh --check
bash tools/patito_marinero/fase2/revisar.sh
```
