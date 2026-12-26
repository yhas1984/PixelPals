# Yuki y el trineo

[Comparar las cuatro bajadas](../../../artifacts/yuki-trineo/yuki-trineo.mp4) · [Cima](../../../artifacts/yuki-trineo/cima.jpg) · [Salto](../../../artifacts/yuki-trineo/salto.jpg) · [Frenada](../../../artifacts/yuki-trineo/frenada.jpg)

## Cómo jugar

En Inicio, toca el trineo o elige **Lanzarse en trineo**. Yuki salta a la manta mientras se forma una pista de nieve. Siempre se lanza cuesta abajo, despega de la rampa y aterriza al otro lado. Si quieres darle impulso, toca el copo azul en la cima o usa **Tocar el copo para saltar más alto**. Solo se puede dar un impulso por bajada.

El bebé abre los ojos durante el salto y da un pequeño bote al aterrizar. El adulto levanta los brazos, llega más lejos y frena en la nieve. El look Aviador conserva las gafas y añade un trazo dorado a la estela. Al final Yuki salta por delante del trineo, lo empuja de vuelta a su sitio y regresa andando.

## Movimiento y dibujo

- [YukiSledPlay](../../../app/src/main/java/com/pixelpals/app/feature/home/YukiSledPlay.kt) calcula la pendiente, el apoyo del patín trasero, el ángulo de despegue, la trayectoria parabólica y la frenada. La base del cuerpo sigue el punto de apoyo de la manta cuando se inclina el trineo. Al bajarse, Yuki y el trineo siguen trayectorias independientes.
- [YukiSledPainter](../../../app/src/main/java/com/pixelpals/app/feature/home/YukiSledPainter.kt) dibuja la pista, las huellas, la nieve y la sombra en el suelo. La [comparación de los ajustes](../../../artifacts/yuki-trineo/ajustes.jpg) muestra la primera versión a la izquierda y la corrección del patín y la iluminación nocturna a la derecha.
- [HomeLocomotion](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt) usa las poses de los atlas existentes, con la misma escala de crecimiento que en el resto de Inicio. Se reutiliza el trineo de madera. La pista se retira al terminar y se conservan las posiciones de los muebles.
- [SignatureVisit](../../../app/src/main/java/com/pixelpals/app/feature/home/SignatureVisit.kt) conserva la memoria y el ritmo de las visitas, refleja la bajada cuando el trineo está a la derecha y reanuda el paseo desde donde aterriza Yuki.

## Comprobaciones en el OnePlus NE2213

| Recorrido con impulso | Fotogramas | Poses de la acción | Altura máxima de los patines sobre la pista |
|---|---:|---:|---:|
| [Bebé original](../../../artifacts/yuki-trineo/clips/BABY-BASE.mp4) | 455 | 11 | 191,9 |
| [Bebé Aviador](../../../artifacts/yuki-trineo/clips/BABY-LOOK.mp4) | 455 | 11 | 191,9 |
| [Adulto original](../../../artifacts/yuki-trineo/clips/ADULT-BASE.mp4) | 451 | 10 | 222,1 |
| [Adulto Aviador](../../../artifacts/yuki-trineo/clips/ADULT-LOOK.mp4) | 451 | 10 | 222,1 |

Las [mediciones](../../../artifacts/yuki-trineo/medidas.csv) usan la cuadrícula de Inicio de 1000 × 760 unidades. La altura se mide desde la pista de aterrizaje. El vídeo conjunto alinea la subida al trineo. Los clips individuales incluyen la aproximación y el regreso.

- [769 pruebas JVM](../../../artifacts/yuki-trineo/jvm.csv) sin fallos ni omisiones. [YukiSledPlayTest](../../../app/src/test/java/com/pixelpals/app/feature/home/YukiSledPlayTest.kt) compara la trayectoria con y sin impulso, el contacto, el aterrizaje y la recuperación en cinco ubicaciones y tres ritmos. [SignatureVisitTest](../../../app/src/test/java/com/pixelpals/app/feature/home/SignatureVisitTest.kt) comprueba el asiento durante la bajada y la separación tras el salto de salida.
- [13 pruebas instrumentadas seleccionadas](../../../artifacts/yuki-trineo/corners.log) y [control de interrupciones](../../../artifacts/yuki-trineo/geometry.csv). [YukiSledRenderingTest](../../../app/src/androidTest/java/com/pixelpals/app/feature/home/YukiSledRenderingTest.kt) cubre el toque, el doble toque, el arrastre, la pulsación larga, la cancelación, la accesibilidad y la bajada automática. Al simular calor, el paseo se interrumpió en ambas etapas y volvió a estar disponible al enfriarse.
- [Exportación](../../../artifacts/yuki-trineo/sequence.log) de 1.812 fotogramas y [verificación de las imágenes](../../../artifacts/yuki-trineo/archivo.log), incluidas 256 muestras de cuatro distribuciones de la habitación.

[Procedimiento reproducible](../../../tools/animation_audit/README.md#yukis-sled). El OnePlus dibujó la vista de Inicio en memoria con pasos de 50 ms y gestos simulados. La prueba deja fuera la latencia táctil y la fluidez real en pantalla. El proyecto aislado usó Gradle 8.13, ViewPager2 1.1.0-beta02 y annotation-experimental 1.5.0. Se retiraron los dos paquetes temporales.
