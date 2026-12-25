# Taro Jardinero · Fase 4

[Comparativa del OnePlus](comparativa.mp4) · [Objetos y gestos](contactos.jpg) · [Manifiesto](pack/manifest.json) · [Instrumentación](instrument.log)

![Dibujo en fondo oscuro y claro](comparativa.png)

## Paquete de ambas edades

Los cuatro atlas PNG de la [fase 3](../fase3/README.md) suman 19.934.169 bytes. El paquete ocupa 2.288.684 bytes con los dos retratos, las vistas adicionales del giro de Inicio y el manifiesto de 24.044 bytes. El ahorro del 88,52 % corresponde a los archivos de arte. El APK de ensayo incluye también los originales y referencias de medida. La integración con PixelPals queda para la fase 5.

| Uso | Celda virtual | Calidad WebP |
| --- | ---: | ---: |
| Marcha y giros | 240 px | 85 |
| Calma, caparazón, contacto, gestos, sueño y curiosidad | 288 px | 90 |
| Cuidados | 256 px | 90 |
| Retrato centrado a partir de M24 | 128 px | 95 |

El [estudio de compresión](profiles.csv) combina tres tamaños de movimiento y un perfil mixto con distintas calidades. La selección reserva más resolución a las poses sostenidas. Frente a aplicar el mismo reparto de calidades con movimiento de 240 px, añade 232.688 bytes. El color tiene compresión con pérdida. Se mantiene el canal alfa exacto de cada referencia a su resolución de destino. El [codificador](../../../../tools/lumi_astral/fase4/encode.cpp) recorta el área transparente, conserva dos píxeles de margen y mantiene el retrato cuadrado. El pivote sigue en las coordenadas del dibujo original para evitar desplazamientos por redondeo.

Cada edad tiene 69 identificadores y 63 texturas. Antes de empaquetar, se compara el RGBA completo de G1 con M12, G3 con M13, M30 con M2 y M31 con M3. M14 y M15 reutilizan los reflejos de M13 y M12. El giro de Inicio conserva siete exposiciones y el de escritorio cuatro. Los [clips](../fase3/clips.csv) conservan los tiempos y repeticiones del original. El vídeo de revisión usa una cadencia de inspección y muestra las cuatro celdas distintas de cada cuidado.

## Memoria en el OnePlus

El [lector de prueba](../../../../tools/taro_jardinero/fase4/GardenerPack.kt) verifica cada archivo, comparte las texturas mediante referencias débiles y permite retener solo el grupo que necesita cada consumidor. La prueba simula dos consumidores de calma y marcha en el mismo proceso. Ambos obtienen los mismos doce objetos. Las cifras siguientes suman allocationByteCount de los bitmaps distintos de cada grupo en MiB.

| Grupo | Bebé | Adulto |
| --- | ---: | ---: |
| Ambos atlas PNG de una edad, ARGB_8888 | 28,50 | 28,50 |
| Todas las texturas WebP de una edad, ARGB_8888 | 9,78 | 10,31 |
| Todas las texturas WebP de una edad, HARDWARE | 11,12 | 11,96 |
| Calma y marcha compartidas, ARGB_8888 | 1,83 | 1,96 |
| Calma y marcha compartidas, HARDWARE | 2,05 | 2,28 |
| Con giro de Inicio, HARDWARE | 2,64 | 2,94 |
| Con giro de escritorio, HARDWARE | 2,34 | 2,61 |
| Con seguimiento del molinillo, HARDWARE | 2,98 | 3,20 |
| Con un cuidado, máximo de seis, HARDWARE | 2,71 | 3,11 |
| Con entrada y salida del caparazón, HARDWARE | 3,61 | 3,72 |
| Solo sueño, HARDWARE | 0,79 | 0,74 |

Se ejecutaron cinco rondas por configuración, después los grupos adicionales y 24 alternancias de edad con cuidados por proceso optimizado. Durante las alternancias se midieron como máximo 3,11 MiB por grupo HARDWARE. Cada fila cuenta solo las texturas solicitadas. Android puede conservar otros recursos y las cifras no miden el pico de GPU. La primera carga compartida HARDWARE tardó 52,75 y 55,38 ms, incluida la verificación de los archivos. Conviene precargar fuera del hilo de dibujo.

| Mediana de PSS del proceso de ensayo tras la primera ronda | Bebé | Adulto |
| --- | ---: | ---: |
| Atlas completos | [92,82 MiB](sheets-bebe.csv) | [78,32 MiB](sheets-adulto.csv) |
| Grupo compartido ARGB_8888 | [31,60 MiB](software-bebe.csv) | [31,82 MiB](software-adulto.csv) |
| Grupo compartido HARDWARE | [28,66 MiB](hardware-bebe.csv) | [28,26 MiB](hardware-adulto.csv) |

La PSS incluye el proceso y los búferes del ensayo. La repetición de los atlas en particular tiene variaciones de unos 29 MiB entre muestras. La columna graphicsKiB de Android tampoco contabiliza por completo los bitmaps HARDWARE. Estos resultados sirven para decidir qué cargar y deben repetirse en la aplicación integrada.

## Ajustes y validación visual

Se utilizó una instrumentación independiente en el OnePlus NE2213 por USB, con HardwareRenderer e ImageReader fuera de pantalla. Se compararon imágenes originales y optimizadas en dos fondos, con igual tamaño de celda para observar los detalles. La [lámina de contactos](contactos.jpg) aplica el factor de crecimiento 0,74 al bebé a la izquierda. En los primeros cuatro paneles se ve el molinillo de maceta arriba y el portátil abajo. Los siguientes muestran comida, comienzo del juego, pata levantada, caricia, limpieza, descanso, medicina y el emblema de curiosidad. Se usaron los pintores del proyecto y una selección de sus dependencias.

Se superaron las ocho ejecuciones finales. Los 87 paneles de la [ruta ARGB_8888](sequence.csv) y la [ruta HARDWARE](hardware.csv) tienen idénticos hashes de imagen en este dispositivo. Las [126 texturas](pixels.csv) reconstruidas conservaron el alfa y el apoyo de sus referencias a la resolución seleccionada. Los 40 puntos de contacto tenían alfa superior a 200/255. La comparación con PNG nativo, incluyendo ambos fondos y el cambio de tamaño, dio 35,32 dB de PSNR para bebé y 33,95 dB para adulto. Al ampliar se suavizan la paja del sombrero y las costuras. En los paneles revisados no se observaron nuevos recortes. La copia temporal se retiró al terminar.

- Los puntos de juego C4 de la fase 3 caían en transparente en las dos edades. El [empaquetador](../../../../tools/taro_jardinero/fase4/package.mjs) los lleva a (200, 210) de la celda de 256 px. En la primera pasada, al seguir la pata apoyada, el molinillo adulto cruzó la separación entre filas. El [ensayo](../../../../tools/taro_jardinero/fase4/PackReview.kt) limita su descenso a medio diámetro por encima del suelo.
- El lecho de musgo se centra según sus límites dibujados y se eleva un 7,2 % de la celda. La cuchara, el emblema, la maceta y el juguete elevado conservan los ajustes de la fase 3.
- En la integración habrá que usar estos puntos y posiciones, compartir el lector entre superficies del mismo proceso y preparar los grupos en segundo plano. Falta medir con Inicio, la superposición, la evolución y los gestos reales. La sesión de prueba no abrió la partida ni solicitó permisos de superposición.

## Reproducción

Desde la raíz, con Node, ImageMagick, FFmpeg, C++20, libpng, libwebp, JDK 17, la distribución local de Gradle 8.13, Android 35, build-tools 36.0.0 y ADB. Para repetir la instrumentación, indicar el dispositivo de prueba en ANDROID_SERIAL. El script conserva instalaciones preexistentes y desinstala solo su copia de QA.

```bash
set -euo pipefail
t=tools/taro_jardinero/fase4
node "$t/check.mjs"    # Evidencias guardadas, sin dispositivo
b=build/taro-jardinero/fase4
bash "$t/encode.sh" "$b"
node "$t/package.mjs" "$b"
bash "$t/build.sh"
bash "$t/device.sh" "$ANDROID_SERIAL"
bash "$t/export.sh"
node "$t/check.mjs"
```
