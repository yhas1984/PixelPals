# Patito Marinero · Fase 4

[Comparación en vídeo](oneplus/cuidados.mp4) · [Cuidados y detalles](oneplus/detail.png) · [Estanque](oneplus/estanque.png) · [Mobiliario](oneplus/hogar.jpg) · [Emociones](oneplus/emociones.png) · [Distintos tamaños](oneplus/sizes.png)

La copia de ensayo usa los bancos de [bebé](pack/bebe/) y [adulto](pack/adulto/). Se mantuvieron las 80 poses y la secuencia temporal de la fase 3. La aplicación habitual conserva sus recursos. La integración equipable queda para la fase 5.

## Peso

| Etapa | PNG de fase 3 | WebP de fase 4 | Lado de celda |
|---|---:|---:|---:|
| Bebé | 3.002.103 B | 463.686 B | 192 px |
| Adulto | 2.129.478 B | 477.812 B | 224 px |
| Total de imágenes | 5.131.581 B | 941.498 B | |

Reducción del 81,65 % en los cuatro archivos de imagen. El paquete con sus cuatro manifiestos suma 953.097 B. Estas cifras excluyen material de pruebas y fuentes artísticas. No se ha medido el aumento de descarga de una versión de Play.

Se compararon [calidades 84, 90 y 94](peso.csv) sobre el mismo reescalado. Se eligió 90 por el detalle de las plumas, el ancla y las dos líneas del cuello. El color tiene compresión con pérdida. Se verificó que el canal alfa de cada WebP coincide con el PNG al mismo tamaño. El cambio de resolución modifica ligeramente la silueta respecto a la celda original de 256 px. Se ajustaron los pivotes al tamaño físico y se conservaron los contactos normalizados. Se acercó el cuenco al pico y se elevó ligeramente el borde manteniendo el cuenco quieto durante la comida.

## Memoria de imágenes en el OnePlus NE2213

Se midió `Bitmap.allocationByteCount` en Android con imágenes ARGB_8888. Las filas son situaciones independientes. La fila de Inicio suma los dos bitmaps retenidos por movimiento y descanso. Las filas de cuidados indican únicamente el bitmap adicional de la acción o panel.

| Recurso | Fase 3 en ambas edades | Bebé | Adulto |
|---|---:|---:|---:|
| Movimiento | 4 MiB | 2,25 MiB | 3,06 MiB |
| Descanso programado de Inicio | 6 MiB | 0,42 MiB | 0,57 MiB |
| Inicio con movimiento y descanso | 10 MiB | 2,67 MiB | 3,64 MiB |
| Panel con seis cuidados | 6 MiB | 3,38 MiB | 4,59 MiB |
| Escritorio, un cuidado salvo descanso | 6 MiB | 0,56 MiB | 0,77 MiB |
| Escritorio, dormir y despertar | 6 MiB | 1,13 MiB | 1,53 MiB |

[Medidas en bytes](oneplus/memory.csv). Los PNG de referencia se decodificaron desde el APK de instrumentación. Los datos no incluyen la memoria de todo el proceso, los buffers temporales del decodificador, las texturas del controlador gráfico ni otras imágenes de la interfaz.

- Inicio lee únicamente C16–C18 para dormir. El panel de cuidados conserva la hoja completa para poder cambiar inmediatamente de acción.
- El escritorio abre cuatro poses contiguas al iniciar un cuidado. El descanso incluye C12–C19 porque el despertar recupera C12. El índice lógico sigue rigiendo tiempos y anclajes. Solo se desplaza el rectángulo de origen al dibujar.
- El decodificador regional se libera al terminar la lectura. Si la lectura devuelve un resultado vacío o falla por E/S, se intenta la ruta de hoja completa. Los recortes se comprobaron contra la decodificación completa, con alfa idéntico y tolerancia de hasta 2 niveles de color ponderado por opacidad.

## Verificación visual y funcional

[7 pruebas aprobadas](oneplus/tests.log). Se capturaron las 40 poses por edad mediante PixelCopy sobre un lienzo acelerado en una actividad temporal. [Bebé](oneplus/BABY-hardware.png) · [Adulto](oneplus/ADULT-hardware.png) · [Descanso programado](oneplus/rest.png)

- [1.056 muestras de cuidados](oneplus/samples.csv) con y sin movimiento reducido. La secuencia de tiempos y celdas coincide con la de fase 3. Ningún píxel de alfa ≥ 32 en el borde de los lienzos de ensayo. El vídeo de 24 s se montó con las 984 muestras de movimiento normal.
- [36 recorridos adicionales](oneplus/sizes.csv) con 80 pasos por recorrido. Se simularon los gestos manuales en el controlador de Inicio a 640 × 440 y cuidados automáticos en ventanas de escritorio de 200 y 400 px. Cada recorrido emitió una sola finalización. El ensayo principal incluye 300 px en escritorio.
- [Máscaras táctiles de movimiento](oneplus/touch.csv). Se compararon 32 máscaras con las originales remuestreadas al centro de cada píxel. Intersección sobre unión mínima de 98,31 %. Desplazamiento vertical máximo del borde inferior de 1 px en la cámara de 256 px.
- Se revisaron las capturas de las reacciones en ambas superficies, los [objetos](oneplus/objects.csv) y el [estanque](oneplus/signature.csv). La superposición se comprobó mediante las vistas y el renderizador de escritorio en el dispositivo. Queda pendiente la prueba sobre el lanzador real con el look equipado.

## Reproducción

Las [herramientas](../../../../tools/patito_marinero/fase4/) trabajan desde la raíz sobre una copia física aislada del proyecto en `build/patito-marinero/fase4/android`, con sufijo debug `.backupqamarino4`, fuentes actuales y la configuración local de pruebas sin secretos.

1. Ejecutar `bash tools/patito_marinero/fase4/encode.sh` con ImageMagick 7 y WebP. Ejecutar `bash tools/patito_marinero/fase4/stage.sh` con Node y patch. Este paso genera el paquete, prepara los PNG originales solo para instrumentación y aplica los ajustes de las fases 3 y 4 en la copia.
2. En la copia, compilar `:app:assembleDebug :app:assembleDebugAndroidTest` con Gradle 8.13. Con el OnePlus disponible, ejecutar `bash tools/patito_marinero/fase4/oneplus.sh` desde la raíz del repositorio. El script comprueba que el paquete esté libre, instala ambas APK de prueba, recupera los resultados y retira ambas APK.
3. Ejecutar `bash tools/patito_marinero/fase4/proof.sh` con ImageMagick y FFmpeg para reconstruir las láminas y el vídeo.

El prototipo utiliza manifiestos de ensayo que apuntan a los WebP. Se conservan los PNG de Patito base para los controles de disponibilidad existentes. Antes de integrar, resolver el manifiesto por etapa y look equipado, separar las claves de caché y limitar los ajustes de dibujo al traje. No aplicar los parches de ensayo directamente a la aplicación publicada.
