# Consolidación global de PixelPals

Primera revisión conjunta de las doce mascotas, en bebé y adulto. Se compararon Inicio y escritorio con el código local sobre `6926204`. La aplicación de prueba usa un identificador temporal y Gradle 8.13 sin conexión. La configuración aislada conserva la etiqueta 2.7.19-debug. Esa etiqueta identifica la plantilla de pruebas, mientras que los archivos de `app/src` proceden del árbol actual.

## El regreso a Inicio

La espera de Menta también afectaba a otras siete mascotas. El reloj de gestos necesitaba entre 8 y 14 segundos disponibles. Antes de que terminase, la mascota podía elegir una siesta, despertar, pasear y volver a dormir. En el recorrido más lento de Taro, el descanso acumuló 71,2 de los 107,2 segundos.

[HomeInstinct](../../app/src/main/java/com/pixelpals/app/feature/home/HomeInstinct.kt) consulta el recuerdo al llegar a una postura estable en Inicio. Si el recuerdo del escritorio ya puede mostrarse, [CompanionMotion](../../app/src/main/java/com/pixelpals/app/feature/home/CompanionMotion.kt) mantiene la animación de espera y [el reloj](../../app/src/main/java/com/pixelpals/app/core/motion/SpeciesInstinct.kt) reserva de 5 a 7 segundos para la primera respuesta. El gesto consume el recuerdo al empezar. Se mantienen los descansos programados, las necesidades, los juegos pedidos y los tiempos entre iniciativas posteriores.

Al ocultar Inicio o el escritorio, Moki, Taro y Patito también esperan al menos cinco segundos disponibles antes de retomar una iniciativa autónoma. La pausa se reinicia si la vista se oculta justo antes de responder. Tela sigue esperando un nodo de la red. Corgi, Ginger y Lumi conservan su propio sistema de recuerdos e invitaciones.

### Comparación controlada

Se cargó la vista de Inicio con una mascota sana y un juego de escritorio registrado 65 segundos antes. Así se respeta el margen de 45 segundos del recuerdo. Se avanzó en pasos de 50 ms con las semillas 4, 19 y 42 para cada edad, sin forzar la postura. Los tiempos se cuentan desde la entrada en Inicio. Son muestras de tiempo simulado, sin incluir el tiempo desde que se jugó ni la carga del atlas.

| Mascota | Mediana anterior, s | Máximo anterior, s | Mediana actual, s |
|---|---:|---:|---:|
| Moki | 19,90 | 41,60 | 5,50 |
| Taro | 32,60 | 107,20 | 5,50 |
| Patito | 19,25 | 40,15 | 5,50 |
| Bloop | 27,50 | 55,95 | 5,50 |
| Angel | 24,75 | 51,45 | 5,50 |
| Diablillo | 15,65 | 32,05 | 5,50 |
| Yuki | 22,85 | 48,30 | 5,50 |
| Menta | 27,65 | 56,20 | 5,50 |
| Tela | 10,20 | 13,35 | 10,20 |

En las 48 secuencias de las ocho mascotas ajustadas, la mediana bajó de 26,75 a 5,50 segundos. Las mismas semillas producen la misma variación inicial. El clip y la continuación del juego dependen de la mascota y su edad. Las seis muestras de Tela sirven de control. [Mediciones anteriores](../../artifacts/consolidacion-global/before.csv) · [Mediciones actuales](../../artifacts/consolidacion-global/after.csv) · [Prueba de regreso](../../app/src/androidTest/java/com/pixelpals/app/feature/home/InstinctEmotionRenderingTest.kt).

## Descanso y cambios de vista

La nube de sueño de Inicio usaba un tamaño fijo salvo en Tela. En Patito bebé llegaba a ocupar más que el cuerpo. [PetDreamPainter](../../app/src/main/java/com/pixelpals/app/feature/care/PetDreamPainter.kt) calcula la proporción con el tamaño del actor en ambas vistas y desplaza los puntos hacia un lado. El escritorio mantiene los límites de su ventana. El tamaño de los cuerpos y las ventanas táctiles se mantiene.

Las láminas emparejan la vista previa de descanso de Inicio con el sueño programado de escritorio. Las tres primeras filas muestran bebés y las tres últimas adultos. Se probaron dos tamaños, ambas orientaciones y movimiento reducido. Cada combinación pasó diez ciclos de sueño y despertar. Los cuatro grupos terminaron las recargas con cero referencias débiles vivas a las vistas anteriores.

| Grupo | Descanso | Alternancia | Recargas |
|---|---|---|---|
| Corgi, Ginger, Lumi | [Antes](../../artifacts/consolidacion-global/antes/companion-rest.png) · [Después](../../artifacts/consolidacion-global/companion-rest.png) | [Invitaciones](../../artifacts/consolidacion-global/visits-bond.csv) | [24](../../artifacts/consolidacion-global/loads-bond.csv) |
| Moki, Taro, Patito | [Antes](../../artifacts/consolidacion-global/antes/second-rest.png) · [Después](../../artifacts/consolidacion-global/second-rest.png) | [Recorridos](../../artifacts/consolidacion-global/visits-second.csv) | [24](../../artifacts/consolidacion-global/loads-second.csv) |
| Bloop, Angel, Diablillo | [Antes](../../artifacts/consolidacion-global/antes/flyer-rest.png) · [Después](../../artifacts/consolidacion-global/flyer-rest.png) | [Recorridos](../../artifacts/consolidacion-global/visits-flight.csv) | [24](../../artifacts/consolidacion-global/loads-flight.csv) |
| Yuki, Menta, Tela | [Antes](../../artifacts/consolidacion-global/antes/fourth-rest.png) · [Después](../../artifacts/consolidacion-global/fourth-rest.png) | [Recorridos](../../artifacts/consolidacion-global/visits-fourth.csv) | [24](../../artifacts/consolidacion-global/loads-fourth.csv) |

Las vistas Android se alternaron fuera de pantalla durante 30 minutos simulados por combinación, con 1.350 segundos en escritorio y 450 en Inicio. En total fueron 12 horas simuladas y 456 cambios. El primer grupo verifica el intervalo entre invitaciones ignoradas y conserva el plazo de los [juegos retomados](../../artifacts/consolidacion-global/offers.csv). Los demás grupos comprueban que cada edad llega a la fase de confianza aunque se cambie de vista en plena acción. Los contadores de invitaciones y de gestos miden cosas distintas.

En las nueve mascotas con reloj de gestos se registraron ocho interrupciones al cambiar de vista. [Tela adulta](../../artifacts/consolidacion-global/events-fourth.csv) inició la práctica en el segundo 134,75 del escritorio. Al cambiar de vista en el segundo 135, la práctica quedó incompleta. Inicio la volvió a intentar en el segundo 145,20 y el escritorio alcanzó la confianza en el segundo 223,15. [InstinctStory](../../app/src/main/java/com/pixelpals/app/feature/home/InstinctStory.kt) solo guarda un capítulo completado.

## Cobertura de la revisión

- [Matriz de las 24 combinaciones](../../artifacts/consolidacion-global/matriz.csv). Las medianas de regreso quedan vacías para Corgi, Ginger y Lumi porque su sistema utiliza otras señales. En este grupo se comprobaron [las rutinas](../../artifacts/consolidacion-global/routines.txt), [la identidad](../../artifacts/consolidacion-global/identity.txt), [los recuerdos](../../artifacts/consolidacion-global/memories.txt), [los gestos de contexto](../../artifacts/consolidacion-global/context.txt) y [la estrella de Lumi](../../artifacts/consolidacion-global/stars.txt).
- Pasaron [678 pruebas JVM debug](../../artifacts/consolidacion-global/jvm-debug.csv) y [667 release](../../artifacts/consolidacion-global/jvm-release.csv). Android se probó por clases y métodos seleccionados en un emulador API 33. Se activaron temporalmente las animaciones del emulador. La primera pasada de diagnóstico encontró la escala del sistema a cero y no pudo observar el gesto. La comparación usa animaciones activas en las dos versiones.
- Pasaron las pruebas de [cierre de la nube de cuidados](../../artifacts/consolidacion-global/cloud.txt), [proporción de los sueños](../../artifacts/consolidacion-global/dreams.txt), [descanso programado](../../artifacts/consolidacion-global/sleep.txt), [cadencia de reposo y despertar](../../artifacts/consolidacion-global/quiet.txt) y [ciclos de descanso](../../artifacts/consolidacion-global/rest.txt).
- La validación se hizo por pasos. La primera prueba prolongada y las recargas precedieron al último ajuste de la pausa interrumpida. Después se repitieron las pruebas JVM, [el regreso](../../artifacts/consolidacion-global/return.txt) y [los gestos de Yuki, Menta y Tela](../../artifacts/consolidacion-global/pause.txt).
- La segunda pasada de alternancia cubrió de nuevo [el primer grupo](../../artifacts/consolidacion-global/repeticion/visits-bond.csv), [el segundo](../../artifacts/consolidacion-global/repeticion/visits-second.csv), [el tercero](../../artifacts/consolidacion-global/repeticion/visits-flight.csv) y [el cuarto](../../artifacts/consolidacion-global/repeticion/visits-fourth.csv). Sumando ambas pasadas se comprobaron 24 horas simuladas y 912 cambios de vista. En la repetición coincidieron 12 cambios con gestos en curso. Todas las historias comprobadas alcanzaron la confianza.

## Comprobación en el lanzador del emulador

[LauncherContinuityTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/LauncherContinuityTest.kt) usó el servicio de escritorio y la vista de Inicio montada en una actividad de prueba. Se eligieron Menta y Taro por las esperas observadas. Se prepararon una caricia en Inicio y un juego en el escritorio con 65 segundos de antigüedad. Los tiempos se midieron en tiempo real a partir de la disponibilidad de la vista. Hay una muestra por combinación.

| Caso | Reaparición de la ventana | Gesto de cercanía en escritorio | Respuesta al juego en Inicio |
|---|---:|---:|---:|
| [Menta bebé](../../artifacts/consolidacion-global/live-MENTA-BABY.csv) | 384 ms | 11,95 s | 5,67 s |
| [Menta adulta](../../artifacts/consolidacion-global/live-MENTA-ADULT.csv) | 161 ms | 16,28 s | 6,12 s |
| [Taro bebé](../../artifacts/consolidacion-global/live-TARO-BABY.csv) | 689 ms | 23,47 s | 6,33 s |
| [Taro adulto](../../artifacts/consolidacion-global/live-TARO-ADULT.csv) | 747 ms | 11,39 s | 5,31 s |

Los cuatro recorridos cerraron la nube de cuidados al tocar fuera, arrastrar, entrar en Inicio y detener el servicio. Cada respuesta se consumió una vez y el juego completó el capítulo de práctica compartida. La única ventana de mascota se ocultó al entrar en Inicio. Al detener el servicio quedaron cero ventanas de la copia.

Se restauraron la escala de animación y el permiso de superposición del emulador. Se retiraron los dos paquetes temporales. Las evidencias enlazadas están en la carpeta local `artifacts/consolidacion-global`, que Git ignora.

## Límites y siguiente revisión

- Medir más regresos al escritorio, especialmente de Taro bebé. Los 23,47 s incluyen la espera para iniciar el gesto. La ventana ya se veía a los 689 ms.
- [Consolidación visual y proporcional](CONSOLIDACION-VISUAL.md) completada en el emulador. Incluye la comparación de las doce mascotas, el apoyo al cambiar de etapa y el contacto con los juguetes.
- La selección instrumentada cubre las vistas y las interacciones descritas. Quedan la batería instrumentada completa, la convivencia manual en un teléfono durante varios días y las mediciones de autonomía con una batería fiable.
