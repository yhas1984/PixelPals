# Lumi Guardián Astral · Fase 3

[Magia, saltos y reacciones](rituales.mp4) · [Cuidados frente al original](cuidados.mp4) · [Árbol luminoso](arbol.jpg) · [Resultado del OnePlus](instrument.log)

![Parejas de bebé y adulto en el saludo, la magia, el salto y la visita al árbol](previa.jpg)

En cada pareja se ve al bebé a la izquierda con el factor de crecimiento 0,76 y al adulto a la derecha. Los dibujos del vestuario incorporan la diadema, el chaleco, la capa, los brazaletes delanteros y el orbe. La luz y las partículas se dibujan por separado.

## Material de trabajo

| Edad | 40 posiciones de movimiento, 384 × 384 px | 24 posiciones de cuidados, 256 × 256 px |
|---|---|---|
| Bebé | [Movimiento](movimiento-bebe.png) | [Cuidados](cuidados-bebe.png) |
| Adulto | [Movimiento](movimiento-adulto.png) | [Cuidados](cuidados-adulto.png) |

Por edad se han preparado 24 dibujos de movimiento y 24 de cuidados en esta fase. Se conservaron las posiciones de los atlas de la app. Las hojas se separaron por regiones conectadas para conservar las orejas que cruzaban la cuadrícula provisional. Se ajustó la transparencia residual, se encajó cada silueta con escala uniforme y se repuso el orbe ausente en la sacudida del adulto, C14. [Instrucciones de arte](prompts.md).

Las 16 posiciones restantes de cada edad reutilizan la [fase 2](../fase2/README.md). M4–11 corresponden a su marcha y M12–15 a perfil, tres cuartos, frente y perfil. M32–35 corresponden a las celdas 11, 13, 15 y 15 de aquella hoja. Las poses intermedias de descanso y la puesta en escena del giro de cinco pasos se mantienen en la fase 2. Para la integración hay que conservar esa secuencia y aplicar el espejo del look. M14 oculta la cola y no lleva luz de orbe.

## Recorrido del OnePlus

| Tiempo | Escena de [rituales.mp4](rituales.mp4) | Qué se comprobó |
|---|---|---|
| 0–3,68 s | Saludo | Entrecierra los ojos, levanta una pata y aparece un corazón. |
| 3,68–6,32 s | Magia | Mira el orbe y levanta la pata hacia él. La estrella de juego se distingue del orbe. La captura simulada produce un corazón. |
| 6,32–9,44 s | Salto y ataque juguetón | Impulso, vuelo, aterrizaje y recuperación M16–23 y M28–31. La capa se levanta sobre el lomo. |
| 9,44–19,84 s | Árbol luminoso | Aproximación, atención al árbol, respuesta de las hojas y vuelta. El bebé llega al gesto de la pata algo más tarde que el adulto. |
| 19,84–23,44 s | Agradecimiento | Destellos dorados tras la comida. |
| 23,44–27,04 s | Buenas noches | Parpadeo y destello de despedida con intensidad reducida. |

En [cuidados.mp4](cuidados.mp4) se ve arriba el original y debajo el atuendo. La secuencia incluye comida (0–4 s), juego (4–9 s), caricias (9–12 s), limpieza (12–16 s), descanso (16–21 s) y medicina (21–24 s). Los tiempos siguen las repeticiones de [los clips de cuidados](clips.csv).

## Alcance y resultados

- La [instrumentación](../../../../tools/lumi_astral/fase3/Review.kt) se ejecutó por USB en un OnePlus NE2213. Dibujó en Canvas fuera de pantalla las 64 comparaciones de ambas edades y los 676 fotogramas del recorrido a intervalos simulados de 40 ms. Se revisaron las hojas completas, los paneles de cuidados y muestras de los dos vídeos. La primera pasada reveló que el visor reutilizaba el alfa de la sombra al saltar. Se separó la pintura de la sombra, se añadió una aserción de opacidad y se repitió la prueba. Se retiró el paquete temporal com.pixelpals.qa.lumiastral3.
- [Mediciones](orbes.csv) y [traza de escenas](timeline.csv). Las 128 celdas tienen un margen mínimo de 16 px con alfa superior a 12/255, una banda externa de 4 px totalmente transparente y base inferior exclusiva de 368 o 238 px. La base mide el extremo de la silueta. No identifica qué pata soporta el peso.
- El [lector de atlas](../../../../tools/lumi_astral/fase3/Atlas.kt) localiza la mayor región turquesa de la cola, excluyendo ojos y broche. Las coordenadas u y v están normalizadas antes del espejo. Entre M36 y M39, la distancia máxima entre centros es 1,80 px en bebé y 2,24 px en adulto. Es una medida de estabilidad local del orbe.
- Se usaron LumiMotionController para los dos primeros toques, LumiMagicPainter para los efectos y SignatureVisit, HabitatEncounter y SignaturePainter para el árbol con ubicación fija y memoria neutra. La cámara, la altura de vuelo, el momento de captura de la estrella y la selección de respuestas son de ensayo. No se dispararon eventos de partida, compras ni cambios de vínculo.
- El vestuario sigue fuera de la app. Quedan por validar la interacción táctil real, los anclajes de boca y utensilios sobre las nuevas poses, las deformaciones corporales, el escritorio real y las transiciones con otros estados. Los cuatro PNG suman 14 000 337 bytes de trabajo. El APK de prueba contiene además originales y escenarios. Este ensayo no mide memoria gráfica ni rendimiento.

## Repetición

La comprobación de los CSV guardados se ejecuta desde la raíz con `node tools/lumi_astral/fase3/check.mjs`. Para repetir el dibujo en un dispositivo de pruebas con un solo destino ADB y el paquete temporal libre, usar el SDK Android 35, build-tools 36.0.0, Kotlin de Gradle 8.13 y FFmpeg.

```bash
set -euo pipefail
b=build/lumi-astral-review/fase3
t=tools/lumi_astral/fase3
pkg=com.pixelpals.qa.lumiastral3
bash "$t/build.sh"
adb install --no-incremental -t "$b/android/render.apk"
trap 'adb uninstall "$pkg"' EXIT
adb shell am instrument -w "$pkg/.Review" | tee "$b/instrument.log"
grep -q 'PASS model=' "$b/instrument.log"
adb exec-out run-as "$pkg" tar -cf - files > "$b/capturas.tar"
tar -xf "$b/capturas.tar" -C "$b"
bash "$t/export.sh"
```
