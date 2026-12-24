# Ginger Coquette · Fase 2

[Visor interactivo](index.html) · [Comparación de 24 s](ginger-coquette.mp4) · [Inicio a un cuarto de velocidad](camara-lenta.mp4) · [Diseño de fase 1](../README.md)

La prueba compara el dibujo original arriba y Coquette debajo. La bebé conserva el factor de crecimiento 0,70. El precio propuesto de 200 monedas incluye ambas etapas. Los dibujos de esta fase solo se usan en el ensayo y quedan fuera de la app.

![Marcha en el visor de movimiento](marcha.png)

## Secuencias

| Inicio | Escritorio | Qué se ve |
|---|---|---|
| 0–4,20 s | 12–16,20 s | Cuatro ciclos de marcha y dos giros de medio segundo. La dirección inicial se invierte en la segunda toma. |
| 4,20–5,34 s | 16,20–17,34 s | Transición de pie a sentada por M18, M17, M16 y M0. |
| 5,34–8,64 s | 17,34–20,64 s | Descanso desde la posición sentada y despertar. La bebé se estira y la adulta abre los ojos antes de incorporarse. |
| 8,64–12 s | 20,64–24 s | Descanso desde la posición de pie y segundo despertar. |

## Ajustes y revisión

- **Marcha.** Se revisaron las cuatro zancadas M4–M7, las patas que se ocultan entre sí y el cruce de la pata delantera frente al vestido. En las poses revisadas no se aprecia otra pata duplicada. La pose de aseo corregida en fase 1 queda fuera de este ciclo.
- **Apoyo.** Cada dibujo se alineó con la referencia vertical de Ginger. Las 25 celdas preparadas tienen su extremo inferior visible en 368 de 384 px, con un umbral de alfa superior a 38/255 antes del balanceo. El margen mínimo a ese umbral es de 16 px. Se comprobó además una banda exterior de 4 px completamente transparente. En M18 bebé queda libre el espacio entre la cola y la cabeza. No se corrigió el blanco del atlas original que aparece arriba en la comparación.
- **[Giro](giro.png).** La bebé original dispone de 19 celdas. El [escritorio](../../../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/GingerBehavior.kt#L616) conserva M18 al girar y refleja la figura. [Inicio](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt#L389) reserva la secuencia completa para la hoja de 24 celdas. En la adulta original M22 mira al lado contrario de M18 antes de la pose frontal M23. En la propuesta se usan los dibujos de pie M18, T22, T23, T22 reflejado y M18 reflejado, con 100 ms por paso. Se descartó la primera propuesta que hacía sentarse a la bebé. T22 y T23 son referencias del prototipo, sin nuevos índices en la app.
- **[Descanso](descanso.png).** La adulta conserva el mismo lazo, falda y cola entre M20 y M21. Se usan los párpados entreabiertos sobre la pose dormida, con el borde suavizado alrededor de los ojos. La bebé mantiene el descanso de una sola pose M2 y el estiramiento M3. La transición de sentada a dormida sigue siendo más breve que la de la adulta.

[Poses de bebé](qa-bebe.png) · [Poses de adulta](qa-adulta.png) · [Fuentes e instrucciones artísticas](prompts.md)

## Evidencia y límites

Se ejecutó una instrumentación desechable y sin permisos de superposición en un OnePlus NE2213. Android dibujó sobre un Canvas fuera de pantalla. Se retiró el paquete al terminar. Las tomas representan dos perfiles del motor con recorridos programados. No son grabaciones de la aplicación instalada ni del lanzador. La prueba usa las clases de postura, reposo y giro de Ginger, HomeGait y las escalas del proyecto. El [guion de prueba](../../../../tools/ginger_coquette/Review.kt) reproduce la marcha de escritorio por distancia y los tiempos del despertar. El tamaño de referencia de escritorio se fijó en 200 px para encajar ambas columnas. Los 50 fotogramas por segundo expresan la frecuencia del muestreo.

Se revisaron las hojas completas, muestras del vídeo normal y de la cámara lenta y los fotogramas consecutivos del giro. Las comprobaciones recorrieron 1.200 instantes por edad y comprobaron las dos orientaciones, el orden de las zancadas, el giro sin desplazamiento y la salida del descanso. El visor se probó en Chrome a 360 y 1280 px de ancho.

[Resultado de Android](instrument.log) · [Mediciones por pose](control.csv) · [Traza de las dos edades](frames.csv) · [Preparación de dibujos](../../../../tools/ginger_coquette/Frames.kt) · [Compilación del ensayo](../../../../tools/ginger_coquette/build.sh)

Desde la raíz se pueden repetir los controles de los CSV con `node tools/ginger_coquette/check.mjs`.

El lazo cambia de lado cuando se refleja el personaje. Hay pequeñas variaciones en el pelaje, la forma de la cara y el volumen del vestido entre dibujos. Antes de integrar conviene comprobar en ambas orientaciones la continuidad de esos detalles, las transiciones con el trepador, el ovillo, los cuidados y el coste del conjunto. Esta fase no mide memoria, consumo ni fluidez de la aplicación.
