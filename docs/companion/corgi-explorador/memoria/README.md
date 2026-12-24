# Memoria gráfica de Corgi Explorador

Seguimiento de la [fase 7](../fase7/README.md) en un OnePlus NE2213 con Android 16 conectado por USB. Se usó una instalación debug aislada con permiso de superposición. La app habitual quedó al margen de la prueba.

## Qué se mantiene en memoria

- Antes se mantenían dos hojas RGBA de 6 MiB mientras Corgi llevaba el conjunto, incluso con los cuidados cerrados.
- Ahora Inicio y escritorio comparten 23 imágenes de movimiento de 256 × 256 sin la celda vacía. Se reconstruyen por filas fuera del dibujo. Android puede subir las poses a la GPU conforme se muestran. La máscara táctil, la animación corporal y el probador usan las mismas poses.
- Inicio añade solo cuatro poses de descanso y despertar en una fila de 1 MiB. El escritorio mantiene únicamente las poses de movimiento. El panel de cuidados pide su hoja completa al abrirse y suelta la referencia al cerrarse. La caché compartida guarda referencias débiles y el sistema decide cuándo recuperar la memoria.
- La validación del conjunto antes de gastar monedas se conserva. Una vez comprobado el paquete de esa edad en el proceso, los cambios de armario evitan repetir la decodificación completa. Se mantienen los archivos de arte y su resolución.

Los mapas de bits de movimiento, descanso y cuidados retenidos por las vistas con el panel cerrado pasan de **12 a 6,75 MiB en Inicio** y de **12 a 5,75 MiB en escritorio** para ambas edades. Se cuenta cada asignación una vez. No se incluyen el retrato, el fondo, otras vistas ni las asignaciones temporales.

## Medición comparativa

[Las 24 muestras](memoria.csv) corresponden a tres pasadas por edad, superficie y versión. Se alternaron bebé y adulto en el mismo teléfono, primero con la optimización y después con la compilación anterior. Se volvió a instalar la compilación optimizada para las pruebas funcionales. Se usaron Inicio en la actividad principal y la ventana real del servicio sobre el lanzador. Se esperaron 1,5 s, se solicitó recolección y se esperaron otros 600 ms. Son medianas en reposo, sin medir el pico al cargar ni el consumo tras recorrer todas las poses.

| Edad y vista | Texturas de imagen HWUI, MB | Cambio | Texturas temporales, MB | PSS del proceso, MiB | Heap nativo, MiB | summary.graphics, MiB |
|---|---:|---:|---:|---:|---:|---:|
| Bebé en Inicio | 9,14 → 3,39 | −62,9 % | 5 → 6 | 175,96 → 162,68 | 69,81 → 52,47 | 3,19 → 3,80 |
| Adulto en Inicio | 9,39 → 3,89 | −58,6 % | 4 → 4,50 | 182,18 → 163,47 | 69,84 → 53,00 | 9,29 → 3,39 |
| Bebé en escritorio | 6,62 → 2,06 | −68,9 % | 7,02 → 6,33 | 149,88 → 146,24 | 44,20 → 37,31 | 2,59 → 2,77 |
| Adulto en escritorio | 6,62 → 2,56 | −61,3 % | 6,77 → 6,33 | 156,34 → 146,98 | 44,03 → 38,09 | 8,40 → 2,78 |

Los porcentajes se refieren a la caché de imágenes del proceso que informa Android en `dumpsys gfxinfo`, bajo `GPU Caches / Image / Texture`. Las texturas temporales de `Scratch` crecieron en Inicio. El contador de memoria gráfica atribuido al proceso por `Debug.MemoryInfo` aumentó en bebé y bajó en adulto. Estas mediciones tienen alcances diferentes, no se suman ni permiten inferir el ahorro total de GPU. La memoria proporcional del proceso (PSS) y la memoria nativa bajaron en los cuatro casos.

## Validación visual y funcional

[Inicio y cuidados](inicio.jpg) · [Escritorio con y sin el conjunto](escritorio.png) · [Vídeo del bebé](bebe.mp4) · [Vídeo del adulto](adulto.mp4)

Se abrieron y cerraron los cuidados tres veces por edad, comprobando la carga y la liberación de la referencia. La captura inicial de prueba dibujaba la escena con el tamaño de toda la pantalla y dejaba a Corgi fuera del panel. La captura corregida de la ventana mediante PixelCopy muestra a Corgi en ambas edades. Los vídeos reconstruyen solo las ventanas de la mascota y su pelota sobre fondo neutro. El controlador real ejecutó marcha, giro, olfateo, mirada, caricias, juego, comida, limpieza, descanso y medicina. Se comprobaron 518 muestras de bebé y 515 de adulto con la mascota visible.

Pasaron 730 pruebas JVM debug, cuatro de integración y tres de cuidados de escritorio en el OnePlus. Se comprobó que la fila de descanso coincide píxel a píxel con las cuatro poses del atlas. También se verificaron el arrastre y el cierre de la nube con los dos aspectos. Las [ocho muestras de seis segundos](fluidez.csv) son una comprobación breve de funcionamiento. Hubo fotogramas fuera de plazo. No se repitió la prueba larga de rendimiento de la fase 7 ni toda la batería instrumentada.

## Armario

En el [recorrido de 20 cambios por edad](armario.csv) se compararon los aspectos 20 veces y se quitó o equipó el conjunto otras 20 veces. La mediana por cambio real fue de 217 ms en bebé y 192 ms en adulto. Se esperó a que la selección se guardara y se sustituyera la ventana oculta del servicio. El conjunto ya estaba comprado en la copia de prueba.

Se amplió el recorrido a 80 cambios reales por edad. La primera pasada terminó sin fallos funcionales pero perdió parte del desglose de texturas. Se repitió completa con el registro activo. Los [18 puntos de control](estabilidad.csv) de la repetición se tomaron cada diez cambios con Explorador equipado, después de solicitar recolección y esperar 450 ms.

| Edad | Texturas de imagen al inicio, cambio 40 y cambio 80 | Heap nativo inicial y final | PSS inicial y final | Gráficos inicial, máximo muestreado y final |
|---|---:|---:|---:|---:|
| Bebé | 7,48 → 7,48 → 0,47 MB | 43,03 → 41,38 MiB | 149,03 → 154,08 MiB | 2,38 → 6,50 → 5,85 MiB |
| Adulto | 8,04 → 8,04 → 1,03 MB | 44,98 → 43,64 MiB | 157,06 → 158,02 MiB | 4,45 → 5,25 → 4,59 MiB |

La caché de imágenes del probador no creció al alternar y liberó entradas en las últimas muestras. El contador gráfico del bebé alcanzó su máximo en el cambio 50 y luego bajó, aunque terminó por encima del inicio. No se observó acumulación de una hoja por cambio. Este recorrido no descarta fugas a más largo plazo.

## Reproducción y alcance

- Para comparar versiones se usó `ExplorerLiveTest#retainedArtwork` con `launcher=true` y `profile=before` o `profile=after`. El perfil posterior comprueba también los límites exactos en bytes. La referencia se midió sobre el APK previo con la sonda compatible.
- Para repetir el armario prolongado se usa `ExplorerLiveTest#shop` con `launcher=true` y `wardrobeStress=true`. Para los vídeos se omite el último argumento. Se usaron también `ExplorerLiveTest#openAndReleaseCare` y `LauncherContinuityTest#explorerOnLauncher` con `seconds=6` en la prueba de continuidad.
- Estas pruebas requieren el paquete desechable autorizado mediante `disposablePackage`. Se desinstalaron tanto la copia temporal como su instrumentación al terminar. [Resultados de compilación y pruebas](verificacion.txt).
