# Taro Jardinero · Fase 7

[Probador y compra de la fase 6](../fase6/README.md) · [Pruebas](pruebas.txt) · [Vídeo de bebé](BABY.mp4) · [Vídeo de adulto](ADULT.mp4)

## Molinillo en el escritorio

El primer recorrido en el OnePlus NE2213 mostró que el molinillo flotaba cuando Taro se acercaba por iniciativa propia. El soporte terminaba 73 px por encima de las patas en bebé y entre 98 y 99 px en adulto. En el probador y los cuidados, el molinillo ya se apoyaba en el suelo.

![Primera fila antes de corregir el soporte y segunda fila después. Bebé a la izquierda y adulto a la derecha](antes-despues.jpg)

El [comportamiento de Taro](../../../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/TaroRuntimeBehavior.kt) usa como suelo el pivote del traje. El [dibujante del hogar](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeScenePainter.kt) comparte las aspas y el eje con el resto de la app. El soporte alcanza el suelo y la sombra acompaña a la base. Se conservan el tamaño de las aspas, el ritmo de giro, la escala de Taro y el tamaño de la ventana táctil.

Los [datos de apoyo](apoyo.csv) comparan la última fila visible de las patas y el extremo de madera dentro de la ventana. Se midió el último píxel del color del soporte y el límite inferior del cuerpo en una franja central que excluye el juguete, con un 4 % de tolerancia al fondo. En la primera captura, `clips`, se midieron 53 muestras. En la segunda, `clips2`, las 27 de bebé coinciden con el suelo y las 28 de adulto se desvían como máximo un píxel. La [regresión instrumentada](../../../../app/src/androidTest/java/com/pixelpals/app/feature/care/PinwheelConsistencyTest.kt) verifica el soporte y el margen del rotor en dos tamaños y 24 ángulos por tamaño.

## Capturas en el lanzador real

![Tres filas de bebé y tres de adulto. Marcha, giro, visita al molinillo, entrada y salida del caparazón y seis cuidados](escritorio.jpg)

La [prueba del lanzador](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/ExplorerLauncherCapture.kt) activa la visita al molinillo, el toque y los cuidados. El reloj de la app mueve la mascota. Se comprueba que la ventana de tipo `TYPE_APPLICATION_OVERLAY` esté visible y activa. La [comprobación de foco](lanzador.csv) identifica el lanzador durante las dos secuencias. Incluye la apertura de la actividad auxiliar y el intervalo de cambio de edad.

Los vídeos reproducen únicamente las vistas de PixelPals sobre un fondo neutro. Conservan la coordenada horizontal, siguen la altura de la mascota y excluyen los iconos y el fondo personal. No tienen audio. Se revisaron fotogramas de las dos edades y se midieron todas las muestras.

| Edad | Duración | Imágenes | Márgenes mínimos izquierdo, superior, derecho e inferior |
| --- | ---: | ---: | --- |
| [Bebé](timeline-BABY.csv) | 38,2 s | 523 | [20, 2, 2 y 120 px](margins-BABY.csv) |
| [Adulto](timeline-ADULT.csv) | 39,5 s | 549 | [10, 3, 3 y 57 px](margins-ADULT.csv) |

Se registraron los ocho pasos, las cuatro poses de giro, las cuatro del molinillo y la entrada y salida del caparazón. Los seis cuidados terminaron y devolvieron el control a Taro. Ninguna muestra quedó vacía o tocó los bordes de la ventana de 300 × 300 px. La comprobación de márgenes incluye indicadores y cuenta píxeles con alfa de al menos 60 sobre 255. Puede omitir transparencias tenues y estados entre capturas.

## Memoria en el escritorio

La [sonda](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/ExplorerMemoryProbe.kt) mide la vista visible y acelerada en una serie independiente de los vídeos y los cuidados. Espera 1,5 s, solicita recolección y espera 600 ms. El servicio se detiene entre muestras. La segunda de las tres pasadas invierte el orden. Las cifras son medianas en MiB de las [12 observaciones](escritorio.csv).

| Edad y aspecto | Bitmaps medidos | PSS del proceso | Memoria nativa asignada | summary.graphics |
| --- | ---: | ---: | ---: | ---: |
| Bebé original | 22,50 | 152,92 | 48,08 | 2,08 |
| Bebé Jardinero | 5,41 | 135,96 | 29,76 | 2,57 |
| Adulto original | 22,50 | 146,29 | 48,01 | 2,07 |
| Adulto Jardinero | 5,41 | 136,27 | 30,27 | 2,57 |

El traje usa 38 imágenes distintas para 40 posiciones de movimiento y un retrato de 64 KiB. La suma de esos bitmaps es un 76 % menor que la del atlas original. El PSS mediano del proceso con el traje bajó 16,96 MiB en bebé y 10,02 MiB en adulto. La categoría gráfica subió alrededor de 0,5 MiB en ambas edades. La [caché de imágenes](texturas.txt) registró de 576 a 864 KiB para el traje y 22,50 MiB para el original. Son contadores de distinto alcance y se solapan. Estas cifras no cuantifican por sí solas el consumo total de GPU.

## Tienda, compra y armario

En **Tienda → Extras → Conjuntos** se probó a Taro bebé y adulto. El [recorrido instrumentado](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/ExplorerLiveTest.kt) pulsa los controles Android, comprueba la pausa del giro al perder el foco y vuelve a la edad elegida sin modificar la edad de la mascota. Al cerrar el diálogo comprueba que la caché de comparación quede vacía y que [Inicio](inicio.jpg) muestre a Taro vestido.

![Caparazón y molinillo en las dos edades dentro del probador](probador.jpg)

[Catálogo](tienda.jpg) · [Confirmación de compra](compra.jpg) · [Marcha y giro](giro.jpg) · [Quitar y equipar](armario.jpg)

En la [compra inicial](compra.csv) se canceló la primera confirmación y se aceptó la segunda. El saldo de prueba pasó de 287 a 37 monedas. La misma compra de **250 monedas** cubrió ambas edades. Después de actualizar la copia temporal con la corrección del molinillo, Taro conservó el conjunto y la selección. Los siguientes recorridos comprobaron el armario con ese artículo ya comprado.

Cada recorrido alternó 20 veces entre Original y Jardinero dentro del probador por edad. La comparación de una edad retiene 26 imágenes de cada aspecto, 7,31 MiB entre ambos. Se comprobó que el escritorio comparte por referencia 24 de las 26 imágenes del traje. Las otras dos completan el giro en Inicio y el probador.

| Medida con la corrección aplicada | Bebé | Adulto |
| --- | ---: | ---: |
| Apertura del probador [sin servicio](tienda-sola.csv) | 147 ms | 123 ms |
| Apertura [con servicio](tienda.csv) | 135 ms | 110 ms |
| Mediana al quitar o equipar en 20 cambios efectivos | 208 ms | 175 ms |
| PSS inicial con el traje equipado | 147,55 MiB | 154,92 MiB |
| PSS con el traje equipado al terminar los 20 cambios | 148,41 MiB | 153,74 MiB |

Las aperturas son observaciones individuales hasta que la vista está lista y tiene el foco. Los cambios de armario incluyen la renovación de la ventana del servicio. Se comprobó que esa ventana permanece oculta y sin animación sobre la tienda. Las muestras de memoria entre series se tomaron con el mismo aspecto equipado después de solicitar recolección y esperar 450 ms.

## Serie de 80 cambios por edad

[Mediciones](tienda-80.csv) · [Cachés de texturas](texturas-80.txt)

En 96,7 s se completó el segundo recorrido con la superposición activa. Se alternó 80 veces entre quitar y equipar por edad. La mediana por cambio fue de 184 ms en bebé y de 162 ms en adulto. La tabla resume las mediciones de PSS en MiB.

| Edad | Inicial | Cambio 20 | Cambio 40 | Cambio 60 | Cambio 80 |
| --- | ---: | ---: | ---: | ---: | ---: |
| Bebé | 149,03 | 151,95 | 151,58 | 150,94 | 150,42 |
| Adulto | 156,26 | 156,57 | 156,09 | 155,16 | 154,93 |

El bebé terminó 1,39 MiB por encima del inicio y el adulto 1,33 MiB por debajo. Desde el cambio 20 hasta el 80 bajó el PSS en ambas edades. En ese mismo intervalo la memoria nativa asignada bajó 503 KiB en bebé y 1.580 KiB en adulto. No se aprecia crecimiento sostenido en estas series. Queda fuera del ensayo la estabilidad durante varias horas.

## Alcance de las pruebas

La primera compilación de la app se hizo por separado de la instrumentación. Hubo dos esperas agotadas, una al capturar el molinillo y otra al esperar el foco del probador. Ambas pruebas pasaron al repetirlas. Para la validación final se generaron conjuntamente las dos APK. Así se aplicó la configuración instrumentada del proyecto, con anuncio de apertura y formulario de privacidad desactivados y banners de prueba habilitados. La causa exacta de las dos interrupciones iniciales no quedó aislada.

La primera regresión con Jardinero equipado dio 20 aciertos de 21. La [prueba del atlas original](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/TaroArtworkContinuityTest.kt) usaba la selección vigente para compararla con el PNG del adulto sin traje. Ahora pide el adulto original explícitamente, conserva la comparación píxel a píxel y evita modificar las preferencias. La [prueba de integración](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/TaroGardenerIntegrationTest.kt) sigue cubriendo el sueño y el despertar con el traje en ambas edades.

Pasaron 740 pruebas JVM de depuración y 30 ejecuciones instrumentadas seleccionadas con el ajuste final, incluidas las comprobaciones del [armario](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/ExplorerWardrobeTest.kt). También se compiló Kotlin de release y se compararon los recursos combinados con los 127 archivos de la fase 4. La validación no cubre toda la batería instrumentada, el flujo de publicidad habitual ni compras con dinero real.

Se retiraron la instalación temporal y su instrumentación. La copia habitual, la partida y el saldo del usuario se mantuvieron intactos. No se publicó ninguna versión.
