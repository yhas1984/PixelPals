# Primeros fotogramas de la tienda

**Fase 5.5 · 2.7.30 (65)**

En la [fase 5.4](ENTRADA-TIENDA.md), el paso directo entre pestañas redujo mucho la espera para ver el contenido. Aun así, Android señaló algún fotograma tardío en cada uno de los 54 cambios del OnePlus. Esta fase se concentra en el trabajo de las primeras visitas.

## Cambios

- En Extras, `StoreTabPreparation` espera a que el hilo principal esté libre. Distribuye entre pausas la creación de la tarjeta destacada, la estructura de Monedas, el panel de recompensas y dos tarjetas pequeñas. No abre las pestañas vecinas ni solicita publicidad o precios. Si el usuario se adelanta, la pestaña puede construir lo que le falta por el camino habitual.
- La preparación se interrumpe si la tienda está oculta, cambia la pestaña, se desplaza la lista o se destruye la vista. Las tarjetas usan la reserva de Hogar y reciben sus acciones al asignarles un artículo. Las vistas de Monedas se entregan una sola vez. Esta estrategia adelanta una cantidad acotada de trabajo y puede crear vistas que el usuario no llegue a utilizar.
- Al entrar en Hogar, `StoreDecorationStage` diferencia una imagen pendiente de otra que no pudo cargarse. Se evita dibujar la habitación provisional con luces, muebles y sombras mientras se decodifica el fondo definitivo. Durante ese intervalo puede verse brevemente la superficie neutra de la tarjeta. Si falla la carga, se conserva el dibujo alternativo. Al reciclar una tarjeta se borra el contenido anterior.
- En Monedas, `DailyCareCard` construye la lista de tareas únicamente al desplegarla y evita reconstruirla cuando se mantienen el progreso, la mascota y su icono de etapa.

## Qué se midió

`StoreJourneyBenchmarkTest.switchStoreTabs` selecciona las pestañas de Material por código y espera el primer fotograma confirmado con el contenido preparado. Repite tres veces la secuencia Hogar → Monedas → Extras → Monedas → Hogar → Extras con Corgi bebé sin look. Las capturas, cuando se solicitan, se realizan fuera de los 150 ms de observación posteriores a cada cambio. La prueba de deslizamiento se hace por separado.

Se conserva el tiempo hasta la pantalla preparada y se registran las fases de los tres primeros fotogramas recibidos de `FrameMetrics`. Para medir los tirones se toma el más lento de esos tres en cada cambio. Se registra también el primero por separado, que puede incluir un dibujo que ya estaba en curso. El plazo depende del fotograma. La suma de los tiempos de CPU y GPU no equivale al tiempo de presentación, porque parte del trabajo ocurre en paralelo.

## OnePlus NE2213 con Android 16

Se utilizó la copia temporal con la pantalla libre. La referencia son los tres registros de la fase 5.4 recogidos en el mismo teléfono, con el mismo recorrido y un intervalo de observación de 150 ms. La nueva instrumentación añade el desglose de las fases. Se agruparon las tres repeticiones de cada versión, con 18 cambios por repetición y capturas en la primera. Se informa del percentil 95 por rango más cercano.

| Indicador | Fase 5.4 | Fase 5.5 |
|---|---:|---:|
| Cambios medidos | 54 | 54 |
| Peor de los tres primeros fotogramas, mediana | 23,89 ms | 22,89 ms |
| Peor de los tres primeros fotogramas, percentil 95 | 62,51 ms | 40,70 ms |
| Cambios con algún fotograma superior a 50 ms entre los tres primeros | 8 | 0 |
| Máximo observado durante los cambios | 106,69 ms | 42,32 ms |
| Mediana de la primera entrada en Hogar hasta tener la pantalla lista | 96 ms | 77 ms |
| Mediana de todos los cambios hasta tener la pantalla lista | 30 ms | 28,5 ms |
| Cambios con algún fotograma fuera del plazo de Android | 54 | 53 |
| Fotogramas fuera de plazo | 55 de 385 | 53 de 382 |
| PSS al terminar la tercera vuelta, mediana | 171,44 MiB | 168,92 MiB |
| Memoria gráfica al terminar la tercera vuelta, mediana | 3,33 MiB | 3,21 MiB |

La mejora se concentra en los tirones más largos. En las nueve primeras visitas, una a cada pestaña por tanda, la mediana del peor de los tres fotogramas iniciales bajó de 62,25 a 35,98 ms. En los 45 cambios posteriores pasó de 23,31 a 22,57 ms. El plazo mediano que Android asignó al primer fotograma de la nueva versión fue de 11,67 ms. Que no se hayan observado esperas de más de 50 ms por fotograma en estas tandas no implica que se cumpla ese plazo. Las lecturas de memoria son puntos de muestreo del proceso. No miden los picos instantáneos.

Las capturas de Extras, Monedas y Hogar coincidieron con las de la fase 5.4 en el área comparada, de 1.080 × 2.260 desde (0, 100). La imagen conjunta está en `oneplus-final.jpg`.

### Pausas para leer precios

Al repetir la prueba con `tabPauseMs=1550` se observó que la tienda descartaba las vistas al cabo de 1,2 segundos. Volver a una pestaña exigía crear y medir otra vez sus elementos. Se amplió el plazo a 3 segundos, conservando el anterior en equipos clasificados por Android como de poca memoria. Se mantiene el límite de dos páginas ocultas. La preparación de vistas en Extras y el resto de los cambios se mantuvieron en ambos recorridos.

| Indicador con pausas de 1,55 s | Conservación de 1,2 s | Conservación de 3 s |
|---|---:|---:|
| Cambios medidos en dos tandas | 36 | 36 |
| Tiempo hasta el contenido listo, mediana | 73,5 ms | 30 ms |
| Peor de los tres primeros fotogramas, mediana | 56,40 ms | 25,33 ms |
| Cambios con algún fotograma superior a 50 ms entre los tres primeros | 23 | 0 |
| Mediana del tiempo de medición y disposición de vistas del primer fotograma | 41,82 ms | 5,50 ms |
| Cambios con algún fotograma fuera de plazo | 36 | 36 |

Un recorrido separado de cinco vueltas por la tienda mostró el coste temporal de esta decisión. Con la tienda aún abierta, tras las dos recolecciones de memoria solicitadas por la prueba, había tres vistas de pestaña en lugar de una. El PSS fue de 147,96 MiB frente a 142,95 MiB en la fase 5.4. Es una observación por versión con distinto PSS inicial. La diferencia de 5,01 MiB no se puede atribuir íntegramente al cambio de plazo.

Al salir a Inicio se liberaron las tres vistas y los recursos de Hogar. Tampoco se retuvieron los cinco probadores. Otra prueba verificó que, al permanecer en la tienda sin cambiar de sección, solo quedó la vista de la pestaña activa y se pudo deslizar de Extras a Monedas y Hogar. Tras pausas de más de tres segundos puede volver a aparecer el coste de reconstrucción. No se midió en un dispositivo de poca memoria.

Los archivos `readTabs` y `readIdle` corresponden a la versión final del OnePlus. `afterIdle` identifica la versión intermedia de 1,2 segundos. Las versiones se probaron en orden sucesivo, sin controlar las cachés del sistema ni la temperatura del dispositivo. Se retiraron los paquetes temporales de la prueba. Se conservó la instalación debug habitual, sin actualizarla.

## Emulador Android 13

Se utilizó un Pixel 5 virtual a 1.080 × 2.340 con renderizado por software SwiftShader. Se comparó la implementación de la fase 5.4 con los cambios previos a ampliar el plazo de 1,2 segundos, usando la misma instrumentación. Hubo tres tandas completas de referencia y cuatro finales. Se descartaron dos tandas de referencia que perdieron la comunicación antes de que Android confirmara su finalización. Las mediciones están en milisegundos. La variabilidad del emulador es alta, sobre todo cuando compila los sombreadores por primera vez.

| Indicador | Referencia | Optimizada |
|---|---:|---:|
| Cambios medidos | 54 | 72 |
| Mediana del primer fotograma registrado | 19,11 | 16,86 |
| Mediana del peor de los tres primeros | 22,74 | 19,87 |
| Percentil 95 del peor de los tres primeros | 1.001,77 | 408,04 |
| Mediana de la primera entrada en Hogar hasta tener el contenido | 1.116 | 536 |
| Mediana de la primera entrada en Monedas hasta tener el contenido | 142 | 130 |
| Mediana del primer regreso a Extras hasta tener el contenido | 73 | 26,5 |
| Mediana de los cambios posteriores a las tres primeras visitas | 26 | 25 |
| Primer fotograma fuera de plazo | 35 de 54 | 41 de 72 |

En la primera visita a Monedas, la mediana de la medición y disposición de vistas del primer fotograma pasó de 61,82 a 17,42 ms. La duración total de ese fotograma subió de 76,32 a 78,99 ms. En Hogar disminuyó especialmente el tiempo de envío de órdenes gráficas. El hardware y los controladores del OnePlus son distintos. Estas cifras solo describen el emulador.

## Otras comprobaciones

Las capturas de Extras, Monedas y Hogar coincidieron píxel a píxel en el área comparada del emulador, de 1.080 × 2.110 desde (0, 100). Son imágenes en reposo y no prueban por sí solas la continuidad del movimiento.

Antes de ampliar el plazo de conservación de pestañas se verificaron en el emulador 48 combinaciones de las doce mascotas, en bebé y adulto, con y sin look, en las cinco vistas de la tienda. El último grupo se repitió después de reiniciar el emulador. En esa misma versión se comprobaron también los deslizamientos, la eliminación de las vistas ocultas, cinco vueltas con el probador y la vuelta a Inicio. No se retuvo ninguno de los cinco probadores ni los recursos de Hogar tras salir en la prueba con referencias débiles. Las cuatro vueltas de los 24 artículos mantuvieron 24 inserciones y cero expulsiones de miniaturas.

Con el cambio de plazo ya incorporado, se repitieron en el emulador los deslizamientos, la comprobación de retención y cuatro pruebas de navegación y conservación de estado.

En la fase pasaron 46 casos instrumentados específicos entre caché, decoración, pagos simulados, recompensas y accesibilidad. La comunicación con ADB se interrumpió durante el bloque de compras. Se contaron los ocho casos que Android ya había marcado como superados y se repitieron los cuatro restantes hasta obtener una confirmación individual. También pasaron 801 pruebas JVM debug y 790 release. La selección instrumentada se centró en la tienda.

## Evidencia local

Los registros de esta fase están en `artifacts/store-frames-qa/`. Las mediciones se realizaron con una compilación debug aislada con sufijo `.debug.backupqarewards`. No se realizaron compras reales. Los nombres `emBaseTabs` y `emDrawTabs` identifican la referencia y la versión optimizada del emulador. La imagen conjunta se guardó como `emu55.jpg`.

```sh
cd artifacts/store-frames-qa
python3 phases.py emBaseTabs emDrawTabs
python3 burst.py emBaseTabs emDrawTabs
python3 compare.py emBase emDraw
python3 burst.py ../store-entry-qa/quickTabs readTabs afterIdle readIdle
python3 phases.py readTabs afterIdle readIdle
python3 ../store-entry-qa/aggregate.py read
python3 compare-phone.py ../store-entry-qa/quick read
```
