# Protocolo del OnePlus

## Alcance

OnePlus NE2213 conectado por USB, con la batería desgastada. La prueba usa la aplicación temporal `com.pixelpals.app.backupqaall12`, con permiso de superposición y datos de prueba. Se mantiene la misma variante debug y el mismo guion de observación en la referencia y en la versión optimizada. Los looks se equipan en la copia de prueba. Se desactivan el horario de sueño y la reducción de movimiento en esa copia durante los recorridos activos.

| Compilación QA | SHA-256 del APK |
| --- | --- |
| Referencia | `d9aa74aadac5655148068ad0774d1e0120f6cd38f0b4f8aa12d617f9daaa54c6` |
| Intermedia | `a8a3fbc68abcaa955a12d8521ef66bc94eddbe23f6a73bffee1c2bd4228e3578` |
| Optimizada | `d19fbf48c37233a9d39a9b73834f229d366a46e4cf3b967ee7409a7bd6d1bca1` |

Cada vuelta recorre los 12 looks en el orden de `PetLook.entries`, primero bebé y luego adulto. Por cada etapa se abre Inicio, se comprueba que la superposición está oculta y detenida, se cierra la actividad y se comprueba que la mascota se anima sobre el lanzador real. La instrumentación exige una ventana de tipo `TYPE_APPLICATION_OVERLAY`, aceleración por hardware, un solo actor de escritorio y el atlas esperado. Se verifica el lanzador antes y después de observar cada escritorio.

Cada visita incluye cuatro esperas de 1,5 s y lecturas de memoria. El tiempo real medido incluye el trabajo intermedio de la instrumentación. Al cerrar una vuelta se solicitan dos recolecciones de basura en la prueba para comprobar las referencias débiles. La aplicación normal no fuerza estas recolecciones.

## Cómo interpretar las medidas

- `timing.csv` guarda una fila por visita. `cpu_ms` mide el tiempo de CPU acumulado por los hilos del proceso mediante `Process.getElapsedCpuTime()`. `main_us` mide el hilo principal mediante `Debug.threadCpuTimeNanos()`. Los cocientes de los informes dividen la suma de tiempos por la duración real de las visitas. El hilo principal está incluido en el proceso.
- `gaps_us` contiene los intervalos entre comienzos de dibujo de la jerarquía de vistas, medidos con `ViewTreeObserver.OnDrawListener` y reloj monotónico. Se excluyen los saltos entre visitas. Los percentiles usan el rango superior más próximo. Los dibujos pueden incluir otros elementos de la ventana. No se midió la presentación final en pantalla por la GPU.
- Los intervalos superiores a 50 ms pueden corresponder a pausas deliberadas de 83 o 100 ms. El umbral de 110 ms sirve para investigar huecos más largos. Ningún umbral equivale por sí solo a contar fotogramas perdidos.
- `measurements.csv` contiene cuatro muestras por visita y un control de liberación por vuelta. El último contador de dibujos puede incluir actualizaciones durante la escritura asíncrona de la traza. La cadencia se calcula exclusivamente con la ventana de `timing.csv`.
- El estado térmico se consulta al final de cada visita. Android no expuso canales de energía utilizables en `dumpsys powerstats`. La duración de la batería y el ahorro de energía en vatios hora quedan sin medir. La CPU y el volumen de dibujo permiten estimar el cambio de carga de trabajo.
- La referencia de una vuelta se compara con la primera vuelta optimizada. Las cuatro vueltas optimizadas se informan aparte para observar la estabilidad. Las visitas miden la escena activa, excluyen la apertura y la carga inicial, y pueden incluir animaciones autónomas diferentes. El teléfono, sus cachés y el estado de la copia pueden cambiar entre ejecuciones.

## Reproducir el análisis desde la raíz del proyecto

```bash
python3 -B tools/looks12/soak_report.py docs/companion/looks12/pacing/after
python3 -B tools/looks12/energy_report.py docs/companion/looks12/pacing
```

El primer informe verifica la serie prolongada de memoria. El segundo comprueba el orden, la identidad del proceso, la duración de las ventanas, la correspondencia de muestras y la integridad de las trazas de dibujo. En los informes por etapa y por look, `before` designa la referencia, `first` la primera vuelta optimizada y `after` el conjunto de las cuatro vueltas optimizadas.

Se repitió la referencia después del recorrido prolongado intermedio y antes del final para comprobar la variación con el dispositivo y la copia de prueba ya usados. `control` identifica esa repetición con el APK anterior. `baseline` reúne las dos referencias, ponderadas por duración. `intermediate` recoge las cuatro vueltas anteriores al ajuste de Tela. Los recorridos se validan por separado y mantienen sus propios identificadores de proceso.

Las dos pruebas de [DisplayFrameClockTest](../../../../app/src/androidTest/java/com/pixelpals/app/core/motion/DisplayFrameClockTest.kt) se ejecutan sin escena en el OnePlus. Una compara la marca temporal entregada por el reloj con un callback independiente de Android en el siguiente refresco. La otra registra 30 intervalos por modo en [clock.csv](clock.csv). Estas marcas de tiempo prueban la programación del reloj. No miden la latencia táctil de extremo a extremo.
