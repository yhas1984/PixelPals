# Bloop Ilusionista · Fase 5

[Inicio y avatar](oneplus/cabecera.jpg) · [Escritorio](oneplus/escritorio.png) · [Evolución](oneplus/evolucion.jpg) · [Cuidados](oneplus/cuidados.mp4) · [Magia y travesuras](oneplus/magia.mp4) · [Farol](oneplus/farol.png)

## Cómo probarlo

En debug, seleccionar Bloop en Inicio y activar **DEBUG · Bloop Ilusionista** debajo de la etapa. Al alternar bebé y adulto se conserva la selección. Al apagar el interruptor vuelven el avatar, el movimiento, los cuidados y la evolución originales. Si el servicio está activo, se solicita la recarga del escritorio. La preferencia de prueba se guarda en `debug_look_preview`, separada del armario, sin comprar ni gastar monedas. La versión de distribución mantiene el look desactivado durante esta fase.

## Integración

- Los [diez recursos](../../../../app/src/main/assets/looks/bloop_ilusionista/) suman 653.486 bytes antes de empaquetar. Incluyen 12 poses de movimiento, 24 de cuidados y un retrato por edad. [BloopIllusionist](../../../../app/src/main/java/com/pixelpals/app/core/visuals/BloopIllusionist.kt) valida dimensiones, rutas y manifiestos de las dos edades antes de activar la pareja.
- [BloopSheet](../../../../app/src/main/java/com/pixelpals/app/core/visuals/BloopSheet.kt) comparte la hoja con referencias débiles y distingue por resolución el escritorio pequeño. Inicio presta la primera celda a la cabecera mientras se muestra la habitación. La cabecera suelta la referencia al parar la pantalla. Las poses de nube aprovechan la misma textura de movimiento.
- El vuelo compensa el recorte de las celdas. La espiral, la burbuja de corazón, la serenidad y las chispas del farol se ajustan al traje. Los accesorios antiguos se ocultan salvo las auras. La cámara de cuidados mantiene los anclajes de boca y mano. El escritorio decodifica una franja por acción y dos para el descanso con despertar.
- La secuencia de evolución carga dos retratos de 384 × 384 a partir de las fuentes sin comprimir. Se comprobó el paso único a adulto, el rechazo de la segunda evolución, el traje posterior en Inicio y cuidados y la recuperación del arte original al desactivarlo. [Registro](oneplus/growth.csv).

## Memoria en el OnePlus NE2213

| Recurso medido | Bebé | Adulto |
|---|---:|---:|
| Hoja compartida entre Inicio, avatar y escritorio de 240 px | 1,42 MiB | 1,69 MiB |
| Inicio del escritorio de 160 px sin hoja previa | 0,75 MiB | 0,75 MiB |
| Panel de cuidados abierto | 2,34 MiB | 3,96 MiB |
| Franja de un cuidado ordinario | 0,39 MiB | 0,66 MiB |
| Descanso del escritorio con despertar | 0,78 MiB | 1,32 MiB |
| Retrato individual de evolución | 0,56 MiB | 0,56 MiB |

[Asignaciones de imágenes](oneplus/memory.csv) · [Apertura y cierre del panel](oneplus/panel.csv) · [Comparativa frente al prototipo de fase 3](oneplus/ahorro.csv). Se midió `Bitmap.allocationByteCount`. El panel oculto no inicia la decodificación y al cerrarlo libera su referencia. Android decide cuándo recuperar la memoria. Si el escritorio pequeño arranca antes que Inicio, las dos resoluciones pueden coexistir.

El [ensayo con las vistas visibles](oneplus/hosts.csv) pulsó el interruptor dos veces por edad para activar el look y otras dos para quitarlo. Se montaron `LivingHomeFragment` y `PetView` con aceleración por hardware en la misma actividad temporal. Tras la espera y la petición de recolección se verificó la identidad del mapa de bits de Inicio, la cabecera y el escritorio. Con ambas vistas visibles, Android informó de 139,34–144,54 MiB de PSS del proceso y 3,43–6,32 MiB en `summary.graphics`. En el adulto, la segunda pasada registró más memoria gráfica que la primera. Son muestras puntuales del proceso completo. Dos ciclos no bastan para medir el pico de la GPU ni para descartar una fuga prolongada.

## Validación

- [11 pruebas dirigidas en conjunto](oneplus/conjunto.log) y [una prueba adicional con la interfaz y las dos vistas](oneplus/attached.log). El cable se mantuvo conectado. ADB se interrumpió durante la extracción de la tanda conjunta. Se repitieron los mismos casos [en dos grupos](oneplus/tests.log) para recuperar las imágenes. Los paquetes temporales se retiraron al finalizar.
- [21 pruebas JVM](oneplus/jvm.csv) de etapas, tamaños, vuelo, emociones y visitas al mobiliario. El ensayo se compiló sin conexión con Gradle 8.13. La copia de prueba utiliza ViewPager2 1.1.0-beta02 de la caché y excluye las dependencias de pruebas ausentes que estos casos no utilizan. La configuración del proyecto original queda intacta.
- [1.056 muestras de cuidados](oneplus/samples.csv), [824 de magia](oneplus/flight.csv) y [36 recorridos de interacción y tamaños](oneplus/sizes.csv) con controles de borde. Las 26 capturas a opacidad cero quedaron vacías con umbral de alfa 32. Se verificaron los CRC de 1.911 PNG del recorrido principal. [Prueba del cambio de look](oneplus/switch.csv) con 43.323 puntos opacos muestreados en las 24 poses y reconocidos por la zona táctil.
- [Emociones](oneplus/emociones.png) · [Juguetes](oneplus/juguetes.png) · [Farol e interrupciones](oneplus/signature.csv) · [Hogar y objetos](oneplus/objects.csv) · [Captura acelerada](oneplus/hardware.png).
- La [comparación de paneles](oneplus/diferencias.csv) con fase 4 identifica una diferencia en el escritorio durante el sueño. La [nube ilustrada](oneplus/sueno.png) aparece cuando el recurso ya está precargado y sustituye el dibujo vectorial de reserva de [PetDreamPainter](../../../../app/src/main/java/com/pixelpals/app/feature/care/PetDreamPainter.kt#L57). Se mantiene la colocación de Bloop. Los tamaños de memoria, los tiempos de cuidados, las máscaras y la secuencia de magia se compararon con los registros anteriores.

El ensayo de escritorio utilizó la vista de la app y ventanas de prueba. Quedan pendientes el servicio flotando sobre el lanzador real, la tienda, el probador y la validación prolongada. La batería instrumentada completa queda fuera de esta fase.

## Reproducción

Ejecutar desde la raíz con un directorio de trabajo de fase 5 nuevo. El primer paso solo es necesario para regenerar el paquete. Las comparaciones utilizan las referencias locales de fase 4.

```sh
t=tools/bloop_ilusionista/fase5
bash "$t/pack.sh"
bash "$t/prepare.sh"
bash "$t/stage.sh"
bash "$t/build.sh"
bash "$t/oneplus.sh" hosts
bash "$t/oneplus.sh"
bash "$t/jvm.sh"
bash "$t/proof.sh"
node "$t/compare.mjs"
```

Para conexiones inestables, las opciones `first` y `second` de `oneplus.sh` ejecutan la tanda principal en grupos. Después, `combine.sh` reúne las capturas antes de `proof.sh`.
