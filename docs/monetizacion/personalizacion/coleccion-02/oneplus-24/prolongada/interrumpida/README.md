# Sesión interrumpida del OnePlus

**Se validaron las 96 variantes una vez y 50 de ellas una segunda vez.** El proceso 32464 permaneció activo durante 24 min 41 s hasta la última visita completa. Inicio perdió el foco en Tela Costurera bebé. AndroidJUnitRunner terminó con [un fallo por foco](mediciones/results.log). Las tres muestras sueltas de esa visita se conservan en el original y se excluyen del análisis. La sesión no alcanzó el control final de liberación de memoria.

[Panel de la sesión parcial](../index.html) · [Mediciones por vuelta y superficie](preview/por-vuelta.csv) · [Variantes](preview/variantes.csv) · [146 visitas](preview/recorridos.csv) · [Totales](preview/total.csv)

## Primera vuelta equilibrada

Cada fila incluye 24 looks y las dos edades. En las siguientes 50 visitas hubo más casos de la segunda colección. Para comparar las superficies se usan aquí solo las 96 primeras.

| Superficie | Visitas | PSS mediana / pico | CPU de un núcleo | Corriente parcial de CPU | Dibujos/s | p95 de procesamiento | Con marca de aplicación |
|---|---:|---:|---:|---:|---:|---:|---:|
| Inicio | 48 | 176,4 / 190,1 MiB | 50,4 % | 24,7 mA | 34,8 | 16,0 ms | 51,5 % |
| Escritorio | 48 | 170,0 / 177,9 MiB | 45,4 % | 26,6 mA | 41,1 | 19,5 ms | 55,8 % |

## Qué muestran las 146 visitas

- Se obtuvieron 584 lecturas de memoria, 50.413 dibujos y 42.908 callbacks de Android. No se observaron paradas de más de 110 ms entre dibujos dentro de las visitas completas. El mayor intervalo fue de 98,85 ms. El p95 general de procesamiento fue de 18,01 ms.
- El pico de 190,66 MiB de PSS apareció en Tela Costurera adulta en Inicio. En las 50 parejas comparables la mediana de la diferencia de PSS por variante fue +1,19 MiB, con extremos de −7,67 y +7,30 MiB. No basta para establecer una fuga. Al cierre natural de la primera vuelta se observaron 167,26 MiB y una referencia de escritorio todavía viva. No se observaron bitmaps de movimiento anteriores en las muestras.
- En Inicio, Tela Relojera adulta tuvo marca de retraso de aplicación en el 97,1 % y el 94,1 % de los callbacks de sus dos visitas, con p95 de 20,1 ms en ambas. En el escritorio, Corgi Explorador bebé alcanzó un p95 de 24,0 ms en esta sesión. Las otras dos sesiones también mostraron valores altos para ese caso.
- Se registraron 22.711 marcas de aplicación y 24.355 de compositor, con 13.020 coincidencias. [El contador global de Android](mediciones/android-r1.txt) a las 09:53:57 marcaba 10.514 fotogramas tardíos de 63.985. Abarca otras ventanas y momentos del proceso y usa otro criterio.
- La temperatura de batería se mantuvo entre 25,9 y 26,9 °C en las lecturas por visita. El estado térmico fue 0. La estimación parcial por frecuencia sumó 9,48 mAh en 1.346,2 segundos de ventanas de energía y cubrió el 93,53 % del tiempo de CPU. No permite estimar la autonomía total.

Los datos brutos están en [mediciones](mediciones/) y cuentan con [sumas SHA-256](mediciones/sha256.txt). Para recalcular desde la raíz del proyecto se puede ejecutar `python3 tools/coleccion_02/long_run.py --preview docs/monetizacion/personalizacion/coleccion-02/oneplus-24/prolongada/interrumpida/mediciones /tmp/pixelpals-parcial`. [Volver al informe y al método](../README.md).
