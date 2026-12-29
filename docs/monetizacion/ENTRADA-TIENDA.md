# Primera carga de Hogar y cambios de pestaña en la tienda

**Fase 5.4 · 2.7.30 (65) · OnePlus NE2213 con Android 16**

La [fase 5.5](FOTOGRAMAS-TIENDA.md) revisa los tres primeros fotogramas y las pausas de lectura entre pestañas.

El primer paso de Extras a Hogar tardó una mediana de **96 ms**, frente a los **425 ms** de la [fase 5.3](HOGAR-TIENDA.md). Abrir la actividad directamente en Hogar siguió costando cerca de un segundo. Son dos recorridos distintos.

## Qué cambió

- Al tocar una pestaña, `StoreFragment` selecciona directamente el destino. Se evita recorrer Monedas al ir de Extras a Hogar. El usuario puede seguir deslizando las páginas con el dedo.
- Durante los cambios rápidos se reutilizan hasta dos páginas ya visitadas. Tras 1,2 segundos de inactividad se vuelve a dejar a cero la capacidad de páginas ocultas. Si hay un arrastre en curso, la cuenta se reinicia al terminar. El temporizador se cancela al destruir la vista de la tienda.
- Al seleccionar Hogar, `StoreRoomResources` adelanta la carga del fondo y de los tres primeros objetos del catálogo general. Las solicitudes simultáneas comparten la misma tarea de carga. El fondo se guarda para una sola especie y las miniaturas mantienen el límite de 3,375 MiB.
- `DecorationsTabFragment` puede recibir el retrato y el fondo en paralelo. Se reutiliza el retrato de Extras para la misma mascota, etapa y estado del look. El mobiliario y la mascota siguen dibujándose con los recursos originales.

## Medición en el OnePlus

Se compararon compilaciones debug en la copia aislada con sufijo `.debug.backupqarewards`, con Corgi bebé sin look. Se hicieron tres tandas por versión para cada recorrido de `StoreJourneyBenchmarkTest`. Cada invocación inicia su propia instrumentación. Se midió hasta que Android confirmó un fotograma con el contenido preparado y el paginador en reposo. En Hogar se exigieron el retrato, el fondo, el objeto destacado y los objetos de las filas presentes en la lista.

- `openRoomDirectly` empieza justo antes de lanzar la actividad con Hogar como destino. La instrumentación y el estado de prueba ya están preparados. No representa el arranque completo del proceso desde el lanzador.
- `switchStoreTabs` parte de Extras y selecciona las pestañas de Material por código. Repite tres veces la secuencia Hogar → Monedas → Extras → Monedas → Hogar → Extras. Se incluyen 150 ms de observación tras cada cambio. Las capturas se hacen después de ese intervalo en la primera tanda. El tiempo no incluye la latencia del sensor táctil.
- Se usaron medianas para los tiempos y la memoria. Los percentiles 95 se calcularon sobre las muestras agrupadas, con el método de rango más cercano. Hay pocas muestras de primera entrada y se ejecutó primero la referencia. La caché del sistema y la carga del teléfono pueden influir.

| Tiempo hasta el contenido listo | Casos por versión | Antes | Después |
|---|---:|---:|---:|
| Actividad abierta directamente en Hogar | 3 | 1.277 ms | 991 ms |
| Primera entrada desde Extras a Hogar | 3 | 425 ms | 96 ms |
| Siguientes entradas a Hogar | 15 | 230 ms | 30 ms |
| Todos los cambios de pestaña | 54 | 246,5 ms | 30 ms |
| Percentil 95 de los cambios | 54 | 419 ms | 96 ms |

Las tres aperturas directas tardaron 1.092, 1.277 y 1.308 ms antes y 1.059, 991 y 939 ms después. Las primeras entradas desde Extras tardaron 425, 419 y 431 ms antes y 135, 96 y 83 ms después.

## Fluidez y límites

| Indicador durante los 54 cambios | Antes | Después |
|---|---:|---:|
| Percentil 95 de duración de fotograma | 52,37 ms | 35,65 ms |
| Fotogramas de más de 50 ms | 74 | 11 |
| Cambios con algún fotograma de más de 50 ms | 32 | 8 |
| Duración máxima de fotograma | 90,44 ms | 106,69 ms |
| Fotogramas fuera del plazo de Android | 66 de 1.301 (5,07 %) | 55 de 385 (14,29 %) |
| Cambios con al menos un retraso | 35 de 54 | 54 de 54 |

El salto directo evita fotogramas intermedios. Parte de la reducción del tiempo se debe a ese cambio de navegación. Bajaron las esperas largas, pero aumentaron la proporción de fotogramas tardíos y la cantidad de cambios con algún retraso. El peor fotograma se registró en la primera entrada a Hogar. Queda margen para repartir mejor la creación inicial de las tarjetas. Se comparó `TOTAL_DURATION` con `DEADLINE` de cada fotograma en `FrameMetrics`, sin pérdidas de informes del monitor.

## Memoria y navegación

| Memoria del proceso, en MiB | Antes | Después |
|---|---:|---:|
| PSS al abrir directamente Hogar | 145,46 | 143,24 |
| PSS al abrir Extras | 167,82 | 157,33 |
| PSS tras la primera vuelta de seis cambios | 182,85 | 169,09 |
| PSS tras la tercera vuelta | 218,19 | 171,44 |
| Memoria nativa tras la tercera vuelta | 49,51 | 28,75 |
| Memoria gráfica tras la tercera vuelta | 4,79 | 3,33 |

Son lecturas al final de cada vuelta, sin forzar la recolección en ese recorrido. El PSS inicial varió entre tandas. Estos puntos de muestreo no miden el máximo instantáneo ni permiten atribuir toda la diferencia a una caché concreta.

En una prueba aparte, `rapidTapsReleaseHiddenPagesAndStillAllowSwiping` comprobó que tras la pausa quedó una sola vista de pestaña y que dos deslizamientos reales de Espresso llegaron a Monedas y Hogar. En las cinco vueltas de `fiveStoreTours`, la comprobación con referencias débiles y recolección solicitada por la prueba encontró cero de cinco probadores retenidos. Tras volver a Inicio se liberaron la vista de la última pestaña y los recursos de Hogar. La tienda se pudo reabrir en la sección anterior.

## Comprobaciones funcionales

- Pasaron 45 pruebas instrumentadas específicas de caché, decoración, compras, recuperación, recompensas y accesibilidad. Los pagos se simularon en la copia aislada.
- `StoreRosterTest` verificó 48 combinaciones de las 12 mascotas, en bebé y adulto, con y sin look. Se comprobaron Extras, probador, Ganar, Comprar y Hogar, con 240 comprobaciones de vista. Se mantuvieron saldo, etapa y equipamiento y se reutilizó el retrato correcto en Hogar. El recorrido de las 48 combinaciones fue funcional. Las cuatro comparaciones de imágenes y las mediciones de velocidad corresponden a Corgi bebé.
- Pasaron 801 pruebas JVM debug y 790 release. La selección instrumentada se limitó a la tienda.
- En una tanda de `decorationTours` se recorrieron los 24 artículos de ida y vuelta cuatro veces. Tras la primera vuelta la caché registró 24 inserciones y ninguna expulsión. Esos valores se mantuvieron en las otras tres. Durante los desplazamientos hubo 8 fotogramas tardíos de 868, con un percentil 95 de 17,89 ms.
- Al acabar se retiraron los dos paquetes temporales. La debug habitual del OnePlus y la instalación de Play se conservaron sin cambios.

## Evidencia local

Los registros y las imágenes están en `artifacts/store-entry-qa/` en el equipo de pruebas. Las cuatro comparaciones de Hogar directo, Extras, Monedas y Hogar desde Extras dieron cero píxeles distintos en el área de 1.080 × 2.260 a partir de (0, 100), excluidas las barras del sistema. Se comparó el estado estable. La imagen conjunta está en `oneplus.jpg`.

```sh
cd artifacts/store-entry-qa
python3 aggregate.py ref quick
python3 compare.py ref quick
python3 ../store-home-qa/aggregate.py full
```
