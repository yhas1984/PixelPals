# Corrección de Pasos de miel y Cola de cometa

PixelPals 2.7.32 (67) · OnePlus NE2213 · Android 16 · 1.080 × 2.412 px · 480 dpi. Compilación debug aislada de la partida. Se conservó la misma escala de 80 dp y la misma superficie táctil.

La [revisión posterior de fluidez](FLUIDEZ-ONEPLUS-67.md) recoge los ajustes de Ginger y Taro y las tres vueltas nuevas. Las cifras de esta página se conservan como referencia para la comparación.

## Resultados

- [Comparar antes y después](../../../../artifacts/new-products-pilot/oneplus-67-trails/physical/estelas-oneplus.html). El recorte de estelas cayó de **148 de 576 casos a 0 de 576**. La prueba dibuja en Android con espacio extra alrededor de la vista. No se ocultó el fallo recortando el lienzo.
- [Comparar el contraste de Tela](../../../../artifacts/new-products-pilot/oneplus-67-trails/physical/tela.html). Hay controles para edad, look, vista y ampliación. En Tela bebé sin look en Inicio, las marcas de Pasos de miel pasaron de 92 a 232 píxeles de contraste alto y la cometa de 110 a 170.
- [Revisar las doce mascotas](../../../../artifacts/new-products-pilot/oneplus-67-trails/physical/revision-oneplus.html). Los seis efectos se compararon con la misma pose sin extra en las dos vistas, las dos edades y las dos apariencias. Se conservaron las 576 comparaciones y 2.880 imágenes de secuencia. El control de tiempo comprueba que las estelas desaparezcan al caducar.

## Cómo se resolvió el recorte

El pintor desplazaba las tres muestras anteriores una distancia adicional fija. En los adultos el espacio restante podía ser menor que la suma del desplazamiento, la distancia recorrida y el radio de la marca. Se producía un corte especialmente visible en la huella más antigua.

[ExtraMotionPainter](../../../../app/src/main/java/com/pixelpals/app/feature/home/ExtraMotionPainter.kt) reserva espacio para las formas y sus bordes. Ajusta la separación de las muestras y conserva el historial en coordenadas del mundo. En movimiento reducido muestra una sola. Mantiene la punta de la cometa junto al pelaje para que la cadera de Corgi no la tape. Tela tiene un borde ciruela en la marca dorada y un trazo más grueso en la cometa.

[PetView](../../../../app/src/main/java/com/pixelpals/app/PetView.kt) comunica al pintor el espacio y el desplazamiento local del dibujo. Los ejes se transforman cuando Moki trepa o avanza por el techo. [HomeSceneView](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) proporciona las dimensiones de su escena. La ventana y el reconocimiento de gestos se mantienen.

| Ensayo en adultos | Casos con recorte antes | Casos con recorte después | Mayor exceso antes |
|---|---:|---:|---:|
| Pasos de miel al 6 % | 0/48 | 0/48 | 0 px |
| Pasos de miel al 10 % | 36/48 | 0/48 | 13 px |
| Pasos de miel al 12 % | 40/48 | 0/48 | 27 px |
| Cola de cometa al 6 % | 0/48 | 0/48 | 0 px |
| Cola de cometa al 10 % | 36/48 | 0/48 | 2 px |
| Cola de cometa al 12 % | 36/48 | 0/48 | 17 px |

En los 288 casos de bebé se mantuvo el resultado de cero recortes. Se probaron tres distancias en ambos sentidos con muestras separadas por 36 ms. Cada celda reúne doce especies, dos apariencias y dos sentidos. Los valores del 6, 10 y 12 % indican cuánto se desplaza la mascota respecto al tamaño del cuerpo. Son condiciones controladas y no estiman la frecuencia del fallo durante el uso diario.

Se repitieron también los [576 casos de la referencia histórica de 288 px](../../../../artifacts/new-products-pilot/oneplus-67-trails/reference288/pilot/trails.tsv). Los casos con recorte pasaron de 148 a 0 y todos mantuvieron píxeles visibles dentro del marco. Esta escala adicional se analiza por separado de la densidad del teléfono.

Los [datos originales](../../../../artifacts/new-products-pilot/oneplus-67/physical/trails/trails.tsv) y los [nuevos](../../../../artifacts/new-products-pilot/oneplus-67-trails/physical/trails/trails.tsv) se pueden contrastar con el [resumen](../../../../artifacts/new-products-pilot/oneplus-67-trails/physical/edges.tsv). Todas las estelas nuevas conservaron al menos 81 píxeles visibles dentro de la vista. El [indicador de contraste](../../../../artifacts/new-products-pilot/oneplus-67-trails/physical/contour/margins.tsv) cuenta diferencias de al menos 48 niveles en un canal frente a la misma pose sin efecto. Mejoró en las 16 combinaciones de Tela, tanto sobre referencia clara como oscura. Es una ayuda para revisar las imágenes y no mide accesibilidad por sí sola.

## Rendimiento del dibujo

Tres ejecuciones a escala del dispositivo, 331.776 dibujos en total. Se comparó con la referencia sin efectos en cada pose. La tabla indica la mediana del coste adicional de CPU por dibujo en microsegundos. Los valores proceden del [ensayo anterior](../../../../artifacts/new-products-pilot/oneplus-67/physical/costs.tsv) y de la [repetición](../../../../artifacts/new-products-pilot/oneplus-67-trails/physical/costs.tsv).

| Efecto | Inicio antes | Inicio después | Vista del escritorio antes | Vista del escritorio después |
|---|---:|---:|---:|---:|
| Pasos de miel | 25,39 | 21,18 | 33,51 | 38,22 |
| Cola de cometa | 22,89 | 21,34 | 31,21 | 36,86 |
| Aro, cometa y prisma | 50,27 | 48,55 | 59,61 | 59,87 |

En escritorio la diferencia observada para las dos estelas individuales fue de +4,71 y +5,65 µs por dibujo. Las variaciones entre procesos también afectan a los productos sin cambios. Las cifras reflejan el trabajo de preparar los comandos de dibujo y excluyen la composición de GPU y la presentación en pantalla.

## Ventanas activas

[Abrir la galería del OnePlus](../../../../artifacts/new-products-pilot/oneplus-67-trails/vistas-activas.html) · [Comparaciones visuales](../../../../artifacts/new-products-pilot/oneplus-67-trails/live-art.tsv) · [Registros originales](../../../../artifacts/new-products-pilot/oneplus-67-trails/device/logs/) · [Compilación de prueba](../../../../artifacts/new-products-pilot/oneplus-67-trails/device/qa-apks.sha256)

Se activó el permiso desde Ajustes solo para **PixelPals Pruebas · Tienda 60**. La [prueba de las dos vistas](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/CosmeticEquipmentDeviceTest.kt#L212) verificó el foco de Inicio, la etapa, el look y una sola ventana de tipo `TYPE_APPLICATION_OVERLAY` con el lanzador en primer plano. El [control de productos](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/LiveProductSweep.kt) verificó la visibilidad y la aceleración gráfica. Los toques y el desplazamiento se estimularon por código a partir del anclaje real de cada mascota.

**576 de 576 comparaciones visuales** pasaron en el primer intento. Las doce especies se probaron en dos etapas, con y sin look, en las dos vistas, con los seis productos por separado. Tras confirmar el fotograma, la prueba dibujó la vista de la app con el efecto y sin él en la misma pose. La menor diferencia fue de 246 píxeles en Inicio y 168 en escritorio. La galería contiene 96 láminas de seis celdas. El fondo del lanzador se sustituyó por fondos de contraste para preservar la privacidad. El recuento confirma un cambio de imagen y se complementa con la inspección de las láminas.

No se apreciaron cortes en las estelas en las tomas revisadas. Quedan dos coincidencias visuales para pulir en el escritorio. En [Ginger adulta con look](../../../../artifacts/new-products-pilot/oneplus-67-trails/device/live/art/07-GINGER-adult-look-desktop.png) un pétalo roza la insignia superior derecha. En [Taro adulto con look](../../../../artifacts/new-products-pilot/oneplus-67-trails/device/live/art/19-TARO-adult-look-desktop.png) el sombrero oculta parte del prisma superior, que gira por detrás del personaje. La misma lámina muestra los pétalos junto a la insignia. En [Tela bebé en Inicio](../../../../artifacts/new-products-pilot/oneplus-67-trails/device/live/art/44-TELA-baby-base-home.png) el efecto sigue siendo pequeño por la escala de la mascota y el detalle de la telaraña.

### Tres vueltas de rendimiento

Se probaron 48 variantes por vuelta en ambas vistas, con los seis productos por separado, sin extras y con Aro de lluvia, Cola de cometa y Prisma de luz juntos. La vuelta [directa](../../../../artifacts/new-products-pilot/oneplus-67-trails/live-forward.tsv) se comparó con la [inversa](../../../../artifacts/new-products-pilot/oneplus-67-trails/live-reverse.tsv) y con una [tercera](../../../../artifacts/new-products-pilot/oneplus-67-trails/live-rotate.tsv) que recuperó el orden de las mascotas de la primera y rotó el de los productos. Los tres recorridos se midieron sin capturar imágenes ni vídeo. Cada intervalo duró unos 480 ms. Se excluyeron los cambios de casilla y los fotogramas duplicados de los volcados.

Cada vuelta tuvo un único proceso, distinto del de las demás, y el estado térmico de Android fue 0 en las 2.304 muestras. Se aceptaron 754, 763 y 765 intervalos, con 11.012, 11.075 y 11.081 fotogramas respectivamente. En total, **2.282 intervalos y 33.168 fotogramas válidos**. Se excluyeron los [22 intervalos inactivos](../../../../artifacts/new-products-pilot/oneplus-67-trails/performance-inactive.txt) de la comparación principal. En las tres vueltas, 746 de 768 condiciones tuvieron tres mediciones válidas y las otras 22 tuvieron dos. La galería y las tablas siguientes corresponden exclusivamente a esas vueltas.

| Inicio | Muestras | p95 | Fuera de plazo | Cambio de p95 | Cambio fuera de plazo | CPU | Δ PSS | Δ Gráfica |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Sin extras | 144/144 | 15,97 ms | 27,49 % | 0,00 % | 0,00 pp | 45,78 % | 0,000 | 0,000 |
| Pétalos al roce | 144/144 | 16,51 ms | 20,95 % | +3,38 % | -6,54 pp | 47,63 % | +0,027 | -0,008 |
| Aro de lluvia | 144/144 | 16,30 ms | 23,98 % | +2,04 % | -3,51 pp | 47,02 % | -0,173 | +0,004 |
| Pasos de miel | 143/144 | 16,08 ms | 20,74 % | +0,70 % | -6,88 pp | 46,73 % | -0,009 | +0,016 |
| Cola de cometa | 144/144 | 16,26 ms | 21,00 % | +1,80 % | -6,49 pp | 45,80 % | +0,092 | +0,002 |
| Farolitos de papel | 144/144 | 16,06 ms | 21,48 % | +0,54 % | -6,01 pp | 46,35 % | +0,039 | +0,023 |
| Prisma de luz | 144/144 | 16,02 ms | 26,59 % | +0,26 % | -0,90 pp | 46,75 % | +0,246 | +0,027 |
| Aro, cometa y prisma | 144/144 | 16,82 ms | 15,47 % | +5,27 % | -12,03 pp | 47,97 % | +0,028 | +0,020 |

| Escritorio real | Muestras | p95 | Fuera de plazo | Cambio de p95 | Cambio fuera de plazo | CPU | Δ PSS | Δ Gráfica |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Sin extras | 144/144 | 20,55 ms | 17,75 % | 0,00 % | 0,00 pp | 39,24 % | 0,000 | 0,000 |
| Pétalos al roce | 141/144 | 19,31 ms | 25,07 % | -6,10 % | +7,03 pp | 47,46 % | -0,078 | 0,000 |
| Aro de lluvia | 139/144 | 19,04 ms | 22,64 % | -7,65 % | +4,71 pp | 44,37 % | -0,383 | 0,000 |
| Pasos de miel | 139/144 | 19,13 ms | 27,01 % | -7,23 % | +9,32 pp | 46,39 % | -0,094 | 0,000 |
| Cola de cometa | 139/144 | 19,34 ms | 26,03 % | -6,21 % | +8,40 pp | 46,25 % | -0,254 | +0,016 |
| Farolitos de papel | 144/144 | 20,27 ms | 21,67 % | -1,36 % | +3,92 pp | 41,06 % | +0,016 | +0,025 |
| Prisma de luz | 144/144 | 20,32 ms | 21,54 % | -1,14 % | +3,78 pp | 40,93 % | +0,002 | +0,023 |
| Aro, cometa y prisma | 141/144 | 19,39 ms | 21,71 % | -5,65 % | +3,78 pp | 48,13 % | +0,203 | +0,023 |

Los [resultados agregados](../../../../artifacts/new-products-pilot/oneplus-67-trails/live-performance.tsv) muestran el tiempo desde el VSync previsto hasta la finalización que registra Android, el porcentaje que terminó después de su plazo y la CPU del proceso como porcentaje de un núcleo. El p95 es el tiempo que no supera el 95 % de los fotogramas. Los [cambios](../../../../artifacts/new-products-pilot/oneplus-67-trails/live-diff.tsv) comparan con la referencia sin extras de las mismas variantes y vueltas. La diferencia de p95 es relativa. La diferencia de fotogramas fuera de plazo se expresa en puntos porcentuales (pp). Las diferencias de memoria son medianas de lecturas emparejadas en MiB. La PSS y la memoria gráfica se solapan.

[Datos por variante](../../../../artifacts/new-products-pilot/oneplus-67-trails/live-cases.tsv) · [Intervalos originales](../../../../artifacts/new-products-pilot/oneplus-67-trails/live-intervals.tsv) · [Plazos de Android](../../../../artifacts/new-products-pilot/oneplus-67-trails/live-deadlines.tsv) · [Resumen por vuelta](../../../../artifacts/new-products-pilot/oneplus-67-trails/live-sessions.tsv)

### Qué requiere atención

- **Memoria y p95.** Frente a los [objetivos del piloto](PLAN-NUEVOS-PRODUCTOS.md#arte-y-rendimiento), el mayor aumento mediano emparejado fue de 0,246 MiB de PSS y 0,027 MiB de memoria gráfica, por debajo de los umbrales de 5 y 3 MiB. El mayor incremento de p95 fue de un 5,27 % en Inicio con tres efectos juntos, dentro del objetivo del 10 %. Son diferencias de intervalos cortos y no descartan picos ni retención a largo plazo.
- **Inicio.** Ningún efecto añadió más de 2 puntos porcentuales de fotogramas tardíos en el agregado. El 27,49 % de la referencia sin extras merece seguimiento. Que algunas condiciones tengan un porcentaje menor depende también de la actividad de la mascota y del plazo de Android.
- **Escritorio.** Las seis diferencias agregadas y la combinación superaron el objetivo de +2 puntos porcentuales. Pasos de miel (+9,32 pp), Cola de cometa (+8,40 pp) y Aro de lluvia (+4,71 pp) superaron el umbral en cada vuelta. Pétalos (+7,03 pp) lo superó en dos. Los farolitos y el prisma fueron más variables. La combinación alcanzó un 48,13 % de CPU de un núcleo frente al 39,24 % sin extras. Es CPU durante una activación.
- **Plazos.** Con Pasos de miel, entre los fotogramas de escritorio con menos de 16,667 ms disponibles (mediana de 11,667 ms), terminó tarde el 44,11 % frente al 30,74 % en su referencia emparejada. Con Cola de cometa fue el 45,31 % frente al 30,30 %. En el grupo de 16,667 a menos de 33,334 ms, ambos efectos registraron cero retrasos. Por eso puede bajar el p95 global y empeorar el cumplimiento de los plazos cortos. Un fotograma tardío de HWUI no equivale por sí solo a una imagen perdida en la pantalla.
- **Siguiente comprobación.** En [PetView](../../../../app/src/main/java/com/pixelpals/app/PetView.kt#L683) una reacción o estela activa interviene en la [cadencia del escritorio](../../../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/PetFramePacingPolicy.kt#L50). Comparar las invalidaciones y el coste de la ventana en una pose y cadencia constantes antes de ajustar la frecuencia. La asociación con el efecto no aísla por sí sola el origen del retraso. Estas pruebas no estiman autonomía ni rendimiento en otros teléfonos.

### Repetición de los intervalos inactivos

Se recuperaron los **22 intervalos** en recorridos separados con la misma app. Primero se repitieron las variantes afectadas en el mismo orden y se recuperaron dos. Para las otras veinte se usó una [instrumentación temporal](../../../../artifacts/new-products-pilot/oneplus-67-trails/wait-active.gradle) que esperaba 380 ms si el efecto se desactivaba, volvía a estimularlo y comprobaba de nuevo la activación antes de medir. Los [identificadores de los APK](../../../../artifacts/new-products-pilot/oneplus-67-trails/device/qa-wait-apks.sha256) permiten contrastar que solo cambió el APK de pruebas. La espera registró sueño en [Ginger](../../../../artifacts/new-products-pilot/oneplus-67-trails/device/repeat2/live/reverse/05-GINGER-baby-look-desktop-wait.txt) y [Yuki](../../../../artifacts/new-products-pilot/oneplus-67-trails/device/repeat2/live/reverse/38-YUKI-adult-base-desktop-wait.txt). En [Moki](../../../../artifacts/new-products-pilot/oneplus-67-trails/device/repeat2/live/forward/13-MOKI-baby-look-desktop-wait.txt) también hubo esperas sin sueño. No puede atribuirse una causa única a las ausencias originales.

[Reintentos por caso](../../../../artifacts/new-products-pilot/oneplus-67-trails/live-retests.tsv) · [Comparación con las 22 muestras recuperadas](../../../../artifacts/new-products-pilot/oneplus-67-trails/live-sensitivity.tsv)

Los 322 fotogramas adicionales completaron una segunda comparación de 2.304 intervalos y 33.490 fotogramas. Cada intervalo recuperado se contrastó con su propia referencia sin extras de la repetición. Se mantuvo la conclusión. En escritorio, Pasos de miel sumó 8,88 puntos porcentuales de fotogramas fuera de plazo, Cola de cometa 7,48 y Pétalos al roce 6,73. Los seis extras y la combinación siguieron por encima del objetivo de dos puntos. Los registros de estas repeticiones se preservan aparte de las tres vueltas completas.

Se retiraron la instalación de prueba y su instrumentación, incluido el permiso temporal. Se comprobó la ausencia de ambos paquetes y se cerró el servidor ADB auxiliar. La app habitual sigue instalada en 2.7.32-debug (67) con la versión anterior al ajuste de las estelas. La compilación local habitual sí incluye el ajuste. No se instaló sobre la partida.

## Regresión y reproducción

- [Pruebas instrumentadas](../../../../artifacts/new-products-pilot/oneplus-67-trails/rotation.log) de contactos de Moki, aterrizaje de Patito, cancelación, caricia y toques. La nueva prueba recorre 96 combinaciones de dos productos, cuatro planos, dos sentidos, tres velocidades y dos modos de movimiento. Usa un lienzo ampliado, una ventana rectangular y desplazamiento local.
- Las [diez pruebas instrumentadas del piloto](../../../../artifacts/new-products-pilot/oneplus-67-trails/reference288/suite.log) terminaron sin fallos ni omisiones. El [vídeo del probador](../../../../artifacts/new-products-pilot/oneplus-67-trails/probador.mp4) contiene 408 imágenes a 25 fps, con Corgi, Ginger y Lumi en una edad por producto. Es una reconstrucción de la vista del probador a pasos de 40 ms. Se completaron las 840 pruebas JVM de debug y las 24 pruebas Python de las herramientas de tienda. Se compiló la app debug habitual aparte de la instalación temporal.
- La [prueba de Android](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/ProductsPilotDeviceTest.kt) utiliza exclusivamente la copia temporal. Para repetir el control de márgenes, ejecutar la matriz con `deviceScale=true` y `trailBounds=true`. Para detectar regresiones con [el verificador](../../../../tools/store/verify_pilot_sweep.py), usar la opción estricta. La misma orden aplicada a la referencia anterior detecta el recorte original.

```bash
python3 -B tools/store/verify_pilot_sweep.py artifacts/new-products-pilot/oneplus-67-trails/physical --bounds --strict
```

