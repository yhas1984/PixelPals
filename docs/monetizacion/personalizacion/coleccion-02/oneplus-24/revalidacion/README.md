# Cuatro vueltas tras el ajuste de Tela Relojera

**OnePlus NE2213 · Android 16 · PixelPals 2.7.32-debug (67) · 31 de diciembre de 2026**

[Panel interactivo](index.html) · [Comparación de las 96 variantes](comparacion.csv) · [384 visitas](recorridos.csv) · [Resultado de Android](mediciones/results.log) · [Sesión de referencia](../fluidez/README.md)

Las cuatro vueltas terminaron en **64 min 54 s**, de 14:07 a 15:12, sin reinicios, cierres inesperados ni [pausas por pérdida de foco](mediciones/looks-pauses.csv). El proceso 7779 recorrió los 24 looks de las 12 mascotas en bebé y adulto, en Inicio y sobre el lanzador real. La prueba instrumentada superó sus comprobaciones de ventana, movimiento y recursos. No se ejecutó toda la batería instrumentada.

**La mejora más clara es la de Tela Relojera adulta en Inicio.** El tiempo de procesamiento p95 bajó un 15,0 % y mejoró en las cuatro visitas. El p95 global apenas varió. La memoria mediana disminuyó en 91 de las 96 variantes. El máximo absoluto subió al arrancar y el incremento no persistió al repetir el caso.

## Fluidez

El p95 es el tiempo de procesamiento que no supera el 95 % de los registros de la superficie. Cuanto menor, mejor. Cada comparación reúne las cuatro vueltas de cada sesión. El [ensayo aislado de Tela](../fluidez/tela/README.md) usa un protocolo diferente y queda fuera de esta comparación.

| Caso | p95 anterior | p95 actual | p99 actual |
|---|---:|---:|---:|
| [Global](total.csv) | 18,05 ms | 18,04 ms | 21,23 ms |
| [Inicio](superficies.csv) | 15,86 ms | 16,08 ms | 18,89 ms |
| [Escritorio real](superficies.csv) | 19,58 ms | 19,59 ms | 22,57 ms |
| Tela Relojera adulta en Inicio | 19,11 ms | **16,24 ms** | 17,72 ms |
| Corgi Explorador bebé en escritorio | 21,44 ms | **20,97 ms** | 23,78 ms |
| Tela Costurera adulta en Inicio | 18,83 ms | 19,31 ms | 21,80 ms |
| Corgi Bombero adulto en escritorio | 21,27 ms | 21,65 ms | 23,87 ms |

- **Tela Relojera adulta.** Los [cuatro p95 actuales](recorridos.csv) fueron 16,44 / 14,76 / 16,94 / 12,20 ms frente a [18,93 / 19,26 / 18,22 / 19,20 ms](../fluidez/recorridos.csv). El intervalo p95 entre dibujos pasó de 84,15 a 67,44 ms.
- **Corgi Explorador bebé.** El p95 agregado bajó 0,46 ms en escritorio, pero solo mejoró la primera vuelta frente a su equivalente anterior. La proporción de marcas de retraso de la app subió del 49,8 % al 56,3 %. La mejora de fluidez en este caso es incierta.
- **Prioridades.** Los mayores p95 actuales de cada superficie corresponden a Tela Costurera adulta y Corgi Bombero adulto. Las dos mayores subidas frente a la referencia son de Ángel Mensajero Celestial adulto en Inicio (+1,66 ms) y Ginger Pintora adulta en Inicio (+1,47 ms). Ambas subieron en tres de cuatro visitas. Conviene repetirlas con la misma acción y la misma cadencia antes de atribuir la diferencia al código.
- **Límites.** De 96 variantes, 43 redujeron su p95. Las acciones autónomas cambian entre sesiones. La referencia tuvo dos pausas excluidas y esta sesión ninguna. Los resultados describen estas dos ejecuciones en un móvil.

Se midieron 128.486 dibujos de las vistas y 107.923 registros de superficie, sin identificadores duplicados ni tiempos inválidos. El mayor intervalo entre dibujos dentro de una visita fue de 98,58 ms, en Yuki Guía de Montaña bebé sobre el escritorio. Ninguno superó 110 ms. El p95 de esos intervalos fue de 34,85 ms en Inicio y 83,24 ms en escritorio. La cadencia baja en reposo y las transiciones entre visitas quedan fuera de ese cálculo.

Sí hubo retrasos. Con un presupuesto de 11,67 ms, Android atribuyó marcas a la app en el 53,39 % de los registros y al compositor en el 56,80 %. Pueden coincidir en un mismo registro. Estas cifras no indican cuántos fotogramas se perdieron. Como segundo control, [gfxinfo con 382 visitas terminadas](mediciones/android-r4.txt) marcó el 13,32 % de 232.685 fotogramas del proceso. Usa otra población y otro criterio, por lo que se presenta por separado.

## Memoria y estabilidad

| Grupo | Visitas | PSS mediana | PSS máxima | Procesamiento p95 |
|---|---:|---:|---:|---:|
| Bebé en Inicio | 96 | 180,97 MiB | 200,63 MiB | 16,05 ms |
| Adulto en Inicio | 96 | 181,82 MiB | 191,81 MiB | 16,11 ms |
| Bebé en escritorio | 96 | 174,38 MiB | 184,29 MiB | 19,60 ms |
| Adulto en escritorio | 96 | 173,96 MiB | 187,37 MiB | 19,58 ms |

[Por edad y superficie](edades.csv) · [Por colección](colecciones.csv) · [Por variante](variantes.csv) · [Muestras originales](mediciones/looks-soak.csv)

La PSS mide la memoria del proceso con la parte proporcional de los recursos compartidos. La mediana pasó de 180,07 a 177,62 MiB y el p95 de 188,54 a 186,71 MiB. El máximo pasó de 193,16 a 200,63 MiB. La tercera muestra de Corgi Explorador bebé en Inicio registró ese pico antes de la primera recolección. En la cuarta muestra la PSS cayó a 150,96 MiB y la memoria Java usada pasó de 56,02 a 6,74 MiB. Al volver al mismo caso los máximos fueron 186,92 / 185,63 / 185,92 MiB. El máximo de toda la sesión tras la primera recolección fue de 191,81 MiB con Tela Costurera adulta en Inicio.

| Vuelta | Mediana activa | PSS a los 1,5 s de cerrar | Memoria nativa asignada al cierre |
|---|---:|---:|---:|
| 1 | 171,86 MiB | 169,18 MiB | 47,48 MiB |
| 2 | 178,71 MiB | 172,18 MiB | 44,21 MiB |
| 3 | 178,10 MiB | 169,51 MiB | 45,79 MiB |
| 4 | 179,86 MiB | 167,86 MiB | 43,27 MiB |
| Tras dos solicitudes de recolección al final | — | 163,13 MiB | 38,94 MiB |

La [mediana activa](vueltas.csv) aumentó 8,00 MiB de la primera a la última vuelta. En los [cierres](cierres.csv) la PSS acabó 1,32 MiB por debajo del primer cierre. En cada uno quedaba una vista de escritorio accesible por referencia débil. Tras la recolección final, ninguna de las vistas anteriores vigiladas seguía accesible y el contador de bitmaps de movimiento anteriores estaba a cero. No se detectó acumulación progresiva al cerrar en este recorrido. La prueba no descarta fugas en otras rutas.

## Método y reproducción

La [instrumentación](../../../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/LooksSoakTest.kt) usó una [copia debug temporal](mediciones/apks.sha256) con permiso de superposición y datos separados. Se retiraron la copia y su paquete de pruebas. La [huella del APK habitual](mediciones/debug.txt) coincide antes y después.

La copia se compiló antes de que el repositorio pasara a 2.7.33 (68) durante la prueba. Entre `1195afcd` y `26640308`, el único cambio en el módulo `app` fue el número de versión en `app/build.gradle.kts`. La medición cubre el ajuste de Tela y los 24 looks en la compilación 67. El binario de distribución 68 queda fuera de esta prueba.

El orden fue directo, inverso, inverso y directo. Cada pareja de look y etapa pasó por Inicio y después por el escritorio real. La instrumentación tomó cuatro muestras por visita separadas por 2.250 ms. Se registraron 1.536 muestras activas en 3.522,31 segundos de observación y cinco controles de cierre. No se forzó la recolección entre vueltas. El móvil tenía el USB conectado. El estado térmico se mantuvo en 0. La estimación parcial de CPU del panel no permite calcular la autonomía de la batería.

Para verificar los archivos y recalcular los resultados desde la raíz del proyecto con Python 3, usando el catálogo de esta versión, ejecuta

```bash
d=docs/monetizacion/personalizacion/coleccion-02/oneplus-24/revalidacion
(cd "$d/mediciones" && sha256sum -c sha256.txt)
python3 -B tools/coleccion_02/long_run.py "$d/mediciones" "$d"
python3 -B "$d/comparar.py"
```

El [comparador](comparar.py) comprueba que las dos sesiones tienen las mismas variantes en el mismo orden y cuatro visitas por variante. El [panel](index.html) funciona sin conexión con los archivos de esta carpeta.
