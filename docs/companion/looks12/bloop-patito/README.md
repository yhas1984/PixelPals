# Bloop Ilusionista bebé → Patito Marinero adulto

## Qué causaba la retención

En el sentido [Patito → Bloop](../patito-bloop/README.md) se había corregido la vida útil del atlas de Patito y de los gráficos privados de ambas habitaciones. El atlas de Bloop seguía usando únicamente referencias débiles. La caché no impedía su recolección, pero el cierre de las vistas tampoco liberaba explícitamente sus píxeles. Al cambiar desde el escritorio, la instancia anterior podía seguir en memoria mientras se dibujaba Patito en Inicio.

La referencia de nueve cambios directos mostró 1 452 KiB de animación anterior en las 36 muestras de Patito en Inicio. En las 36 de escritorio ya había desaparecido. Ninguna de las habitaciones anteriores mantenía imágenes activas en esas muestras. Los tres controles después de la recolección quedaron limpios. Es una retención transitoria, sin indicios de una fuga acumulativa en este recorrido.

## Corrección

- `MotionSheetCache` registra por separado el uso de cada imagen en Inicio y escritorio. Al cerrar el último usuario controlado se recicla la imagen. Se conserva el comportamiento seguro para el probador, el descanso programado y consumidores sin fecha conocida de cierre, que siguen dependiendo de la recolección normal.
- `BloopSheet` mantiene la versión pequeña para un escritorio que se abre primero y aprovecha la de tamaño completo si Inicio ya la cargó. Ambas resoluciones tienen contadores independientes. `PatitoSailor` usa el mismo mecanismo.
- `LivingHomeFragment` deja de mostrar el fotograma prestado al retrato antes de cargar otra escena. `HomeSceneView` y `BaseBehavior` cierran su uso al retirar la mascota o al terminar una carga cancelada. El descanso de Bloop toma los píxeles de la propia escena.

## Protocolo en el OnePlus NE2213

Se usó la copia temporal con aceleración gráfica y permiso de superposición sobre el lanzador real. Cada sesión de comparación tuvo un único proceso, tres vueltas de tres pares y cuatro lecturas por superficie separadas por un segundo. El servicio permaneció activo al cambiar de Bloop a Patito y se detuvo al acabar cada par. Se pidió recolección solo después de cada vuelta. La prueba comprueba la etapa, el look, la visibilidad, el dibujo y que ambas vistas compartan la lámina cuando ya está cargada a tamaño completo.

La columna `previous_motion_kib` usa referencias débiles y excluye las imágenes recicladas y la imagen actual reutilizada. La PSS mide la memoria proporcional de todo el proceso con instrumentación. Un máximo muestreado puede omitir picos más breves y refleja también la carga de otras partes de la aplicación. La categoría gráfica de Android se solapa con la PSS.

## Resultados del cambio directo

| Patito adulto | Antes | Después |
| --- | ---: | ---: |
| Muestras con animación anterior en Inicio | 36/36 | 0/36 |
| Muestras con animación anterior en escritorio | 0/36 | 0/36 |
| Mediana de PSS en Inicio | 144,64 MiB | 137,57 MiB |
| Máximo de PSS en Inicio | 147,34 MiB | 142,46 MiB |
| Mediana de PSS en escritorio | 133,87 MiB | 130,91 MiB |
| Máximo de PSS en escritorio | 135,47 MiB | 132,52 MiB |

La lámina retirada representaba 1,42 MiB. La diferencia de PSS entre sesiones incluye también el efecto de la recolección, las cachés, las animaciones y el estado del teléfono. No se puede atribuir toda la diferencia a la liberación de esos píxeles. En el recorrido corregido las 144 muestras activas de las dos mascotas registraron cero KiB de animación anterior y de habitación retirada. El máximo de la categoría gráfica de Bloop en Inicio pasó de 3,18 a 3,20 MiB.

[Referencia](reverse-before/memory.csv) · [Corrección](reverse-final/memory.csv) · [Resumen](resumen.csv) · [Regresión en Android](regression.log)

Se compilaron las dos variantes, pasaron 59 pruebas JVM seleccionadas y 22 pruebas instrumentadas de regresión. Se comprobó el cierre en ambos órdenes, el cierre repetido, la liberación independiente de la versión reducida y la convivencia con imágenes prestadas en ambas edades. Se usó `LooksSoakTest` con `-e focus illusionist-sailor -e liveSwitch yes -e rounds 3 -e pairs 3 -e intervalMs 1000`. La validación del CSV se reproduce desde la raíz con el siguiente comando.

```bash
python3 -B tools/looks12/transition_report.py docs/companion/looks12/bloop-patito --reverse
```

## Validación prolongada de los doce looks

El OnePlus completó cuatro vueltas en un proceso (PID 19136) en 22 min 13 s. Fueron 12 looks × 2 etapas × 2 superficies × 4 vueltas, con 4 muestras por visita cada 1,5 s. Se verificaron 768 lecturas activas y cuatro controles de liberación. En cada visita se comprobó el redibujado con aceleración de hardware, la mascota, la etapa, el look, la visibilidad y la ventana de superposición. En este recorrido se detuvo el servicio entre mascotas para mantener la comparación con la [sesión anterior](../soak-optimized/README.md). El cambio directo en orden inverso se probó por separado.

| Vuelta | Mediana Inicio | Mediana escritorio | PSS tras liberar | Memoria nativa asignada tras liberar | Vistas e imágenes seguidas tras liberar |
| --- | ---: | ---: | ---: | ---: | ---: |
| 1 | 164,24 MiB | 157,26 MiB | 146,43 MiB | 41,25 MiB | 0 |
| 2 | 168,40 MiB | 161,31 MiB | 147,17 MiB | 40,85 MiB | 0 |
| 3 | 170,66 MiB | 162,77 MiB | 149,43 MiB | 42,87 MiB | 0 |
| 4 | 173,18 MiB | 164,16 MiB | 152,34 MiB | 46,11 MiB | 0 |

| Medida en MiB, cuatro vueltas | Inicio anterior | Inicio actual | Escritorio anterior | Escritorio actual |
| --- | ---: | ---: | ---: | ---: |
| Mediana de PSS | 169,73 | 169,76 | 160,04 | 161,58 |
| Máximo de PSS | 185,34 | 187,24 | 169,99 | 174,59 |
| Máximo de la categoría gráfica | 7,37 | 7,97 | 6,23 | 6,57 |

### Qué sigue pendiente

- La PSS tras liberar aumentó 5,91 MiB entre el primer control y el último. La memoria nativa asignada aumentó 4,85 MiB, mientras que la categoría gráfica pasó de 1,96 a 1,95 MiB y el uso de Java de 5,66 a 5,69 MiB. Son métricas distintas y no aditivas. El recorrido demuestra continuidad del proceso y liberación de los objetos vigilados, pero no descarta crecimiento en otras asignaciones. Para localizarlo se necesitaría un perfil de asignaciones nativas con puntos de comparación equivalentes.
- Los máximos de PSS se observaron con Tela adulta al final de la cuarta vuelta en ambas superficies. La posición al final del recorrido impide atribuir el aumento a Tela. Los máximos gráficos se observaron con Moki en la segunda vuelta.
- En Inicio se registraron temporalmente fotogramas de otros looks. Por ejemplo, las 16 muestras con Patito bebé tras Taro adulto registraron 5 472 KiB anteriores, compatibles con el banco de Taro. Ninguna muestra de escritorio conservó fotogramas anteriores. La métrica sigue las listas de fotogramas y ahora también las láminas únicas de Bloop y Patito. No cubre todas las asignaciones del proceso. Los tamaños de animación se mantuvieron en las 48 combinaciones.
- En la secuencia completa, la mediana de Bloop bebé entre las vueltas 2 y 4 varió −6,10 MiB en Inicio y −0,29 MiB en escritorio. La secuencia de nueve pares es el control específico para la retención de Bloop al entrar en Patito.

[Datos del recorrido](soak/measurements.csv) · [Registro](soak/test.log) · [Vueltas](soak/summary.csv) · [48 combinaciones](soak/paired.csv) · [Comparativa completa](soak/comparison.csv)

```bash
python3 -B tools/looks12/soak_report.py docs/companion/looks12/bloop-patito/soak
python3 -B tools/looks12/soak_compare.py docs/companion/looks12/soak-optimized docs/companion/looks12/bloop-patito/soak --full
```

## Validación visual y limpieza

En un [cambio directo adicional](reverse-live/memory.csv) se capturaron las vistas activas sin incluir el fondo personal del lanzador. A la izquierda está Inicio y a la derecha la superposición sobre fondo neutro. Ambas mascotas y sus prendas se ven completas en estos fotogramas. Las capturas se hicieron fuera de las mediciones comparadas.

![Bloop bebé y Patito adulto en Inicio y escritorio](reverse-live.jpg)

Al terminar se retiraron la instalación temporal con su permiso, la instrumentación y los cinco registros guardados en el teléfono. El SHA-256 de la debug habitual 2.7.27 coincidió con el anterior y su permiso de superposición seguía activo.
