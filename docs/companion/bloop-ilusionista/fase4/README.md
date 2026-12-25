# Bloop Ilusionista · Fase 4

[Comparación con fase 3](oneplus/ajustes.png) · [Cuidados en vídeo](oneplus/cuidados.mp4) · [Magia en vídeo](oneplus/magia.mp4) · [Captura acelerada](oneplus/hardware.png) · [Pruebas](oneplus/tests.log)

Paquete de arte y prototipo Android aislado. La aplicación habitual conserva sus recursos y su selección de vestuario. Las rutas de esta prueba se resuelven en la copia temporal. La integración con el selector de looks queda para la fase 5.

## Peso del paquete

| Etapa | Movimiento, 12 poses | Cuidados, 24 poses | Imágenes | Con JSON |
|---|---|---|---:|---:|
| [Bebé](pack/bebe/) | 704 × 528 | 640 × 960 | 272.950 B | 278.324 B |
| [Adulto](pack/adulto/) | 768 × 576 | 832 × 1.248 | 325.784 B | 331.268 B |

Los cuatro PNG de [movimiento](../fase2/) y [cuidados](../fase3/) suman 4.902.511 B. Los cuatro WebP suman 598.734 B, un 87,79 % menos por el recorte, el cambio de resolución y la codificación. Con los cuatro JSON son 609.592 B. La variación de tamaño del APK de distribución se tendrá que medir al integrarlo.

El movimiento descarta 16 px transparentes por lado en bebé y 32 en adulto antes de reducir. La cámara compensa el recorte, conserva el centro de vuelo y mantiene el apoyo de la nube en el equivalente a y = 320 de la celda original de 384. Los cuidados mantienen los anclajes normalizados por pose. Se ajustó la altura de la comida del adulto y la trayectoria de la estrella del juguete según la posición de cada mano.

La [comparativa de tamaños](peso.csv) incluye calidades 84, 90 y 94. Se eligió 90. Frente a 84 mejora el detalle medido y subir a 94 cuesta 76.828 B más para una ganancia inferior a 0,38 dB en cada hoja. [PSNR](calidad.csv) frente al PNG ya redimensionado, sobre fondo oscuro y crema. La comprobación de alfa exige igualdad byte a byte frente a ese PNG en los tres niveles.

## Memoria en el OnePlus

Las [asignaciones de Android](oneplus/memory.csv) se midieron con `Bitmap.allocationByteCount` en ARGB_8888. El [resumen](oneplus/ahorro.csv) suma los mapas de bits necesarios en cada escenario, contando cada imagen compartida una vez. No incluye cachés auxiliares, máscaras, subidas de textura, picos de decodificación ni la memoria total del proceso o de la GPU.

| Escenario | Fase 3 | Bebé | Adulto |
|---|---:|---:|---:|
| Inicio con descanso programado | 10,50 MiB | 1,42 MiB | 1,69 MiB |
| Escritorio de 160 px iniciado solo | 0,78 MiB | 0,75 MiB | 0,75 MiB |
| Escritorio de 240 px | 1,76 MiB | 1,42 MiB | 1,69 MiB |
| Inicio y escritorio de 240 px simultáneos | 12,26 MiB | 1,42 MiB | 1,69 MiB |
| Solo hoja del panel de cuidados | 6,00 MiB | 2,34 MiB | 3,96 MiB |
| Escritorio de 240 px con comida | 7,76 MiB | 1,81 MiB | 2,35 MiB |
| Escritorio de 240 px con descanso | 7,76 MiB | 2,20 MiB | 3,01 MiB |

La referencia reproduce en la APK instrumentada los ocho PNG de 768 px de fase 3, el muestreo de Inicio a 384 px, el escalado del escritorio y la hoja completa de cuidados de 24 × 256² px que Inicio cargaba para dormir. La hoja original de doce poses solo sirve para comparar siluetas.

- Inicio reutiliza las poses 10, 7 y 11 de movimiento para el [descanso](oneplus/nube.png). El escritorio de 240 px usa el mismo objeto. Se comprueba que sigue siendo válido al destruir el comportamiento del escritorio.
- Al iniciar el [escritorio pequeño](oneplus/compacto.png) sin hoja completa en memoria se decodifican celdas de 128 px para un sprite de 160. Las máscaras distinguen las resoluciones. Si Inicio se abre después, ambas resoluciones pueden coexistir mientras el escritorio conserve la pequeña. La caché solo guarda referencias débiles.
- El escritorio lee la fila de cuatro poses de cada cuidado. El descanso requiere dos filas por la recuperación. Se comparó cada región con la hoja completa, con alfa idéntico y diferencia por canal ponderada por alfa de hasta 2 sobre 255. Si falla la decodificación regional, se conserva la alternativa de cargar la hoja completa.

## Validación visual en el OnePlus NE2213

![Comida, juego y descanso. Bebé arriba, adulto abajo](oneplus/previa.png)

- Pasaron las [ocho pruebas dirigidas](oneplus/tests.log). Se revisaron las capturas aceleradas por hardware con PixelCopy, las vistas de Inicio, el dibujo de escritorio en ventanas de prueba y fotogramas de ambos vídeos. La cuadrícula de hardware usa celdas iguales para revisar detalle. Los tamaños relativos se ven en los paneles de juego.
- [1.056 muestras de cuidados](oneplus/samples.csv) y [824 de magia](oneplus/flight.csv) sin píxeles de alfa ≥ 32 en el perímetro. Las 26 muestras a opacidad cero quedaron vacías con ese umbral. La secuencia de celdas y tiempos de los cuidados coincide con fase 3. Se comprobó el modo reducido.
- [36 recorridos](oneplus/sizes.csv) con una finalización por acción. Incluyen contacto manual simulado en el panel y cuidados automáticos con sprites de 160 y 320 px en escritorio. [Ventanas](oneplus/ventanas.png) · [Escritorio de 240 px](oneplus/desktop.png) · [Inicio](oneplus/home.png).
- [Zona táctil](oneplus/touch.csv). La intersección sobre la unión de las máscaras de las 24 poses completas con sus originales fue como mínimo 97,61 %. El extremo inferior se desplazó como máximo 1 px en coordenadas de origen. Se contrastó la máscara con el alfa decodificado en las dos resoluciones, incluyendo el tamaño pequeño.
- [Emociones](oneplus/emociones.png) · [Farol](oneplus/farol.png) · [Juguetes](oneplus/juguetes.png) · [Hogar](oneplus/hogar.jpg). El ensayo incluye el paso de emociones entre superficies, visitas al farol, interrupciones y preferencias aprendidas.
- Hubo cortes de ADB. La ejecución final se completó en el teléfono. Durante la extracción faltó la última imagen del farol del bebé, recuperada repitiendo [ese caso](oneplus/farol.log) con la misma APK. Se verificaron los bloques PNG y sus CRC en las 1.900 capturas antes del montaje. Se retiraron los paquetes temporales de aplicación e instrumentación.

Quedan para la integración la selección del look y su persistencia, la convivencia del servicio sobre el lanzador real, la evolución y los picos de memoria al alternar edades y superficies. El ensayo usa una copia aislada con el look forzado. El uso del lector de regiones se extiende a Bloop en esa copia sin activar las reglas de posición de Patito.

## Reproducción

Desde la raíz, con una carpeta de ensayo nueva, JDK 17, Gradle 8.13, Android SDK, Node 22, rsync, ImageMagick 7 y FFmpeg. La preparación usa la caché local, limita la compilación instrumentada a las clases necesarias, omite Room Testing y UI Automator ausentes y resuelve ViewPager2 1.1.0-beta02 en la copia. La batería instrumentada completa queda fuera de este ensayo.

```sh
t=tools/bloop_ilusionista/fase4
bash "$t/prepare.sh"
bash "$t/encode.sh"
bash "$t/quality.sh"
bash "$t/stage.sh"
bash "$t/build.sh"
bash "$t/oneplus.sh"
bash "$t/proof.sh"
```

[Montaje aislado](../../../../tools/bloop_ilusionista/fase4/stage.mjs) · [Decodificación compartida](../../../../tools/bloop_ilusionista/fase4/BloopSheet.kt) · [Mediciones](../../../../tools/bloop_ilusionista/fase4/IllusionMemoryTest.kt) · [Ensayos de dibujo](../../../../tools/bloop_ilusionista/fase4/IlusionistaReviewTest.kt). La imagen de comparación histórica requiere las capturas locales de fase 3.
