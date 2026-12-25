# Moki Ninja de Bambú · Fase 3

[Reacciones, caza y terrario](rituales.mp4) · [Cuidados con objetos](objetos.mp4) · [Comparación con el original](cuidados.mp4) · [Registro del OnePlus](instrument.log)

![Contacto, camuflaje, caza y visita al terrario](previa.jpg)

En cada escena el bebé está a la izquierda y el adulto a la derecha. La prueba se ejecutó en un OnePlus NE2213 por USB, con un APK de instrumentación temporal independiente. El teléfono dibujó en Canvas fuera de pantalla. Se recuperaron los fotogramas y se montaron los vídeos en el ordenador. La prueba no necesita ventanas superpuestas, datos de partida ni acceso a la tienda.

## Vestuario y comportamiento

| Etapa | Movimiento, 20 celdas de 384 px | Cuidados, 24 celdas de 256 px |
| --- | --- | --- |
| Bebé | [Movimiento](movimiento-bebe.png) | [Cuidados](cuidados-bebe.png) |
| Adulto | [Movimiento](movimiento-adulto.png) | [Cuidados](cuidados-adulto.png) |

Los atlas mantienen los índices originales. Cada edad aporta 8 dibujos nuevos de movimiento y 20 de cuidados. Se conservaron M4–M11, M13–M16 y las cuatro poses de sueño de la [fase 2](../fase2/README.md). El giro propio de Inicio G1–G3 sigue en aquella hoja. Las poses de atención y camuflaje conservan la base en y = 300. Se recuperó la cola en C5 bebé y se corrigió la bufanda en C4 adulto. [Instrucciones de arte](prompts.md).

| Tiempo en el vídeo de reacciones | Qué se ve |
| --- | --- |
| 0–10,36 s | Calma, curiosidad, cariño y celebración. Se prueban las miradas laterales, la lengua corta, los emblemas y el confeti. |
| 10,36–11,68 s | Camuflaje M0–M12–M0. Se aclaran la piel y la ropa. Se conservan los ojos y la silueta. |
| 11,68–17,32 s | Primero observa al insecto, luego falla un intento y finalmente lo atrapa. El adulto se adelanta al bebé. |
| 17,32–21,40 s | Ritual de vigilancia con la dirección invertida y tiempo adicional de observación. |
| 21,40–25,72 s | Arrastre, postura de bola, aterrizaje y alcance con las dos manos. C5–C7 se prueban aquí porque no están en el clip normal de juego. |
| 25,72–39,24 s | Seguimiento de mariposas, desplazamiento al terrario, salto, observación sobre el soporte y regreso. |

En la [secuencia de captura](captura.jpg), M13 conserva la presa y M14 la sustituye por la lengua. El punto de MokiInsect cae sobre el color coral opaco en ambos atlas. Se comprueba también que la presa sigue visible en M14 cuando escapa. El probador usa el borde derecho del hocico de M13 más una separación de 0,045 celdas para aproximar el insecto. Se ensayan los dos sentidos en horizontal.

## Cuidados

[Ver los seis objetos](objetos.jpg) · [Puntos de contacto](anclajes.csv) · [Clips originales](clips.csv)

El vídeo de 24 s recorre comida, juego, caricias, limpieza, descanso y medicina. La prueba utiliza los dibujos de los utensilios de PixelPals, CareSpoonGeometry y la variante directa de CarePlayChoreography. Los 40 puntos del CSV están en píxeles de la celda de 256 px. Comida, juego y medicina se refieren a la boca, caricia a la cabeza y limpieza al cuerpo. La rama se coloca detrás de las patas sobre la línea de apoyo.

En la primera revisión con objetos, la mosca cruzaba un ojo y la cuchara tapaba demasiado el hocico. En [CareReview](../../../../tools/moki_ninja/fase3/CareReview.kt) se modificó la aproximación de la mosca para que alcance la boca desde abajo y desaparezca al recogerse la lengua. La cuchara pasó del 30 al 23 % del tamaño de celda y la hoja se separó de la cara. Son ajustes del probador. La comparación sin objetos reproduce las repeticiones del JSON, con el original arriba y Ninja debajo.

## Comprobaciones y límites

El [ensayo](../../../../tools/moki_ninja/fase3/Review.kt) usa MokiHunt, MokiInsect, la secuencia de InstinctExpression, SpecialMomentPainter, HabitatEncounter, HabitatDetails, SignatureVisit y SignaturePainter. Se eligieron los estímulos, la posición del terrario y la trayectoria de arrastre. La memoria se deja neutra. Se revisaron las 44 comparaciones y muestras de las transiciones. Los controles automáticos cubren [88 celdas](medidas.csv) y [1.581 fotogramas](timeline.csv), incluidos 600 de cuidados con objetos. El margen mínimo es de 8 px con alfa superior a 12/255, sin píxeles en los cuatro bordes externos. Con el factor 0,72, la dimensión visible mayor del bebé queda por debajo de la del adulto en las 44 parejas.

Para integrar el traje quedan tres puntos concretos.

- [MokiMotionController](../../../../app/src/main/java/com/pixelpals/app/core/motion/MokiMotionController.kt#L120) procesa CAMOUFLAGE, pero no se encontró una transición que entre en ese estado. Aquí se reproduce el clip directamente, redondeando cada paso de 420 a 440 ms a 25 fps. No se validó su activación autónoma.
- El M13 del traje ya mira hacia la derecha. Evitar el espejo adicional de [MokiBehavior](../../../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/MokiBehavior.kt#L58) y [HomeLocomotion](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt#L717). Revisar la colocación del insecto junto a la pared derecha y trasladar los ajustes de esquina de la fase 2.
- Aplicar los anclajes del traje al renderizador de cuidados y comprobar los gestos táctiles, las deformaciones corporales y las ventanas reales. El ensayo usa una cámara fija y no altera SpeciesCareRenderer, el comportamiento de producción ni el APK habitual. No mide memoria gráfica ni rendimiento.

## Repetición

Desde la raíz se pueden comprobar las trazas guardadas con `node tools/moki_ninja/fase3/check.mjs`. Para repetir la instrumentación se necesitan Android 35, build-tools 36.0.0, JDK 17, Kotlin de Gradle 8.13, ADB, Node, ImageMagick y FFmpeg. Con un dispositivo de prueba seleccionado en ANDROID_SERIAL se puede ejecutar lo siguiente.

```bash
set -euo pipefail
t=tools/moki_ninja/fase3
bash "$t/build.sh"
bash "$t/device.sh" "$ANDROID_SERIAL"
bash "$t/export.sh"
```

El script se detiene si ya hay una copia con el mismo identificador temporal. Al salir desinstala la copia que acaba de instalar.
