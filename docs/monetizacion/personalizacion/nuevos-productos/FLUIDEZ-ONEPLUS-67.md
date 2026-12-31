# Fluidez de los seis efectos y espacio para Ginger y Taro

PixelPals 2.7.32 (67) · OnePlus NE2213 · Android 16 · 1.080 × 2.412 px · 480 dpi · mascota de 80 dp · debug aislada.

[Comparar las dos versiones](../../../../artifacts/new-products-pilot/oneplus-67-pacing/comparacion.html) · [Explorar las doce mascotas](../../../../artifacts/new-products-pilot/oneplus-67-pacing/vistas-activas.html) · [Medición anterior](ESTELAS-ONEPLUS-67.md) · [Sincronización posterior](SINCRONIZACION-ONEPLUS-67.md)

En las 831 comparaciones de escritorio con el mismo efecto activo en ambas versiones, el porcentaje de fotogramas tardíos bajó en los seis productos. El conjunto pasó de **23,91 % a 21,03 %**. Las pausas de más de 50 ms entre finalizaciones bajaron de 4,21 % a 3,60 %. El p95 de procesamiento subió ligeramente, de 19,58 a 19,78 ms. El objetivo del piloto de sumar como máximo dos puntos respecto a la mascota sin extras sigue pendiente. Los solapamientos de Ginger y Taro se corrigieron en los casos probados.

## Qué cambia en el escritorio

- [PetView](../../../../app/src/main/java/com/pixelpals/app/PetView.kt) aprovecha hasta 8 px del margen transparente del OnePlus para los pasos horizontales cortos en reposo. Así evita solicitar a Android otro desplazamiento de la ventana en cada paso. Conserva la posición lógica para dibujar las marcas y confirma la posición al agarrar a la mascota. No cambia la superficie táctil. Los cambios de altura, Moki en las paredes y Tela en su hilo necesitan la ventana y los anclajes juntos. Moki y Tela mantienen el desplazamiento de la ventana en todas las posturas.
- [ExtraMotionPainter](../../../../app/src/main/java/com/pixelpals/app/feature/home/ExtraMotionPainter.kt) prepara una vez por vista los dos pétalos y los motivos de suelo y vuelo que necesite. Son como máximo cuatro imágenes de 48 × 48 px, 36 KiB de píxeles. La transparencia, posición y orientación se calculan al dibujar. La cometa conserva su punta y el brillo en cada tramo. En escritorio se simplifica la curvatura de hasta 0,006 veces el tamaño del cuerpo. El aro conserva sus círculos y reflejos.
- [SceneCosmeticPainter](../../../../app/src/main/java/com/pixelpals/app/feature/home/SceneCosmeticPainter.kt) reutiliza la imagen de 96 × 96 px del aura seleccionada, la matriz de transformación y el pincel. Los prismas reutilizan el seno y coseno de la órbita. No se guardan fotogramas de las mascotas. Se conservan las prioridades de interacción, sueño y movimiento reducido.
- En **Ginger** y el resto de mascotas, si el toque coincide con el lado de la insignia, los pétalos y el aro dejan sitio para ella durante toda la animación. En **Taro**, dos prismas giran a los lados y uno se desplaza por debajo. El sombrero y el caparazón ya no tapan el prisma superior en las poses de control. El cambio de trayectoria solo se aplica a Taro en el escritorio.

## Evidencia visual

[Pruebas de geometría](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/ProductsPilotDeviceTest.kt) · [Ejecución física](../../../../artifacts/new-products-pilot/oneplus-67-pacing/geometry.log) · [Bordes](../../../../artifacts/new-products-pilot/oneplus-67-pacing/physical/edges.tsv) · [Contraste](../../../../artifacts/new-products-pilot/oneplus-67-pacing/physical/contour/margins.tsv)

- Ginger y Taro, ambas edades y aspectos. **768 comprobaciones** del margen de la insignia con pétalos y aro, en ambos lados y 24 instantes de cada animación. **192 comprobaciones** de los prismas de Taro contra la silueta de referencia, 48 instantes por variante. Cero cruces de píxeles con alfa de al menos 128 en ambas máscaras. Es una comprobación de las poses ensayadas.
- [Cero recortes en 576 casos de estelas](../../../../artifacts/new-products-pilot/oneplus-67-pacing/physical/trails/trails.tsv). Dos sentidos y tres distancias para las dos estelas y las 48 variantes. Otra prueba recorre los cuatro planos de apoyo en ventana rectangular con desplazamiento local, tres velocidades y movimiento reducido o completo.

[576 comparaciones visuales](../../../../artifacts/new-products-pilot/oneplus-67-pacing/live-art.tsv) · [Ginger adulta con look](../../../../artifacts/new-products-pilot/oneplus-67-pacing/device/live/art/07-GINGER-adult-look-desktop.png) · [Taro adulto con look](../../../../artifacts/new-products-pilot/oneplus-67-pacing/device/live/art/19-TARO-adult-look-desktop.png)

La [prueba de las dos vistas](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/CosmeticEquipmentDeviceTest.kt) verificó el foco de Inicio, la etapa, el look y una ventana de tipo `TYPE_APPLICATION_OVERLAY` con el lanzador en primer plano. Se activaron toques y estelas por código y se esperó la confirmación del fotograma. Por privacidad, se guardó únicamente la vista de la app dibujada en el dispositivo. Para el escritorio se añadieron fondos de contraste.

En la [primera serie](../../../../artifacts/new-products-pilot/oneplus-67-pacing/device/art-with-margin/live-art.tsv) se quitaba todo el equipo al comparar. Como eso podía mover la insignia, se repitió la captura con el mismo margen y un toque sin activar en la referencia del escritorio. La conexión con la prueba se interrumpió tras 31 pares completos. Al reanudarla se procesaron los otros 17. La galería usa esta segunda serie. Las 576 comparaciones pasaron sin reintentos de imagen. El menor cambio frente a la misma pose fue de 245 píxeles en Inicio y 157 en escritorio. El recuento confirma visibilidad y se complementa con la revisión de las 96 láminas de seis efectos. Tela bebé en Inicio conserva un detalle pequeño sobre la telaraña.

El [control de posición y agarre](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/DesktopMotionProbe.kt) confirmó el paso local seguido de arrastre y cancelación en 40 variantes. Las ocho de Moki y Tela movieron la ventana real manteniendo las coordenadas lógicas. Se comprobó el funcionamiento de la galería a 320, 412 y 1.120 px.

## Tiempo de preparación del dibujo

[Medición anterior](../../../../artifacts/new-products-pilot/oneplus-67-trails/physical/costs.tsv) · [Medición actual](../../../../artifacts/new-products-pilot/oneplus-67-pacing/physical/costs.tsv) · [Comparativa en tabla](../../../../artifacts/new-products-pilot/oneplus-67-pacing/comparacion.tsv)

Medianas del trabajo adicional del hilo principal en microsegundos por dibujo de escritorio, frente a la misma pose sin producto. En cada versión se registraron 331.776 dibujos de ambas vistas repartidos en tres procesos, con el orden alternado. Este ensayo aísla la preparación de comandos de dibujo. La composición en pantalla se evalúa por separado. La pequeña diferencia del aro está dentro de la variación entre sesiones.

| Producto | Antes | Ahora | Cambio |
|---|---:|---:|---:|
| Pétalos al roce | 37,15 µs | 24,27 µs | -34,67 % |
| Aro de lluvia | 9,72 µs | 9,53 µs | -1,95 % |
| Pasos de miel | 38,22 µs | 25,58 µs | -33,07 % |
| Cola de cometa | 36,86 µs | 28,55 µs | -22,54 % |
| Farolitos de papel | 23,98 µs | 18,14 µs | -24,35 % |
| Prisma de luz | 21,48 µs | 13,20 µs | -38,55 % |
| Aro, cometa y prisma | 59,87 µs | 42,61 µs | -28,83 % |

## Tres vueltas con las ventanas activas

[Directa](../../../../artifacts/new-products-pilot/oneplus-67-pacing/live-forward.tsv) · [Inversa](../../../../artifacts/new-products-pilot/oneplus-67-pacing/live-reverse.tsv) · [Productos rotados](../../../../artifacts/new-products-pilot/oneplus-67-pacing/live-rotate.tsv) · [Sesiones](../../../../artifacts/new-products-pilot/oneplus-67-pacing/live-sessions.tsv) · [Registros de Android](../../../../artifacts/new-products-pilot/oneplus-67-pacing/device/logs/)

Cada vuelta recorre las 48 variantes en Inicio y escritorio, sin grabar ni capturar. Se miden unos 480 ms por condición, con cada uno de los seis productos, sin extras y con Aro de lluvia, Cola de cometa y Prisma de luz juntos. El orden de los productos cambia. La [instrumentación](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/LiveProductSweep.kt) toma los tiempos de HWUI y excluye duplicados y transiciones entre condiciones. Se conserva el registro de los intervalos en que la animación no estaba activa al iniciar la medición. Estos se excluyen del agregado principal.

Se obtuvo un proceso por vuelta y nivel térmico 0 en las 2.304 lecturas. Se aceptaron 748, 762 y 758 intervalos, con 11.016, 11.204 y 11.124 fotogramas. **2.268 intervalos y 33.344 fotogramas válidos**, todos con plazo. De las 768 condiciones, 737 tuvieron tres activaciones registradas, 26 tuvieron dos y 5 tuvieron una. Los [36 intervalos inactivos](../../../../artifacts/new-products-pilot/oneplus-67-pacing/performance-inactive.txt) tienen una repetición separada.

[Resultados](../../../../artifacts/new-products-pilot/oneplus-67-pacing/live-performance.tsv) · [Diferencias emparejadas](../../../../artifacts/new-products-pilot/oneplus-67-pacing/live-diff.tsv) · [Detalle por variante](../../../../artifacts/new-products-pilot/oneplus-67-pacing/live-cases.tsv) · [Intervalos](../../../../artifacts/new-products-pilot/oneplus-67-pacing/live-intervals.tsv) · [Plazos de Android](../../../../artifacts/new-products-pilot/oneplus-67-pacing/live-deadlines.tsv)

El p95 mide el tiempo que no supera el 95 % de los fotogramas desde el VSync previsto hasta la finalización registrada por Android. Se cuenta un retraso si la finalización supera el plazo asignado a ese fotograma. Este plazo varía. El recuento no determina cuántas imágenes se perdieron físicamente en la pantalla. Las diferencias respecto a la misma variante sin extras en la misma vuelta se expresan como cambio relativo de p95 y puntos porcentuales de retraso. La CPU es la del proceso durante el intervalo como porcentaje de un núcleo. Las diferencias de memoria son medianas emparejadas en MiB. La PSS y la memoria gráfica se solapan.

| Inicio | Muestras | p95 | Fuera de plazo | Cambio de p95 | Cambio fuera de plazo | CPU | Δ PSS | Δ Gráfica |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Sin extras | 144/144 | 15,76 ms | 23,72 % | 0,00 % | 0,00 pp | 44,01 % | 0,000 | 0,000 |
| Pétalos al roce | 144/144 | 16,52 ms | 19,69 % | +4,82 % | -4,03 pp | 46,38 % | +0,059 | -0,004 |
| Aro de lluvia | 144/144 | 16,28 ms | 23,23 % | +3,31 % | -0,49 pp | 45,33 % | -0,314 | 0,000 |
| Pasos de miel | 144/144 | 16,23 ms | 22,40 % | +2,98 % | -1,31 pp | 46,62 % | +0,004 | 0,000 |
| Cola de cometa | 144/144 | 16,45 ms | 23,15 % | +4,36 % | -0,56 pp | 45,85 % | +0,191 | +0,004 |
| Farolitos de papel | 144/144 | 16,23 ms | 23,17 % | +2,94 % | -0,54 pp | 44,89 % | +0,037 | +0,025 |
| Prisma de luz | 144/144 | 15,83 ms | 26,92 % | +0,41 % | +3,20 pp | 45,92 % | +0,279 | +0,027 |
| Aro, cometa y prisma | 144/144 | 16,76 ms | 17,10 % | +6,32 % | -6,62 pp | 46,41 % | +0,033 | +0,014 |

| Escritorio real | Muestras | p95 | Fuera de plazo | Cambio de p95 | Cambio fuera de plazo | CPU | Δ PSS | Δ Gráfica |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Sin extras | 144/144 | 19,74 ms | 16,00 % | 0,00 % | 0,00 pp | 37,48 % | 0,000 | 0,000 |
| Pétalos al roce | 136/144 | 19,33 ms | 22,03 % | -1,78 % | +6,04 pp | 43,68 % | +0,143 | +0,027 |
| Aro de lluvia | 138/144 | 19,48 ms | 19,36 % | -1,32 % | +3,25 pp | 43,21 % | -0,049 | 0,000 |
| Pasos de miel | 139/144 | 19,33 ms | 20,67 % | -2,08 % | +4,52 pp | 43,77 % | -0,023 | +0,004 |
| Cola de cometa | 136/144 | 19,98 ms | 22,73 % | +1,28 % | +6,54 pp | 45,90 % | -0,221 | +0,004 |
| Farolitos de papel | 144/144 | 20,18 ms | 21,00 % | +2,23 % | +5,01 pp | 40,81 % | +0,004 | +0,031 |
| Prisma de luz | 144/144 | 20,51 ms | 20,09 % | +3,93 % | +4,09 pp | 40,74 % | +0,063 | +0,041 |
| Aro, cometa y prisma | 135/144 | 19,97 ms | 19,31 % | +1,68 % | +3,10 pp | 47,07 % | +0,094 | +0,027 |

## Interpretación y límites

- [Comparación entre versiones](../../../../artifacts/new-products-pilot/oneplus-67-pacing/live-cadence.tsv). Se cruzan especie, etapa, apariencia, superficie, modo y vuelta. Se exige actividad y dos o más fotogramas en ambas versiones. El conjunto de seis excluye el control y la combinación. Se agrupan los fotogramas de esos intervalos. Los huecos se calculan entre finalizaciones consecutivas dentro de un mismo intervalo. La animación autónoma, el instante de sueño y la carga del sistema pueden variar.
- **Escritorio.** En esos casos comparables, Pasos de miel pasó de 26,99 % a 20,71 % de fotogramas tardíos. Cola de cometa pasó de 25,69 % a 22,86 %. La referencia sin extras también cambió, de 17,75 % a 16,00 %. Por eso la ventaja frente a la versión anterior es compatible con un sobrecoste frente al control del mismo recorrido. En las tres vueltas, Pétalos y Cola de cometa superaron los dos puntos adicionales en cada una. Farolitos varió entre +0,30 y +14,39 pp. [Directa](../../../../artifacts/new-products-pilot/oneplus-67-pacing/live-forward-diff.tsv) · [Inversa](../../../../artifacts/new-products-pilot/oneplus-67-pacing/live-reverse-diff.tsv) · [Rotada](../../../../artifacts/new-products-pilot/oneplus-67-pacing/live-rotate-diff.tsv).
- **Plazos cortos.** Con menos de 16,667 ms disponibles, mediana 11,667 ms, Cola de cometa llegó tarde en un 36,74 % frente al 26,45 % de su control. Con Pasos de miel fue un 30,01 % frente al 26,71 %. En el grupo de 16,667 a menos de 33,334 ms hubo cero retrasos de escritorio. Conviene aislar a continuación el coste de presentar la ventana con idéntica cadencia de movimiento y plazos, en particular para la cometa y los pétalos.
- **Inicio.** Prisma de luz añadió 3,20 puntos. Las diferencias individuales fueron −3,80, +12,38 y +1,24 puntos. El resto de los modos quedó por debajo del umbral en el agregado. El p95 del conjunto de seis en casos comparables pasó de 16,20 a 16,27 ms y el porcentaje tardío de 22,46 % a 23,10 %.
- **Memoria y p95.** El mayor aumento mediano emparejado observado en las dos vistas fue de 0,279 MiB de PSS y 0,041 MiB gráficos. El mayor incremento de p95 fue de un 6,32 % en Inicio con la combinación. Los tres están por debajo de los [presupuestos del piloto](PLAN-NUEVOS-PRODUCTOS.md#arte-y-rendimiento) de 5 MiB, 3 MiB y 10 %. La prueba no mide máximos instantáneos.

## Repeticiones y verificación

Se repitieron las variantes afectadas en [11 recorridos adicionales](../../../../artifacts/new-products-pilot/oneplus-67-pacing/device/repeat1/logs/) con el mismo APK de la aplicación. La [instrumentación temporal](../../../../artifacts/new-products-pilot/oneplus-67-pacing/wait-active.gradle) esperaba 380 ms si el efecto se suprimía antes de medir y volvía a estimularlo. Se conservaron las esperas y los [identificadores de los APK](../../../../artifacts/new-products-pilot/oneplus-67-pacing/device/qa-wait-apks.sha256). No se puede atribuir una causa única a las ausencias originales.

Se recuperaron [los 36 intervalos](../../../../artifacts/new-products-pilot/oneplus-67-pacing/live-retests.tsv), 509 fotogramas, con su referencia sin extras de la propia repetición. La [tabla con la cobertura completa](../../../../artifacts/new-products-pilot/oneplus-67-pacing/live-sensitivity.tsv) reúne **2.304 intervalos y 33.853 fotogramas**. El objetivo de dos puntos sigue pendiente en los seis efectos del escritorio y con los tres juntos. Cola de cometa añadió 7,02 puntos y Pétalos al roce 6,85. La galería conserva las cifras de las tres vueltas originales.

- [APK de las vueltas](../../../../artifacts/new-products-pilot/oneplus-67-pacing/device/qa-live-apks.sha256) · [Instrumentación de las imágenes](../../../../artifacts/new-products-pilot/oneplus-67-pacing/device/qa-neutral-apks.sha256). Solo se usa la aplicación temporal de pruebas. La compilación normal y la instrumentación compilan en debug. Pasaron 840 pruebas JVM de debug y 24 pruebas Python de las herramientas de tienda. Es una selección de pruebas en el dispositivo.
- Se retiraron la copia temporal y su instrumentación, incluido el permiso de superposición. La app habitual del OnePlus se mantuvo sin actualizar. No hubo publicación.
- Los resultados describen esta compilación y este teléfono. Son intervalos cortos con activaciones controladas. No permiten estimar la retención de memoria durante horas, la CPU en reposo ni la autonomía con la batería deteriorada y el cable conectado. Los archivos de evidencia están en la máquina de pruebas, fuera de Git.
