# Fase 6 · Bloop, Angel y Diablillo en Inicio y escritorio

Se usó una copia temporal de la aplicación en el OnePlus NE2213, con el código local sobre `6f16957`. Las pruebas separan la animación acelerada, los días de calendario simulados y la observación en el lanzador.

## Pausa al regresar a una vista

En la [primera ejecución](../../artifacts/tercera-tanda/fase-6/antes/daily-instinct-events.csv) siete gestos autónomos empezaron antes de cinco segundos tras cambiar de vista. Angel adulto empezó uno a los 0,2 s en el escritorio y Bloop adulto a los 0,4 s en Inicio. Una vista oculta dejaba de recibir pasos de animación antes de que su reloj pudiera aplicar la pausa habitual.

Ahora [Inicio](../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) y [escritorio](../../app/src/main/java/com/pixelpals/app/PetView.kt) avisan al [reloj de gestos](../../app/src/main/java/com/pixelpals/app/core/motion/SpeciesInstinct.kt) al ocultarse. Para estas tres mascotas se conserva el mayor entre el tiempo pendiente y cinco segundos de actividad. Ocultar dos veces la vista no acumula esperas. Este cambio afecta a los gestos autónomos. El usuario puede seguir tocando, arrastrando y cuidando a su mascota.

## Alternancia de vistas

[CompanionEnduranceTest.flyerDailyVisits](../../app/src/androidTest/java/com/pixelpals/app/feature/home/CompanionEnduranceTest.kt) alternó 135 s de escritorio y 45 s de Inicio diez veces por caso con pasos de 50 ms. Se simularon tres horas de animación en total y 114 cambios de vista. El historial conserva sus plazos de reloj real. Las dos ejecuciones usaron las mismas semillas y la hora de revisión 14.

| Mascota | Etapa | Gestos en escritorio | En Inicio | Interrumpidos al cambiar | Menor espera tras volver |
| --- | --- | ---: | ---: | ---: | ---: |
| Bloop | Bebé | 28 | 4 | 0 | 5,00 s |
| Angel | Bebé | 28 | 5 | 0 | 5,00 s |
| Diablillo | Bebé | 30 | 6 | 1 | 5,00 s |
| Bloop | Adulto | 28 | 4 | 0 | 5,00 s |
| Angel | Adulto | 27 | 5 | 0 | 5,50 s |
| Diablillo | Adulto | 28 | 6 | 0 | 5,70 s |

El [resumen](../../artifacts/tercera-tanda/fase-6/daily-instinct-daily.csv) cuenta gestos iniciados. En la [secuencia posterior](../../artifacts/tercera-tanda/fase-6/daily-instinct-events.csv) no hubo inicios por debajo de cinco segundos. Un gesto ordinario de Diablillo bebé se canceló al abandonar la vista. Las seis combinaciones llegaron hasta confianza en orden y guardaron el último capítulo. No se detectaron cuidados espontáneos, rutinas aprendidas sin jugar ni emociones pendientes al terminar.

## Descanso, memoria y hábitos

- En [24 recargas](../../artifacts/tercera-tanda/fase-6/loads-companion-reloads.csv) se alternaron edades y orden de carga. Al final no seguían vivas las referencias débiles de las vistas observadas.
- Se comprobaron diez ciclos de sueño y despertar por combinación, alternando orientación y movimiento reducido. La [lámina de descanso](../../artifacts/tercera-tanda/fase-6/rest-flyer-rest.png) muestra Inicio y escritorio por pares sobre fondos claros y oscuros.
- En seis segundos simulados por caso, Inicio realizó [90 dibujos](../../artifacts/tercera-tanda/fase-6/quiet-quiet.csv) frente a [360 a 60 Hz](../../artifacts/tercera-tanda/fase-6/base-quiet.csv). La suma de CPU del hilo fue de 641 y 2.455 ms, respectivamente. Ambos recorridos usaron la misma compilación y el segundo forzó el ritmo de referencia. Se verificaron 1.800 fotogramas de escritorio por caso y el despertar. Es una medición fuera de pantalla del ahorro que ya estaba implementado.
- [SharedHabitsTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/SharedHabitsTest.kt) simula siete fechas. Tras tres días de aprendizaje se acepta el ritual, se ignora, se cancela y se acepta otra vez. Solo los juegos completados cuentan. Tras una semana adicional sin jugar se deja de ofrecer ese horario.

## Lanzador real del OnePlus

Las seis ejecuciones de [LauncherContinuityTest.flyersOnLauncher](../../app/src/androidTest/java/com/pixelpals/app/feature/home/LauncherContinuityTest.kt) terminaron con éxito. Se usó el servicio real sobre el lanzador y la vista de Inicio montada en una actividad de prueba. Cada caso hizo dos recorridos. Al entrar en Inicio, la única ventana de mascota de la copia quedó oculta y en pausa. En el escritorio se comprobó su reaparición. La nube se cerró al tocar fuera, arrastrar, entrar en Inicio y detener el servicio. Tras detenerlo quedaron cero ventanas de mascota y de cuidados del proceso observado. Se retiraron la instalación temporal con su permiso de superposición y la instrumentación.

| Caso | Aparición en el escritorio | Cercanía en escritorio | Entusiasmo en Inicio |
| --- | ---: | ---: | ---: |
| [Bloop bebé](../../artifacts/tercera-tanda/fase-6/live-bloop-baby.txt) | 556 ms | 13,57 s | 29,95 s |
| [Angel bebé](../../artifacts/tercera-tanda/fase-6/live-angel-baby.txt) | 595 ms | 19,98 s | 24,53 s |
| [Diablillo bebé](../../artifacts/tercera-tanda/fase-6/live-diablillo-baby.txt) | 536 ms | 14,29 s | 10,67 s |
| [Bloop adulto](../../artifacts/tercera-tanda/fase-6/live-bloop-adult.txt) | 490 ms | 14,92 s | 49,72 s |
| [Angel adulto](../../artifacts/tercera-tanda/fase-6/live-angel-adult.txt) | 595 ms | 11,10 s | 36,06 s |
| [Diablillo adulto](../../artifacts/tercera-tanda/fase-6/live-diablillo-adult.txt) | 576 ms | 9,93 s | 15,45 s |

[Mediciones del lanzador](../../artifacts/tercera-tanda/fase-6/launcher.csv). La primera espera se midió al salir de la actividad. Las otras dos se midieron desde que la vista estuvo disponible, consultando cada 40 ms. Hay una muestra por caso. Conviene repetir las esperas de Bloop y Angel adultos. [HomeInstinct](../../app/src/main/java/com/pixelpals/app/feature/home/HomeInstinct.kt) espera a que la mascota esté observando y sin girar. El registro no separa el tiempo dedicado a cada actividad.

La prueba fijó un estado saludable, preparó un descubrimiento previo e introdujo una caricia desde Inicio y un juego desde el escritorio con 65 s de antigüedad para superar el margen de 45 s. Se verificaron el consumo único de ambas emociones, la práctica compartida al volver a Inicio y su guardado. Se enviaron eventos directamente a las vistas de la copia. Quedan fuera el recorrido manual por la aplicación principal y los cuidados realizados por una persona.

Para repetir, usar una copia desechable con prefijo `com.pixelpals.app.backupqa`, permiso de superposición y el lanzador visible. Pasar `-e disposablePackage` con el identificador de esa copia, y por ejemplo `-e onlyCase BLOOP,BABY`. Recoger `cache/instinct-launcher.csv` después de cada ejecución.

## Regresión y límites

- [Gradle 8.13](../../artifacts/tercera-tanda/fase-6/build.txt) en la copia aislada ejecutó [661 pruebas JVM debug](../../artifacts/tercera-tanda/fase-6/jvm-debug.csv) y [650 release](../../artifacts/tercera-tanda/fase-6/jvm-release.csv). Se volvió a [compilar la instrumentación](../../artifacts/tercera-tanda/fase-6/build-instrumentation.txt) tras ampliar los casos de sueño, hábitos y nube.
- Pruebas dirigidas en el OnePlus por grupos. Pasaron [historias y rituales](../../artifacts/tercera-tanda/fase-6/stories.txt), [hábitos y emociones](../../artifacts/tercera-tanda/fase-6/habits.txt), [gestos, continuidad y sueño](../../artifacts/tercera-tanda/fase-6/emotions.txt) y [dos recorridos de la segunda tanda](../../artifacts/tercera-tanda/fase-6/second.txt). La batería instrumentada completa sigue pendiente.
- [CareCloudWindowTest](../../app/src/androidTest/java/com/pixelpals/app/feature/care/CareCloudWindowTest.kt) usa paneles de actividad. Pasaron [cinco pruebas](../../artifacts/tercera-tanda/fase-6/cloud.txt), incluidos 180 cierres con botones obsoletos y los callbacks de ocultación, pantalla apagada, cambio de configuración, sustitución y parada para nueve mascotas en ambas etapas.
- El teléfono estaba alimentado por USB y su batería está deteriorada. Las cifras de CPU incluyen instrumentación. No permiten estimar la autonomía. El [medidor](../../tools/companion/field_session.py) acepta las nueve especies y distingue ambas edades. Pasaron [siete pruebas](../../artifacts/tercera-tanda/fase-6/field.txt).

## Seguimiento cotidiano

El [diario de siete días](CONVIVENCIA-FASE-6-BLOOP-ANGEL-DIABLILLO.csv) queda en blanco para observaciones reales. Anotar en qué momentos se reconoce un gesto sin pistas, si se repite al cambiar de vista y si la espera resulta natural. Faltan sesiones sin cable con batería fiable y uso cotidiano con teclado, bloqueo e interrupciones físicas.
