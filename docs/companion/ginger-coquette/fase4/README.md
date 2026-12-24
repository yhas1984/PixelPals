# Ginger Coquette · Fase 4

[Visor interactivo](index.html) · [Comparativa en el OnePlus](comparativa.mp4) · [Paquete y coordenadas](pack/manifest.json) · [Fase 3](../fase3/README.md)

**Decisión para la integración.** Usar las poses recortadas por separado con su posición en la celda original. El paquete de ambas edades ocupa **2.049.229 bytes (1,95 MiB)**. Para dibujo acelerado en el OnePlus conviene decodificar directamente a bitmaps de hardware. Las vistas que leen píxeles o dibujan en un lienzo de software necesitarán la alternativa ARGB_8888 o una máscara preparada aparte. Evitar mantener las dos variantes de la misma pose a la vez.

![Comparación de la pose frontal en el OnePlus](frente.png)

## Lazo y vestido

En el centro de los dos giros se usa una misma pose frontal durante 100 ms. La nueva ilustración coloca el nudo encima del corazón de la frente, conserva las mangas por delante de la falda y deja las cuatro patas visibles. La primera propuesta tapaba las mangas. Se mantuvo el lazo más grande en la bebé y el acabado de pelo de la adulta. [Referencia anterior](base-frontal.png) · [Nuevo dibujo](arte-frontal.png) · [Instrucción artística](prompts.md).

Se suavizó el cambio de lado al girar. En las vistas de perfil se sigue reflejando el personaje completo, incluidos el lazo y la margarita. Fijarlos a una sola oreja o costado anatómico exigiría más dibujos. La falda aún tiene pequeñas variaciones de volumen entre posturas. Los fotogramas de [marcha](marcha.png) y [aseo](aseo.png) conservan la anatomía aprobada de la fase 3. En las imágenes ampliadas sobre fondo claro y oscuro no se aprecian nuevos recortes de patas, ribetes o bigotes.

## Peso de los archivos

| Alternativa | Bytes de archivos con manifiesto | PSNR de color |
|---|---:|---:|
| WebP sin pérdida | 6.151.887 | Exacto |
| Calidad 95 | 2.555.963 | 40,98 dB |
| Calidad 90 | 2.110.001 | 38,89 dB |
| Calidad 85 | 1.811.775 | 36,92 dB |
| **Selección por familia** | **2.049.229** | **38,46 dB** |

- [Mediciones por imagen](metrics.csv). Para las alternativas se contabiliza el mismo tamaño de manifiesto. El conjunto elegido incluye 93 poses y dos retratos de 128 px. Los cinco PNG de fase 3 sumaban 9.104.063 bytes sin retratos. El ahorro respecto a esas hojas es del 77,49 %. Solo la carpeta [pack](pack/) se propone para distribución. El coste real del APK y de la descarga de Play sigue pendiente.
- Las imágenes vestidas cambian también la cara y el pelo. Se guardan enteras dentro de sus contornos. Se mantienen los pivotes y la resolución, con dos píxeles de margen para el filtrado. Se descartó una primera codificación casi sin pérdida que alteraba el alfa. Se eligió calidad 95 en los retratos, 85 en M8–M15 y las reservas adultas M2–M3, y 90 en las demás. El color tiene pérdida. Para la comparación se mide el error de RGB ponderado por opacidad sobre los píxeles visibles.
- El compilador elimina el ruido con alfa de hasta 8/255 antes de preparar las referencias PNG. Las [95 decodificaciones verificadas en Android](pixels.csv) conservan exactamente el alfa de esas referencias, con PSNR conjunto de 38,30 dB. En la peor imagen, el percentil 99 del error máximo por canal fue de 18 sobre 255. No se compara con el dibujo anterior en las dos poses rediseñadas.

## Memoria en el OnePlus NE2213

Se ejecutaron [seis procesos independientes](isolated/isolated.log). La memoria de bitmaps suma las asignaciones únicas de la escena. El PSS es la mediana del proceso en cuatro lecturas tras una inicial, con recolección solicitada. El tiempo es el de la primera preparación de cada perfil en ese proceso. Las cifras del proceso incluyen el banco de pruebas y no se suman a las de los bitmaps.

| Edad y perfil | Bitmaps | PSS | Primera carga |
|---|---:|---:|---:|
| [Bebé, hojas completas](isolated/sheets-bebe.csv) | 18,38 MiB | 61,73 MiB | 106,83 ms |
| [Bebé, ARGB_8888](isolated/software-bebe.csv) | 4,04 MiB | 36,12 MiB | 51,82 ms |
| [Bebé, hardware](isolated/hardware-bebe.csv) | **4,39 MiB** | **32,38 MiB** | 59,57 ms |
| [Adulta, hojas completas](isolated/sheets-adulta.csv) | 19,50 MiB | 64,42 MiB | 109,98 ms |
| [Adulta, ARGB_8888](isolated/software-adulta.csv) | 3,70 MiB | 36,42 MiB | 49,03 ms |
| [Adulta, hardware](isolated/hardware-adulta.csv) | **4,11 MiB** | **28,70 MiB** | 66,93 ms |

La referencia carga juntas todas las hojas de una edad, incluidos los cuidados y el giro. Los perfiles optimizados en reposo comparten once poses entre dos consumidores simulados. El ahorro de bitmaps del 76,11 % en bebé y 78,93 % en adulta incluye tanto el recorte como la carga bajo demanda. Los bitmaps de hardware reservan algo más por alineación y presentan un PSS menor en este teléfono. El contador de gráficos de Android por sí solo no representa todas las texturas.

- En juego se necesitan 13 poses, unas 4,96 MiB en bebé y 4,49 MiB en adulta con carga de hardware. El arrastre usa una pose separada. Cada cuidado solicita cuatro imágenes. En las pruebas de alternancia, 20 recorridos por edad y proceso, las 15 imágenes activas de hardware ocuparon como máximo 5,10 y 4,76 MiB respectivamente. El PSS máximo observado durante los cambios en los dos procesos de hardware fue de 32,72 MiB.
- La [prueba mixta ARGB_8888](memory.csv) también midió el caso con las once poses y el juego retenidos simultáneamente. Llegó a 6,39 MiB en bebé y 5,74 MiB en adulta. Recuperó el conjunto de once referencias al cerrar el cuidado. La caché gráfica del proceso mixto acumuló recursos de las distintas pruebas. Por eso se separaron los procesos para comparar perfiles. Las pruebas breves no descartan fugas a largo plazo.
- El [lector](../../../../tools/ginger_coquette/pack/CoquettePack.kt) comprueba las huellas SHA-256, valida los límites y comparte referencias débiles por edad y pose. Se debe preparar el siguiente grupo fuera del dibujo y cambiarlo cuando esté completo. Una lectura inicial puede superar el tiempo disponible para un fotograma.

## Validación visual y alcance

La [instrumentación](../../../../tools/ginger_coquette/pack/PackReview.kt) se ejecutó en una copia temporal aislada. El OnePlus dibujó en una superficie acelerada fuera de pantalla. Se corrigió el tamaño del nodo de dibujo tras detectar capturas negras. Cada panel comprueba ahora el fondo y el contenido de sus cuatro columnas. Se retiró la copia al terminar y se verificó la desinstalación.

Los 62 paneles de la [secuencia](sequence.csv) coinciden byte a byte al cambiar el método de carga de los WebP, según las huellas [ARGB_8888](isolated/sw.hash) y [hardware](isolated/hw.hash). El registro de [la segunda pasada](film.log) incluye el parámetro de etapa predeterminado del lanzador de prueba. La galería siempre dibuja las dos edades. El [control de píxeles](instrument.log) se ejecuta en la primera pasada. Se revisó el conjunto completo de paneles y primeros planos. El vídeo alterna los giros en ambos sentidos, marcha, aseo, salto, reposo, seis cuidados y retratos. Las dos edades se amplían para comparar detalles. Los cuidados se presentan una vez por dibujo. El visor se comprobó a 360 y 1280 px de ancho.

Es una validación de recursos. Faltan la integración con las vistas reales, la comprobación de la máscara táctil, la evolución y la medición del consumo en el lanzador y la tienda. El paquete de la aplicación habitual se mantuvo intacto.

## Reproducción

Desde la raíz se verifican el manifiesto, los 95 archivos, las coordenadas y los registros guardados con `node tools/ginger_coquette/pack/check.mjs`.

Para reconstruir en un directorio de trabajo usando ImageMagick, C++20, libpng, libwebp y el SDK local se puede ejecutar lo siguiente. El último comando construye solo la instrumentación.

```sh
out=build/ginger-coquette-4
bash tools/ginger_coquette/pack/encode.sh "$out"
node tools/ginger_coquette/pack/package.mjs "$out/candidate" "$out"
diff -qr "$out/candidate/pack" docs/companion/ginger-coquette/fase4/pack
bash tools/ginger_coquette/build.sh "$out/build" pack "$out"
```

El paquete temporal es `com.pixelpals.qa.gingercoquette4` y la instrumentación es `.PackReview`. El modo predeterminado genera la comparación, la traza mixta y los controles de píxeles. Los modos `hardware`, `software` y `sheets` aceptan `stage` con `bebe` o `adulta`. El modo `film` repite los paneles con bitmaps de hardware. [Exportación del vídeo](../../../../tools/ginger_coquette/pack/export.sh).
