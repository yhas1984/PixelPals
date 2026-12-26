# Tela, el telar y la telaraña

[Ver las cuatro variantes juntas](../../../artifacts/tela-telar/tela-telar.mp4) · [Recogida de la seda](../../../artifacts/tela-telar/seda.jpg) · [Corazón terminado](../../../artifacts/tela-telar/corazon.jpg) · [Salto](../../../artifacts/tela-telar/salto.jpg)

## Cómo jugar

Toca el telar de madera en Inicio o elige **Tejer en el telar**. Tela sigue los hilos hasta un punto alto de su red, desciende hasta la lanzadera y lleva una hebra al centro. Con las patas va trazando el corazón sobre la telaraña.

Cuando aparezca el círculo luminoso, toca el corazón del centro. También puedes usar la acción **Tocar el corazón de seda para hacer saltar a Tela**. La telaraña cede bajo su peso, la impulsa y recoge el aterrizaje. La bebé da dos saltos, el segundo más corto. La adulta da una voltereta. Si la dejas tranquila, sonríe y regresa a su recorrido. El look Costurera combina el hilo turquesa y los remates dorados con el lazo. El aspecto original usa tonos rosa y violeta.

[Muestras nocturnas](../../../artifacts/tela-telar/noche.jpg) · [Comparativa de las correcciones](../../../artifacts/tela-telar/ajustes.jpg)

En la comparativa, la versión anterior está a la izquierda y la corrección a la derecha. Arriba se ve cómo la mosca superior despeja el salto. Abajo, Tela conserva el apoyo cuando termina la invitación sin respuesta.

## Movimiento y continuidad

- [TelaLoomPlay](../../../app/src/main/java/com/pixelpals/app/feature/home/TelaLoomPlay.kt) coordina el descenso, el tejido, la espera, el impulso y el retorno. Usa las mismas curvas para colocar las patas y dibujar las puntadas. El vuelo sigue una parábola mientras la tela recupera la tensión.
- [TelaLoomPainter](../../../app/src/main/java/com/pixelpals/app/feature/home/TelaLoomPainter.kt) dibuja la hebra, los nudos, el corazón y los destellos que se propagan por los radios. [TelaHomeWebPainter](../../../app/src/main/java/com/pixelpals/app/feature/home/TelaHomeWebPainter.kt) deforma el centro de la red, manteniendo fijos los extremos y los puntos de alimentación.
- [HomeLocomotion](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt) reutiliza los atlas de cada edad y apariencia. La mosca superior se aparta durante el tejido y regresa al terminar. [HomeSceneView](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) comprueba los toques sobre las posiciones dibujadas.

## Validación en el OnePlus NE2213

| Recorrido | Fotogramas | Poses de la interacción | Saltos | Altura máxima |
|---|---:|---:|---:|---:|
| [Bebé original](../../../artifacts/tela-telar/clips/BABY-BASE.mp4) | 459 | 14 | 2 | 81,0 |
| [Bebé Costurera](../../../artifacts/tela-telar/clips/BABY-LOOK.mp4) | 459 | 14 | 2 | 81,0 |
| [Adulta original](../../../artifacts/tela-telar/clips/ADULT-BASE.mp4) | 438 | 13 | 1 | 134,0 |
| [Adulta Costurera](../../../artifacts/tela-telar/clips/ADULT-LOOK.mp4) | 438 | 13 | 1 | 134,0 |

Las [mediciones](../../../artifacts/tela-telar/medidas.csv) usan la cuadrícula de 1000 × 760 unidades de Inicio. La altura se mide con respecto al apoyo en la red sin carga. El vídeo conjunto alinea los descensos. Cada clip individual incluye el recorrido completo.

- [774 pruebas JVM](../../../artifacts/tela-telar/jvm.csv) sin fallos ni omisiones. [TelaLoomPlayTest](../../../app/src/test/java/com/pixelpals/app/feature/home/TelaLoomPlayTest.kt) cubre el trazado simétrico, cinco ubicaciones, la respuesta temprana y tardía, el recorrido sin toque y el regreso a un nodo distinto del centro.
- [Primer lote de 9 pruebas](../../../artifacts/tela-telar/corners.log) y [segundo lote de 7](../../../artifacts/tela-telar/more.log). [TelaLoomRenderingTest](../../../app/src/androidTest/java/com/pixelpals/app/feature/home/TelaLoomRenderingTest.kt) incluye accesibilidad, doble toque, arrastre, pulsación larga, cancelación, espera y caza. [Control de interrupciones](../../../artifacts/tela-telar/geometry.csv).
- Tras las 23:00, [dos pruebas de agarre de Corgi](../../../artifacts/tela-telar/isolated-grip.log) también fallaron al ejecutar solo la clase. [HomeGripTest](../../../app/src/androidTest/java/com/pixelpals/app/feature/home/HomeGripTest.kt) ahora prepara el estado despierto en sus propias preferencias aisladas. La hora simulada de la habitación por sí sola no anula el horario real de descanso.
- [Exportación](../../../artifacts/tela-telar/sequence.log) y [verificación de las imágenes](../../../artifacts/tela-telar/archivo.log) con 1.794 fotogramas y 256 muestras adicionales de cuatro distribuciones de la habitación.

[Procedimiento reproducible](../../../tools/animation_audit/README.md#telas-loom-and-web). La vista de Inicio se dibujó en el OnePlus en memoria con pasos de 50 ms y gestos simulados. La prueba deja fuera la latencia táctil y la fluidez real en pantalla. El proyecto aislado usó Gradle 8.13, ViewPager2 1.1.0-beta02 y annotation-experimental 1.5.0. Se retiraron los dos paquetes temporales.
