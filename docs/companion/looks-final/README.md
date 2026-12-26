# Cinco conjuntos para PixelPals

La ronda añade un producto por mascota. El precio elegido es de 250 monedas por conjunto, igual que Patito y Bloop. El probador es gratuito. La compra cubre ambas etapas y el armario permite quitar o volver a equipar el conjunto.

| Mascota | Conjunto | Movimiento bebé / adulto | Cuidados bebé / adulto |
| --- | --- | --- | --- |
| Ángel | Mensajero Celestial | 16 / 16 | 24 / 24 |
| Diablillo | Pirata de Brasas | 10 / 10 | 24 / 24 |
| Yuki | Aviador Polar | 16 / 16 | 24 / 24 |
| Menta | Princesa del Rocío | 16 / 16 | 24 / 24 |
| Tela | Costurera | 40 / 43 | 24 / 24 |

## Evidencia del OnePlus

Las filas de las láminas siguen el orden de la tabla. El bebé aparece a la izquierda y el adulto a la derecha.

- [Probador y armario](probador.jpg) muestra la vista del diálogo antes de comprar y al volver a abrirlo tras la evolución.
- [Inicio](home.jpg) muestra el dibujo de HomeSceneView con una escena de prueba.
- [Escritorio](desktop.jpg) muestra el primer fotograma de cada actor de PetView en un lienzo fuera de pantalla. Se utilizó un fondo oscuro para revisar los bordes. No se concedió permiso de superposición a la copia temporal.
- [Cuidados](cuidados.jpg) contiene dos filas por mascota, primero bebé y luego adulto. Las columnas muestran comida, juego, caricias, limpieza, descanso y medicina. Se usó el renderizador compartido, sin la decoración personalizada del usuario.

## Comprobaciones

- [Resultados](pruebas.csv). Pasaron 25 pruebas JVM seleccionadas y 10 recorridos instrumentados en el OnePlus NE2213. La copia temporal recibió mascotas y monedas ficticias. Se comprobó saldo insuficiente, cancelación, compra, equipamiento, evolución, reapertura en un proceso nuevo, compra repetida sin coste y retirada y recuperación del conjunto.
- Se comprobó el dibujo y la detección de toques en 199 poses de movimiento. Para los seis cuidados se muestrearon 21 instantes por acción, etapa, mascota, superficie y modo de movimiento. Las pruebas verifican los índices y la ejecución del dibujo. Las láminas recogen instantes concretos.
- [Memoria de imágenes](bitmaps.csv). Inicio, el probador y el actor de escritorio compartieron la misma imagen de movimiento para cada combinación. El pico por lámina de movimiento fue 4.915.200 bytes en Tela adulta. En los cuidados de escritorio el máximo por ventana decodificada fue de 1.769.472 bytes en Diablillo adulto. Son asignaciones de bitmaps, no el consumo total del proceso ni de la GPU.
- Los 50 archivos de los conjuntos ocupan 4.200.095 bytes y su contenido comprimido en el APK ocupa 4.150.945 bytes. Los 439 fotogramas tienen un margen mínimo de tres píxeles para alfa superior a 20. Se cotejaron los 50 archivos del repositorio con ambos APK.
- Se actualizó la instalación debug habitual, versión 2.7.26-debug (61). El SHA-256 del APK instalado coincidió con el local. Se retiraron los dos paquetes temporales. No se probó el lanzador real, la batería ni una sesión prolongada en esta ronda.

## Reproducción

Desde la raíz, `node tools/looks_final/check.mjs` valida los recursos empaquetados con ImageMagick. `bash tools/looks_final/build.sh qa` prepara una copia aislada de prueba con las dependencias disponibles en la caché local. Solo esa copia utiliza ViewPager2 1.1.0-beta02 para resolver las dependencias instrumentadas sin conexión. `bash tools/looks_final/jvm.sh` ejecuta la selección JVM. `bash tools/looks_final/build.sh debug` construye la debug habitual con sus dependencias originales.

En una instalación temporal nueva, el test `com.pixelpals.app.feature.store.AtlasOutfitTest` requiere el argumento de instrumentación `pet` con el nombre de la especie en mayúsculas. Se ejecuta primero `buyAndGrow` y luego `reopen` en procesos distintos con los mismos datos. La protección por identificador limita estas operaciones a `com.pixelpals.app.backupqalooks8`.

Los recursos finales están en `app/src/main/assets/looks`. Para futuras revisiones artísticas, `tools/looks_final/references.sh` prepara las referencias originales. Las veinte hojas ilustradas de esta sesión son intermedios locales en `build/looks-final/raw`. El comando `node tools/looks_final/pack.mjs` requiere esas hojas para volver a empaquetar los conjuntos. La app y el validador funcionan directamente con los WebP y JSON finales.

## Alcance del catálogo

En la rama feat/extras-bloop, PetLook ya ofrecía Patito y Bloop. Con los cinco añadidos hay siete conjuntos comprables. Los recursos de retrato de Corgi, Ginger, Lumi, Moki y Taro que hay en esta rama no incluyen sus animaciones ni sus productos en PetLook. No se fusionaron otras ramas.
