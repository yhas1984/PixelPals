# Lumi Guardián Astral · Fase 4

[Visor por secuencias](index.html) · [Vídeo del OnePlus](comparativa.mp4) · [Manifiesto](pack/manifest.json) · [Resultados de instrumentación](instrument.log)

**El paquete de las dos edades ocupa 2.079.747 bytes (1,98 MiB).** Los cuatro PNG de la [fase 3](../fase3/README.md) sumaban 14.000.337 bytes. La reducción de archivos es del 85,15 %, incluidos los retratos y dos poses intermedias de sueño por edad. Solo la carpeta [pack](pack/) se propone para distribución. Los originales, las mediciones y el vídeo se mantienen fuera del APK de PixelPals.

![Contacto de la pata con el orbe en las dos edades](magia.png)

## Cambios de arte y coordenadas

- **Magia.** En M38 del adulto la pata toca el borde inferior izquierdo del orbe sin tapar la estrella central. Se actualizó el centro del efecto. [Dibujo corregido](contacto.png) e [instrucciones de arte](prompts.md).
- **Limpieza.** Se reflejó la [sacudida C14 del adulto](limpieza.png) para que la cola permanezca a la derecha como en C13 y C15. Se ajustaron los puntos del orbe, la boca y la cabeza. Las 48 poses de cuidados tienen [referencias de boca y cabeza](../../../../tools/lumi_astral/fase4/anchors.mjs) sobre el dibujo vestido. Se comprobó que caen sobre el personaje. El contacto con los utensilios sigue pendiente de la integración.
- **Giro y descanso.** Se conservaron los cinco pasos del giro y las dos posturas de la [fase 2](../fase2/README.md) para flexionar las patas y bajar la cola. M14 oculta el orbe. M15 y M35 reutilizan M12 y M34 tras comprobar contenido y posición. El lector resuelve los alias antes de consultar la caché, de modo que no duplica esas imágenes.
- Cada edad tiene 40 posiciones de movimiento, 24 de cuidados, dos transiciones de sueño y un retrato. Los dos alias dejan 65 texturas distintas por edad. Las posiciones se miden en la celda lógica de cada pose. La base está en 230 de 240 o en 276 de 288 para movimiento, equivalentes a 368 de 384. En cuidados sigue en 238 de 256. El espejo de pantalla debe aplicarse también a los puntos normalizados.

## Tamaño y calidad

Los [perfiles de prueba](profiles.csv) comparan los mismos dibujos por separado, con márgenes transparentes de dos píxeles para el filtrado. Se probó WebP sin pérdida y con calidades 95, 90 y 85. La columna siguiente usa la misma selección de calidad por familia en todas las resoluciones.

| Resolución del movimiento | WebP sin manifiesto |
|---|---:|
| 384 px | 2.887.040 B |
| 288 px | 2.202.336 B |
| 240 px | 1.890.328 B |
| 240 y 288 px | **2.056.818 B** |

Se eligieron 240 px en marcha, impulso, vuelo, aterrizaje y ataque juguetón. Las demás poses de movimiento conservan 288 px para que el rostro, la diadema y los bordados se lean mejor en pausa. Se mantienen los cuidados de 256 px y los retratos de 128 px. Los movimientos rápidos y C4–7 usan calidad 85, los retratos 95 y el resto 90. El manifiesto añade 22.929 B. Dos reconstrucciones independientes produjeron archivos idénticos.

**Resultados visuales.** El OnePlus NE2213 dibujó 81 paneles sobre fondos claro y oscuro en una superficie acelerada fuera de pantalla. Se revisó la serie completa a tamaño reducido y se ampliaron marcha, frontal, magia, limpieza y retratos. Las dos edades se muestran a igual tamaño de celda para comparar detalles. El vídeo de 29,18 s usa tiempos de revisión y muestra una vez cada pose de cuidado. Las columnas PNG contienen los originales con las dos correcciones de esta fase.

- Las huellas de los 81 paneles con [carga ARGB_8888](sequence.csv) y [carga de hardware](hardware.csv) coinciden. El dibujo de ambos usa HWUI. La coincidencia compara métodos de carga del WebP.
- Las [130 texturas verificadas](pixels.csv) conservan el alfa de los PNG **ya escalados**. La compresión de color tiene pérdida. El PSNR del color ponderado por alfa en Android fue de 33,60 dB en bebé y 33,71 dB en adulto. El peor percentil 99 del error máximo por canal fue de 37/255. En ampliación se suavizan algunos bordes de pelaje y del ribete, especialmente durante la marcha.
- La comparación final con los PNG nativos, incluidos el escalado y los fondos, dio 35,14 y 35,74 dB. Se midieron dos zonas de 300 × 316 por edad y panel, antes de codificar el vídeo. [Mediciones del codificador](metrics.csv).

## Memoria en el OnePlus

Cada combinación de edad y perfil se midió en un proceso independiente. La primera columna numérica suma las asignaciones de bitmaps distintos seleccionados. El PSS es la mediana de cuatro lecturas posteriores a la primera y abarca todo el proceso de prueba. La primera carga mide la preparación de las imágenes con el lector ya creado. No se suman PSS y bitmaps.

| Edad y perfil | Bitmaps | PSS | Primera carga |
|---|---:|---:|---:|
| [Bebé, hojas completas](sheets-bebe.csv) | 28,50 MiB | 81,89 MiB | 158,94 ms |
| [Bebé, ARGB_8888](software-bebe.csv) | 2,80 MiB | 36,92 MiB | 40,67 ms |
| [Bebé, hardware](hardware-bebe.csv) | 3,10 MiB | 32,18 MiB | 75,60 ms |
| [Adulto, hojas completas](sheets-adulto.csv) | 28,50 MiB | 80,02 MiB | 165,89 ms |
| [Adulto, ARGB_8888](software-adulto.csv) | 2,79 MiB | 34,21 MiB | 43,33 ms |
| [Adulto, hardware](hardware-adulto.csv) | 3,27 MiB | 28,99 MiB | 79,64 ms |

La referencia decodifica juntos movimiento y cuidados de una edad. El grupo básico comparte 15 imágenes de calma, marcha y giro entre dos consumidores simulados. Así se ahorra un 89,13 % en bebé y un 88,53 % en adulto con bitmaps de hardware. El ahorro incluye recorte, escala, reutilización y carga por grupos. No equivale al ahorro de memoria total de la aplicación.

| Grupo de hardware | Bebé | Adulto |
|---|---:|---:|
| Básico más magia | 4,27 MiB | 4,24 MiB |
| Básico más salto | 4,48 MiB | 4,77 MiB |
| Básico más un cuidado, máximo | 3,96 MiB | 4,14 MiB |
| Solo sueño | 1,16 MiB | 1,01 MiB |
| Todas las poses de movimiento y transiciones | 8,50 MiB | 8,51 MiB |

Se alternaron edad y cuidado 24 veces por proceso optimizado. Se verificaron referencias compartidas y la vuelta a 15 imágenes seleccionadas al cerrar un cuidado. La caché usa referencias débiles. Las cifras de grupo no incluyen posibles referencias en tránsito ni prueban liberación inmediata. Los contadores de Android no cubren toda la memoria del controlador gráfico.

**Para la fase 5.** Preparar la siguiente acción fuera del hilo de dibujo y conservar solo los grupos necesarios. Usar bitmaps de hardware en destinos acelerados compatibles. Reservar ARGB_8888 para lectura de píxeles, malla o lienzos de software. Evitar mantener ambas variantes de una misma textura en paralelo. Faltan la integración en Inicio y escritorio real, la interacción táctil, la evolución y la medición del APK. No se modificó la instalación habitual. La prueba temporal se retiró.

## Reproducción

Con Node se pueden verificar los resultados guardados desde la raíz del proyecto. Para reconstruir el paquete se usan además ImageMagick, C++20, libpng y libwebp.

```bash
t=tools/lumi_astral/fase4
b=build/lumi-astral-review/fase4
node "$t/check.mjs"
bash "$t/encode.sh" "$b"
node "$t/package.mjs" "$b" "$b/candidate"
diff -qr "$b/candidate/pack" docs/companion/lumi-guardian-astral/fase4/pack
```

La [instrumentación](../../../../tools/lumi_astral/fase4/PackReview.kt) se compila con el SDK 35, build-tools 36 y el compilador de Kotlin de Gradle 8.13. En una terminal con ANDROID_SERIAL configurado para el dispositivo de prueba y el nombre temporal libre, ejecutar tras la reconstrucción

```bash
set -euo pipefail
bash "$t/build.sh"
adb install --no-incremental -t "$b/android/render.apk"
trap 'adb uninstall com.pixelpals.qa.lumiastral4' EXIT
bash "$t/profiles.sh"
bash "$t/export.sh"
node "$t/check.mjs"
```

La exportación usa FFmpeg y sustituye los informes, las capturas y el vídeo de esta carpeta.
