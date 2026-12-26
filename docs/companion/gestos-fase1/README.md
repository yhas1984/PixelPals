# PixelPals · Interacciones táctiles de la fase 1

**OnePlus NE2213 · 26 de diciembre de 2026**

[Comparar las grabaciones](../../../artifacts/gestos-fase1/index.html) · [Escritorio](desktop.csv) · [Inicio y escritorio](live.csv) · [Recuperación simulada](recovery.csv) · [Procedimiento de prueba](../../../tools/animation_audit/README.md)

## Cómo probarlo

En el escritorio, toca la mascota para abrir la nube. Cierra la nube y arrastra el cuerpo. Invierte varias veces el sentido del movimiento con el dedo. Detente un momento antes de soltar. Repite con un solo desplazamiento rápido para distinguir el lanzamiento del vaivén. La detección usa la trayectoria táctil. El acelerómetro queda fuera del gesto.

En Inicio, prueba con Corgi despierto, disponible y con energía. Un toque abre la caricia. Un desplazamiento horizontal temprano acaricia. Mantener el dedo quieto en el cuerpo hasta la respuesta táctil permite levantarlo, moverlo y dejarlo caer. Durante la caída se puede volver a recoger. Al salir de la habitación, iniciar un cuidado o cambiar de mascota se cancela el agarre. La edición y las interacciones con objetos conservan su propio destino. El levantamiento se desactiva con movimiento reducido.

## Qué diferencia a las mascotas en el escritorio

| Mascota | Comportamiento que conviene observar |
| --- | --- |
| Corgi | Se prepara al mantener el dedo, recoge y alterna las patas en el aire, gira hacia el usuario y amortigua el apoyo. El cachorro responde con más inclinación y a un ritmo más rápido. |
| Ginger | Compensa la inversión con el cuerpo, mueve la cola y recoge las patas. Su trepador permanece igual. |
| Lumi | Mira al frente y acerca la pata al orbe. La pose mágica del agarre no inicia una partida ni ofrece otra estrella. |
| Moki | Al tocar saca la lengua. Al mantener se agarra. En el aire alterna extensión y recogida. Al soltar, orienta el cuerpo hacia la superficie más cercana. |
| Taro | Se esconde con el movimiento. Tras una pausa de más de 420 ms se asoma y se protege otra vez al reanudarlo. |
| Patito | Alterna las alas según el tiempo y la distancia recorrida. Las extiende al parar. |
| Bloop | Flota, mira de reojo y se ríe ante el vaivén. Se mantiene visible. |
| Ángel | Alterna aleteos y extensión de las alas para compensar el desplazamiento. |
| Diablillo | Abre las alas y da dos impulsos cortos sin volteretas. |
| Yuki | Se inclina en la dirección del arrastre y parpadea tras el vaivén. |
| Menta | La onda avanza con la distancia. Necesita un movimiento sostenido para invertir la posición de la cabeza. |
| Tela | Se balancea, mueve las patas y se recoge hacia un borde con un hilo temporal. En Inicio su cuerpo tiene prioridad sobre la estantería situada detrás. |

La lógica de [CarryMotion](../../../app/src/main/java/com/pixelpals/app/core/motion/CarryMotion.kt) mide las inversiones respecto al tamaño visible y diferencia una sacudida reciente de un desplazamiento sostenido. Las respuestas se aplican sobre los dibujos originales y los del look equipado. Se reutilizan las hojas de animación. El gesto no añade imágenes nuevas al APK.

## Evidencia y límites

- Se reunieron 60 secuencias principales con 10.492 muestras. Son 48 de escritorio y 12 de Inicio. Cada especie de escritorio pasó por bebé y adulto, original y con look. En Inicio se grabaron Corgi, Moki y Tela. El visor usa las últimas repeticiones de Taro, Yuki y Menta. Los recorridos iniciales se conservan aparte.
- Se usaron ventanas reales de Android en una copia temporal. La prueba envió eventos táctiles reproducibles a las vistas y guardó únicamente las capas de PixelPals. La opción de trayectoria reconstruye la posición de la ventana a partir de las coordenadas registradas. El vídeo no mide la frecuencia de presentación del teléfono ni el recorrido del dedo humano por todo el sistema de entrada.
- Las 48 nubes de escritorio se abrieron y se cerraron. El agarre se mantuvo durante el vaivén, con entre 5 y 6 inversiones registradas por ventana. La diferencia entre la mayor y la menor separación horizontal dedo-ventana quedó por debajo de 1,9 px. En Yuki adulto Aviador, un avance de 10,11 px se redondeó a 10 px, justo en el umbral del contador. Se conservan los dos recuentos en [desktop.csv](desktop.csv).
- [Desplazamiento horizontal máximo entre muestras](lateral.csv) al soltar en el centro, comparado con la [fase 0](../auditoria-movimiento-fase0/lateral.csv). Moki pasó de 361–420 a 91–100 px. Tela pasó de 420 a 97–129 px. En la fase posterior al lanzamiento de Tela pasó de 231–385 a 80–81 px. Los intervalos entre muestras varían. Estos máximos describen los vídeos y no son velocidades ni distancias por fotograma de pantalla.
- En las cuatro variantes de Inicio, Corgi pasó de 0 a 117–162 unidades de recorrido horizontal en una escena de 1.000 unidades. Las cuatro pasaron por las poses 0, 20, 21 y 22. En la primera grabación de escritorio de Corgi bebé se registró un salto inicial de 1.190 px. Después de ajustar la posición de creación de la ventana, las 48 muestras de cuatro aperturas en orden inverso se mantuvieron en Y = 2.024 px.
- La primera serie de Inicio conservó dos fallos de apertura de cuidados para Tela bebé. Después de corregir la prioridad del toque, las cuatro repeticiones con una estantería detrás de Tela abrieron el panel. La esquina libre del mueble mantuvo su acción. [Paneles tras la corrección](../../../artifacts/gestos-fase1/shelf.jpg).
- En las cuatro pruebas del lanzador, el hilo de Tela se creó sin capturar toques y desapareció al terminar el regreso. La [captura conjunta inicial](../../../artifacts/gestos-fase1/silk.jpg) mostró el hilo por encima de la mascota. Se eliminaron las excepciones de márgenes de sistema de la ventana del hilo para que coincidan con las del cuerpo. Al terminar el tiempo de uso del lanzador, se verificaron los parámetros y el dibujo de ambas capas en el OnePlus fuera de pantalla. [El resultado](../../../artifacts/gestos-fase1/silk-final.jpg) muestra el hilo tocando las patas en las cuatro variantes. Falta repetir el último ajuste con las dos ventanas conectadas al lanzador.
- Al acabar el vídeo corto de escritorio, 29 casos estaban en reposo lógico, 11 en interacción y 8 en caída. En una prueba separada de ocho segundos simulados, los 48 casos de Corgi, Moki y Tela a 20 y 60 pasos por segundo regresaron a IDLE. No se comprobó el final de cada animación de las otras nueve especies mediante esa prueba.
- Se ejecutaron 750 pruebas JVM de depuración y [19 pruebas instrumentadas dirigidas](../../../artifacts/gestos-fase1/finaltests.log) en el teléfono. Se usó un proyecto de prueba aislado con Gradle 8.13 y las versiones disponibles sin conexión de ViewPager2 y de las dependencias de prueba de Room, Work y coroutines. No se ejecutó toda la batería instrumentada ni una compilación de publicación.

La copia de pruebas y su instrumentación se desinstalaron. Las instalaciones habituales de PixelPals y PixelPals debug permanecen en el OnePlus. El trabajo de esta fase se limita a las interacciones táctiles. El rediseño del disco de Corgi y de las demás visitas al mobiliario queda para una fase posterior.
