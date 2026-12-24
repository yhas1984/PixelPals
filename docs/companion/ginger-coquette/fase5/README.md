# Ginger Coquette · Fase 5

[Diseño](../README.md) · [Paquete de origen](../fase4/README.md) · [Pruebas del OnePlus](pruebas.txt) · [Bitmaps y proceso](memory.csv) · [Dibujo acelerado](hardware.csv)

En una compilación debug con Ginger seleccionada, el interruptor **DEBUG · Ginger Coquette** aparece en Inicio junto al de etapa. Vuelve a pulsarlo para recuperar el aspecto original. La elección se conserva al crecer. Solo se puede cambiar fuera de los cuidados. El piloto no cambia el inventario, las monedas ni el progreso. La tienda y el armario quedan para la fase siguiente.

![Bebé arriba y adulta abajo. A la izquierda está Inicio y a la derecha el dibujo del escritorio y del ovillo.](resumen.jpg)

## Revisión en OnePlus NE2213

Se ejecutaron las vistas de Android en una copia temporal aislada. El panel acelerado combina HomeSceneView, PetView y el dibujo de GingerYarnArt sobre una superficie de prueba. La composición permite ver los detalles del salto y del contacto con el ovillo. El resto de capturas se dibujó en lienzos de software. La evolución usa la vista de transición sin cambiar los datos del animal.

| Escena | Bebé | Adulta |
|---|---|---|
| Inicio | [Habitación](home-baby.png) | [Habitación](home-adult.png) |
| Trepador y ovillo | [12 momentos](tree-yarn-baby.png) | [12 momentos](tree-yarn-adult.png) |
| Dibujo acelerado | [HWUI](hardware-baby.png) | [HWUI](hardware-adult.png) |
| Escritorio | [Poses](desktop-baby.png) | [Poses](desktop-adult.png) |
| Giro en los dos sentidos | [Secuencia](turn-baby.png) | [Secuencia](turn-adult.png) |
| Parpadeo, bostezo, aseo y cola | [Gestos](gestures-baby.png) | [Gestos](gestures-adult.png) |
| Seis cuidados en Inicio y escritorio | [Cuidados](care-baby.png) | [Cuidados](care-adult.png) |
| Descanso programado | [Entrada y salida](sleep-baby.png) | [Entrada y salida](sleep-adult.png) |
| Evolución | [Antes](evolution-baby.png) | [Después](evolution-adult.png) |

- La bebé mantiene el factor de crecimiento 0,70. Las láminas de gestos y giros usan un encuadre igualado para examinar la ropa. La comparación de tamaños se ve en las habitaciones y en el panel acelerado.
- El giro frontal coincide píxel por píxel al entrar por los dos lados. Los perfiles siguen reflejando el cuerpo entero, incluido el lazo. El recorrido del trepador acaba y el ovillo completa las seis fases de juego antes de volver a la rutina.
- La cesta queda dentro de la ventana con la altura calculada por el comportamiento de Ginger. La primera prueba usaba la altura genérica de reserva y cortaba la base. Se conservó la comprobación de los bordes. El dibujo de una fila de cuidados frente al de la hoja completa difirió en dos píxeles de 62.500 en la caricia adulta. Los demás puntos de comparación, incluido el despertar, coincidieron.
- La primera regresión dejó visible la preferencia del piloto en tres comparaciones de la apariencia original. Las pruebas ahora escriben en preferencias aisladas por caso y restauran el estado de la aplicación. Tras una instalación limpia, se ejecutaron primero las ocho pruebas de Coquette y después las 32 de regresión.

## Peso y memoria

Los 95 WebP y su manifiesto ocupan 2.049.229 bytes en disco y 2.043.197 bytes de contenido comprimido en el APK debug, sin contar las cabeceras ZIP. Se verificó la identidad con el paquete de fase 4 y su ausencia en los recursos combinados de release.

| Asignaciones únicas de bitmaps | Bebé | Adulta |
|---|---:|---:|
| Movimiento, gestos y retrato compartidos | 5,43 MiB | 6,09 MiB |
| Adicional al cargar el panel de seis cuidados | 3,38 MiB | 3,38 MiB |
| Adicional por fila de escritorio | 0,56 MiB | 0,56 MiB |
| Adicional en descanso de escritorio con recuperación | 1,13 MiB | 1,13 MiB |

Los WebP recuperan su posición sobre celdas de movimiento de 240 px con apoyo en 230 px, proporcional al original de 384 y 368 px. Se usa ARGB_8888 legible por CPU para el mapa táctil y la malla corporal. El modelo comparte las celdas de la edad activa mediante referencias débiles y evita decodificar simultáneamente el movimiento original. En bebé se reutiliza el descanso existente en los tres índices reservados. El panel usa celdas de 192 px y el descanso de escritorio incluye la fila de recuperación C12. El piloto carga el movimiento completo, frente a las once poses de reposo simuladas en la fase 4.

Las cifras de la tabla suman allocationByteCount de las imágenes del conjunto. Excluyen los fondos, la máscara, el mobiliario y las copias privadas de la evolución. En dos recorridos de carga y liberación de los seis cuidados por edad, el PSS inicial y final del proceso fue de 130.179 y 128.148 KiB en bebé, y de 129.640 y 128.552 KiB en adulta. En la prueba acelerada, el máximo de summary.graphics fue de 6.888 KiB. Este contador corresponde al proceso completo y no mide todas las texturas. No debe sumarse a la tabla. Es una prueba corta con recolección de memoria solicitada.

## Alcance

- [Integración](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/GingerCoquetteIntegrationTest.kt) y [lector](../../../../app/src/main/java/com/pixelpals/app/core/visuals/GingerCoquette.kt). Compilación debug, APK de pruebas, Kotlin y recursos de release correctos. Pasaron 732 pruebas JVM debug sin omisiones y 40 pruebas instrumentadas seleccionadas, incluidas las de continuidad de Ginger en descanso y cuidados y las de Corgi Explorador.
- Se retiraron los dos paquetes temporales. Quedan fuera de esta comprobación las pulsaciones reales del interruptor, el ciclo completo del servicio sobre el lanzador, el consumo prolongado y la batería instrumentada completa. No se actualizó la instalación personal del teléfono ni se publicó ninguna versión.
