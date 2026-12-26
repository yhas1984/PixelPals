# Ginger Coquette y Lumi Guardián Astral en el OnePlus

## Recorrido de Ginger a Lumi

Se completaron 384 muestras en pantalla en dos ejecuciones de tres vueltas por versión. En los doce controles posteriores a la retirada del servicio se liberaron las escenas y ventanas seguidas mediante referencias débiles. Se descartó [un intento interrumpido](interrupted.log) porque el lanzador perdió el primer plano. Se repitió entero en otro proceso.

| Máximo observado, MiB | PSS Inicio | PSS escritorio | Android gráficos Inicio | Android gráficos escritorio |
| --- | ---: | ---: | ---: | ---: |
| Ginger bebé | 169,20 → 162,14 | 164,35 → 157,71 | 3,82 → 3,80 | 4,15 → 3,88 |
| Ginger adulta | 199,94 → 181,06 | 174,35 → 167,42 | 4,69 → 4,23 | 4,29 → 3,87 |
| Lumi bebé | 186,15 → 191,68 | 163,56 → 168,74 | 4,50 → 4,11 | 4,57 → 4,35 |
| Lumi adulto | 183,39 → 192,98 | 170,24 → 171,49 | 5,30 → 4,91 | 5,22 → 4,93 |

La mediana de la PSS en Inicio pasó de 181,68 a 175,35 MiB. En el escritorio pasó de 163,70 a 162,20 MiB. Bajaron los máximos gráficos en las ocho combinaciones. El máximo de la PSS de Lumi subió en este orden, pese a que sus imágenes decodificadas ocupaban menos. En los controles finales de cada vuelta no quedaron vistas de visitas anteriores. Las muestras intermedias sí incluyen memoria pendiente de recolección.

Las láminas del recorrido [antes](base-live.jpg) y [después](optimized-live.jpg) muestran en orden Ginger bebé, Ginger adulta, Lumi bebé y Lumi adulto. La izquierda es Inicio. La derecha muestra la vista de la mascota mientras estaba adjunta al lanzador real sobre un fondo de contraste, sin capturar el fondo ni los iconos personales. Las poses espontáneas pueden ser distintas entre ejecuciones.

## Qué cambió

- Las imágenes de los looks se decodifican a 192 × 192 px en ARGB_8888, con el apoyo a 184 px. Los originales conservan toda su resolución. Inicio, el probador y la superposición reutilizan las mismas celdas mientras haya referencias. Los gestos de la cara de Ginger, los puntos del orbe de Lumi y las hojas de cuidados mantienen sus datos originales.
- Al medir las siluetas de movimiento, Inicio reutiliza un único búfer temporal durante la carga. Antes se reservaba un array por fotograma sin límites precalculados.
- Inicio carga las decoraciones presentes, las que se están colocando y los juguetes que deben responder de inmediato. Se conservan las imágenes ya disponibles si se mueve un objeto. El trepador de Ginger se decodifica a la mitad por eje. La imagen sigue superando el tamaño de su rectángulo de dibujo en este OnePlus.
- La caché de retratos e ilustraciones del diario usa un límite de 3 MiB con expulsión por uso reciente. Se vacía al recibir la señal de interfaz oculta. Las vistas que ya usan un recurso mantienen su referencia. Las tres nubes de sueño quedan aparte porque también las usa el escritorio.
- Las pruebas de comparación se limitan al paquete de QA. El usuario no necesita comprar los looks ni cambiar de etapa en su partida.

## Imágenes a hora fija

| Imágenes decodificadas en MiB | Movimiento anterior | Movimiento actual | Ahorro de la habitación | Ahorro conjunto |
| --- | ---: | ---: | ---: | ---: |
| Ginger bebé | 4,61 | 2,95 | 5,51 | 7,17 |
| Ginger adulta | 5,27 | 3,38 | 5,51 | 7,41 |
| Lumi bebé | 7,12 | 5,63 | 2,81 | 4,31 |
| Lumi adulto | 7,12 | 5,63 | 2,81 | 4,31 |

Las diferencias se calculan antes de redondear. El ahorro de la habitación corresponde al montaje de control con cuatro muebles. Puede variar al decorar el hogar. Se verificó el mismo ahorro en las dos condiciones de iluminación. Para el escritorio se cuenta únicamente el banco de movimiento compartido, sin sumar la habitación.

En la [comparación de poses](details.jpg), las primeras dos columnas muestran la referencia bebé y adulta y las siguientes dos la optimización. Se revisaron el apoyo, la silueta y los accesorios a escala de dibujo. En [la escena anterior](base-review.jpg) y [la escena optimizada](optimized-review.jpg) la primera columna es de día y la segunda de noche. Las vistas fijas no sustituyen la prueba sobre el lanzador.

Pasaron las 59 pruebas JVM seleccionadas y [19 pruebas instrumentadas de regresión](regression.log). Entre ellas están la liberación de caché, la edición de habitaciones, las nubes de sueño, la transparencia del trepador y las interacciones con el ovillo. La compilación de la debug habitual se comprobó aparte.

### Diseño de la comparación

Se compararon dos compilaciones debug 2.7.27 (62) en el mismo OnePlus NE2213. La referencia usa el código anterior a los cambios de imágenes y cachés. Ambas pruebas se hicieron con el mismo identificador temporal y el mismo permiso de superposición. La app habitual quedó fuera de las mediciones. La variante de pruebas usa la resolución local de dependencias descrita en el [informe de los doce looks](../README.md).

- En cada compilación se ejecutaron dos procesos independientes con tres vueltas por proceso. Cada vuelta recorrió Ginger bebé, Ginger adulta, Lumi bebé y Lumi adulto, en ese orden. Cada visita incluyó Inicio y el escritorio real. Se tomaron cuatro muestras por superficie separadas por al menos 750 ms. Las capturas se hicieron en otra ejecución. El primer proceso de la referencia también preparó las compras simuladas de la copia.
- El control de Inicio exige la escena real cargada y la superposición oculta y en pausa. El de escritorio exige la vista de la mascota visible y animada, aceleración por hardware, una sola ventana de superposición y el lanzador en primer plano antes y después de la observación. En cada cierre de vuelta se solicita recolección y se cuentan mediante referencias débiles las escenas y ventanas ya retiradas.
- La PSS es la memoria proporcional del proceso completo, incluida la instrumentación. Los máximos son las mayores muestras recogidas durante estas visitas. Pueden existir picos entre muestras. La categoría gráfica de Android y las asignaciones nativas se solapan con otras métricas. No se suman.
- La prueba de dibujo a hora fija usa las vistas de la app sobre lienzos fuera de pantalla en el mismo móvil. Comprueba por identidad que Inicio y escritorio comparten los recursos. Mide bytes de las imágenes únicas de movimiento, fondo, mobiliario, trepador, capa nocturna y otros recursos del look. No representa la memoria total de la GPU.
- Los originales WebP siguen intactos. Las celdas de movimiento pasan de 240 a 192 px para Ginger y de 216 a 192 px para Lumi. Mantienen la proporción de apoyo 23/24 y el mismo tamaño lógico en escena. La reducción puede suavizar detalles finos al ampliar. Los resultados corresponden a este dispositivo y a estas visitas. No prueban el consumo en sesiones de varias horas ni el de otros modelos de teléfono.

### Reproducción

Con `tools/looks12/build.sh qa` se genera la copia aislada. Para la prueba real, ejecutar la clase `com.pixelpals.app.feature.store.LooksSoakTest` con los argumentos de instrumentación `-e focus ginger-lumi -e rounds 3 -e intervalMs 750`, con el lanzador activo y permiso para la superposición. Repetir en otro proceso. Para la revisión visual se usa una vuelta aparte con `-e capture yes -e intervalMs 580`. Para la comparación controlada se usa `com.pixelpals.app.feature.home.LookPeakTest`.

Los resultados de las pruebas reales están en [referencia](base/memory.csv), [segunda referencia](base-repeat/memory.csv), [optimización](optimized/memory.csv) y [segunda optimización](optimized-repeat/memory.csv). El comando `python3 tools/looks12/peak_report.py docs/companion/looks12/peak` verifica los registros y vuelve a generar [la comparativa en KiB](comparison.csv). Los bytes de las escenas de día y noche figuran en [antes](base/banks.csv) y [después](optimized/banks.csv).

La [validación posterior con ambos órdenes](../handoff/README.md) repitió las mediciones con el mismo protocolo y añadió una comparación antes y después de corregir las cargas de herramientas y señales. Allí se presentan por separado las mediciones con el servicio activo y las de Inicio sin superposición.

Se retiraron el paquete de prueba, su instrumentación y los registros temporales del teléfono. La app habitual sigue siendo la 2.7.26-debug (61).
