# Sincronización de los seis efectos en el OnePlus

PixelPals 2.7.32 (67) · OnePlus NE2213 · Android 16 · 1.080 × 2.412 px · 480 dpi · mascota de 80 dp · debug aislada.

[Comparar las versiones](../../../../artifacts/new-products-pilot/oneplus-67-sync/comparacion.html) · [Explorar las doce mascotas](../../../../artifacts/new-products-pilot/oneplus-67-sync/vistas-activas.html) · [Referencia anterior](FLUIDEZ-ONEPLUS-67.md)

**Inicio ganó regularidad durante los gestos.** Con Cola de cometa, los intervalos de más de 50 ms entre fotogramas terminados bajaron del 1,89 % al 0,46 %. Con Pétalos al roce bajaron del 1,67 % al 0,19 %. En los seis productos individuales, pasaron del 1,58 % al 0,79 %. En estas mismas muestras, la proporción de fotogramas fuera de plazo de Android subió del 23,09 % al 24,55 %.

**En el escritorio el resultado fue mixto.** Los retrasos de Cola de cometa bajaron del 23,02 % al 21,31 % y los de Pétalos del 21,64 % al 20,73 %. En cambio, los intervalos de más de 50 ms aumentaron del 0,68 % al 0,92 % para la cometa y del 0,38 % al 0,66 % para los pétalos. En el conjunto de seis, esos intervalos subieron del 3,59 % al 4,00 %. Todavía queda margen para reducir el tiempo entre la solicitud del dibujo y su finalización.

## El reloj de la mascota y los efectos

- En [Inicio](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) y [escritorio](../../../../app/src/main/java/com/pixelpals/app/PetView.kt) se consultaba el reloj al alcanzar la capa de los toques y estelas. Si la CPU llegaba tarde al dibujo de una pose, el efecto podía adelantarse. Ahora la hora que Android asigna al dibujo de la vista sirve para las capas de ese fotograma. [ExtraMotion](../../../../app/src/main/java/com/pixelpals/app/feature/home/ExtraMotion.kt) evita retroceder respecto al último contacto o muestra, incluso si un gesto llega justo después del pulso. Se conserva el tiempo de simulación para las escenas de prueba de Inicio.
- [DisplayFrameClock](../../../../app/src/main/java/com/pixelpals/app/core/motion/DisplayFrameClock.kt) sigue los pulsos de pantalla durante la animación de efectos a 30 fps. Solo avanza la física y dibuja cuando corresponde. [FrameCadence](../../../../app/src/main/java/com/pixelpals/app/core/motion/FrameCadence.kt) recupera la fase si la entrega se atrasa hasta 8,5 ms, aproximadamente un pulso de 120 Hz. Tras una pausa mayor toma una nueva referencia. El toque directo puede adelantar el siguiente fotograma. Esta sincronización puede añadir consultas al reloj entre dibujos. Los periodos de reposo y el movimiento reducido conservan las esperas largas. La presencia de un aura por sí sola no fuerza la salida del reposo.
- [ExtraMotionPainter](../../../../app/src/main/java/com/pixelpals/app/feature/home/ExtraMotionPainter.kt) reutiliza los dos pétalos en Inicio con aceleración gráfica y tamaño de dibujo hasta 270 unidades. Se generan bajo demanda y ocupan como máximo 18 KiB de píxeles por vista de Inicio. En tamaños mayores conserva las curvas vectoriales. Para la cometa de hasta 180 unidades en Inicio, la curvatura máxima era 1,08 unidades y se sustituyó por tramos directos como en escritorio. El brillo, la dirección y el desvanecimiento se conservan. El efecto de Pétalos sigue durando 700 ms y Cola de cometa 450 ms.
- [Ensayos exploratorios](../../../../artifacts/new-products-pilot/oneplus-67-sync/probes.txt). Con las ocho variantes de Corgi y Ginger se comparó una [petición de 30 Hz a Android](../../../../artifacts/new-products-pilot/oneplus-67-sync/hint/run.log) con la [sincronización en la app](../../../../artifacts/new-products-pilot/oneplus-67-sync/pulse/run.log). La segunda dio menos retrasos en los dos efectos prioritarios en escritorio, aunque el p95 aumentó en esa muestra corta. Se descartó la petición de frecuencia a Android. Estas pruebas también difieren en el dibujo de Inicio y el estado autónomo de las mascotas. Se excluyeron del resultado principal.

## Comprobaciones visuales y de interacción

- La [prueba de las dos vistas](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/CosmeticEquipmentDeviceTest.kt) verificó el foco de Inicio, la etapa, el look y una ventana de tipo `TYPE_APPLICATION_OVERLAY` con el lanzador en primer plano. Se probaron las doce mascotas en bebé y adulto, con y sin look.
- [576 de 576 comparaciones](../../../../artifacts/new-products-pilot/oneplus-67-sync/live-art.tsv) en 96 láminas de seis celdas, sin reintentos. Tras confirmar cada fotograma se dibujó la vista de la app y se comparó con la misma pose sin el efecto, preservando la posición de la insignia. La menor diferencia fue de 215 píxeles en Inicio y 152 en escritorio. Los toques y desplazamientos fueron estímulos controlados. La galería usa fondos de contraste en vez de guardar el contenido del lanzador. Es una reproducción de la vista después de confirmar el fotograma. La captura en lienzo de software de Inicio usa el pétalo vectorial. Los tiempos se registran en la ventana acelerada.
- La revisión de [Ginger](../../../../artifacts/new-products-pilot/oneplus-67-sync/device/live/art/07-GINGER-adult-look-desktop.png) y [Taro](../../../../artifacts/new-products-pilot/oneplus-67-sync/device/live/art/19-TARO-adult-look-desktop.png) mantiene la separación de los pétalos y los tres prismas alrededor del caparazón. En Tela bebé, los efectos se ven pequeños en el hogar. En algunos ángulos el prisma pasa detrás de las orejas de Lumi o de la cabeza de Moki. La vista del escritorio conserva el anclaje de las estelas durante los desplazamientos pequeños. Pasaron 40 comprobaciones de agarre y cancelación tras un desplazamiento corto. Las 8 variantes de Moki y Tela movieron su ventana para conservar los anclajes.
- [Siete pruebas instrumentadas específicas](../../../../artifacts/new-products-pilot/oneplus-67-sync/geometry.log), con reloj, toque, suspensión, ascenso, vuelo, giro y solapamientos. Se verificaron 768 instantes de margen para Pétalos y Aro y 192 cruces contra la silueta de Taro. Los [intervalos de referencia](../../../../artifacts/new-products-pilot/oneplus-67-sync/looks-clock.csv) se midieron sin la carga de las escenas. En [el test del reloj](../../../../app/src/androidTest/java/com/pixelpals/app/core/motion/DisplayFrameClockTest.kt) se comprobó también que no se acumulen devoluciones de llamada tras cancelar.

- Se comprobaron [576 composiciones de control](../../../../artifacts/new-products-pilot/oneplus-67-sync/physical/contour/margins.tsv) en las dos vistas, con un margen mínimo de 6 px. Las [doce láminas de secuencias](../../../../artifacts/new-products-pilot/oneplus-67-sync/physical/contour/) contienen cinco momentos por composición. En [576 desplazamientos de escritorio](../../../../artifacts/new-products-pilot/oneplus-67-sync/physical/edges.tsv), con pasos del 6 %, 10 % y 12 % del tamaño en ambos sentidos, ninguna estela salió de la ventana.
- La [prueba gráfica de Inicio](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/EffectsHardwareTest.kt) dibujó en el OnePlus los [30 ejemplos acelerados](../../../../artifacts/new-products-pilot/oneplus-67-sync/physical/accelerated.png) y sus equivalentes en software. Se midió la suma de las opacidades mínimas dividida por la suma de las máximas, píxel a píxel. La [coincidencia mínima](../../../../artifacts/new-products-pilot/oneplus-67-sync/physical/accelerated.tsv) fue del 84,51 % en tres instantes del efecto de pétalos y del 96,69 % en los dos sentidos de la cometa. Las seis escalas incluyen 180 y 181, 270 y 271. La prueba verifica la silueta y la opacidad, sin exigir que el suavizado de los bordes produzca los mismos colores.
- En tres sesiones de [preparación de dibujo con la pose fija](../../../../artifacts/new-products-pilot/oneplus-67-sync/physical/costs.tsv), 20.736 dibujos por condición y superficie, el coste adicional mediano frente a la misma pose sin extras en Inicio pasó de [24,04 a 20,75 µs para Pétalos y de 21,86 a 19,62 µs para la cometa](../../../../artifacts/new-products-pilot/oneplus-67-sync/../oneplus-67-pacing/physical/costs.tsv). En escritorio pasó de 24,27 a 24,84 µs y de 28,55 a 28,94 µs, respectivamente. Son tiempos de CPU para grabar instrucciones gráficas. El procesado de la escena completa, la GPU y la presentación se miden por separado o quedan fuera del ensayo.

## Rendimiento en las ventanas reales

[Directa](../../../../artifacts/new-products-pilot/oneplus-67-sync/live-forward.tsv) · [Inversa](../../../../artifacts/new-products-pilot/oneplus-67-sync/live-reverse.tsv) · [Productos rotados](../../../../artifacts/new-products-pilot/oneplus-67-sync/live-rotate.tsv) · [Resumen por vuelta](../../../../artifacts/new-products-pilot/oneplus-67-sync/live-sessions.tsv) · [Registros de Android](../../../../artifacts/new-products-pilot/oneplus-67-sync/device/logs/)

Cada vuelta recorre las 48 variantes en ambas vistas, sin capturas. Cada intervalo dura unos 480 ms, con uno de los seis efectos, una referencia sin extras o Aro de lluvia, Cola de cometa y Prisma de luz juntos. La [instrumentación](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/LiveProductSweep.kt) descarta duplicados y transiciones. Se apartaron dos intentos interrumpidos de la vuelta inversa, con [31 parejas](../../../../artifacts/new-products-pilot/oneplus-67-sync/device/partial-reverse/) y [3 parejas](../../../../artifacts/new-products-pilot/oneplus-67-sync/device/interrupted-reverse/), y uno de la vuelta rotada, con [17 parejas](../../../../artifacts/new-products-pilot/oneplus-67-sync/device/partial-rotate/). Los tres intentos se apartaron por falta de un resultado completo de Android. Las dos vueltas se reiniciaron desde el principio.

Se obtuvieron **33.421 fotogramas en 2.268 intervalos activos**, todos con plazo válido y estado térmico 0. De las 768 combinaciones de las ocho condiciones de prueba y las 96 vistas, 738 tuvieron tres muestras activas, 25 tuvieron dos y 4 tuvieron una. Solo Cola de cometa en Ginger bebé con look en escritorio estuvo inactiva en las tres vueltas de rendimiento. La [captura de esa variante](../../../../artifacts/new-products-pilot/oneplus-67-sync/device/live/art/05-GINGER-baby-look-desktop.png) sí mostró la cometa. Las 36 muestras inactivas quedaron fuera de los agregados principales.

La directa y la inversa se completaron cada una en un proceso. La rotada se completó en dos tramos de 30 y 18 variantes. La conexión de control se interrumpió en el último tramo y se comprobó el [resultado de Android](../../../../artifacts/new-products-pilot/oneplus-67-sync/device/rotate-runner.txt) del proceso que terminó las 18. El [verificador](../../../../artifacts/new-products-pilot/oneplus-67-sync/detail.py) revisó los 48 marcadores de cada vuelta, el orden, la ausencia de solapamiento temporal y que cada pareja de vistas con sus ocho condiciones correspondiera al mismo proceso. Esta vuelta no demuestra continuidad de memoria entre los dos tramos.

### Frente a la versión anterior

[Intervalos comparables](../../../../artifacts/new-products-pilot/oneplus-67-sync/live-cadence.tsv). Se emparejaron entre versiones los datos de vuelta, mascota, etapa, apariencia, producto y superficie, exigiendo activación y al menos dos fotogramas en ambas versiones. Cada intervalo aporta sus fotogramas y las diferencias entre finalizaciones consecutivas dentro del propio intervalo. El conjunto de seis agrupa los seis productos individuales. La posición, el comportamiento autónomo y los plazos del sistema pueden variar.

La flecha va del recorrido anterior al actual. Los [pulsos](../../../../artifacts/new-products-pilot/oneplus-67-sync/live-vsync.tsv) corresponden a la diferencia entre inicios previstos por Android (`IntendedVsync`). Los finales se calculan con `FrameCompleted`. Un salto entre dos inicios puede deberse al reposo intencionado de las auras a 12 fps. Para los dos efectos de interacción se muestran también sus filas por separado.

| Efecto | Pares | Pulsos a más de 50 ms | Finales a más de 50 ms | p95 entre finales | p95 de procesamiento | Fuera de plazo |
|---|---:|---:|---:|---:|---:|---:|
| Inicio · Cola de cometa | 144 | 1,55 → 0,00 % | 1,89 → 0,46 % | 37,59 → 36,80 ms | 16,45 → 16,53 ms | 23,15 → 22,50 % |
| Inicio · Pétalos al roce | 144 | 1,43 → 0,00 % | 1,67 → 0,19 % | 37,87 → 36,94 ms | 16,52 → 16,55 ms | 19,69 → 21,90 % |
| Inicio · Seis individuales | 864 | 1,35 → 0,46 % | 1,58 → 0,79 % | 37,49 → 37,05 ms | 16,27 → 16,46 ms | 23,09 → 24,55 % |
| Escritorio · Cola de cometa | 131 | 0,11 → 0,11 % | 0,68 → 0,92 % | 42,18 → 43,06 ms | 20,09 → 20,79 ms | 23,02 → 21,31 % |
| Escritorio · Pétalos al roce | 134 | 0,11 → 0,22 % | 0,38 → 0,66 % | 41,00 → 41,49 ms | 19,37 → 19,68 ms | 21,64 → 20,73 % |
| Escritorio · Seis individuales | 824 | 2,95 → 3,41 % | 3,59 → 4,00 % | 45,13 → 46,29 ms | 19,81 → 20,63 ms | 20,92 → 20,32 % |

En Inicio, con Pétalos y con Cola de cometa se midieron 4.306 intervalos entre inicios de fotogramas y ninguno superó los 50 ms. En escritorio, [359 de los 421 intervalos largos](../../../../artifacts/new-products-pilot/oneplus-67-sync/live-spacings.tsv) de los seis efectos coinciden con unos 83,33 ms entre inicios previstos, con tolerancia de 1 ms. De esos 359, 334 se produjeron con las auras. Es compatible con la cadencia de reposo y se incluyen en el total porque el intervalo por sí solo no identifica el estado de la mascota.

La [distribución por plazos](../../../../artifacts/new-products-pilot/oneplus-67-sync/live-deadlines.tsv) muestra que todos los retrasos de los seis efectos comparados se concentran en los plazos inferiores a 16,67 ms. En escritorio, el 62,33 % de sus fotogramas tenía un plazo corto y el 0,45 % tardó más de 33,33 ms en terminar. La distribución de los plazos, los dibujos de otras vistas y las acciones autónomas limitan la comparación entre sesiones.

### Frente a la misma mascota sin extras

[Datos agregados](../../../../artifacts/new-products-pilot/oneplus-67-sync/live-performance.tsv) · [Diferencias](../../../../artifacts/new-products-pilot/oneplus-67-sync/live-diff.tsv) · [Por variante](../../../../artifacts/new-products-pilot/oneplus-67-sync/live-cases.tsv) · [Intervalos](../../../../artifacts/new-products-pilot/oneplus-67-sync/live-intervals.tsv) · [Plazos de Android](../../../../artifacts/new-products-pilot/oneplus-67-sync/live-deadlines.tsv)

El p95 mide el tiempo que no supera el 95 % de los fotogramas desde el pulso previsto hasta la finalización que registra Android. Un fotograma tardío supera el plazo que le asigna Android. Estas cifras no miden directamente la presentación física en pantalla. El cambio de p95 se expresa en porcentaje relativo y el de retrasos en puntos porcentuales respecto al control de la misma variante y vuelta. La CPU del proceso se expresa como porcentaje de un núcleo. Las medianas de las diferencias emparejadas de memoria se expresan en MiB y no se suman porque se solapan.

| Inicio | Muestras | p95 | Fuera de plazo | Cambio de p95 | Cambio fuera de plazo | CPU | Δ PSS | Δ Gráfica |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Sin extras | 144/144 | 15,87 ms | 24,24 % | 0,00 % | 0,00 pp | 45,79 % | 0,000 | 0,000 |
| Pétalos al roce | 144/144 | 16,55 ms | 21,90 % | +4,27 % | -2,33 pp | 48,55 % | +0,016 | +0,012 |
| Aro de lluvia | 144/144 | 16,49 ms | 21,97 % | +3,91 % | -2,27 pp | 46,93 % | -0,385 | -0,008 |
| Pasos de miel | 144/144 | 16,42 ms | 24,57 % | +3,45 % | +0,34 pp | 48,36 % | -0,008 | -0,004 |
| Cola de cometa | 144/144 | 16,53 ms | 22,50 % | +4,16 % | -1,73 pp | 48,17 % | +0,070 | 0,000 |
| Farolitos de papel | 144/144 | 16,38 ms | 31,35 % | +3,18 % | +7,12 pp | 47,28 % | +0,023 | +0,025 |
| Prisma de luz | 144/144 | 16,37 ms | 25,15 % | +3,16 % | +0,91 pp | 47,33 % | +0,104 | +0,029 |
| Aro, cometa y prisma | 144/144 | 17,08 ms | 21,07 % | +7,62 % | -3,17 pp | 50,84 % | +0,025 | +0,018 |

| Escritorio real | Muestras | p95 | Fuera de plazo | Cambio de p95 | Cambio fuera de plazo | CPU | Δ PSS | Δ Gráfica |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Sin extras | 144/144 | 20,14 ms | 18,24 % | 0,00 % | 0,00 pp | 39,88 % | 0,000 | 0,000 |
| Pétalos al roce | 138/144 | 19,76 ms | 21,25 % | -1,41 % | +2,78 pp | 44,65 % | +0,064 | +0,027 |
| Aro de lluvia | 138/144 | 20,41 ms | 19,64 % | +1,31 % | +1,26 pp | 44,00 % | -0,467 | -0,002 |
| Pasos de miel | 137/144 | 19,42 ms | 22,72 % | -3,67 % | +4,78 pp | 44,33 % | -0,109 | +0,012 |
| Cola de cometa | 134/144 | 20,88 ms | 21,53 % | +3,67 % | +3,85 pp | 45,02 % | +0,010 | +0,004 |
| Farolitos de papel | 144/144 | 21,31 ms | 20,00 % | +5,79 % | +1,76 pp | 40,49 % | +0,043 | +0,037 |
| Prisma de luz | 144/144 | 21,29 ms | 17,20 % | +5,71 % | -1,03 pp | 39,56 % | -0,098 | +0,008 |
| Aro, cometa y prisma | 137/144 | 20,46 ms | 20,07 % | +1,59 % | +1,83 pp | 47,52 % | +0,016 | +0,035 |

Las medianas de PSS y memoria gráfica y el cambio del p95 quedan por debajo de los [límites del piloto](PLAN-NUEVOS-PRODUCTOS.md) de 5 MiB, 3 MiB y 10 %. El límite de 2 puntos adicionales de fotogramas tardíos se superó en Inicio con Farolitos de papel (+7,12), y en el escritorio con Pétalos (+2,78), Pasos de miel (+4,78) y Cola de cometa (+3,85). En estas ventanas breves de escritorio la mediana del coste adicional de CPU frente al control pasó de +7,46 a +3,37 puntos para Cola de cometa y de +3,10 a +1,62 para Pétalos respecto a la [medición previa](../../../../artifacts/new-products-pilot/oneplus-67-sync/../oneplus-67-pacing/live-diff.tsv). El umbral de CPU sostenida en reposo requiere una sesión diferente.

### Comprobación adicional de Farolitos en Inicio

Para separar el coste de la programación del coste del dibujo, la [instrumentación de contraste](../../../../artifacts/new-products-pilot/oneplus-67-sync/lantern.gradle) mantuvo el APK de la aplicación y el mismo objeto de animación en las dos condiciones con farolitos. Cambió solo el identificador de prueba que determina si se siguen los pulsos o se espera con un temporizador. Cada una de las 48 apariencias se midió dos veces por condición en la misma visita a Inicio. Se alternaron los seis órdenes posibles y se repitió cada uno en orden inverso. Antes de medir se dejaron 108 ms para que se entregara cualquier fotograma ya programado. Se ejecutó en un proceso, sin la ventana del escritorio.

| [Comparación adicional](../../../../artifacts/new-products-pilot/oneplus-67-sync/lamps/comparison.tsv) | Fotogramas | Plazos cortos | Fuera de plazo | Intervalos mayores de 50 ms | p95 | CPU |
|---|---:|---:|---:|---:|---:|---:|
| Sin extras | 1.480 | 52,64 % | 36,08 % | 1,08 % | 16,28 ms | 47,41 % |
| Farolitos con espera anterior | 1.468 | 45,57 % | 30,11 % | 1,68 % | 16,54 ms | 48,18 % |
| Farolitos con pulsos actuales | 1.503 | 43,85 % | 27,68 % | 1,21 % | 16,66 ms | 48,15 % |

Se mantiene el reloj nuevo. Con él se midieron menos intervalos largos en ambas mitades del ensayo. La mejora en plazos es menos consistente. En la primera mitad hubo menos retrasos y en la segunda, algo más. Este ejercicio no permite atribuir el aumento de 7,12 puntos de la prueba general exclusivamente al reloj. Ese resultado sigue pendiente de revisión en sesiones de uso prolongado.

## Repetición y alcance

La repetición de [las 36 muestras inactivas](../../../../artifacts/new-products-pilot/oneplus-67-sync/live-retests.tsv) añadió 514 fotogramas. Se usó el mismo APK de la aplicación y se cambió solo la [instrumentación](../../../../artifacts/new-products-pilot/oneplus-67-sync/wait-active.gradle) para esperar hasta veinte veces 380 ms si no se activaba el efecto. Se recuperaron las 36 en 12 recorridos, incluidas las tres de Ginger bebé con look y Cola de cometa. La [tabla complementaria](../../../../artifacts/new-products-pilot/oneplus-67-sync/live-sensitivity.tsv) asocia cada repetición a su propio control y cubre 2.304 intervalos con 33.935 fotogramas. En ella los retrasos de escritorio respecto al control suben 3,82 puntos en Pétalos, 3,95 en Cola de cometa, 5,32 en Pasos de miel y 2,11 con los tres extras combinados. Las repeticiones son sesiones más cortas y arrancan con cachés diferentes. No sustituyen a la medición principal.

- [Compilación de las vueltas](../../../../artifacts/new-products-pilot/oneplus-67-sync/device/qa-live-apks.sha256). Las pruebas de recompilación de debug y de su instrumentación terminaron correctamente. Pasaron [843 pruebas JVM](../../../../artifacts/new-products-pilot/oneplus-67-sync/jvm.txt), incluidas las simulaciones de 60, 90 y 120 Hz, y 24 pruebas Python de las herramientas de tienda. Se ejecutó una selección de pruebas instrumentadas en el teléfono.
- Se retiraron la instalación de prueba y su instrumentación, incluido el permiso temporal. La app habitual del OnePlus se mantuvo sin actualizar. No hubo publicación.
- Las sesiones fueron breves por condición, con cable y una batería deteriorada. No cabe estimar autonomía, retención de memoria a largo plazo ni rendimiento de distribución. Las mediciones y láminas completas son archivos locales de la máquina de pruebas, excluidos de Git.
