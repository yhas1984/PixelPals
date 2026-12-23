# Fase 5 · Naturalidad emocional en Inicio y escritorio

23 de diciembre de 2026 · OnePlus NE2213, Android 16 · Rama `feat/bebes-evolucion`, base `a45baa0` con cambios locales. [Resultados previos](FASE-5-ESCRITORIO.md).

## Cambios visibles

- **Corgi** puede frenar al detectar un recuerdo pendiente de Inicio mientras pasea en el escritorio. [PetView](../../app/src/main/java/com/pixelpals/app/PetView.kt) comprueba la disponibilidad y [CorgiBehavior](../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/CorgiBehavior.kt) acorta el tramo restante a 0,4 s de animación como máximo. El giro de borde conserva su transición. [CompanionResponses](../../app/src/main/java/com/pixelpals/app/feature/home/CompanionResponses.kt) comprueba otra vez el encuentro antes de marcarlo como visto, una vez que Corgi puede expresarse con las patas apoyadas. Se conserva la caducidad de tres minutos y la prioridad del descanso, los cuidados y el arrastre.
- **Los tres compañeros** comparten entre vistas el historial de las dos últimas invitaciones sin respuesta. Ante la primera propuesta ignorada, Corgi suele insistir en la misma actividad, Ginger cambia y Lumi puede hacer cualquiera de las dos cosas. En las siguientes oportunidades, si la preferencia coincide con la última acción, la probabilidad de cambiar es del 35 % para Corgi, 65 % para Ginger y 50 % para Lumi. Tras dos iguales se cambia de actividad. [CompanionInitiative](../../app/src/main/java/com/pixelpals/app/feature/home/CompanionInitiative.kt) conserva los intervalos, la prioridad de las invitaciones aprendidas y las restricciones por energía. El historial de variación se limpia al responder. Los porcentajes son ajustes de diseño sujetos a validación humana.
- **Lumi** observa cuánto tiempo lleva aproximadamente en la misma posición horizontal. Tras 16 s en etapa bebé o 20 s en adulta, [DailyRoutine](../../app/src/main/java/com/pixelpals/app/feature/home/DailyRoutine.kt) puede ofrecer un paseo corto hacia el interior seguido de un gesto social. [Inicio](../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) y escritorio usan el recorrido y giro propios de cada vista. La rutina espera a una postura libre, respeta las invitaciones y los hábitos de descanso y comida, y requiere energía de al menos 50. Los umbrales indican cuándo considerar el paseo. Los gestos en curso pueden alargar la pausa.

## Verificación

[Regresión de Android](../../artifacts/validacion-fase5/naturalidad/regression-final.txt) de 52 casos en un proceso, todos superados en la instalación aislada. [JVM por clase](../../artifacts/validacion-fase5/naturalidad/jvm.csv) con Gradle 8.13 y Java 17, 625 pruebas debug y 614 release, sin fallos, errores ni omisiones. Los conjuntos se solapan. Quedan fuera otras clases instrumentadas.

[Pruebas de Android](../../app/src/androidTest/java/com/pixelpals/app/feature/home/CompanionEnduranceTest.kt) · [Pruebas de invitaciones](../../app/src/test/java/com/pixelpals/app/feature/home/CompanionInitiativeTest.kt) · [Pruebas de movimiento](../../app/src/test/java/com/pixelpals/app/feature/home/DailyRoutineTest.kt)

En la [prueba de frenado](../../artifacts/validacion-fase5/naturalidad/regression-final-braking.csv) la nube se simuló abierta al registrar la caricia. Tras cerrarse, ambas etapas recorrieron 37 px y activaron el recuerdo en diez pasos de 50 ms de simulación. Se verificó que el recuerdo seguía pendiente mientras la nube estaba abierta y quedó consumido al mostrar la respuesta. Esta medición aísla el frenado. Los 85,78 s anteriores incluían otras actividades y esperas en el lanzador real.

La prueba específica de Lumi adelantó el contador de inmovilidad y comprobó el desplazamiento efectivo en ambas vistas y etapas. La prueba prolongada utilizó los tiempos normales de decisión con un reloj acelerado. Cada sesión alternó 20 visitas durante 30 minutos, con perfil sano, energía 75 y vínculo 35. Se fijó la semilla de las invitaciones para reproducir sus elecciones. Otras decisiones de movimiento y temporizadores pueden variar entre ejecuciones.

| Hora de invitación | Nuevas en escritorio | Nuevas en Inicio | Juegos retomados | Pausa máxima de Lumi bebé / adulta en escritorio |
| --- | ---: | ---: | ---: | ---: |
| [12 h](../../artifacts/validacion-fase5/naturalidad/cycle12-offers.csv) | 29 | 4 | 2 | [28,90 / 27,30 s](../../artifacts/validacion-fase5/naturalidad/cycle12-daily.csv) |
| [17 h](../../artifacts/validacion-fase5/naturalidad/cycle17-offers.csv) | 31 | 2 | 7 | [32,40 / 24,80 s](../../artifacts/validacion-fase5/naturalidad/cycle17-daily.csv) |
| [22 h](../../artifacts/validacion-fase5/naturalidad/cycle22-offers.csv) | 28 | 4 | 3 | [39,45 / 25,00 s](../../artifacts/validacion-fase5/naturalidad/cycle22-daily.csv) |

Las 18 sesiones suman **9 horas simuladas y 342 cambios**. Hubo 98 propuestas nuevas. Ninguna de las 18 secuencias incluyó tres propuestas iguales consecutivas. Once juegos pasaron a Inicio y uno al escritorio con el mismo identificador y plazo. El intervalo mínimo entre las dos primeras invitaciones fue de 180,35 s y entre las siguientes de 360,25 s.

La mayor pausa observada de Lumi bebé en el escritorio pasó de 73,55 a 39,45 s entre las dos rondas. En adulta pasó de 51,70 a 27,30 s. La pausa corresponde a la posición de la ventana. En los 39,45 s de la muestra más larga cambiaron 72 fotogramas. Los máximos de estas muestras no predicen el máximo en otros perfiles.

## Entrega y límites

Se actualizó [PixelPals debug](../../artifacts/validacion-fase5/naturalidad/PixelPals-debug.apk) mediante instalación sobre la versión existente. La APK de desarrollo 2.7.17-debug (52) instalada coincide con la local, SHA-256 `db407de52695da002a485211c3cf059d43b9add916ac6f65b88c68fd3a03986d`. Producción continúa en 2.6.9 (34). Los registros y la APK se conservan localmente en una carpeta ignorada por Git.

Queda repetir la medición del lanzador real con la superposición autorizada en la copia desechable. El ajuste no permaneció abierto y la copia seguía sin permiso. Se retiraron los dos paquetes temporales y se verificaron los permisos originales. También queda contrastar durante [siete días de uso cotidiano](CONVIVENCIA-FASE-5.csv) si se percibe suficiente variedad y si Lumi interrumpe al usuario. Esta ronda no mide autonomía.
