# Fase 6 · Moki, Taro y Patito en Inicio y escritorio

**Resultado.** Las seis combinaciones de especie y etapa pasaron el recorrido instrumentado sobre el lanzador del OnePlus. Quedan abiertas la percepción de naturalidad durante una semana y las mediciones de autonomía.

Se probó el código local sobre `7744b48`, versión 2.7.18 (53), con Gradle 8.13 y un identificador de aplicación temporal. El dispositivo fue un OnePlus NE2213 con Android 16 (API 36). Se retiraron la instalación de prueba con su permiso de superposición y la instrumentación. Se conservaron la app normal, la debug y sus pruebas.

## Qué cambia

- [Inicio](../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) cancela la acción local al ocultar o retirar la ventana. Un capítulo a medias queda disponible para un nuevo intento. Solo se conserva el último capítulo terminado. El [test de historia interrumpida](../../app/src/androidTest/java/com/pixelpals/app/feature/home/InstinctStoryRenderingTest.kt) oculta la ventana antes de pausar y comprueba el reintento.
- En Inicio, tras 0,4 s observando sin moverse o 2,5 s de descanso estable, se espera 25 o 64 ms respectivamente antes del siguiente ciclo de pantalla. Se recupera el ritmo normal al despertar o iniciar un gesto, una excursión o una expresión.
- En [escritorio](../../app/src/main/java/com/pixelpals/app/PetView.kt) se consulta el horario una vez por fotograma. Durante el sueño estable los pasos adicionales actualizan el reloj de descanso y los temporizadores. El primer paso sigue evaluando el despertar.

## Lanzador real

[LauncherContinuityTest.instinctsOnLauncher](../../app/src/androidTest/java/com/pixelpals/app/feature/home/LauncherContinuityTest.kt) tardó [337,94 s](../../artifacts/segunda-tanda/fase-6/live3.txt). Cada caso hizo dos recorridos con el servicio real. Se comprobó una sola ventana de mascota de la copia en el escritorio, oculta y en pausa en Inicio. En los seis casos la nube se cerró al tocar fuera, arrastrar, volver a Inicio y detener el servicio. Tras detenerlo quedaron cero ventanas de mascota y de cuidados del proceso observado.

| Mascota | Etapa | Hasta mostrar el escritorio de la mascota | Cercanía en escritorio | Entusiasmo al volver a Inicio |
| --- | --- | ---: | ---: | ---: |
| Moki | Bebé | 88 ms | 20,48 s | 13,16 s |
| Taro | Bebé | 458 ms | 18,06 s | 11,68 s |
| Patito | Bebé | 533 ms | 11,59 s | 21,60 s |
| Moki | Adulto | 563 ms | 20,48 s | 39,85 s |
| Taro | Adulto | 470 ms | 25,07 s | 33,36 s |
| Patito | Adulto | 550 ms | 17,13 s | 13,65 s |

[Datos del lanzador](../../artifacts/segunda-tanda/fase-6/live3-instinct-launcher.csv). La primera espera se midió al salir de la actividad. Las dos siguientes se midieron desde que la vista estuvo disponible, con comprobaciones cada 40 ms. La mascota espera una pausa adecuada. Los tiempos de Moki y Taro adultos al volver merecen seguimiento. Hay una muestra por caso.

El test montó las vistas reales de Inicio dentro de una actividad de prueba, fijó la salud e introdujo una caricia de Inicio y un juego de escritorio en el registro compartido con 65 s de antigüedad para superar el margen de 45 s. Se comprobó el consumo de cada emoción, el juego posterior y la ausencia de repetición inmediata en el escritorio durante 2,4 s. Los toques se enviaron a las ventanas de la copia. Quedan fuera la navegación manual completa, la ejecución del cuidado por una persona y las ventanas de otras instalaciones.

Para repetir, usar una instalación aislada con el prefijo `com.pixelpals.app.backupqa`, el permiso de superposición y el lanzador en primer plano. El argumento de instrumentación `-e disposablePackage` debe coincidir con el paquete de prueba. `-e onlyCase TARO,ADULT` limita la ejecución a un caso. Guardar `cache/instinct-launcher.csv` antes de desinstalar.

## Cambios de vista y memoria

[CompanionEnduranceTest.secondGroupDailyVisits](../../app/src/androidTest/java/com/pixelpals/app/feature/home/CompanionEnduranceTest.kt) alternó 135 s de escritorio y 45 s de Inicio diez veces por caso. Fueron **tres horas de animación simulada** con pasos de 50 ms, 114 cambios de vista y sin respuestas del usuario. Los plazos de varias horas del historial siguen usando el reloj real.

| Caso | Acciones iniciadas en escritorio | En Inicio | Interrumpidas al cambiar |
| --- | ---: | ---: | ---: |
| Moki bebé | 22 | 6 | 1 |
| Taro bebé | 18 | 3 | 1 |
| Patito bebé | 27 | 5 | 0 |
| Moki adulto | 22 | 6 | 1 |
| Taro adulto | 18 | 4 | 2 |
| Patito adulto | 28 | 6 | 0 |

[Resumen](../../artifacts/segunda-tanda/fase-6/s1cycles-instinct-daily.csv) y [secuencia de acciones](../../artifacts/segunda-tanda/fase-6/s1cycles-instinct-events.csv). Los seis casos alcanzaron los tres capítulos en orden. Taro adulto inició el tercero en Inicio a los 175,1 s, cambió de vista a los 180 s y volvió a intentarlo en escritorio a los 208,25 s. Los totales cuentan intentos. No se detectaron cuidados espontáneos, hábitos aprendidos sin interacción ni emociones pendientes al terminar.

En `secondGroupReleasesBothAges` se alternaron edades y orden de carga en ocho rondas. Tras liberar [24 pares de vistas](../../artifacts/segunda-tanda/fase-6/s1loads-companion-reloads.csv) y solicitar la recolección de memoria, ninguna referencia débil seguía viva. Esta comprobación cubre las vistas observadas.

## Reposo y regresión

[QuietRenderingTest.secondGroupKeepsRestAndWakeTiming](../../app/src/androidTest/java/com/pixelpals/app/feature/home/QuietRenderingTest.kt) usó `-e profileQuiet true` y una segunda ejecución con `-e baseline true` para reproducir el ritmo anterior de Inicio en la misma compilación. En seis segundos simulados por caso, a 60 Hz, se pasó de [360 dibujos](../../artifacts/segunda-tanda/fase-6/s1base-quiet.csv) a [90 dibujos](../../artifacts/segunda-tanda/fase-6/s1quiet-quiet.csv). La suma de CPU del hilo en Inicio pasó de 1.835 a 527 ms para los seis casos. En escritorio se verificaron 1.800 fotogramas de seis pasos por caso, el avance de los temporizadores y el despertar. Ambas ejecuciones usaron el mismo código de escritorio.

- [Compilación y JVM](../../artifacts/segunda-tanda/fase-6/build.txt) con 648 pruebas debug y 637 release sin fallos ni omisiones. Se compararon los árboles de fuentes de la copia y el repositorio.
- [56 pruebas dirigidas](../../artifacts/segunda-tanda/fase-6/android.txt), incluidas las de tamaño, descanso, historias, rituales y cuidados. [CareCloudWindowTest](../../app/src/androidTest/java/com/pixelpals/app/feature/care/CareCloudWindowTest.kt) verifica los callbacks de giro, ocultación, sustitución y parada con paneles de actividad y comprueba 120 cierres con botones obsoletos.
- [18 pruebas del primer grupo](../../artifacts/segunda-tanda/fase-6/primer-grupo.txt), incluidas memoria, arrastre, identidad y estrella de Lumi. La batería instrumentada completa sigue pendiente.

## Convivencia pendiente

El teléfono estaba [alimentado por USB](../../artifacts/segunda-tanda/fase-6/live3-battery.txt) y su batería está deteriorada. Las cifras de CPU incluyen instrumentación y la medición de reposo se realizó fuera de pantalla. No hay una estimación de autonomía.

1. Completar el [diario de siete días por mascota](CONVIVENCIA-FASE-6.csv) con cambios de vista, ausencias, gestos reconocidos sin pistas y repeticiones molestas. Anotar en especial las esperas al volver con Moki y Taro adultos.
2. En un teléfono con batería fiable, comparar sesiones de una hora sin cable en Inicio, escritorio y referencia con la mascota desactivada. Repetir tres veces por condición manteniendo brillo y uso similares. El [medidor](../../tools/companion/field_session.py) acepta las seis especies y `--etapa bebe` o `--etapa adulto`. La etapa se indica manualmente. El resumen separa escenario, especie y etapa, incluidos registros antiguos sin edad. Pasaron [siete pruebas del medidor](../../artifacts/segunda-tanda/fase-6/field.txt).
3. Repetir con interrupciones físicas, teclado, bloqueo, accesibilidad y retirada de permisos. Los callbacks simulados cubren parte del recorrido.
