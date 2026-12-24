# Ginger Coquette · Validación final en el OnePlus NE2213

[Diseño](../README.md) · [Probador y compra](../fase6/README.md) · [Resultados de pruebas](pruebas.txt)

Se usó una instalación de depuración aislada, con el móvil conectado por cable y una partida de prueba. El producto cuesta **200 monedas por las dos edades**. En la primera pasada, cancelar conservó las 237 monedas y confirmar dejó 37. Al reabrir el armario en adulta, el conjunto ya estaba disponible. Las recompensas de los cuidados pueden modificar el saldo entre recorridos.

[Compra inicial](compra.jpg) · [Armario e Inicio](armario.jpg)

![Estilos y poses de ambas edades](probador.jpg)

## Probador con el servicio de escritorio activo

El probador conserva solo las poses que muestra. La comparación original usa seis imágenes en bebé y ocho en adulta, con la misma corrección de transparencias y cámara que Inicio. Las ocho imágenes vestidas pueden compartirse con el escritorio incluso cuando el probador se abre primero. El lector conserva referencias débiles y el diálogo vacía su caché al cerrarse.

| Memoria de imágenes en el probador | Bebé | Adulta |
|---|---:|---:|
| Original antes | 2,81 MiB | 3,38 MiB |
| Original después | 0,84 MiB | 1,13 MiB |
| Coquette | 1,76 MiB | 1,76 MiB |
| Ambos estilos después | 2,60 MiB | 2,88 MiB |

La suma de los dos estilos excluye el fondo y los controles. Se midió con allocationByteCount de las imágenes distintas en el diálogo. El ahorro exacto al conservar la comparación es de 2.064.384 y 2.359.296 bytes. Las imágenes compartidas con el escritorio se cuentan una sola vez en el proceso.

Se hicieron 20 alternancias Original/Coquette y otras 20 acciones de quitar/equipar por edad. La superposición se mantuvo oculta en la tienda. Abrir el probador tardó 135 ms en bebé y 112 ms en adulta. La mediana de quitar/equipar, incluyendo la renovación de la ventana, fue 212 y 180 ms. Son valores de una ejecución instrumentada.

| PSS del proceso con el diálogo abierto | Inicial | Tras 10 cambios | Tras 20 cambios |
|---|---:|---:|---:|
| Bebé | 146,38 MiB | 149,02 MiB | 149,39 MiB |
| Adulta | 154,35 MiB | 154,82 MiB | 152,76 MiB |

[Recorrido inicial](tienda-antes.csv) · [Recorrido optimizado](tienda.csv). Las filas settled se tomaron después de solicitar recolección y esperar 450 ms. Las otras filas incluyen asignaciones transitorias. En bebé el PSS creció 3,02 MiB durante la serie. Estas muestras cortas no descartan fugas a largo plazo. El primer recorrido empieza sin propiedad y el segundo con el conjunto comprado, por lo que la diferencia entre procesos no mide por sí sola el ahorro de los bitmaps.

La compilación instrumentada mantuvo activados los banners de prueba. Se abrió una segunda ventana durante el giro y se comprobó que el reloj de animación se detenía y reanudaba sin cerrar el probador. La configuración instrumentada desactiva UMP y anuncios de apertura. No se verificó un anuncio servido ni la aparición de un formulario real de privacidad.

## Escritorio real

[Vídeo de bebé](BABY.mp4) · [Vídeo de adulta](ADULT.mp4) · [Fotogramas de bebé](timeline-BABY.csv) · [Fotogramas de adulta](timeline-ADULT.csv)

![Marcha, giro, cuidados y juego con el ovillo](escritorio.jpg)

Se comprobó la ventana de tipo TYPE_APPLICATION_OVERLAY con el lanzador en primer plano. La prueba activa las rutinas reales de marcha, giro y seis cuidados. La captura recompone las vistas de la app sobre fondo neutro con sus posiciones horizontales y sigue la altura de Ginger. No incluye el fondo ni los iconos personales. El muestreo ronda 12 imágenes por segundo y no mide la fluidez de pantalla.

El ovillo ocupaba gran parte de la cara cuando Ginger aterrizaba encima. Ahora rueda más bajo y se dibuja al 72 % de su tamaño anterior, con la misma ventana táctil. El escritorio reserva espacio para que aterrice a un lado y pueda invertir el recorrido cerca de los bordes. El ajuste también se aplica al aspecto original. El juego admite cruces breves en movimiento.

## Memoria en el lanzador

Se hicieron tres pasadas por edad y aspecto, alternando el orden en la segunda. Cada muestra se registra en una vista visible y acelerada, sin grabar vídeo, tras 1,5 s de actividad, una solicitud de recolección y otros 600 ms. Se detiene el servicio entre muestras. Son medianas en MiB de una sesión breve de escritorio sin cuidados activos.

| Edad y aspecto | Imágenes medidas | PSS del proceso | Heap nativo asignado | summary.graphics |
|---|---:|---:|---:|---:|
| Bebé original | 11,25 | 148,83 | 44,11 | 2,74 |
| Bebé Coquette | 5,43 | 141,96 | 35,00 | 3,66 |
| Adulta original | 13,50 | 153,05 | 45,79 | 3,28 |
| Adulta Coquette | 6,09 | 145,03 | 36,14 | 3,55 |

[Medidas por pasada](escritorio.csv) · [Cachés de gfxinfo](texturas.txt). En original se midió el atlas de movimiento. En Coquette se sumaron las celdas únicas, las caras y el retrato. La columna care_kib queda en cero por el alcance del ensayo, sin cuantificar cuidados. En cada bloque de gfxinfo, la primera línea de textura corresponde a Image y la segunda a Scratch. Image registró entre 450 y 675 KiB en Coquette durante estas muestras. No representa el máximo de todas las poses. El contador global summary.graphics aumentó ligeramente con Coquette. Los contadores se solapan y no se suman.

## Comprobaciones y alcance

- [Compilación y pruebas](pruebas.txt). Se generaron los APK debug y AndroidTest, se compiló Kotlin de release y se combinaron sus recursos. Las 734 pruebas JVM debug pasaron sin omisiones. El nuevo ensayo de aterrizaje simula 600 recorridos en 15 posiciones, 20 semillas y las dos edades.
- En la [prueba de integración](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/GingerCoquetteIntegrationTest.kt) se compara cada celda original del probador con su región de Inicio. Se exige igualdad de píxeles de origen y de encuadre. Una primera comparación estricta de la salida filtrada a 360 × 360 falló en el paso 4 de bebé. La comprobación final separa la igualdad exacta del origen y la cámara del error de interpolación. La suma absoluta de las diferencias entre canales premultiplicados debe quedar como máximo en el 0,1 % de la suma de referencia.
- El [recorrido de tienda](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/ExplorerLiveTest.kt) y la [captura del escritorio](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/ExplorerLauncherCapture.kt) se repitieron por separado tras una interrupción del proceso de prueba. También se corrigió una carrera de captura que intentaba leer el ovillo antes de que su ventana tuviera tamaño. Las tomas finales registraron 520 muestras de bebé y 484 de adulta. Se comprobó que aparecen las poses 22 y 23 durante el giro y que el juguete tiene ventana propia.
- Las mediciones de escritorio en reposo son anteriores al último ajuste de las trayectorias del ovillo. Las capturas finales incluyen ese ajuste. No se midieron máximos durante los saltos ni consumo de batería. La regresión instrumentada es una selección de pruebas.

En las tandas de cierre pasaron **52 pruebas instrumentadas**. Fueron 47 de regresión, el probador con el servicio activo, la comparación de memoria en escritorio, la captura del lanzador, la compra con evolución y la recuperación en un proceso nuevo. Se retiraron los dos paquetes temporales del OnePlus y se verificó que se conservaban los paquetes habituales. No se publicó ninguna versión.
