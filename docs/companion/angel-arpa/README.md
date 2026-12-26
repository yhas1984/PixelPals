# Ángel y el arpa celestial

[Vídeo comparativo](../../../artifacts/angel-arpa/angel-arpa.mp4) · [Contacto](../../../artifacts/angel-arpa/cuerdas.jpg) · [Tu turno](../../../artifacts/angel-arpa/duo.jpg) · [Despedida](../../../artifacts/angel-arpa/saludo.jpg)

## Cómo jugar

En Inicio, toca el arpa o elige **Pulsar las cuerdas del arpa**. Ángel se acerca y toca dos cuerdas de bebé o tres de adulto. Cuando te ofrezca la mano y aparezca el anillo luminoso, toca una de las siete cuerdas. Tu nota aparece en azul. La acción accesible **Tocar el arpa a dúo** elige la central.

El bebé repite tu cuerda dos veces. El adulto empieza en ella y recorre las cuerdas hasta el extremo más lejano. Con Mensajero Celestial, Ángel se despide mostrando un sobre con un corazón. Si esperas, recoge las manos, cierra los ojos y regresa a su sitio. La interacción es visual y silenciosa.

## Movimiento y contacto

- [AngelHarpPlay](../../../app/src/main/java/com/pixelpals/app/feature/home/AngelHarpPlay.kt) coordina el turno, la respuesta y el regreso. Cada pulsación tira de una cuerda, la suelta y deja que se amortigüe su vibración. El gesto conserva el lado del instrumento, la memoria del mueble y el ritmo de las visitas espontáneas.
- [HomeLocomotion](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt) mide la distancia entre los ojos y las yemas en la imagen equipada. [AngelHarpArm](../../../app/src/main/java/com/pixelpals/app/feature/home/AngelHarpArm.kt) articula el antebrazo y la manga en una copia de la pose de alcance de 192 × 192 píxeles. La copia se crea al usarla y ocupa 144 KiB de píxeles ARGB. Los atlas originales permanecen intactos.
- [AngelHarpPainter](../../../app/src/main/java/com/pixelpals/app/feature/home/AngelHarpPainter.kt) dibuja las cuerdas entre las clavijas de la ilustración, detrás de la mano. El destello se dibuja delante. En rincones pequeños la nube mueve el instrumento hacia el centro. La [comparación del estante](../../../artifacts/angel-arpa/estante.jpg) muestra arriba las cuerdas ocultas y abajo el resultado corregido.
- La [primera comprobación de la visita](../../../artifacts/angel-arpa/settle-before.log) omitía la muestra de despedida al calcular el progreso de la salida corta con la duración del dúo completo. Ahora el reloj de la visita reserva el tramo final para la respuesta elegida o la reverencia. Se conservó la misma prueba general.

## Validación en el OnePlus NE2213

| Recorrido completo | Fotogramas | Tiempo simulado al arpa | Pulsaciones tras tocar un extremo |
|---|---:|---:|---:|
| [Bebé original](../../../artifacts/angel-arpa/clips/BABY-BASE.mp4) | 381 | 7,65 s | 2 |
| [Bebé Mensajero Celestial](../../../artifacts/angel-arpa/clips/BABY-LOOK.mp4) | 381 | 7,65 s | 2 |
| [Adulto original](../../../artifacts/angel-arpa/clips/ADULT-BASE.mp4) | 355 | 7,05 s | 7 |
| [Adulto Mensajero Celestial](../../../artifacts/angel-arpa/clips/ADULT-LOOK.mp4) | 355 | 7,05 s | 7 |

- [765 pruebas JVM](../../../artifacts/angel-arpa/jvm.csv) sin fallos ni omisiones. [AngelHarpPlayTest](../../../app/src/test/java/com/pixelpals/app/feature/home/AngelHarpPlayTest.kt) verifica los siete destinos, las posiciones de los dedos al soltar, el progreso hasta la despedida y el regreso en cinco ubicaciones.
- [Diez pruebas instrumentadas](../../../artifacts/angel-arpa/corners.log) con [interrupciones y regreso](../../../artifacts/angel-arpa/geometry.csv). [AngelHarpRenderingTest](../../../app/src/androidTest/java/com/pixelpals/app/feature/home/AngelHarpRenderingTest.kt) obtiene 256 muestras en cuatro distribuciones y comprueba el toque anticipado, el doble toque, el arrastre, la pulsación larga, la cancelación, la accesibilidad y la salida sin respuesta. La tanda incluye regresión de Bloop, Patito, Taro, Moki, Lumi y gestos de Inicio.
- [Exportación](../../../artifacts/angel-arpa/sequence.log) de 1.472 fotogramas y [mediciones](../../../artifacts/angel-arpa/medidas.csv). El vídeo conjunto alinea las llegadas al instrumento. Los cuatro vídeos individuales incluyen la ida y la vuelta.

[Procedimiento reproducible](../../../tools/animation_audit/README.md#angels-harp). El OnePlus dibujó la vista de Inicio en memoria con pasos de 50 ms y gestos simulados. La prueba deja fuera la latencia táctil real y la fluidez en pantalla. La compilación aislada usó Gradle 8.13, ViewPager2 1.1.0-beta02 y annotation-experimental 1.5.0. Se retiraron ambos paquetes de prueba.
