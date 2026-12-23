# Continuidad al interrumpir una acción

Se probaron las doce mascotas, en etapa bebé y adulta, tanto en Inicio como en el escritorio. El cambio principal consiste en iniciar el despertar desde la última postura visible. Antes, una interrupción temprana podía llevar al animal directamente a la postura de sueño profundo y hacerlo levantarse desde allí.

## Resultados del despertar

Cada fila incluye 48 combinaciones de mascota, edad y vista. Se compara el cuerpo en el último instante de descanso y en el instante cero del despertar.

| Descanso antes de interrumpir | Saltos antes | Saltos después |
|---|---:|---:|
| 150 ms | 40 | 0 |
| 550 ms | 36 | 0 |
| 1850 ms | 8 | 0 |
| 6000 ms | 0 | 0 |
| **Total** | **84** | **0** |

En la [medición inicial](../../artifacts/consolidacion-transiciones/antes/transitions.csv) hubo 42 diferencias por vista. Yuki ya coincidía en todos los casos. En la [repetición](../../artifacts/consolidacion-transiciones/transitions.csv) se comprobaron también la presencia del cuerpo y el regreso a observación. En otras 48 secuencias se reactivó el horario de sueño durante el despertar. Las mascotas terminaron de incorporarse antes de volver a descansar.

- `HomeLocomotion`, `HomeRestArtwork` y `CompanionMotion` conservan la postura alcanzada al sentarse, recostarse o plegar las alas. Las secuencias de despertar que tienen dibujos propios conservan su temporización.
- `HomeSceneView` mantiene la altura alcanzada por las mascotas flotantes al interrumpir el descenso y evita avanzar dos veces el reloj de Tela cuando se reactiva el horario.

## Gestos, juego y cuidados

- La [prueba inicial](../../artifacts/consolidacion-transiciones/antes/transitions.txt) registró 68 comprobaciones fallidas entre pulsaciones pendientes, toques tardíos y arrastres. `HomeSceneView` y `PetView` descartan esos gestos al pausar. La prueba final también envía una liberación tardía tras reactivar el escritorio.
- Al abrir cuidados desde `LivingHomeFragment`, Inicio termina el juego, incluso si surgió por iniciativa de la mascota. Se verificaron la posición de retorno y la conservación del descanso en las 24 parejas de mascota y edad.
- En el escritorio, `PetView` usa la orientación de la mascota para dormir. `GingerBehavior` conserva la última dirección del ovillo al regresar a reposo. Se probaron ambos sentidos en las dos edades durante seis actualizaciones.
- [RosterTransitionTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/RosterTransitionTest.kt) reúne las cuatro pruebas. Sus [resultados](../../artifacts/consolidacion-transiciones/transitions.txt) se complementan con los de [ventana y postura](../../artifacts/consolidacion-transiciones/window.txt) y [cierre de la nube](../../artifacts/consolidacion-transiciones/carecloud.txt).

## Revisión visual

Cada vídeo tiene tres filas. De izquierda a derecha se ven Inicio bebé, Inicio adulto, escritorio bebé y escritorio adulto. Primero se interrumpe el descanso tras 300 ms. A continuación se dejan transcurrir seis segundos de descanso y se observa el despertar. Se revisaron muestras de entrada, sueño y salida de los cuatro grupos.

| Grupo | Vídeo local |
|---|---|
| Corgi, Ginger y Lumi | [Ver secuencia](../../artifacts/consolidacion-transiciones/transitions-0.mp4) |
| Moki, Taro y Patito | [Ver secuencia](../../artifacts/consolidacion-transiciones/transitions-1.mp4) |
| Bloop, Ángel y Diablillo | [Ver secuencia](../../artifacts/consolidacion-transiciones/transitions-2.mp4) |
| Yuki, Menta y Tela | [Ver secuencia](../../artifacts/consolidacion-transiciones/transitions-3.mp4) |

Los vídeos usan dibujos nativos de Android sobre un fondo de prueba. Inicio muestra el cuerpo con el reloj de movimiento de la habitación. El escritorio utiliza `ScheduledPetSleep` durante el descanso y el despertar, con cama y sueños, y el dibujo de referencia fuera de ese intervalo. La comparación de píxeles excluye cama, sueños y desplazamiento de la ventana para aislar la postura. Los vídeos permiten comparar la sucesión de poses. La fluidez a la frecuencia real de una pantalla requiere una revisión en dispositivo.

Para reproducirlos, ejecutar la clase en una instalación de pruebas con `-e recordTransitions true`, extraer de la caché los 48 archivos `sequence-0.png` a `sequence-47.png` y ejecutar `bash tools/companion/movement_video.sh ENTRADA SALIDA 20/3`. Renombrar los cuatro archivos de `motion-N.mp4` a `transitions-N.mp4`. Cada vídeo contiene 64 muestras a intervalos de 150 ms, sin interpolación, a 1024 × 768.

## Alcance de la comprobación

Se usó una copia aislada en el emulador Android. Pasaron [687 pruebas JVM debug](../../artifacts/consolidacion-transiciones/jvm-debug.csv), [676 JVM release](../../artifacts/consolidacion-transiciones/jvm-release.csv) y [121 pruebas instrumentadas de 37 clases](../../artifacts/consolidacion-transiciones/instrumentacion.csv). Las clases instrumentadas se ejecutaron por separado, por lo que queda abierta la comprobación de interferencias en un mismo proceso. También quedan pendientes la batería instrumentada completa y la convivencia prolongada en un móvil físico.

Las evidencias bajo `artifacts/consolidacion-transiciones` son locales y están excluidas de Git. Se restauró la escala de duración de las animaciones y se retiraron el permiso de superposición y la instalación de prueba del emulador.
