# CPU y cadencia de los 12 looks en el OnePlus

En la versión final el tiempo de CPU del proceso bajó un **19,4 % en Inicio** y un **7,5 % en el escritorio real** frente al conjunto de dos recorridos con el APK anterior. La mejora alcanzó las 24 combinaciones de Inicio y 17 de las 24 de escritorio. Las pruebas usaron el cable USB y el teléfono no proporcionó contadores directos de energía. Estos porcentajes describen carga de CPU. El ahorro de batería queda pendiente de medición.

## Qué cambió

[DisplayFrameClock](../../../../app/src/main/java/com/pixelpals/app/core/motion/DisplayFrameClock.kt) coordina las actualizaciones de cada vista con el refresco de Android. Mantiene una sola solicitud pendiente, la cancela al pausar y adelanta el siguiente dibujo al tocar la mascota. El escritorio sigue simulando la física en pasos de 1/60 s. Inicio avanza por tiempo transcurrido.

Los objetivos son hasta 60 actualizaciones por segundo para interacción y movimientos rápidos, unas 30 para movimiento suave, 12 en pausas y 10 para el sueño programado en escritorio. La reducción de movimiento y la pausa al ocultar Inicio mantienen sus reglas. Los looks usan el mismo reloj en las dos etapas. No se modificaron los atlas.

## Comparación

Se hicieron dos vueltas de referencia en procesos independientes, una antes y otra después de la prueba intermedia. Tanto la versión intermedia como la final completaron cuatro vueltas cada una. Se compara el tiempo total de CPU dividido por la duración real de las visitas en cada superficie.

| Superficie y etapa | Anterior, ms CPU/s | Final, ms CPU/s | Cambio | Dibujos/s anteriores | Dibujos/s finales |
|---|---:|---:|---:|---:|---:|
| Inicio · bebé | 558,10 | 450,82 | −19,2 % | 50,64 | 33,16 |
| Inicio · adulto | 552,75 | 444,70 | −19,5 % | 50,76 | 32,77 |
| Escritorio · bebé | 451,53 | 424,48 | −6,0 % | 45,83 | 42,79 |
| Escritorio · adulto | 462,75 | 421,42 | −8,9 % | 46,58 | 42,63 |

En conjunto, la CPU de Inicio pasó de 555,43 a 447,76 ms/s y la del escritorio de 457,14 a 422,95 ms/s. El hilo principal pasó de 230,25 a 196,31 ms/s en Inicio y de 230,40 a 225,60 en escritorio. Comparando solo la primera referencia y la primera vuelta final, la CPU del proceso bajó un 17,0 % y un 5,0 %, respectivamente.

**Excepciones en escritorio.** La CPU aumentó en Corgi bebé (+7,7 %) y adulto (+2,5 %), Ginger bebé (+7,2 %), Ángel bebé (+2,8 %) y adulto (+8,0 %), Yuki adulto (+0,6 %) y Menta bebé (+1,7 %). Cada visita duró unos seis segundos y el comportamiento autónomo podía variar. Conviene comparar en particular a Ángel, Corgi y Ginger con secuencias de movimiento idénticas antes de atribuir las diferencias a una causa concreta.

## Fluidez y ajuste de Tela

En Inicio, la mediana entre dibujos pasó de 16,9 a 33,0 ms y el percentil 95 de 33,6 a 35,1 ms. Se redujo la frecuencia durante la actividad tranquila. El percentil 99 subió de 35,2 a 82,7 ms. Los 242 intervalos de más de 50 ms de la versión final en Inicio corresponden a Tela, que ahora espacia los dibujos cuando está quieta en un cruce y recupera la cadencia de movimiento al salir. En escritorio el percentil 99 bajó de 100,1 a 85,4 ms. Ninguno de los 44 256 intervalos finales entre dibujos superó los 110 ms. Son medidas de dibujo de la jerarquía de vistas.

Tela fue la excepción en Inicio durante el [primer recorrido prolongado](intermediate/test.log). El ajuste posterior distingue el reposo en la telaraña de los giros y la caza. En el escritorio se espacia únicamente el balanceo quieto sin interacción ni efectos adicionales.

| Tela, ms CPU/s | Referencia | Intermedia | Final |
|---|---:|---:|---:|
| Inicio · bebé | 396,88 | 468,35 | 337,51 |
| Inicio · adulta | 389,84 | 470,41 | 351,54 |
| Escritorio · bebé | 386,27 | 391,49 | 339,89 |
| Escritorio · adulta | 397,70 | 444,88 | 345,53 |

En las [pruebas del reloj](clock.log), las 12 solicitudes de reactivación coincidieron con el siguiente refresco y se verificó la cancelación. Las medianas de los [cuatro modos](clock.csv) fueron de 16,67, 33,33, 83,33 y 100 ms. Una de las 30 esperas del modo de 100 ms llegó a 108,32 ms.

## Estabilidad y evidencia

El [recorrido final](after/test.log) duró 22 min 13 s en un proceso (PID 9418), con 192 visitas, 768 muestras activas y cuatro controles de liberación. En los cuatro controles quedaron a cero los contadores de vistas anteriores. No se encontraron fotogramas de movimiento anteriores en las muestras activas. La [PSS tras liberar](after/summary.csv) fue de 147,1, 150,6, 148,8 y 147,8 MiB. El estado térmico de Android fue 0 al cerrar todas las visitas.

La [primera regresión](regression-initial.log) detectó que la previsualización debug conservaba el atlas de Corgi adulto al destruirse. Ahora libera la escena y la prueba de pausa también libera su vista auxiliar. Pasaron [31 pruebas de regresión](regression.log), las dos del reloj y [81 pruebas JVM seleccionadas](jvm.csv). La batería instrumentada completa queda fuera de esta medición.

Se retiraron la aplicación temporal y su instrumentación. El SHA-256 de la instalación habitual 2.7.27-debug se mantuvo intacto. Los [detalles del protocolo](method.md), el [resumen por vuelta](summary.csv), las [mediciones por etapa](by-stage.csv) y los [resultados por look](by-look.csv) permiten revisar los resultados.
