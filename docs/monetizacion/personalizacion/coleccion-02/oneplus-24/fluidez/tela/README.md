# Tela Relojera adulta en Inicio

**31 de diciembre de 2026 · OnePlus NE2213 · Android 16 · PixelPals 2.7.32-debug (67)**

El p95 de procesamiento bajó un **23,7 %** en la comparación de cinco visitas por versión. En las cinco visitas finales estuvo entre 13,42 y 17,04 ms, por debajo del rango de la referencia (19,52 a 20,23 ms). El cambio se limita a las paradas breves de Tela Relojera adulta en la telaraña de Inicio.

[Resultados por visita](comparacion.csv) · [Referencia](control/results.log) · [Versión final](final/results.log) · [Instalación](instalacion.txt)

| Medición agregada | Referencia | Final |
|---|---:|---:|
| Registros de superficie | 1.013 | 1.075 |
| Procesamiento mediano | 12,57 ms | 11,90 ms |
| Procesamiento p95 | 19,94 ms | 15,21 ms |
| Procesamiento p99 | 22,33 ms | 17,18 ms |
| Por encima de 16,67 ms | 143 (14,12 %) | 21 (1,95 %) |
| Marcas de retraso de la aplicación | 53,90 % | 35,53 % |
| GPU p95 en fotogramas emparejados | 9,05 ms | 2,85 ms |
| Intervalo entre dibujos p95 | 84,44 ms | 67,28 ms |
| Dibujos por segundo | 22,13 | 23,54 |
| CPU del proceso respecto a un núcleo | 38,33 % | 37,75 % |
| PSS mediana del proceso | 156,02 MiB | 156,40 MiB |
| PSS máxima del proceso | 160,39 MiB | 163,52 MiB |
| PSS tras la comprobación de liberación | 134,83 MiB | 135,03 MiB |

La CPU varió entre visitas. La pequeña diferencia de medias no demuestra ahorro. El pico de memoria subió 3,13 MiB. El control de liberación final terminó sin vistas previas retenidas entre las vigiladas. En ambas tandas principales el estado térmico fue 0, sin pausas ni reinicios. La batería alcanzó 28,3 °C y 29,1 °C respectivamente. Todavía hubo fotogramas fuera de plazo, sobre todo en la primera visita. Los resultados corresponden a este móvil y a Inicio con el servicio de escritorio apagado. El [recorrido prolongado anterior](../README.md) tenía el servicio activo y su resultado es independiente.

## Pruebas y aspecto

- Pasaron [838 pruebas JVM](jvm.csv) y [10 pruebas dirigidas en Android](visual.log), incluidas caza, alimentación, telar, descanso y reloj de fotogramas. No se repitió la batería instrumentada completa.
- Las [128 capturas](capturas.sha256) del lienzo de Android coincidieron byte por byte con las de la [referencia visual](visual-antes.log). Se comprobaron dos edades, cuatro distribuciones y 16 instantes por distribución. Se guardaron dos ejemplos de la adulta, [telar nocturno](telar.jpg) y [corazón de seda](tejido.jpg). Son capturas deterministas fuera de la medición de pantalla.
- La [actualización debug](instalacion.txt) conservó el identificador de instalación, la fecha de primera instalación y el permiso de superposición. Se verificaron la firma y la huella del APK. Se retiraron los dos paquetes temporales. No se modificó la instalación de Google Play.

## Qué cambió

La Relojera adulta hace pequeñas paradas entre los tramos de la telaraña. Las alas de las moscas y el ambiente siguen en movimiento. Durante esas paradas, el [reloj de dibujo](../../../../../../../app/src/main/java/com/pixelpals/app/core/motion/FrameCadence.kt) pasa de 83 a 66 ms por actualización, aproximadamente de 12 a 15 dibujos por segundo. En el [hogar](../../../../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) se aplica solo al look de Relojera adulta despierta y sin una interacción activa. La marcha mantiene la sincronización con la pantalla. La caza, el telar, el contacto, el sueño y el movimiento reducido conservan su tratamiento anterior. No se cambiaron los atlas ni la velocidad de la simulación.

## Cómo se verificó

Se instaló una copia temporal con la misma lógica de dibujo y un identificador de pruebas. Cada visita abrió Inicio en la actividad real, comprobó la edad, el atlas de Relojera, el foco, la aceleración gráfica y la ausencia del servicio de escritorio. Las lecturas de memoria se tomaron a intervalos de 2.250 ms. Entre visitas se cerró la actividad. El [ensayo](../../../../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/LooksSoakTest.kt) descarta los tramos interrumpidos y espera al lanzador. Los resultados incluyen las aperturas de las ventanas y la variación del comportamiento autónomo. Se midió en debug con USB conectado. El uso de CPU se expresa respecto a un núcleo y no permite inferir la duración de la batería.

Los [tiempos de superficie y ventana](../../../../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/LookWindowMetrics.kt) se registraron en el propio teléfono. El p95 de procesamiento deja por debajo el 95 % de los tiempos de la superficie. El intervalo entre dibujos se mide aparte. El presupuesto habitual de Android fue de 11,67 ms. Una marca de retraso de la aplicación no equivale por sí sola a un fotograma perdido. Para desglosar tiempos se emparejaron los eventos por visita e identificador de sincronización. Android entregó más de un registro de ventana para algunos fotogramas, a veces con plazos distintos. El cálculo comprueba que las duraciones coincidan antes de contar una sola vez cada fotograma. Las fases pueden solaparse.

La comparación principal usa cinco visitas por versión. En las pruebas de selección se compararon también la [referencia corta](antes/), el [dibujo de moscas con textura reutilizable](alas/), la [pausa de 50 ms](pausa/), la [pausa de 66 ms](intermedia/), la [simplificación adicional de la habitación](ligera/) y la [marcha sin alineación continua](ajuste/). La pausa de 50 ms apenas redujo el p95 respecto a 66 ms en esas tres visitas y requirió más CPU. Se descartaron los cambios que añadían complejidad sin una ventaja clara. El [cambio de aplicación](ajuste/looks-pauses.csv) se produjo en una de las variantes descartadas. Se volvió con Atrás desde la ventana de QA que Android había reabierto. No se pulsó Inicio. Se excluyó una ejecución final sin resultado de instrumentación tras dos visitas y se repitió entera.

## Reproducción del análisis

Desde la raíz del repositorio, con Python 3, el siguiente comando reconstruye la tabla por visita y el agregado de cada tanda.

```bash
d=docs/monetizacion/personalizacion/coleccion-02/oneplus-24/fluidez/tela
python3 -B tools/coleccion_02/clockmaker_profile.py "$d"/{antes,alas,pausa,intermedia,ligera,control,ajuste,final} > /tmp/clockmaker.csv
cmp /tmp/clockmaker.csv "$d/comparacion.csv"
```

El ensayo de Inicio usa el paquete temporal de la segunda colección con los argumentos `-e focus clockmaker -e windowMetrics yes -e homeOnly yes -e pauseOnFocusLoss yes -e rounds 5 -e intervalMs 2250`. Solo se admite el identificador de QA indicado también en `disposablePackage`. No se necesita permiso de superposición.
