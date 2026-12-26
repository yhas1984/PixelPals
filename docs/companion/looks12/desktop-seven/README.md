# CPU del escritorio en los siete casos pendientes

En el OnePlus NE2213 el tiempo de CPU del proceso bajó un **8,39 %** al comparar las siete combinaciones con la [versión de la fase anterior](../pacing/README.md) bajo el mismo guion. Los siete promedios bajaron. De las 28 parejas de visitas individuales, 23 consumieron menos CPU. Son medidas de la ventana activa en la copia de prueba conectada por USB. El teléfono tiene la batería deteriorada y no se midieron vatios hora ni autonomía.

## Resultado por look

Cada fila agrega cuatro visitas de unos seis segundos por versión. La CPU se expresa en milisegundos de proceso por segundo de observación. Los porcentajes se calculan a partir de las tasas agregadas. Un dibujo corresponde a un recorrido de dibujo de la jerarquía de vistas de la ventana, no necesariamente a una pose nueva.

| Look y etapa | CPU anterior | CPU final | Cambio | Dibujos/s antes → después | Visitas con menor CPU |
|---|---:|---:|---:|---:|---:|
| Corgi Explorador bebé | 377,61 | 364,81 | −3,39 % | 38,80 → 30,53 | 2/4 |
| Corgi Explorador adulto | 428,73 | 403,89 | −5,79 % | 48,76 → 37,29 | 2/4 |
| Ginger Coquette bebé | 400,57 | 370,27 | −7,56 % | 37,83 → 30,74 | 4/4 |
| Ángel Mensajero Celestial bebé | 490,78 | 431,53 | −12,07 % | 55,20 → 38,82 | 4/4 |
| Ángel Mensajero Celestial adulto | 493,96 | 432,74 | −12,39 % | 55,19 → 38,84 | 4/4 |
| Yuki Aviador adulto | 344,60 | 323,59 | −6,10 % | 28,18 → 21,23 | 3/4 |
| Menta Princesa bebé | 405,84 | 368,34 | −9,24 % | 40,80 → 29,73 | 4/4 |
| **Total ponderado** | **420,24** | **385,00** | **−8,39 %** | **43,53 → 32,45** | **23/28** |

La CPU del hilo principal pasó de 228,99 a 193,29 ms/s. El volumen de dibujo bajó un 25,45 %. El intervalo máximo entre dibujos pasó de 100,29 a 88,23 ms y el percentil 99 de 87,42 a 85,08 ms. La mediana aumentó de 19,81 a 32,81 ms al reducir recorridos adicionales. Yuki acumuló más intervalos mayores de 50 ms por su fundido en reposo. Esta instrumentación no registra la presentación final de la GPU.

## Qué se cambió

La traza de Ángel registraba alrededor de 55 dibujos por segundo durante visitas en las que predominaba la cadencia solicitada de 30. El servicio actualizaba la posición de la ventana de Android incluso al avanzar pocos píxeles. La [primera modificación](intermediate/timing.csv) permitió hacer parte del recorrido dentro del margen existente. Con ese cambio la CPU conjunta ya bajó un 7,43 %.

[PetView](../../../../app/src/main/java/com/pixelpals/app/PetView.kt) conserva la posición lógica para física, gestos y consultas de posición. Durante desplazamientos autónomos pequeños traslada el dibujo dentro del margen transparente. Al superar el límite, detenerse o iniciar un toque, vuelve a alinear la ventana. El tamaño de la zona táctil no aumenta. Durante el movimiento puede haber una diferencia de hasta ocho píxeles por eje entre el centro de la ventana y el centro lógico en el dispositivo probado. Las interacciones activas, los cuidados, la nube de cuidados abierta y los efectos incompatibles tienen prioridad. El ajuste se acota a los siete pares de look y etapa estudiados, con disposición de izquierda a derecha.

La [política de cadencia](../../../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/PetFramePacingPolicy.kt) reserva al menos dos tercios del margen y limita el desplazamiento a 1/30 del tamaño de la mascota por eje. En la versión final también se reservó espacio para que la reacción de la esquina acompañe al movimiento. El fundido de la burbuja de Yuki adulto en reposo usa intervalos de 50 ms después de los primeros 350 ms. El movimiento y la interacción recuperan sus cadencias habituales.

## Controles de movimiento y encuadre

Los [recorridos anteriores](before/paths.csv) y los [finales](after/paths.csv) acumularon 717 y 718 cambios del índice de pose. En 25 de las 28 parejas de visitas el número de cambios coincidió y en el resto difirió en uno. La diferencia máxima de distancia acumulada fue de 18 px. La distancia incluye el desplazamiento inicial si la ventana aún está adoptando su posición de partida. La semilla fija las decisiones que consumen el generador de movimiento. La carga, el reloj del sistema y la ejecución asíncrona pueden variar.

La [primera prueba de imagen](initial-geometry.log) exigía coincidencia exacta de cada canal después de rasterizar a distintas posiciones. Detectó diferencias en el interior de Corgi. La [prueba de geometría](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/DesktopMotionProbe.kt) comprueba por separado la traslación exacta al deshacer el desplazamiento antes de rasterizar, la ausencia de píxeles visibles descartados en los bordes y el error de color premultiplicado tras dibujar en cada posición. El [resultado](geometry.csv) fue de hasta 2 niveles sobre 255 por canal. Las cuatro esquinas de las siete ventanas pasaron con una burbuja visible. La prueba [verificó también](geometry.log) el contacto sin salto, el inicio de arrastre y su cancelación mediante eventos enviados a la vista. Cubre una pose por combinación y cuatro desplazamientos por pose, sin examinar todos los fotogramas de los atlas.

## Reproducción

El modo `DESKTOP_REPLAY=1 bash tools/looks12/build.sh qa` habilita semillas únicamente en la copia temporal. Con ambas APK de pruebas instaladas, superposición habilitada y el lanzador libre, la clase `LooksSoakTest` usa `-e focus desktop-seven -e rounds 4 -e intervalMs 1500`. La prueba de encuadre añade `-e probe yes` y usa una vuelta con intervalo de 1100 ms. El guion abre Inicio para cargar cada look, comprueba los atlas y mide la superposición en el lanzador real. Alterna el orden de las siete combinaciones y usa las semillas 42, 43, 44 y 45. Los archivos de tiempos, trayectorias y memoria se guardan por ejecución. Los contadores de trayectorias incluyen el tiempo de escritura entre la última captura de CPU y la retirada del observador.

La [comparativa reproducible](summary.csv) se regenera desde la raíz con `python3 -B tools/looks12/desktop_report.py docs/companion/looks12/desktop-seven`. Incluye los resultados de la [referencia](before/test.log), la [versión intermedia](intermediate/test.log) y la [versión final](after/test.log). Cada ejecución completó las cuatro vueltas en un proceso. Los controles al terminar cada vuelta quedaron sin vistas anteriores ni fotogramas previos de movimiento retenidos entre los recursos seguidos. No se detectó limitación térmica en las muestras. El orden de compilaciones fue fijo. La comparación de Corgi presenta mayor variación entre visitas que las de Ginger, Ángel y Menta.

Las compilaciones debug habitual y de prueba sin semillas se generaron correctamente. Pasaron [83 pruebas JVM](jvm.csv) y [33 pruebas instrumentadas seleccionadas](regression.log).

## Recorrido final sin semillas

En la compilación temporal con el servicio normal se completaron [48 visitas en 5 min 35 s](natural/test.log) en un solo proceso. Los 12 looks aparecieron en bebé y adulto en Inicio y escritorio real. El [registro](natural/timing.csv) contiene 4 814 intervalos de dibujo de Inicio y 5 813 del escritorio. Los máximos fueron 86,78 y 101,25 ms, respectivamente. El [control de liberación](natural/measurements.csv) terminó sin vistas ni fotogramas anteriores entre los seguidos. Esta vuelta comprueba la integración, se excluye de los porcentajes de la comparación controlada.

Se retiraron la copia temporal con su permiso, su instrumentación y los registros ya archivados. La instalación habitual 2.7.27-debug conservó la misma huella SHA-256.
