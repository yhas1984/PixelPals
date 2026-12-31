# Tela, Corgi y cuatro vueltas de los 24 looks

[Seguimiento de Tela Relojera adulta en Inicio](tela/README.md). En la medición posterior de cinco visitas por versión, el p95 bajó de 19,94 a 15,21 ms. Se instaló la debug actualizada. Este informe conserva los datos de las cuatro vueltas anteriores.

**31 de diciembre de 2026 · OnePlus NE2213 · Android 16 · PixelPals 2.7.32-debug (67)**

[Panel interactivo](index.html) · [Mediciones por variante](variantes.csv) · [384 visitas](recorridos.csv) · [Resultado de Android](mediciones/results.log) · [Sesión anterior](../prolongada/README.md)

Las cuatro vueltas finalizaron en un proceso, con 96 variantes por vuelta. El máximo de memoria del proceso se mantuvo entre 191,1 y 193,2 MiB. En la prueba dirigida, el tiempo de procesamiento de Corgi Explorador bebé mejoró en el conjunto de las tres visitas. En Tela Relojera adulta se redujo el coste de la telaraña y mejoró la mediana, pero los fotogramas más lentos siguen siendo un problema en Inicio.

## Comparación dirigida

Tres visitas por versión, con la misma duración, en el mismo teléfono. Se cargaron ambas edades y las dos superficies en cada repetición. Para esta tabla se eligieron de antemano Tela adulta en Inicio y Corgi bebé en el escritorio. Cada valor de tiempo resume los registros individuales de las tres visitas. El p95 es el tiempo por debajo del cual terminó el 95 % de los fotogramas medidos.

| Indicador | Corgi antes | Corgi después | Tela antes | Tela después |
|---|---:|---:|---:|---:|
| Procesamiento mediano | 12,38 ms | 12,18 ms | 14,68 ms | 13,94 ms |
| Procesamiento p95 | 21,99 ms | 20,61 ms | 19,43 ms | 19,48 ms |
| Procesamiento p99 | 25,84 ms | 24,10 ms | 21,77 ms | 22,29 ms |
| Retrasos atribuidos a la app | 54,1 % | 52,4 % | 83,3 % | 75,4 % |
| CPU del proceso respecto a un núcleo | 42,5 % | 40,5 % | 38,5 % | 37,5 % |
| Dibujos/s | 32,89 | 31,19 | 22,29 | 22,29 |

[Comparación completa](comparacion/comparacion.csv) · [Repeticiones individuales](comparacion/repeticiones.csv) · [APK de referencia](comparacion/baseline.sha256) · [APK probado](comparacion/apks.sha256)

- **Corgi.** El p95 agregado bajó un 6,3 %. Los valores individuales estuvieron entre 17,46 y 23,25 ms antes, y entre 18,55 y 21,64 ms después. La variación entre pasadas es mayor que la diferencia agregada. Cambian las acciones autónomas y el tiempo en reposo. El resultado indica una mejora en esta muestra, sin garantizar el mismo porcentaje en otros recorridos.
- **Tela.** La diferencia de +0,05 ms en el p95 queda dentro de la variabilidad observada. En la sesión completa el p95 fue de 19,11 ms y Android atribuyó retrasos a la app en el 89,2 % de los 814 registros de esta variante. Continúa siendo la de mayor p95 de Inicio. En una siguiente medición conviene separar el tiempo del hilo principal, el hilo de renderizado y la GPU antes de cambiar la cadencia.
- **Interpretación.** Las marcas de [SurfaceControl.JankData](https://developer.android.com/reference/android/view/SurfaceControl.JankData) indican incumplimientos de plazo. El compositor y la app pueden tener marca en un mismo fotograma. No se deben interpretar como porcentaje de fotogramas perdidos. La animación adapta la frecuencia al estado. El presupuesto habitual fue de 11,67 ms y los intervalos entre dibujos se midieron dentro de las visitas.

## Cambios y comprobaciones

- [Telaraña de Tela](../../../../../../app/src/main/java/com/pixelpals/app/feature/home/TelaHomeWebPainter.kt). Se elimina una celda vacía por borde. La textura ARGB pasa de 1.000 × 760 a 900 × 684, con 577.600 bytes menos por instancia (19 %). La malla pasa de 441 a 361 vértices sin mover los nodos en la habitación. Las patas de cada mosca se dibujan en una llamada con coordenadas reutilizadas. Esta reducción se aplica a la telaraña compartida por ambas edades y trajes.
- [Movimiento de Corgi](../../../../../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/CorgiBehavior.kt) y [ventana táctil](../../../../../../app/src/main/java/com/pixelpals/app/PetView.kt). Los pasos de marcha y salto reutilizan coordenadas separadas de los parámetros que conserva Android. Solo el cachorro Explorador aprovecha el margen horizontal ampliado, con las restricciones de movimiento local, sin burbuja y sin efectos activos. Durante el salto vertical se mantiene el límite previo. La ventana conserva su tamaño.
- [Sincronización](../../../../../../app/src/main/java/com/pixelpals/app/core/motion/DisplayFrameClock.kt). En los tramos de 33 ms se usa el pulso del display para [Tela Relojera adulta](../../../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) y para el cachorro Explorador en movimiento. Se conservan el paso temporal de la simulación y las esperas largas de descanso.
- [Control visual de Tela](comparacion/visual.csv). Se compararon 128 pares de JPG de la vista Android en memoria en las dos etapas, con cuatro configuraciones de mobiliario y 16 instantes por configuración. 123 pares coincidieron byte por byte. Los otros cinco difirieron en 21 a 94 píxeles de 760.000, con un máximo de dos niveles de canal sobre 255. Ejemplo del rebote [antes](comparacion/tela-antes.jpg) y [después](comparacion/tela-despues.jpg). Estas capturas se hicieron fuera de las sesiones de rendimiento.
- [Prueba de Corgi](comparacion/agarrar.log). Se verificaron en la ventana real las cuatro esquinas con burbuja (±8 px) y los extremos del nuevo margen horizontal (±12 px). Ningún píxel visible salió del marco. El contacto recentró la ventana sin salto y el arrastre se canceló correctamente. Los eventos se enviaron a la vista de pruebas. Las [seis filas de geometría](comparacion/geometry.csv) registran mascota, etapa, desplazamiento X e Y, píxeles visibles, píxeles que difieren, error medio y máximo, respectivamente.
- [837 pruebas JVM](jvm.csv) y [15 pruebas instrumentadas dirigidas](comparacion/final.log) superadas. Se verificó por separado la [referencia previa](comparacion/inicial.log). No se ejecutó toda la batería instrumentada.

## Memoria y estabilidad

La prueba usó el PID 10217, sin reinicios. Cada vuelta recorrió 24 looks × 2 edades × 2 superficies, primero Inicio y después la superposición real. El orden de parejas fue directo, inverso, inverso y directo. Hubo cuatro mediciones por visita y 1.536 lecturas activas en total. Se comprobaron etapa, atlas, ventana, visibilidad, dibujo y cierre del servicio. Las lecturas de PSS corresponden al proceso entero.

| Vuelta | Mediana activa | Pico | PSS al cerrar | Heap nativo al cerrar |
|---|---:|---:|---:|---:|
| 1 | 175,07 MiB | 192,84 MiB | 173,36 MiB | 49,44 MiB |
| 2 | 179,99 MiB | 191,07 MiB | 171,98 MiB | 44,52 MiB |
| 3 | 182,08 MiB | 193,16 MiB | 173,80 MiB | 47,82 MiB |
| 4 | 182,33 MiB | 192,63 MiB | 171,91 MiB | 43,92 MiB |

[Cuatro vueltas](vueltas.csv) · [Cierres naturales y control final](cierres.csv) · [Superficies](superficies.csv) · [Edades](edades.csv) · [Colecciones](colecciones.csv)

La mediana activa aumentó 7,26 MiB entre la primera y la última vuelta, de los que 0,25 MiB corresponden al último paso. El máximo fue de Tela Costurera bebé en Inicio. En el escritorio se alcanzaron 189,47 MiB. Los cierres naturales, 1,5 s después de apagar el servicio, terminaron 1,45 MiB por debajo del primero. Cada cierre conservaba por entonces una referencia débil de escritorio todavía viva. Tras dos solicitudes de recolección solo al final se midieron **165,88 MiB de PSS, 39,59 MiB de heap nativo y cero vistas anteriores o bitmaps de movimiento antiguos en las referencias vigiladas**. No se observó acumulación progresiva al cerrar durante estas cuatro vueltas. Esta comprobación no descarta fugas en otros recorridos.

La prueba duró 85 min 42 s de reloj. Se descartaron [dos intervalos con pérdida de foco](mediciones/looks-pauses.csv) de 17 min 15 s y 3 min 34 s, incluidos los intentos parciales. Se repitieron Diablillo Estrella de Rock bebé y Diablillo Pirata adulto desde el principio. Quedaron 64 min 54 s de recorrido con transiciones y 58 min 42 s de medición de animación. El proceso siguió vivo durante las pausas, que pueden influir en memoria y temperatura. Se volvió con Atrás desde la propia copia de pruebas inactiva y se comprobó el lanzador antes de reanudar. No se pulsó Inicio ni se cerraron otras apps.

Se registraron [129.089 dibujos y 107.915 registros de superficie](total.csv). El intervalo máximo dentro de las visitas fue de 102,69 ms. No hubo cierres inesperados ni errores de memoria observados. El estado térmico se mantuvo en 0. La batería estuvo entre 28,3 y 30,3 °C y el USB conectado. El consumo parcial modelado de CPU no permite estimar autonomía. [Método y límites de la medición](../prolongada/README.md).

## Evidencias y reproducción

La copia temporal se retiró con su paquete de pruebas. La [huella del APK debug habitual](mediciones/debug.txt) coincidió antes y después y conservó su permiso de superposición. La app habitual no incluye todavía estos cambios. La prueba usa las fuentes locales aisladas, sin alterar la partida.

Desde la raíz del proyecto, con Python 3, los [CSV originales y sus huellas](mediciones/sha256.txt) permiten recalcular los resultados. El segundo comando reconstruye las dos tablas de la comparación en su propia carpeta.

```bash
d=docs/monetizacion/personalizacion/coleccion-02/oneplus-24/fluidez
python3 -B tools/coleccion_02/long_run.py "$d/mediciones" /tmp/pixelpals-cuatro-vueltas
python3 -B tools/coleccion_02/compare_pacing.py "$d/comparacion"
```

[El test](../../../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/LooksSoakTest.kt) solo habilita las métricas de ventana en la copia de QA de esta colección. La ejecución larga usó cuatro vueltas, intervalos de 2.250 ms, orden ABBA y reanudación tras pérdida de foco. La comparación dirigida usó tres vueltas por producto y versión con los mismos intervalos. Los cuatro conjuntos de datos dirigidos están en [Tela antes](comparacion/bt/), [Tela después](comparacion/at/), [Corgi antes](comparacion/bc/) y [Corgi después](comparacion/ac/).
