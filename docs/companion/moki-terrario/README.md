# Moki y el terrario

[Vídeo de las cuatro variantes](../../../artifacts/moki-terrario/moki-terrario.mp4) · [Trepa](../../../artifacts/moki-terrario/trepa.jpg) · [Captura](../../../artifacts/moki-terrario/captura.jpg) · [Cómo repetir las pruebas](../../../tools/animation_audit/README.md#mokis-terrarium)

## Cómo jugar

Toca el terrario en Inicio o pulsa **Trepar al terrario**. Moki se acerca, levanta el cuerpo apoyando las patas delanteras y recoge las traseras hasta encaramarse en las hojas. Al cambiar de color sigue al insecto de alas claras y abdomen dorado. Tienes algo más de dos segundos para tocarlo. También puedes usar la acción de accesibilidad **Ayudar a Moki a atrapar el insecto**.

Si respondes, Moki se agacha, extiende la lengua, la recoge y se relame. Si esperas, sigue al insecto mientras se aleja. En ambos casos se recoge sobre la cola, baja, aterriza y vuelve al punto de partida. Mantener el dedo pulsado o arrastrarlo desde el insecto deja pasar la invitación sin abrir los cuidados.

## Animación

- [MokiTerrariumPlay](../../../app/src/main/java/com/pixelpals/app/feature/home/MokiTerrariumPlay.kt) coordina las cuatro posiciones de agarre, el cambio de apoyo, el vuelo, la captura y la bajada. El bebé mantiene el 72 % de la escala del adulto y realiza el recorrido algo más despacio. En el último hueco de la habitación el soporte crece más para que haya espacio para las patas y la cola.
- [HomeLocomotion](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt) calcula las posiciones de las patas, el hocico y la lengua en el atlas seleccionado. Compensa el cambio de encuadre entre apuntar y extender la lengua. El camuflaje da un tono verde hoja a la misma pose para evitar un segundo contorno en los ojos y la boca.
- [MokiTerrariumPainter](../../../app/src/main/java/com/pixelpals/app/feature/home/MokiTerrariumPainter.kt) dibuja el tallo, las hojas flexibles y el insecto. Se mantiene la imagen del terrario y se reutilizan las poses existentes en ambas etapas y aspectos.
- [SignatureVisit](../../../app/src/main/java/com/pixelpals/app/feature/home/SignatureVisit.kt) y [HomeSceneView](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) reservan los gestos iniciados sobre el insecto o la estrella de Lumi para esa invitación. Se mantienen los requisitos de energía, descanso y movimiento reducido. No se modifican el escritorio, la tienda ni las recompensas.

## Validación en el OnePlus

Por petición del usuario, el OnePlus NE2213 ejecutó las pruebas sin ocupar la pantalla. [MokiTerrariumRenderingTest](../../../app/src/androidTest/java/com/pixelpals/app/feature/home/MokiTerrariumRenderingTest.kt) dibuja la vista de Inicio en memoria sin abrir una actividad. La escena recibe eventos táctiles simulados y avanza en pasos de 50 ms. El vídeo reproduce esos pasos a 20 fotogramas por segundo y empieza justo antes de trepar. Quedan fuera de esta prueba la fluidez real en pantalla, la latencia táctil y la convivencia con otras ventanas.

| Recorrido | Fotogramas del recorrido | Poses de la acción | Tiempo simulado de la acción |
| --- | ---: | ---: | ---: |
| [Bebé original](../../../artifacts/moki-terrario/clips/BABY-BASE.mp4) | 348 | 18 | 9,05 s |
| [Bebé Ninja de Bambú](../../../artifacts/moki-terrario/clips/BABY-LOOK.mp4) | 348 | 18 | 9,05 s |
| [Adulto original](../../../artifacts/moki-terrario/clips/ADULT-BASE.mp4) | 326 | 18 | 8,55 s |
| [Adulto Ninja de Bambú](../../../artifacts/moki-terrario/clips/ADULT-LOOK.mp4) | 326 | 18 | 8,55 s |

- [Pruebas de encuadre y control](../../../artifacts/moki-terrario/corners.log). Seis pruebas dirigidas, incluidas las de la estrella de Lumi, interrupciones y recuperación del control. Para Moki se guardaron 168 muestras de doce combinaciones de etapa, aspecto y distribución. Se probó el toque a la derecha de noche, la espera sin responder a la izquierda y la acción de accesibilidad en el último hueco de la habitación. El gesto largo y el arrastre no activaron la captura ni los cuidados.
- [Secuencias](../../../artifacts/moki-terrario/recheck.log) y [mediciones](../../../artifacts/moki-terrario/medidas.csv). Una prueba adicional recorre las cuatro variantes de Moki. Se verificaron los cuatro apoyos sucesivos, una sola captura por invitación, la bajada, el regreso y la recuperación del toque de cuidados. El primer registro se interrumpió por USB. Se verificó la [lectura de todos los archivos](../../../artifacts/moki-terrario/archivo.log) y se repitió la prueba hasta obtener el resultado completo.
- [Pruebas JVM](../../../artifacts/moki-terrario/jvm.csv). 755 pruebas correctas. [MokiTerrariumPlayTest](../../../app/src/test/java/com/pixelpals/app/feature/home/MokiTerrariumPlayTest.kt) cubre el recorrido sin respuesta a varios ritmos y los toques tempranos y tardíos en ambos lados del hogar.

Se usó una compilación debug aislada con Gradle 8.13 y las versiones de la caché local, incluidas ViewPager2 1.1.0-beta02 y annotation-experimental 1.5.0. No se ejecutó la batería instrumentada completa. Se retiraron los dos paquetes temporales. La app habitual quedó intacta.
