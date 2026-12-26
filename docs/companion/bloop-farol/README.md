# Bloop y el farol mágico

[Vídeo comparativo](../../../artifacts/bloop-farol/bloop-farol.mp4) · [La luz](../../../artifacts/bloop-farol/destello.jpg) · [El escondite](../../../artifacts/bloop-farol/escondite.jpg) · [La salida](../../../artifacts/bloop-farol/regreso.jpg)

## Cómo jugar

En Inicio, toca el farol o elige **Despertar la luz del farol**. Una chispa se acerca a los ojos de Bloop y regresa al cristal. Bloop la sigue, se hace pequeño y se asoma desde dentro. Cuando aparezcan la estrella dorada y el anillo, toca el farol para llamarlo. Con el lector de pantalla puedes usar **Llamar a Bloop para que salga del farol**.

La invitación dura unos dos segundos y medio al ritmo habitual. El bebé sale con dos impulsos y corazones. El adulto dibuja un arco de cinco estrellas. Si esperas, Bloop sale con calma y vuelve a su sitio. La visita admite una sola respuesta. También puede empezar por iniciativa de Bloop.

## Animación

- [BloopLanternPlay](../../../app/src/main/java/com/pixelpals/app/feature/home/BloopLanternPlay.kt) coordina el recorrido y la ventana de respuesta. [SignatureVisit](../../../app/src/main/java/com/pixelpals/app/feature/home/SignatureVisit.kt) conserva la memoria del mueble, el ritmo y el regreso al punto de partida.
- [HomeLocomotion](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt) alinea los ojos de cada pose de ambos aspectos con la trayectoria. El adulto original mantiene la silueta completa durante la transformación. Con Ilusionista se levanta la chistera. Se reutilizan las imágenes existentes.
- [BloopLanternPainter](../../../app/src/main/java/com/pixelpals/app/feature/home/BloopLanternPainter.kt) coloca la iluminación detrás de Bloop y los reflejos delante. La [comparación de la esquina](../../../artifacts/bloop-farol/esquina.jpg) muestra arriba el recorte que detectamos en el adulto y abajo la trayectoria corregida.
- [HomeSceneView](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) reserva el cristal durante el truco. Un [segundo toque abría los cuidados](../../../artifacts/bloop-farol/double-tap-before.log). La [regresión instrumentada](../../../app/src/androidTest/java/com/pixelpals/app/feature/home/BloopLanternRenderingTest.kt) cubre el doble toque, el toque anticipado, el arrastre, la pulsación larga, la cancelación, la accesibilidad y la salida sin respuesta.

## Validación en el OnePlus NE2213

| Recorrido completo | Fotogramas | Tiempo simulado de la acción | Poses distintas |
|---|---:|---:|---:|
| [Bebé original](../../../artifacts/bloop-farol/clips/BABY-BASE.mp4) | 369 | 6,05 s | 7 |
| [Bebé Ilusionista](../../../artifacts/bloop-farol/clips/BABY-LOOK.mp4) | 369 | 6,05 s | 7 |
| [Adulto original](../../../artifacts/bloop-farol/clips/ADULT-BASE.mp4) | 333 | 5,55 s | 4 |
| [Adulto Ilusionista](../../../artifacts/bloop-farol/clips/ADULT-LOOK.mp4) | 333 | 5,55 s | 5 |

- [763 pruebas JVM](../../../artifacts/bloop-farol/jvm.csv) sin fallos ni omisiones. [BloopLanternPlayTest](../../../app/src/test/java/com/pixelpals/app/feature/home/BloopLanternPlayTest.kt) comprueba las trayectorias y la recuperación en cinco posiciones, con diferentes ritmos y respuestas tempranas o tardías.
- [Nueve pruebas instrumentadas](../../../artifacts/bloop-farol/corners.log) con [interrupciones y regreso](../../../artifacts/bloop-farol/geometry.csv). Se tomaron 256 muestras de Bloop en cuatro distribuciones, de día y de noche. La tanda incluye regresión de Patito, Taro, Moki, Lumi y gestos de Inicio.
- [Exportación](../../../artifacts/bloop-farol/sequence.log) de 1.404 fotogramas y [mediciones](../../../artifacts/bloop-farol/medidas.csv). El vídeo conjunto alinea las llegadas al farol. Los cuatro vídeos individuales incluyen el camino de ida y vuelta.

[Procedimiento reproducible](../../../tools/animation_audit/README.md#bloops-lantern). La copia aislada usa Gradle 8.13, ViewPager2 1.1.0-beta02 y annotation-experimental 1.5.0. El OnePlus dibujó la vista de Inicio en memoria con pasos de 50 ms y gestos simulados. La prueba deja fuera la latencia táctil real y la fluidez en pantalla.
