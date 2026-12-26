# Gestión de atlas de los doce looks

## Resultado

El OnePlus NE2213 completó las cuatro vueltas en un proceso (PID 2304) en 22 min 13 s. En Inicio, las muestras con fotogramas de movimiento anteriores pasaron de 84/384 a 0/384. En el escritorio se mantuvieron en 0/384. También desaparecieron los 5 472 KiB anteriores observados al pasar de Taro adulto a Patito bebé. No se detectaron reinicios del proceso durante el recorrido.

| Medida en MiB | Inicio anterior | Inicio actual | Escritorio anterior | Escritorio actual |
| --- | ---: | ---: | ---: | ---: |
| Mediana de memoria nativa asignada | 57,61 | 57,51 | 53,70 | 51,96 |
| Máximo de memoria nativa asignada | 75,57 | 68,60 | 64,88 | 62,01 |
| Mediana de PSS | 169,76 | 169,50 | 161,58 | 160,41 |
| Máximo de PSS | 187,24 | 184,92 | 174,59 | 171,72 |
| Máximo de la categoría gráfica | 7,97 | 5,50 | 6,57 | 5,84 |

La memoria nativa corresponde a `Debug.getNativeHeapAllocatedSize()`. La PSS mide la memoria proporcional del proceso completo, incluida la instrumentación. La categoría gráfica es `summary.graphics` de Android. Las tres métricas se solapan y no se suman. Los máximos son valores muestreados, pueden omitir picos más breves.

## Controles de liberación

| Vuelta | Mediana de PSS Inicio | Mediana de PSS escritorio | PSS tras liberar | Nativa tras liberar | Vistas y fotogramas anteriores seguidos |
| --- | ---: | ---: | ---: | ---: | ---: |
| 1 | 161,99 | 153,76 | 146,48 | 40,61 | 0 |
| 2 | 170,31 | 161,06 | 152,03 | 45,53 | 0 |
| 3 | 172,11 | 161,83 | 150,09 | 43,52 | 0 |
| 4 | 170,92 | 160,70 | 149,83 | 42,95 | 0 |

Valores de memoria en MiB. Entre el primer y el último control, la PSS aumentó 3,35 MiB frente a 5,91 MiB en la [sesión anterior](../bloop-patito/README.md). La memoria nativa asignada creció 2,33 MiB frente a 4,85 MiB. Ambas bajaron tras la segunda vuelta. No se observa crecimiento continuo en este intervalo. Los contadores cubren vistas y animaciones seleccionadas y no permiten descartar otras retenciones.

El pico nativo bajó en 36 de las 48 combinaciones de look, edad y superficie. La mayor subida del pico fue con Patito adulto en escritorio (+3,47 MiB) y en Inicio llegó a +2,67 MiB. Con Moki bebé en Inicio aumentó la mediana nativa (+6,67 MiB) y bajó el máximo (−8,93 MiB). La mediana nativa de Taro adulto en Inicio bajó 9,54 MiB. Estas mediciones incluyen la memoria de todo el proceso en cada visita. Con una sesión por versión, la posición en el recorrido, el recolector y las cachés impiden atribuir cada diferencia a una mascota concreta.

## Implementación

- `MotionSheetCache` gestiona el uso compartido del atlas por Inicio y escritorio. Para los grupos de fotogramas, reserva el banco de la etapa antes de leer la caché, reconoce las referencias repetidas y conserva solo las celdas que haya tomado prestadas una vista sin cierre conocido. El final de la decodificación y el cierre de un usuario se coordinan sin bloquear el hilo de dibujo durante la lectura de archivos.
- Corgi, Ginger, Lumi, Moki y Taro aplican la gestión a los grupos de fotogramas y a las poses adicionales. Patito y Bloop mantienen la gestión de sus láminas completas. Ángel, Diablillo, Yuki, Menta y Tela la usan mediante `AtlasOutfit`. Los retratos independientes, cuidados externos y vistas sin cierre explícito conservan su propia vida útil.
- `HomeSceneView` publica el nuevo look solo si la carga todavía corresponde a la vista. Cierra las cargas descartadas y retira los recursos privados de descanso y habitación al salir. `Home3dArtwork` espera al fin del dibujo nocturno para liberar el fondo y el trepador. `BaseBehavior` libera el uso de escritorio al terminar la carga cancelada o destruir la vista.
- Los tamaños de los bancos de movimiento se mantuvieron en las 48 combinaciones frente a la referencia. No se modificaron los archivos de arte ni se redujo la resolución.

## Cobertura y evidencia

Se repitieron el orden y la cadencia anteriores. Hubo 12 looks × 2 edades × 2 superficies × 4 vueltas, con 4 lecturas por visita separadas por 1,5 s. Se comprobó el redibujado, el look, la etapa, la ventana de superposición y la visibilidad en el lanzador real. La instrumentación abre Inicio y pasa al escritorio en cada visita. Detiene el servicio entre visitas y solicita recolección solo en los cuatro controles. La comprobación de identidad admite que Bloop conserve una versión reducida si primero se abrió el escritorio.

La nueva prueba rastrea las láminas completas de los cinco looks de `AtlasOutfit`, además de los dos atlas y las listas de fotogramas medidos previamente. Excluye píxeles reciclados e imágenes en uso por la visita actual. Las lecturas sin fotogramas anteriores no implican que Android haya devuelto toda la memoria nativa al sistema.

Pasaron las 59 pruebas JVM seleccionadas y las 25 pruebas Android en dos ejecuciones, la segunda con comprobaciones ampliadas de cambios en vivo y probador. Se probaron ambos órdenes de cierre, cierre doble, celdas prestadas, cambio descartado, recarga y composición nocturna. Se usó una copia temporal con superposición. Se retiraron la copia, su permiso, la instrumentación y los registros temporales. El APK habitual 2.7.27-debug conservó su huella SHA-256 y su permiso.

[Mediciones](measurements.csv) · [Registro del recorrido](test.log) · [Resumen por vuelta](summary.csv) · [Memoria nativa por look](native.csv) · [Controles](checkpoints.csv) · [PSS por look](comparison.csv) · [Visitas](paired.csv) · [Regresión](regression.log) · [Cambios de ropa](switches.log)

Para regenerar los informes desde la raíz del proyecto se pueden ejecutar los siguientes comandos.

```bash
python3 -B tools/looks12/soak_report.py docs/companion/looks12/atlas-global
python3 -B tools/looks12/soak_compare.py docs/companion/looks12/bloop-patito/soak docs/companion/looks12/atlas-global --full --native
```
