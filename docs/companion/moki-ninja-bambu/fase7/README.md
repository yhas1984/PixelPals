# Moki Ninja de Bambú · Fase 7

[Probador y compra de la fase 6](../fase6/README.md) · [Pruebas](pruebas.txt) · [Mediciones del lanzador](escritorio.csv)

## Tienda y armario

En el OnePlus NE2213 con Android 16 se usó una copia aislada de depuración por USB, con fondos de prueba. Se seleccionó Moki, se abrió **Tienda → Extras → Conjuntos** y se alternó 20 veces por edad entre Original y Ninja de Bambú. La prueba ejercita los botones de la interfaz de Android, incluida la pausa y reanudación del giro al perder y recuperar el foco. La vista previa mantiene la edad real y la mascota seleccionada.

![Original, marcha, caza y camuflaje en el probador en ambas edades](probador.jpg)

Se canceló la primera confirmación y se aprobó la segunda. El saldo pasó de 287 a 37 monedas. La misma compra permitió equipar al bebé, pasar a adulto, quitar el traje y volver a equiparlo. El diálogo liberó su caché al cerrarse.

[Catálogo y compra](tienda.jpg) · [Confirmación y armario](armario.jpg) · [Giro y regreso a Inicio](inicio.jpg)

| Medida en tienda | Bebé | Adulto |
| --- | ---: | ---: |
| Abrir el probador sin el servicio de escritorio | 102 ms | 117 ms |
| Abrirlo con el servicio activo | 135 ms | 109 ms |
| Mediana de quitar o equipar en 20 cambios, incluida la renovación de la ventana | 202,5 ms | 176,5 ms |
| PSS al iniciar la serie con el traje equipado | 142,46 MiB | 148,31 MiB |
| PSS tras 20 cambios, de nuevo con el traje equipado | 145,31 MiB | 148,61 MiB |

[Tienda sola](tienda-sola.csv) · [Tienda con el servicio activo](tienda.csv)

El [recorrido instrumentado](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/ExplorerLiveTest.kt) verifica que la ventana de escritorio está oculta y sin animación sobre la tienda. De las 14 imágenes del traje en el probador, 11 se comparten con el escritorio y las tres de giro se usan en el probador e Inicio. Junto con las 11 del aspecto original, la comparación de una edad ocupa **3,52 MiB** en bitmaps. Al cambiar de edad se libera la referencia a la comparación anterior.

## Memoria en el escritorio real

Se realizaron tres pasadas de cada edad y aspecto, invirtiendo el orden de los aspectos en la segunda. La [sonda](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/ExplorerMemoryProbe.kt) comprueba que la ventana sea una superposición visible y acelerada, espera 1,5 s, solicita recolección y espera otros 600 ms. El servicio se detiene entre muestras. La grabación y los cuidados se ejecutan por separado.

| Medianas de tres muestras por combinación | Imágenes medidas | PSS del proceso | Memoria nativa asignada | summary.graphics |
| --- | ---: | ---: | ---: | ---: |
| Bebé original | 11,25 MiB | 140,42 MiB | 35,62 MiB | 1,89 MiB |
| Bebé Ninja | 2,88 MiB | 132,86 MiB | 26,33 MiB | 1,81 MiB |
| Adulto original | 11,25 MiB | 139,80 MiB | 35,65 MiB | 1,85 MiB |
| Adulto Ninja | 2,88 MiB | 132,60 MiB | 26,38 MiB | 1,96 MiB |

Las 20 imágenes de movimiento del traje suman 2.880 KiB y el retrato añade 64 KiB. Frente al atlas original, el PSS mediano bajó 7,56 MiB en bebé y 7,20 MiB en adulto. El contador gráfico del proceso varió −0,08 y +0,11 MiB respectivamente. Las [cachés de Android](texturas.txt) reflejan las imágenes dibujadas en ese instante. Los contadores se solapan y no se suman. La reducción de bitmaps no equivale al ahorro total de GPU.

## Segunda serie de 80 cambios por edad

[Mediciones](tienda-80.csv) · [Cachés de texturas](texturas-80.txt)

En 96,04 segundos se completó el segundo recorrido del armario con el servicio activo. Se alternó entre quitar y equipar 80 veces por edad, además de alternar estilos dentro del probador. La mediana por cambio de armario fue de 183,5 ms en bebé y 169 ms en adulto. Cada diez cambios se tomaron muestras en el mismo estado, con el traje equipado, después de solicitar recolección y esperar 450 ms.

| PSS del proceso | Inicial | Cambio 20 | Cambio 40 | Cambio 60 | Cambio 80 |
| --- | ---: | ---: | ---: | ---: | ---: |
| Bebé, MiB | 141,36 | 144,71 | 145,18 | 144,12 | 143,28 |
| Adulto, MiB | 146,84 | 146,85 | 146,70 | 146,03 | 145,94 |

Del cambio 20 al 80, el PSS varió −1.464 KiB en bebé y −933 KiB en adulto. La memoria nativa asignada varió −739 KiB y −276 KiB, respectivamente. No se aprecia crecimiento continuo durante esta serie. La prueba no permite descartar fugas en sesiones de varias horas.

## Correcciones en la superposición

| Medida en la esquina inferior derecha | Primera captura | Tras la corrección |
| --- | ---: | ---: |
| Desplazamiento horizontal del contacto al iniciar la trepada, bebé | 25 px | 1 px |
| Desplazamiento horizontal del contacto al iniciar la trepada, adulto | 33 px | 0 px |
| Muestras de caricia con recorte superior en adulto | 36 | 0 |

[Coordenadas antes y después](apoyo.csv) · [Cuatro orientaciones](esquinas.jpg) · [Cuidados de ambas edades](cuidados.jpg)

![Moki adulto antes y después, con la última pose del giro, el primer paso de trepada y la caricia](antes-despues.jpg)

La primera fila corresponde al ensayo inicial y la segunda al corregido. La medida horizontal usa la posición de la ventana en pantalla más el límite derecho visible. Se compara la última muestra de la esquina con la primera de trepada. Los identificadores clips y clips2 corresponden a esas dos sesiones.

- En la esquina, el extremo de la pose de giro se apoyaba al 92 % del ancho de su celda. La marcha girada usaba el 78,125 %. [MokiNinja](../../../../app/src/main/java/com/pixelpals/app/core/visuals/MokiNinja.kt) ahora alinea ambas superficies con la misma referencia. El [controlador](../../../../app/src/main/java/com/pixelpals/app/core/motion/MokiMotionController.kt) descuenta del recorrido de entrada y salida la distancia ya cubierta por el dibujo de la esquina. La máscara táctil usa el mismo desplazamiento que el dibujo.
- Al iniciar una caricia desde la pared, la proyección vertical del apoyo girado dejaba la cabeza y la mano fuera de la ventana. [MokiBehavior](../../../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/MokiBehavior.kt) usa el apoyo vertical del traje para los cuidados independientemente de la rotación. La ventana táctil conserva su tamaño.
- La [prueba de integración](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/MokiNinjaIntegrationTest.kt) compara la última pose del giro con las cuatro poses de marcha en las cuatro orientaciones, con una tolerancia de dos píxeles. También comprueba la máscara táctil y el apoyo de los cuidados. La [prueba JVM](../../../../app/src/test/java/com/pixelpals/app/core/rest/MokiRestTest.kt) comprueba el avance de entrada y salida con tres distancias distintas.

## Validación visual en el lanzador real

[Vídeo de bebé](BABY.mp4) · [Vídeo de adulto](ADULT.mp4) · [Secuencia de bebé](timeline-BABY.csv) · [Secuencia de adulto](timeline-ADULT.csv)

![Primero el bebé y luego el adulto en marcha, caza, camuflaje, giro, trepada y cuidados](escritorio.jpg)

Se usó la ventana de tipo `TYPE_APPLICATION_OVERLAY` con el lanzador del OnePlus en primer plano. La [captura](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/ExplorerLauncherCapture.kt) reproduce únicamente las vistas de la app sobre fondo neutro. Conserva la posición horizontal y sigue la altura de Moki. Los vídeos duran unos 40 segundos cada uno y no contienen audio ni iconos personales. El ensayo activa la caza y los cuidados en la aplicación. La marcha y la trepada avanzan con el reloj de la mascota.

La versión corregida produjo [493 muestras de bebé](margins-BABY.csv) y [489 de adulto](margins-ADULT.csv). Ninguna quedó vacía o tocó los bordes de la ventana de 300 × 300. Los márgenes mínimos fueron 2 y 3 píxeles, respectivamente, contando también los indicadores con alfa de al menos 60 sobre 255. En la caricia de adulto el margen superior mínimo fue de 28 píxeles. Se revisaron visualmente muestras de ambas edades. Estas cifras cubren las capturas registradas y pueden omitir transparencias tenues y estados entre muestras.

Las vistas instrumentadas de Inicio y escritorio comparten las imágenes de movimiento. El [registro de memoria](memory.csv) suma 4.046.848 bytes con el retrato y siete imágenes adicionales de Inicio. El panel de cuidados añade 3,38 MiB. El escritorio añade 0,56 MiB por cuidado y 0,70 MiB durante el descanso con recuperación. El [registro de dibujo acelerado](hardware.csv) corresponde a la prueba del terrario y la caza fuera del lanzador.

## Alcance

Las dos primeras tentativas de la tienda se interrumpieron al esperar la caza y al perder el foco durante el camuflaje. La aplicación se había compilado por separado del APK de instrumentación. Al generar ambos juntos se aplicó la configuración de pruebas del proyecto, con anuncio de apertura y formulario de privacidad desactivados y banners de prueba habilitados. El recorrido completo pasó. No se verificó la entrega de anuncios ni compras con dinero real.

Pasaron 739 pruebas JVM y 21 ejecuciones instrumentadas seleccionadas. La compra inicial se verificó antes del ajuste del escritorio. Las otras 20 comprobaciones se ejecutaron con la corrección, incluidas las series de 20 y 80 cambios por edad. Se generaron los APK de depuración e instrumentación, se compiló Kotlin de release y se compararon los recursos combinados con el paquete de arte de la fase 4. La prueba no cubre toda la batería instrumentada.

Se retiraron la copia temporal y su instrumentación. El inventario de paquetes de PixelPals coincidió con el registrado antes de la instalación. La aplicación habitual se mantuvo intacta.
