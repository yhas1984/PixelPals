# Corgi Bombero · Fase 4

[Comparar las dos versiones](index.html) · [Saltos, reacciones y hueso](oneplus/rescate.mp4) · [Cuidados en ambas superficies](oneplus/cuidados.mp4) · [Paquete](pack/manifest.json)

**Las dos edades ocupan 1,78 MiB con sus metadatos.** Se conservan 74 celdas útiles por edad y los tiempos de la [fase 3](../fase-3/README.md). En el OnePlus NE2213, API 36, pasaron juntas las [11 pruebas dirigidas](oneplus/pruebas.log) de la copia aislada de 2.7.32-debug (67).

![Bebé y adulto durante el salto, el hallazgo del hueso, el saludo y la caricia](oneplus/muestra.png)

## Peso y fidelidad

| Etapa | Cinco PNG originales | Cinco WebP | Ahorro en imágenes | Celda final |
|---|---:|---:|---:|---:|
| Bebé | 5.391.515 B | 818.322 B | 84,82 % | 176 × 176 |
| Adulto | 5.119.471 B | 1.036.270 B | 79,76 % | 208 × 208 |
| Total | 10.510.986 B | 1.854.592 B | **82,36 %** | |

El paquete incluye además cuatro descripciones de atlas y un manifiesto con las coordenadas de la mordida en la cuadrícula original de 256 px. Los 15 archivos suman **1.869.179 B**. Se cotejaron byte a byte con los del APK de prueba. Los originales, los vídeos y las hojas de revisión quedan fuera de ese total. El tamaño de descarga de una futura versión de Google Play sigue pendiente de medición.

Se compararon [40 variantes de codificación](calidad.csv). El movimiento y el giro conservan más detalle con calidad 94 y un filtro Lanczos más nítido. Los cuidados y los saltos usan calidad 90. El color tiene compresión con pérdida. El alfa del WebP coincide píxel a píxel con el PNG ya reducido. El margen mínimo es de 6 px al umbral de alfa 16/255. Con la escala de crecimiento 0,73, el cachorro sigue siendo más bajo y estrecho en las 74 parejas.

En las ampliaciones se suavizan el escudo y el ribete de la chaqueta. En el [comparador](index.html) se distinguen el nudo del pañuelo del bebé y la linterna del adulto en el costado visible. El casco desaparece en el descanso. Se redujo y bajó la cuchara para despejar la nariz y se ajustó el tamaño de la ventana de la pelota al usado en la prueba de juego. El giro usa las dimensiones reales de cada hoja y reutiliza el rectángulo de dibujo.

## Memoria de imágenes decodificadas

Se midió `Bitmap.allocationByteCount` en el teléfono. Cada fila suma las imágenes distintas que requiere esa situación. Las tres repeticiones dieron el mismo resultado en los 15 escenarios de cada edad. La referencia reconstruye la carga de atlas de la fase 3 con sus PNG. Las filas son independientes.

| Situación | Fase 3 por edad | Bebé optimizado | Adulto optimizado |
|---|---:|---:|---:|
| Inicio | 14,25 MiB | 4,37 MiB | 6,11 MiB |
| Escritorio | 6,00 MiB | 2,84 MiB | 3,96 MiB |
| Inicio y escritorio a la vez | 20,25 MiB | **4,37 MiB (−78,41 %)** | **6,11 MiB (−69,84 %)** |
| Panel de cuidados | 6,00 MiB | 2,84 MiB | 3,96 MiB |
| Escritorio durante un cuidado | 12,00 MiB | 3,31 MiB | 4,62 MiB |
| Salto en un sentido, reproductor aislado | 16,50 MiB | 1,06 MiB | 1,49 MiB |

[Resumen por escenario](oneplus/resumen.csv) · [90 mediciones](oneplus/memoria.csv) · [Pruebas de liberación](oneplus/propietarios.csv)

- Inicio y escritorio comparten el mismo mapa de bits del movimiento por edad. Se verificó su identidad entre `HomeLocomotion` y `CorgiBehavior`. En 24 ciclos alternando edad y orden de cierre, el último consumidor liberó el atlas.
- Inicio carga una fila de descanso. El escritorio decodifica las cuatro celdas de la acción activa y puede recurrir a la hoja completa si falla la lectura parcial. El juego de pelota del escritorio necesita los fotogramas 0–2, mientras que el panel usa 4–7. En las [12 filas](oneplus/filas.csv) el alfa coincidió y el error máximo de color ponderado fue de un nivel.
- El reproductor de gestos abre únicamente las hojas necesarias para el gesto y el sentido de movimiento. Las cifras de salto incluyen solo esas hojas.

## Memoria que informa Android

Con `HardwareRenderer` e `ImageReader` se dibujaron cuatro poses en un búfer de 1024 × 256. Se tomó la diferencia entre el búfer vacío y el mismo búfer tras cinco dibujos. Las cifras son medianas de tres repeticiones en KiB, con el orden de las versiones invertido en la segunda. Cada columna muestra la fase 3 y la fase 4.

| Etapa | Gráficos de Android | PSS del proceso | Memoria nativa asignada |
|---|---:|---:|---:|
| Bebé | 14.636 → 1.688 | 32.661 → 12.620 | 20.809 → 4.872 |
| Adulto | 14.632 → 2.220 | 32.312 → 16.156 | 20.839 → 6.495 |

Son incrementos puntuales del proceso de ensayo. Las métricas se solapan y se deben interpretar por separado. El pico de GPU en el lanzador y la retención tras sesiones prolongadas quedan pendientes. [Lecturas de Android](oneplus/hardware.csv) · [Mínimos, medianas y máximos](oneplus/deltas.csv)

## Validación visual y límites

- En las [148 siluetas](oneplus/mascaras.csv), la intersección sobre la unión de las máscaras táctiles alcanzó como mínimo el 98,08 %. La base se desplazó como máximo 0,77 px en la cuadrícula de 256.
- [1.056 muestras de cuidados](oneplus/samples.csv) y [600 de gestos](oneplus/gestos.csv) conservaron sus tiempos y fotogramas. Ninguna tocó el borde al umbral de la prueba. Se revisaron las seis acciones, el movimiento reducido y las respuestas al toque.
- En las [213 muestras de bebé](oneplus/BABY-hueso.csv) y [208 de adulto](oneplus/ADULT-hueso.csv) se mantuvieron el giro, el agarre y la respuesta a la entrega. El punto calculado de la boca varió menos de 0,001 px. [Ver la secuencia](oneplus/hueso.png).

Las imágenes proceden del dibujo de Android fuera de pantalla en el OnePlus. Los vídeos montan las muestras a 25 fps para revisarlas a distinta velocidad. La cadencia del montaje no mide la fluidez de la pantalla. La copia temporal sustituyó el arte base dentro del entorno de prueba y se retiró al acabar. La debug habitual sigue instalada. La integración con el selector de looks, la evolución y la superposición en el lanzador real pertenece a las siguientes fases.

## Reproducir

Ejecutar desde la raíz con ImageMagick 7, Python con NumPy y Pillow para las mediciones, Node 22, JDK 17, Gradle 8.13 con dependencias locales, SDK 36, ADB, FFmpeg con Lato y Chrome. Los scripts usan las rutas del equipo de desarrollo. [Código de la fase 4](../../../../tools/corgi_bombero/fase4/)

```bash
p=tools/corgi_bombero
b=build/corgi-bombero/fase4/android
bash "$p/fase4/encode.sh"
python3 -B "$p/fase4/measure.py"
node "$p/fase4/pack.mjs"
if [ ! -e "$b" ]; then bash "$p/fase3/prepare.sh" --fase4; fi
node "$p/fase4/stage.mjs"
bash "$p/fase3/build.sh" --fase4
ADB_SERVER_PORT=5217 bash "$p/fase4/oneplus.sh" all
```

El puerto utilizado fue 5217. Sin la variable se usa 5037. El script comprueba el modelo y que el identificador de prueba esté libre antes de instalar. Para regenerar los resultados, asignar a `ensayo` la ruta que imprime «Ensayo en».

```bash
node "$p/fase3/proof.mjs" "$ensayo" --fase4
node "$p/fase3/galeria.mjs" "$ensayo" --fase4
node "$p/fase4/report.mjs" "$ensayo"
```
