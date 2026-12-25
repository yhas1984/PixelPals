# Taro Jardinero · Fase 3

[Reacciones y molinillo](rituales.mp4) · [Cuidados con objetos](objetos.mp4) · [Cuidados originales y vestidos](cuidados.mp4) · [Registro del OnePlus](instrument.log)

![Reacciones, molinillos y regadera en el OnePlus](previa.jpg)

El OnePlus NE2213 dibujó las dos edades en Canvas fuera de pantalla mediante una instrumentación temporal independiente. En cada pareja, el bebé aparece a la izquierda y el adulto a la derecha. Se recuperaron los fotogramas por USB y se montaron los vídeos en el ordenador. La prueba no abrió la partida, el lanzador ni una ventana de superposición. La copia temporal se retiró al terminar cada recorrido.

## Arte y clips

| Etapa | Movimiento, 8 × 5 celdas de 384 px | Cuidados, 4 × 6 celdas de 256 px |
| --- | --- | --- |
| Bebé | [Movimiento](movimiento-bebe.png) | [Cuidados](cuidados-bebe.png) |
| Adulto | [Movimiento](movimiento-adulto.png) | [Cuidados](cuidados-adulto.png) |

Se conservan los índices de los [clips](clips.csv). Cada etapa reúne 24 dibujos nuevos de cuidados y 12 de movimiento. M0–M3 corresponden a calma, M26–M27 a alegría y sorpresa, M28–M29 al contacto y M36–M39 al seguimiento. M30–M31 recuperan M2–M3. M24–M25 vienen de la [fase 1](../README.md). La marcha, el caparazón, el sueño lateral y las vistas de giro vienen de la [fase 2](../fase2/README.md). El giro de cuatro celdas usa G1, G3, G3 reflejada y G1 reflejada. Conservar las siete exposiciones de la fase 2 para la transición más suave de Inicio. [Instrucciones de generación](prompts.md).

## Reacciones e interacción

| Tiempo | Recorrido de 50,24 s |
| --- | --- |
| 0–10,96 s | Calma, curiosidad, cariño y celebración con InstinctExpression y SpecialMomentPainter. |
| 10,96–15,56 s | Saludo, sorpresa, contacto, entrada y salida del caparazón. |
| 15,56–36,44 s | Seis visitas al molinillo con marcha de aproximación, observación, giro y vuelta. |
| 36,44–39,44 s | Seguimiento de las abejas del invernadero con HabitatEncounter y HabitatDetails. |
| 39,44–50,24 s | Visita a la regadera, inclinación, caída de agua y regreso con SignatureVisit y SignaturePainter. |

[Secuencia de los dos molinillos](molinillo.jpg) · [Primera prueba a la izquierda y segunda a la derecha](ajustes.jpg)

En la primera ejecución el corazón tapaba el hocico del adulto en M38 y el molinillo quedaba bajo. En la segunda se desplazó el emblema y se elevó el juguete portátil. La simulación de Inicio usa [la maceta original](../../../../app/src/main/assets/home3d/starters/taro_toy.webp) con [PinwheelArtwork](../../../../app/src/main/java/com/pixelpals/app/feature/home/PinwheelArtwork.kt) para girar solo las aspas. La simulación de escritorio usa CarePropPainter sobre fondo oscuro y mira a la izquierda.

La [traza](timeline.csv) anota el ángulo lógico en centésimas de grado tras el signo @. Se comprueban cuatro poses de 360 ms durante los 1,44 s de observación y una muestra final del ángulo. [TaroPinwheel](../../../../app/src/main/java/com/pixelpals/app/core/motion/SpeciesInstinct.kt) produce 273,6° con brisa libre, 48° de ida y vuelta a cero en descubrimiento, 180° en práctica, 360° en práctica compartida y 540° en confianza. El ritual en dos impulsos termina en 225° para el bebé y 337,5° para el adulto. Las escenas se activan desde el ensayo.

## Cuidados

[Los seis cuidados](objetos.jpg) · [40 puntos de contacto](anclajes.csv)

El vídeo recorre comida con lechuga (0–4 s), juego con molinillo (4–9 s), caricias (9–12 s), cepillado del caparazón (12–16 s), descanso sobre musgo (16–21 s) y medicina (21–24 s). Los puntos se expresan en píxeles de la celda de 256 px. Comida y medicina siguen la boca, el juguete sigue el alcance de la pata y la mano y el cepillo siguen el caparazón. El musgo se dibuja detrás de Taro. Se redujo la cuchara al 20 % de la celda y se acercó el juguete a la pata en la segunda revisión. El ensayo usa CareSpoonGeometry y la variante directa de CarePlayChoreography. La comparación con el original reproduce las repeticiones de cada JSON.

## Validación y pendientes

Se revisaron las 64 comparaciones de ambas edades, muestras de las transiciones y los cambios entre ejecuciones. Los controles sobre [128 celdas](medidas.csv) y 1.856 fotogramas del recorrido final incluyen 600 fotogramas de cuidados con objetos. El margen mínimo con alfa mayor de 12/255 es de 16 px en el bebé y 10 px en el adulto. Los cuatro bordes están libres. El apoyo queda en 368 px en movimiento y 238 px en cuidados. Con el factor 0,74 el bebé es más pequeño en ambas dimensiones en las 64 parejas.

Los cambios de posición, escala de objetos y trayectorias se aplican al [ensayo](../../../../tools/taro_jardinero/fase3/Review.kt) y al [visor de cuidados](../../../../tools/taro_jardinero/fase3/CareReview.kt). En la integración habrá que trasladarlos a los renderizadores del traje, comprobar que el juguete elevado cabe en la ventana real y verificar los gestos táctiles. La prueba no mide rendimiento, activación autónoma o memoria gráfica. Los atlas permanecen fuera del APK habitual.

## Repetición

Desde la raíz se pueden revisar las trazas con `node tools/taro_jardinero/fase3/check.mjs`. Para repetir el dibujo en un dispositivo de prueba, usar JDK 17, la distribución local de Gradle 8.13, Android 35, build-tools 36.0.0, ADB, Node, ImageMagick y FFmpeg. Con ANDROID_SERIAL apuntando al dispositivo elegido, ejecutar

```bash
set -euo pipefail
t=tools/taro_jardinero/fase3
bash "$t/build.sh"
bash "$t/device.sh" "$ANDROID_SERIAL"
bash "$t/export.sh"
```

El APK se firma con una identidad temporal bajo build. El script conserva cualquier instalación previa del mismo identificador y solo desinstala la copia que acaba de instalar. La imagen de ajustes reúne los dos recorridos históricos y queda fuera de la exportación de una sola ejecución.
