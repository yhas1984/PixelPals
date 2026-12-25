# Lumi Guardián Astral · Fase 5

[Paquete de origen](../fase4/README.md) · [Pruebas](pruebas.txt) · [Bitmaps y proceso](memory.csv) · [Dibujo acelerado](hardware.csv)

En una nueva compilación debug con Lumi seleccionado, el interruptor **DEBUG · Lumi Guardián Astral** aparece en Inicio junto al de etapa. Se puede cambiar fuera de los cuidados. El aspecto se mantiene al crecer y se puede desactivar para recuperar el original. La elección usa preferencias de prueba independientes del inventario y de las monedas. La tienda, el probador y el armario quedan para la fase 6.

![Bebé arriba y adulto abajo. A la izquierda está la visita al árbol. A la derecha, el escritorio con la estrella y el detalle de magia.](resumen.jpg)

## Revisión en OnePlus NE2213 con Android 16

Se ejecutó una copia aislada por USB. Las capturas aceleradas combinan la habitación de HomeSceneView con PetView en una ventana de dibujo del tamaño del escritorio y una ampliación de la pose de magia. La estrella se pudo atrapar mediante accesibilidad una vez por aparición. La visita al árbol alcanzó la fase de acción y terminó con el regreso de Lumi. Las otras capturas son de las vistas y dibujantes de Android en lienzos de software. La evolución usa las dos imágenes privadas de la escena sin modificar la partida.

| Escena | Bebé | Adulto |
|---|---|---|
| Inicio | [Habitación](home-baby.png) | [Habitación](home-adult.png) |
| Árbol luminoso, escritorio y magia | [HWUI](hardware-baby.png) | [HWUI](hardware-adult.png) |
| Escritorio | [Poses](desktop-baby.png) | [Poses](desktop-adult.png) |
| Giro, descanso y magia a escala de inspección | [Secuencia](sequence-baby.png) | [Secuencia](sequence-adult.png) |
| Descanso programado | [Entrada y salida](sleep-baby.png) | [Entrada y salida](sleep-adult.png) |
| Seis cuidados en Inicio y escritorio | [Cuidados](care-baby.png) | [Cuidados](care-adult.png) |
| Evolución | [Antes](evolution-baby.png) | [Después](evolution-adult.png) |

### Ajustes comprobados

- El giro mantiene su duración y reparte la transición entre cinco poses. El orbe queda oculto de frente. El halo usa los puntos del traje, incluido el desplazamiento de la cola articulada. El descanso conserva los apoyos a 1,6 y 3,2 segundos con dos poses intermedias. Se comprobó el despertar desde cada una a 30, 60 y 120 Hz simulados.
- El tamaño de bebé conserva el factor 0,76. Al quitar el traje se recuperaron los mismos píxeles de la habitación y de las cuatro poses de escritorio que antes de activarlo. El cambio conserva el controlador de movimiento.
- Se corrigió el recorte inferior de la cama adulta y se acercaron el cuenco y la cuchara al hocico. El primer intento de despertar en el escritorio omitía C10 y C1. La hoja compacta ahora incluye esas dos poses junto a las cuatro de sueño. Se comparó con la hoja completa al 82, 87, 92, 97 y 100 % del descanso.
- Las celdas compactas coinciden píxel por píxel con sus originales en la hoja completa. Tras el filtrado de Android se admite un error absoluto medio inferior a 0,01 niveles por canal sobre 255. El peor caso observado fue 0,00450 en la recuperación de medicina adulta. El [registro](diferencias.txt) indica los píxeles distintos y la suma de las diferencias absolutas RGBA solo en los casos con diferencias.

## Coste observado

Los 130 WebP y su manifiesto ocupan 2.079.747 bytes, idénticos al paquete de fase 4. Aportan 2.066.193 bytes de contenido comprimido al APK debug, sin cabeceras ZIP. Se verificó la ausencia del paquete en los recursos combinados de release.

| Asignación por edad activa | Bebé | Adulto |
|---|---:|---:|
| Movimiento y retrato compartidos entre Inicio y escritorio | 7,18 MiB | 7,18 MiB |
| Panel de seis cuidados, adicional | 3,38 MiB | 3,38 MiB |
| Un cuidado de escritorio, adicional | 0,56 MiB | 0,56 MiB |
| Descanso de escritorio con recuperación, adicional | 0,84 MiB | 0,84 MiB |

La tabla suma allocationByteCount de bitmaps distintos. Las 43 posiciones de movimiento usan 40 imágenes de 216 × 216 con apoyo en 207, equivalentes a 368 de 384. Se mantienen legibles por CPU para el mapa táctil y la malla. Se comparten por referencia débil entre las dos vistas. Los cuidados usan celdas de 192 × 192. La tabla excluye fondos, mobiliario, máscaras, copias de evolución y texturas internas del sistema.

En dos recorridos de los seis cuidados por edad con recolección de memoria solicitada, el PSS del proceso pasó de 136.682 a 136.317 KiB en bebé y de 137.091 a 136.620 KiB en adulto. El máximo muestreado de summary.graphics en la prueba acelerada fue de 3.672 KiB. Este contador cubre el proceso y puede omitir texturas. No se suma a la tabla. La sesión corta no permite descartar fugas a largo plazo.

## Alcance

Se completaron las 735 pruebas JVM debug, las siete de [integración de Lumi](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/LumiAstralIntegrationTest.kt) y otras 23 instrumentadas de regresión. Las vistas del dispositivo se probaron fuera del lanzador. Quedan pendientes la superposición en el escritorio real, el interruptor en la interfaz completa y una sesión prolongada. La copia temporal y su instrumentación se desinstalaron.
