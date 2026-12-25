# Moki Ninja de Bambú · Fase 2

[Vídeo de 15 segundos](moki-ninja.mp4) · [Atlas bebé](atlas-bebe.png) · [Atlas adulto](atlas-adulto.png) · [Mediciones](medidas.csv) · [Instrucciones de arte](prompts.md)

![Marcha en Inicio y giro en el escritorio](previa.png)

La columna izquierda muestra al bebé y la derecha al adulto. La fila clara representa Inicio y la oscura el escritorio. Es una simulación local de vestuario sobre fondos de contraste. Los recursos de la app siguen intactos.

## Recorrido visual

| Tiempo | Inicio | Escritorio |
| --- | --- | --- |
| 0–2,40 s | Marcha hacia la derecha. | Marcha hasta la esquina. El bebé da más pasos en la misma distancia. |
| 2,40–5 s | Giro de 0,36 s, vuelta hacia la izquierda y segundo giro. La cola se oculta en el centro y reaparece al otro lado. | A los 3 s empieza la esquina. Los cuatro dibujos incorporan la inclinación. Tras 0,84 s se gira la marcha 90° para subir. |
| 5–8 s | Dos repeticiones de apuntar, extender, recoger y volver a la postura de alerta. | Corte al suelo para comparar las mismas acciones. La bufanda conserva el lado al recoger la lengua. |
| 8–13 s | La cabeza baja hasta las manos en C16–C18, a 0,4 s por dibujo. | Secuencia de cuidados C16–C19. Los extremos de la bufanda descansan a un lado y la cola queda recogida al otro. |
| 13–15 s | Despertar y alerta. | Despertar desde el sueño profundo y alerta. |

## Resultado y límites

Se revisaron secuencias extraídas del vídeo, incluidos el cierre del paso, las dos direcciones del giro, la entrada y salida de la esquina, la lengua y el despertar. Se eliminó una segunda bufanda en el descanso del bebé, se corrigió la orientación de la espiral al trepar y se alinearon las poses de alerta y retirada. No se aprecian rellenos blancos en las espirales sobre el fondo oscuro.

La primera prueba con pivote fijo dejó la cola por debajo del suelo y los dedos detrás de la pared. El [visor de prueba](../../../../tools/moki_ninja/Review.kt) ahora reserva el largo de la cola y alinea cada pose de esquina con ambas guías. El controlador sigue trazando la misma trayectoria. Al integrar el look habrá que conservar estos ajustes de dibujo y verificar la zona táctil.

Los 750 fotogramas respetan las guías de la prueba. Se cubren 21 combinaciones de dibujo y orientación por edad en cada superficie. Las 40 celdas tienen un margen mínimo de 8 px, ningún píxel con alfa en los bordes y una sola región conectada con alfa superior a 12/255. La dimensión visible más larga del bebé es menor en las 20 comparaciones al aplicar el factor 0,72.

| Punta de la lengua en la celda de 384 px | Base | Ninja |
| --- | --- | --- |
| Bebé M14 | (365, 240) | (365, 240) |
| Bebé M15 | (327, 233) | (327, 233,5) |
| Adulto M14 | (338, 265,5) | (338, 265,5) |
| Adulto M15 | (337, 262,5) | (337, 263) |

Se mide el centro vertical de la última columna rojiza visible de la punta, antes de aplicar el anclaje en pantalla. El desfase de M14 de la [fase 1](../README.md) desaparece en las dos edades. El visor alinea los pies con el suelo. En el bebé, el extremo inferior de M14 y M15 difiere 2 px del atlas original. Al integrar se debe medir el contacto con el insecto una vez aplicados los anclajes reales.

## Correspondencia y reproducción

Cada hoja contiene 4 columnas y 5 filas de 384 px. Los índices empiezan en cero.

| Celdas | Uso |
| --- | --- |
| 0–3 | M4–M7, marcha y subida por pared mediante rotación. |
| 4–7 | M8–M11, transición de esquina. |
| 8–10 | G1–G3, giro de Inicio. Secuencia 8, 9, 10, 9 reflejada, 8 reflejada. |
| 11 | M0, alerta. |
| 12–15 | M13–M16, lengua. M13 ya apunta a la derecha. Evitar el espejo adicional que utiliza el atlas base. |
| 16–19 | C16–C19, descanso. |

El ensayo JVM compila [MokiMotionController](../../../../app/src/main/java/com/pixelpals/app/core/motion/MokiMotionController.kt), [HomeGait](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeGait.kt) y PetArtworkScale. Usa la función mokiStrikeFrame y lee la secuencia de cuidados de cada edad. La distancia, la cámara, la velocidad de Inicio y el recorrido de despertar son de prueba. Se eligieron celdas adultas de 269 px en Inicio y 216 px en escritorio. El giro propio de Inicio sustituye en la demostración el recurso de reposo usado por [HomeLocomotion](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt). Quedan pendientes el renderizado Android, el deslizamiento fino de los apoyos y la revisión en el OnePlus.

Desde la raíz, con JDK 17, la distribución local de Gradle 8.13 y FFmpeg con libx264, ejecutar

```bash
bash tools/moki_ninja/revisar.sh
diff docs/companion/moki-ninja-bambu/fase2/medidas.csv build/moki-ninja-bambu/fase2/revision/medidas.csv
```

El ensayo genera las medidas, la portada y el vídeo de 1280 × 824 px a 50 fotogramas por segundo dentro de build.
