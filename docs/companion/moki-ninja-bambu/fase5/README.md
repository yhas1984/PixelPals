# Moki Ninja de Bambú · Fase 5

[Pruebas](pruebas.txt) · [Memoria](memory.csv) · [Dibujo acelerado](hardware.csv) · [Caza](caza.jpg) · [Cuidados](cuidados.jpg)

Con Moki seleccionado en una compilación debug, Inicio ofrece **DEBUG · Moki Ninja de Bambú** junto al cambio de etapa. Se puede activar o desactivar con la escena cargada y los cuidados cerrados. El cambio conserva el controlador de movimiento, actualiza el retrato y solicita recargar el escritorio. La preferencia de prueba es independiente del inventario y se conserva al crecer. La tienda y el armario quedan para la fase 6.

![Prueba en el OnePlus. Arriba bebé y abajo adulto. A la izquierda está el terrario, a la derecha la captura de escritorio y el detalle ampliado.](resumen.jpg)

## Qué se comprobó en el OnePlus NE2213

Se usaron una app debug aislada y su instrumentación por USB. Se retiraron ambas al terminar. Las vistas de Inicio y escritorio dibujaron fuera de pantalla. El ensayo acelerado usó HomeSceneView con el terrario, PetView en un área del tamaño de la ventana táctil y una ampliación de la pose de juego a escala de inspección. La ampliación usa el mismo tamaño de celda para ver la lengua en ambas edades. En las vistas se mantiene el factor de crecimiento 0,72 del bebé.

| Escena | Bebé | Adulto |
| --- | --- | --- |
| Inicio | [Habitación](home-baby.png) | [Habitación](home-adult.png) |
| Uso del terrario y caza de escritorio | [HWUI](hunt14-baby.png) | [HWUI](hunt14-adult.png) |
| Giro, camuflaje y lengua | [Secuencia](sequence-baby.png) | [Secuencia](sequence-adult.png) |
| Escritorio | [Poses](desktop-baby.png) | [Poses](desktop-adult.png) |
| Trepada en las cuatro orientaciones | [Esquinas](corner-baby.png) | [Esquinas](corner-adult.png) |
| Sueño programado y despertar | [Descanso](sleep-baby.png) | [Descanso](sleep-adult.png) |
| Seis cuidados en ambas vistas | [Cuidados](care-baby.png) | [Cuidados](care-adult.png) |
| Evolución | [Antes](evolution-baby.png) | [Después](evolution-adult.png) |

- La pose M13 del traje apunta a la derecha de origen. Se conserva el espejo adicional solo en el arte original. Las cuatro poses de caza usan el mismo suelo y el insecto sigue el desplazamiento de la punta en M14. Se comprobó el color en el contacto. La visita al terrario llegó a la fase de acción y terminó con el regreso de Moki.
- El giro de Inicio usa G1–G2–G3 y el regreso invertido. La trepada respeta la inclinación dibujada. Los desplazamientos de esquina se aplican también a la máscara táctil. Las pruebas comprueban que la silueta no toca los bordes de la ventana y que se reconoce al menos el 97 % de las muestras opacas.
- El camuflaje entra durante una pausa de observación en Inicio y en la pausa inferior antes de caminar en el escritorio. Se omite con movimiento reducido y cede ante el descanso. En la primera comprobación de accesibilidad se comparó la pose estática con el instante 0,6 s del clip de observación. Se corrigió el ensayo para comparar con la primera pose y se repitió la clase completa.
- Los cuidados usan los anclajes del traje. La mosca se acerca por debajo del ojo y se retira al recoger la lengua. Se preservan los objetos 3D y el mobiliario elegido. La mano, la esponja y la cuchara usan la zona central de sus iconos para evitar que el margen transparente reduzca su tamaño visible. La hoja de juego se apoya en el suelo.
- El juego de escritorio carga C4, C8, C9 y C11. El descanso añade C12 a C16–C19 para despertar. Los píxeles de las celdas compactas coinciden con la hoja completa. Tras el filtrado se exige un error medio inferior a 0,01 niveles por canal sobre 255. El [registro](diferencias.txt) indica las muestras con diferencias, el número de píxeles y la distancia absoluta RGBA.
- Se comprobó que al retirar el traje vuelven los mismos píxeles de Inicio y escritorio. Las copias de la evolución se liberaron sin afectar a los dibujos del personaje.

## Peso y memoria

Los 96 WebP y su manifiesto coinciden con el [paquete de la fase 4](../fase4/README.md). Ocupan 1.324.060 bytes y añaden 1.312.689 bytes de contenido comprimido al APK de prueba, sin cabeceras ZIP. Se verificó su ausencia en los recursos combinados de release.

| Imágenes retenidas por edad activa | MiB |
| --- | ---: |
| 20 poses de movimiento y retrato compartidos | 2,88 |
| Tres poses de giro y cuatro de descanso adicionales | 0,98 |
| Total de Inicio y escritorio | **3,86** |
| Panel de seis cuidados, adicional | 3,38 |
| Una acción de escritorio, adicional | 0,56 |
| Descanso con recuperación de escritorio, adicional | 0,70 |

El [lector](../../../../app/src/main/java/com/pixelpals/app/core/visuals/MokiNinja.kt) reconstruye celdas de 192 px legibles por CPU para el dibujo y la máscara táctil. El coste de las 27 poses y el retrato es mayor que el de las ocho texturas de marcha y observación medidas por separado en la fase 4. Las dos vistas comparten imágenes por edad. El descanso programado reutiliza los dibujos de Inicio. La tabla suma allocationByteCount de bitmaps distintos y excluye fondos, mobiliario, máscaras, copias temporales y recursos internos de Android.

Tras dos recorridos de los cuidados con recolección de memoria solicitada, el PSS del proceso pasó de 119.013 a 118.537 KiB en bebé y de 119.193 a 118.644 KiB en adulto. El máximo muestreado de summary.graphics en la prueba acelerada fue de 3.528 KiB. Este contador del proceso puede omitir texturas. La sesión corta no permite descartar fugas a largo plazo.

## Alcance

Se ejecutaron 737 pruebas JVM debug, nueve [pruebas instrumentadas de integración](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/MokiNinjaIntegrationTest.kt) y cuatro de regresión de descanso reducido, transparencia y mobiliario. Quedan pendientes el recorrido manual del interruptor en la interfaz completa, la superposición en el lanzador real y la prueba prolongada con tienda y armario. La instalación habitual del teléfono se conservó.
