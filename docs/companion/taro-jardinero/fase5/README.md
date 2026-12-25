# Taro Jardinero · Fase 5

[Resultados](pruebas.txt) · [Memoria](memory.csv) · [Dibujo acelerado](hardware.csv) · [Molinillo](molinillo.jpg) · [Caparazón](caparazon.jpg) · [Cuidados](cuidados.jpg) · [Evolución](evolucion.jpg)

![Arriba bebé y abajo adulto. A la izquierda está Inicio. A la derecha se ven el escritorio y la pose ampliada.](resumen.jpg)

## Uso en debug durante la fase 5

> Desde la [fase 6](../fase6/README.md), el acceso se hace en **Tienda → Extras → Conjuntos**. El interruptor de esta fase se retiró.

Seleccionar a Taro en Inicio y esperar a que cargue la habitación. Con los cuidados cerrados, activar **DEBUG · Taro Jardinero** junto al cambio de etapa. [Inicio](../../../../app/src/main/java/com/pixelpals/app/feature/home/LivingHomeFragment.kt) actualiza el retrato, conserva el controlador de movimiento y solicita recargar el escritorio. La selección de prueba se guarda para Taro en ambas edades y es independiente de las monedas y del inventario. El bebé mantiene el factor de crecimiento 0,74. El cambio de aspecto se descarta si durante la carga cambia la escena, la mascota o la etapa.

Los 126 WebP y el manifiesto están en [assets de debug](../../../../app/src/debug/assets/looks/taro_jardinero/) y coinciden con la [fase 4](../fase4/README.md). El contenido de esos archivos suma 2.288.684 bytes y ocupa 2.273.215 bytes comprimidos dentro del APK de prueba, sin cabeceras ZIP. Se comprobó que la carpeta queda fuera de los recursos combinados de release.

## Validación en el OnePlus NE2213

Se ejecutaron las [pruebas de integración](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/TaroGardenerIntegrationTest.kt) en una copia debug aislada por USB. Las vistas Android dibujaron fuera de pantalla. Se usaron HomeSceneView con el invernadero, PetView en el tamaño real de la ventana táctil, los renderizadores de cuidados y EvolutionCutsceneView. El panel acelerado muestra además la pose ampliada a la misma escala para inspeccionar el arte.

| Escena | Bebé | Adulto |
| --- | --- | --- |
| Inicio | [Habitación](home-baby.png) | [Habitación](home-adult.png) |
| Seguimiento con aceleración gráfica | [M38](wheel38-baby.png) | [M38](wheel38-adult.png) |
| Giro, caparazón y sueño | [Secuencia](sequence-baby.png) | [Secuencia](sequence-adult.png) |
| Escritorio | [Poses](desktop-baby.png) | [Poses](desktop-adult.png) |
| Toque, retirada y salida | [12 poses](tap-baby.png) | [12 poses](tap-adult.png) |
| Sueño programado y despertar | [Descanso](sleep-baby.png) | [Descanso](sleep-adult.png) |
| Seis cuidados en ambas vistas | [Acciones](care-baby.png) | [Acciones](care-adult.png) |
| Evolución | [Antes](evolution-baby.png) | [Después](evolution-adult.png) |

- El [lector](../../../../app/src/main/java/com/pixelpals/app/core/visuals/TaroGardener.kt) comprueba el manifiesto y los archivos. Reconstruye celdas de 192 px para que el dibujo y la detección táctil compartan la misma silueta. Se conservan las 40 posiciones de movimiento, con M30 y M31 compartidas con M2 y M3. M14 y M15 se reflejan al cargar para que la máscara corresponda a los píxeles. Inicio añade G2 y G4 para completar las siete exposiciones del giro.
- Se comprobó que quitar el traje recupera el dibujo original de ambas vistas y que el original sigue disponible si otra vista todavía lo usa. El toque del controlador de escritorio recorre M28–M31, M16–M19 y M20–M23. En cada dibujo se verificaron los cuatro bordes libres y al menos el 97 % de aciertos entre las muestras opacas.
- La visita al molinillo recorrió M36–M39 y terminó en ambas vistas. Durante el cuidado se aumentó el diámetro del juguete del 28 al 40 % de la celda tras revisar la primera captura. La prueba comprueba la posición del pie en diez instantes por edad y superficie. El juguete portátil del escritorio utiliza una posición elevada para despejar el hocico.
- Comida y medicina siguen la boca, el juego usa la pata como contacto y la mano y el cepillo siguen el caparazón. Las hojas compactas de escritorio contienen las mismas celdas que el panel completo y el descanso incluye la recuperación C12. El [registro](diferencias.txt) recoge cuatro diferencias de redondeo del filtrado al despertar con error medio inferior a 0,01 sobre 255 por canal. Las celdas de origen coinciden píxel a píxel.
- La evolución usa copias independientes. Tras liberarlas, la habitación carga las dos etapas con el traje. La prueba reproduce la escena de crecimiento sin modificar la partida.

## Memoria

| Imágenes por edad activa | MiB |
| --- | ---: |
| 38 celdas de movimiento y retrato | 5,41 |
| Dos celdas adicionales de giro | 0,28 |
| Inicio y escritorio juntos | **5,69** |
| Panel completo de cuidados, adicional | 3,38 |
| Una acción de escritorio, adicional | 0,56 |
| Descanso con recuperación de escritorio, adicional | 0,70 |

La suma de allocationByteCount incluye una sola vez cada bitmap del traje. La integración mantiene todas las poses de movimiento para responder al instante a cambios de estado. En la fase 4 el grupo de calma y marcha medía solo doce imágenes. Los fondos, máscaras, mobiliario, objetos temporales y recursos internos de Android quedan fuera de esta suma.

Con dos rondas de carga de los seis cuidados y recolección solicitada, la PSS del proceso pasó de 122.592 a 121.649 KiB en bebé y de 122.417 a 121.682 KiB en adulto. En el recorrido acelerado el máximo muestreado de summary.graphics fue de 3.608 KiB. Este contador puede omitir texturas. La sesión corta no descarta fugas a largo plazo.

Pasaron 739 pruebas JVM debug, 10 instrumentadas de integración y 9 de regresión seleccionadas. La aplicación temporal y su instrumentación se desinstalaron. Quedan pendientes el recorrido manual del interruptor en la interfaz completa, la superposición en el lanzador real y la validación prolongada. El probador, la compra y el armario corresponden a la fase 6.
