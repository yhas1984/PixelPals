# Moki Ninja de Bambú · Fase 4

[Comparación en el OnePlus, 23,34 s](comparativa.mp4) · [Esquinas y captura junto a la pared](contactos.jpg) · [Registro de Android](instrument.log) · [Manifiesto](pack/manifest.json)

![Extensión de la lengua sobre fondo oscuro y claro](lengua.png)

El vídeo compara el PNG de origen con el WebP reconstruido en cada edad. Se igualó la celda para poder localizar diferencias. La [lámina de contacto](contactos.jpg) sí aplica el factor 0,72 al bebé. En cada cuadro el bebé está a la izquierda y el adulto a la derecha. La segunda fila invierte el sentido de la primera.

## Peso

Los [cuatro atlas de la fase 3](../fase3/README.md) suman 6.087.992 bytes. El paquete contiene 1.305.642 bytes de WebP y 18.418 de manifiesto, **1.324.060 bytes en total**. Ocupa un 78,3 % menos e incluye también los giros de la fase 2 y los retratos. Es una comparación de recursos antes de empaquetar en Android. En la comparación con el mismo inventario de 96 texturas, el WebP sin pérdida a resolución original ocupa 4.460.666 bytes sin manifiesto.

| Contenido por edad | Lado lógico en la textura | Calidad WebP |
| --- | ---: | ---: |
| M0–M3, M12, M13 y M16 | 288 px | 90 |
| M4–M11, M17–M19 y G1–G3 | 240 px | 85 |
| M14 y M15, extensión y recogida de lengua | 384 px | 95 |
| C0–C23, incluidos los cuatro pasos de descanso | 256 px | 90 |
| P0, retrato centrado | 128 px | 95 |

[Perfiles comparados](profiles.csv) · [Dimensiones, tamaños y error por textura](metrics.csv)

El codificador quita el área transparente exterior salvo dos píxeles de margen y conserva el alfa de la referencia a la resolución seleccionada. El retrato conserva su lienzo cuadrado. El color utiliza compresión con pérdida. Los valores de PSNR por perfil comparan con el PNG de **esa resolución**. La comparación en pantalla sí incluye el cambio de tamaño.

## Memoria en el OnePlus NE2213

Se ejecutaron ocho instrumentaciones fuera de pantalla en una instalación temporal. Los tamaños de la tabla suman allocationByteCount de las imágenes distintas de cada conjunto. La referencia carga las dos hojas PNG completas de una edad en ARGB_8888. Las demás filas usan Bitmap.Config.HARDWARE. El lector conserva referencias débiles y los consumidores mantienen las poses activas. Dos solicitudes simultáneas de las ocho poses de observación y marcha comparten los mismos objetos en la prueba.

| Conjunto medido | Bebé, MiB | Adulto, MiB |
| --- | ---: | ---: |
| Dos hojas completas de la fase 3 | 17,25 | 17,25 |
| Observación y marcha compartidas | 1,17 | 1,03 |
| Con giro de Inicio | 1,51 | 1,32 |
| Con esquina | 1,76 | 1,54 |
| Con camuflaje | 1,33 | 1,19 |
| Con captura | 1,95 | 1,62 |
| Con un cuidado, máximo de seis | 1,94 | 1,63 |
| Descanso solo | 0,55 | 0,52 |
| Las 48 texturas de la edad, carga forzada | 7,23 | 6,46 |

[Hojas bebé](sheets-bebe.csv) · [Hojas adulto](sheets-adulto.csv) · [Hardware bebé](hardware-bebe.csv) · [Hardware adulto](hardware-adulto.csv) · [Software bebé](software-bebe.csv) · [Software adulto](software-adulto.csv)

La mediana de PSS del proceso en las cuatro rondas posteriores a la primera fue de 59,75 y 56,84 MiB con hojas, y de 30,65 y 28,09 MiB con las ocho poses en hardware. Android puede conservar recursos fuera de las referencias activas. Estos datos no permiten inferir el pico transitorio de GPU ni el consumo total de PixelPals. Cada uno de los cuatro ensayos del lector hizo 24 cargas alternando edades y cuidados. La primera carga compartida en hardware tardó 39,62 y 37,45 ms. Conviene preparar los grupos fuera del hilo de dibujo.

## Validación visual y ajustes

- Los [67 paneles con imágenes en software](sequence.csv) y los [67 con imágenes en hardware](hardware.csv) se dibujaron con HWUI. Sus huellas coinciden por pares. Se revisaron las dos filas de fondos, los giros y las poses de cuidado. No se aprecian rellenos blancos en la espiral ni cortes en la bufanda, los dedos o la lengua. La comparación en pantalla frente al PNG original dio 38,30 dB en bebé y 39,24 dB en adulto.
- En las [96 reconstrucciones](pixels.csv) hubo cero diferencias de alfa frente a las referencias de cada resolución. Se comprobaron los 40 anclajes de cuidados y el color de la punta en M14. El juego conserva C4, C8, C9 y C11. Las poses C5–C7 se muestran aparte en la galería.
- El pivote de cada pose se calcula antes de recortar. M8–M11 mantienen además el apoyo lateral para evitar una segunda rotación y que la cola baje del suelo. En la prueba con MokiHunt y MokiInsect se reservó un 7 % de celda entre la punta de la lengua y la pared. M13 mira hacia la presa sin el espejo adicional del atuendo base. Se invierte la escena completa para cazar a la izquierda.
- El vídeo se montó en el ordenador a partir de las capturas del teléfono. La captura se ralentizó para inspeccionar la punta y los cuidados se muestran por índice. El móvil ejecutó la prueba sin abrir ventanas, sin permisos de superposición y sin modificar la partida. Se retiró el paquete temporal al terminar.

## Pendiente de integración

El [lector](../../../../tools/moki_ninja/fase4/NinjaPack.kt) y el [ensayo](../../../../tools/moki_ninja/fase4/PackReview.kt) son de prueba. En la fase 5 hay que conectar los recursos a Inicio y escritorio, condicionar el espejo de M13 en [HomeLocomotion](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt#L717) y [MokiBehavior](../../../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/MokiBehavior.kt#L58), aplicar los anclajes con los objetos reales y probar evolución y ventanas táctiles. La prueba activa directamente la secuencia de camuflaje. Queda por resolver su entrada autónoma en [MokiMotionController](../../../../app/src/main/java/com/pixelpals/app/core/motion/MokiMotionController.kt#L120).

## Repetición

La comprobación local de los archivos guardados se ejecuta con `node tools/moki_ninja/fase4/check.mjs`. Para regenerar los perfiles y repetir en un teléfono de pruebas se necesitan ImageMagick, g++ con C++20, libpng, libwebp, Node, Android 35, build-tools 36.0.0, Kotlin de Gradle 8.13, JDK 17, ADB y FFmpeg. Desde la raíz, con ANDROID_SERIAL definido, se puede ejecutar lo siguiente.

```bash
set -euo pipefail
t=tools/moki_ninja/fase4
b=build/moki-ninja-bambu/fase4
bash "$t/encode.sh" "$b"
node "$t/package.mjs" "$b"
bash "$t/build.sh"
bash "$t/device.sh" "$ANDROID_SERIAL"
bash "$t/export.sh"
node "$t/check.mjs"
```

El ensayo reutiliza el [codificador de texturas](../../../../tools/lumi_astral/fase4/encode.cpp). Se detiene si el paquete temporal ya existe. Las mediciones de tiempo, asignaciones y PSS pueden cambiar entre ejecuciones y dispositivos.
