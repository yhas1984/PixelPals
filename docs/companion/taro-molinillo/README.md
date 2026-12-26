# Taro y el molinillo

[Comparativa de las cuatro variantes](../../../artifacts/taro-molinillo/taro-molinillo.mp4) · [Soplido](../../../artifacts/taro-molinillo/soplo.jpg) · [Invitación](../../../artifacts/taro-molinillo/invitacion.jpg) · [Reacción](../../../artifacts/taro-molinillo/respuesta.jpg)

## Cómo jugar

En Inicio, toca el molinillo de la maceta inicial o el que hayas colocado desde la tienda. Taro camina hacia él, levanta la cabeza, toma aire y sopla. Cuando se vuelve hacia ti y te saluda, toca las aspas dentro del círculo luminoso. La acción de accesibilidad se llama **Hacer girar el molinillo con Taro**.

- El bebé da un soplido de una vuelta. Si colaboras, las hojas lo sorprenden, se refugia en el caparazón y asoma la cabeza poco a poco.
- El adulto consigue dos vueltas con su soplido. Si colaboras, levanta el cuello para seguir las hojas y sonríe.
- Tu toque añade dos vueltas. Si no respondes, Taro observa el molinillo y se relaja. Mantener el dedo pulsado o arrastrarlo desde el círculo deja pasar la invitación.
- Taro también puede empezar por su cuenta. La regadera conserva **Regar un brote**. Siguen disponibles las historias, los rituales y el molinillo de viaje.

## Implementación

[TaroPinwheelPlay](../../../app/src/main/java/com/pixelpals/app/feature/home/TaroPinwheelPlay.kt) coordina el soplido, la desaceleración de las aspas, el saludo y la reacción. El bebé conserva el 74 % de la escala del adulto y su secuencia dura un 10 % más. El segundo impulso empieza en el instante del toque. La ventana para responder dura unos 1,9 segundos en bebé y 1,7 en adulto.

[RoomObjectPlay](../../../app/src/main/java/com/pixelpals/app/feature/home/RoomObjectPlay.kt) y [HomeInstinct](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeInstinct.kt) comparten el gesto en el juego con objetos y las visitas espontáneas ordinarias. [HomeLocomotion](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt) sitúa la boca según la etapa y el atlas equipado. [RoomContactPainter](../../../app/src/main/java/com/pixelpals/app/feature/home/RoomContactPainter.kt) dibuja el aire, las hojas y la señal del toque. Se reutilizan las ilustraciones y los atlas existentes. El cambio se limita a Inicio.

## Comprobaciones

- [759 pruebas JVM](../../../artifacts/taro-molinillo/jvm.csv) sin fallos ni omisiones. [TaroPinwheelPlayTest](../../../app/src/test/java/com/pixelpals/app/feature/home/TaroPinwheelPlayTest.kt) cubre los dos juguetes, las 15 posiciones, ambas edades, respuesta y espera, el toque tardío y la retirada del juguete durante una visita espontánea.
- [Siete pruebas instrumentadas](../../../artifacts/taro-molinillo/corners.log) en el OnePlus NE2213. Se comprobaron los gestos de Taro, el inicio espontáneo, la accesibilidad, el movimiento reducido, la retirada del juguete y la [regadera](../../../artifacts/taro-molinillo/geometry.csv). Se incluyeron las pruebas de Moki, Lumi y agarre en Inicio.
- [TaroPinwheelRenderingTest](../../../app/src/androidTest/java/com/pixelpals/app/feature/home/TaroPinwheelRenderingTest.kt) generó 168 muestras del molinillo de maceta a la izquierda, del de tienda a la derecha de noche y del de tienda entre otros objetos. La [exportación de secuencias](../../../artifacts/taro-molinillo/sequence.log) generó otros 908 fotogramas del juego con la maceta.
- [Mediciones](../../../artifacts/taro-molinillo/medidas.csv) y [procedimiento](../../../tools/animation_audit/README.md#taros-pinwheel). La copia temporal usó Gradle 8.13 sin conexión, ViewPager2 1.1.0-beta02 y annotation-experimental 1.5.0. Se retiraron los dos paquetes temporales.

| Variante | Fotogramas con la caminata | Poses durante el juego | Duración simulada del juego con respuesta |
|---|---:|---:|---:|
| [Bebé original](../../../artifacts/taro-molinillo/clips/BABY-BASE.mp4) | 241 | 18 | 5,95 s |
| [Bebé Jardinero](../../../artifacts/taro-molinillo/clips/BABY-LOOK.mp4) | 241 | 18 | 5,95 s |
| [Adulto original](../../../artifacts/taro-molinillo/clips/ADULT-BASE.mp4) | 213 | 13 | 5,40 s |
| [Adulto Jardinero](../../../artifacts/taro-molinillo/clips/ADULT-LOOK.mp4) | 213 | 13 | 5,40 s |

La prueba dibujó la vista de Inicio en memoria en el teléfono y le envió gestos simulados. La comparativa alinea las llegadas y reproduce un fotograma cada 50 ms. Quedan fuera de esta medición la fluidez de la ventana en pantalla y la latencia táctil real.
