# Fase 5 · Del escritorio a Inicio y de vuelta

23 de diciembre de 2026 · OnePlus NE2213, Android 16 (API 36) · Base local `a45baa0` con cambios locales, versión de desarrollo 2.7.17 (52). Se utilizó una instalación temporal con datos propios. Esta ronda añade pruebas y documentación.

**Resultado principal.** En las seis combinaciones de mascota y etapa apareció el recuerdo en ambas direcciones. El mayor riesgo es la espera de Corgi adulto. La reacción llegó casi un minuto y medio después de volver al escritorio. El usuario puede haber cambiado de pantalla para entonces.

## Lanzador real

[Prueba de servicio y ventanas](../../app/src/androidTest/java/com/pixelpals/app/feature/home/LauncherContinuityTest.kt) · [Primer intento](../../artifacts/validacion-fase5/escritorio/launcher1.txt) · [Repetición](../../artifacts/validacion-fase5/escritorio/launcher2.txt) · [Tiempos](../../artifacts/validacion-fase5/escritorio/launcher2-launcher.csv) · [Muestras de espera](../../artifacts/validacion-fase5/escritorio/launcher2-waiting.csv)

Se inició `PetService` con permiso de superposición y se comprobó la presencia de una única `PetView` de tipo `TYPE_APPLICATION_OVERLAY`. Se observó el foco del lanzador de OnePlus mediante ADB. Para Inicio se montaron las vistas reales `HomeSceneView` e `InvitationRoom` dentro de una actividad de prueba. Se inyectó una caricia en Inicio y un juego en el escritorio mediante `CompanionResponses.remember`. La prueba cubre la respuesta posterior al encuentro. Quedan fuera la navegación completa por la app y la ejecución manual de los cuidados.

| Mascota | Etapa | Hasta mostrar el escritorio¹ | Recuerdo de caricia en escritorio | Recuerdo del juego en Inicio |
| --- | --- | ---: | ---: | ---: |
| Corgi | Bebé | 364 ms | 4,71 s | 41 ms |
| Ginger | Bebé | 542 ms | 6,47 s | 41 ms |
| Lumi | Bebé | 598 ms | 2,27 s | 41 ms |
| Corgi | Adulto | 589 ms | **85,78 s** | 40 ms |
| Ginger | Adulto | 587 ms | 6,44 s | 40 ms |
| Lumi | Adulto | 596 ms | 2,26 s | 41 ms |

¹ Desde que termina el cierre de la actividad hasta detectar la vista visible y animándose por primera vez. Las otras columnas miden desde que el escritorio está visible o la habitación tiene foco hasta detectar la reacción activa. El sondeo se realiza aproximadamente cada 40 ms. Son tiempos de estado interno de una pasada, sin medir la presentación del píxel en pantalla.

En cada caso el escritorio quedó oculto y pausado con Inicio en primer plano. Se reutilizó la misma vista de escritorio. En los tres segundos observados al salir por segunda vez no se detectó una repetición del recuerdo, del agradecimiento ni del saludo. La nube estaba cerrada en los puntos de control. Al detener el servicio se comprobó que quedaban cero vistas de mascota.

### Por qué investigar a Corgi adulto

La [primera ejecución](../../artifacts/validacion-fase5/escritorio/launcher1-launcher.csv) completó las tres etapas bebé y falló al agotar 20 s en Corgi adulto. La repetición mantuvo la exigencia de recibir la caricia y amplió la observación hasta el plazo de 180 s de [SharedFeeling](../../app/src/main/java/com/pixelpals/app/feature/home/CompanionResponses.kt). **La demora sigue abierta.** Cambiar el plazo de la prueba permite medirla.

[PetView](../../app/src/main/java/com/pixelpals/app/PetView.kt#L691) exige disponibilidad, postura compatible y ausencia de otros gestos. [CorgiBehavior](../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/CorgiBehavior.kt#L405) permite invitar mientras camina, pero exige la postura alerta para señalar. En 2.031 muestras de Corgi adulto, la primera con ambos permisos, sin rutina, invitación, burbuja ni reacción activa y con capacidad de respuesta llegó a los 84,37 s. La traza cubre parte de las condiciones de la vista. Falta medir la frecuencia del retraso con más perfiles antes de decidir si se debe reservar una pausa breve para recordar.

## Convivencia acelerada

[Prueba de visitas alternas](../../app/src/androidTest/java/com/pixelpals/app/feature/home/CompanionEnduranceTest.kt) · [Controlador de invitaciones](../../app/src/main/java/com/pixelpals/app/feature/home/CompanionInitiative.kt)

Se probaron tres horarios de invitación, tres especies y dos etapas. Cada caso acumula 22 min 30 s de escritorio y 7 min 30 s de Inicio, repartidos en 20 visitas. Total de **9 horas simuladas y 342 cambios**. Se avanzó una sola vista cada vez en pasos de 50 ms, con dibujo periódico fuera de pantalla. Se fijó la hora de decisión de las invitaciones, se desactivó el descanso programado y se mantuvo el perfil sano, con energía 75 y vínculo 35. Algunos temporizadores internos siguen el reloj real del móvil. La prueba mide las decisiones y el traspaso entre vistas. No mide la autonomía ni el tiempo real de uso.

El [piloto](../../artifacts/validacion-fase5/escritorio/cycle1-daily.csv) alternaba 135 s y 45 s. Ningún cambio coincidió con una historia activa. Para estudiar ese límite se adelantó la primera salida al segundo 25 y se añadieron los 110 s restantes a la segunda visita al escritorio. Se incluyó la pelota o el ovillo en la habitación. El piloto queda fuera del total.

| Hora de invitación | Nuevas en escritorio | Nuevas en Inicio | Juegos retomados | Primeras propuestas con el perfil inicial |
| --- | ---: | ---: | ---: | --- |
| [12 h](../../artifacts/validacion-fase5/escritorio/cycle12-offers.csv) | 29 | 3 | 3 | Corgi pide juego, Ginger y Lumi piden cariño |
| [17 h](../../artifacts/validacion-fase5/escritorio/cycle17-offers.csv) | 32 | 1 | 6 | Los tres piden juego |
| [22 h](../../artifacts/validacion-fase5/escritorio/cycle22-offers.csv) | 31 | 2 | 2 | Lumi pide juego, Corgi y Ginger piden cariño |

- Hubo **98 invitaciones nuevas** sin respuesta. El intervalo entre la primera y la segunda fue de 184,95 a 254,10 s. Los siguientes fueron de 360,45 a 485,70 s. La vista oculta no presentaba invitaciones y el estado de cuidados se mantuvo estable. La duración desigual y el momento escogido para alternar favorecen que las propuestas nazcan en el escritorio.
- Diez juegos pasaron a Inicio y uno al escritorio. Conservaron identificador y hora de caducidad. Los 11 se contabilizaron aparte de las invitaciones nuevas.
- **Riesgo de repetición.** En los perfiles iniciales se repite dos veces la acción preferida y en la tercera se ofrece la alternativa. A las 17 h las seis secuencias empiezan con juego, juego y cariño. Conviene contrastar si el usuario percibe esa repetición con el vínculo ya desarrollado.
- Mantener la ventana en el mismo sitio puede coincidir con una animación activa. Lumi bebé permaneció 73,55 s en la misma posición y cambió de fotograma 153 veces sin dormir. Se contó el índice de fotograma, sin comparar los píxeles de cada dibujo. [Resumen de mediodía](../../artifacts/validacion-fase5/escritorio/cycle12-daily.csv) · [Tarde](../../artifacts/validacion-fase5/escritorio/cycle17-daily.csv) · [Noche](../../artifacts/validacion-fase5/escritorio/cycle22-daily.csv).

## Persistencia y regresión

- En tres procesos se [guardó un encuentro](../../artifacts/validacion-fase5/escritorio/emotion-write.txt) de juego de seis minutos de antigüedad simulada, se [recuperó la emoción en escritorio](../../artifacts/validacion-fase5/escritorio/emotion-read.txt) y se [comprobó que Inicio no volvía a reclamarla](../../artifacts/validacion-fase5/escritorio/emotion-verify.txt). Se verificó el cambio de proceso para cada paso.
- Se [registraron rituales](../../artifacts/validacion-fase5/escritorio/ritual-write.txt) y se [reabrieron en otro proceso](../../artifacts/validacion-fase5/escritorio/ritual-read.txt). La pelota de Corgi, el rincón de Ginger y las buenas noches de Lumi conservaron la última respuesta. Quedaron disponibles al día siguiente sin repetirse el mismo día simulado.
- [Regresión Android](../../artifacts/validacion-fase5/escritorio/regression.txt) de diez clases en un proceso, **43 de 43**. Incluye la nube de cuidados, arrastre, memoria de infancia, identidad por etapa, estrella de Lumi, teclado y gestos de respuesta. Es una selección de la batería instrumentada. Los ensayos de procesos separados se solapan con el lote.
- Gradle 8.13 sin conexión, Java 17. Compilación debug y de instrumentación correcta. Se compararon las fuentes de la copia de prueba con el árbol local. Los XML de las tareas JVM reutilizadas por Gradle registran 620 pruebas debug y 609 release, sin fallos, errores ni omisiones. Los conjuntos se solapan.
- Se eliminaron la instalación temporal con su permiso de superposición y el paquete de instrumentación temporal. Las instalaciones originales de producción (34), debug (52) y pruebas debug permanecen instaladas. Se comprobaron los permisos de superposición originales. Los registros de texto y CSV son locales y Git los ignora.

## Cómo repetir

La prueba de lanzador necesita Android 10 o superior, una instalación desechable cuyo identificador empiece por `com.pixelpals.app.backupqa`, el permiso de superposición, la pantalla desbloqueada en el lanzador y el servicio inicialmente detenido. Pasar `-e disposablePackage <identificador de la copia>` al ejecutar `LauncherContinuityTest#serviceHidesAndRemembersBothWays`. Recoger `launcher.csv` y `waiting.csv` de la caché antes de desinstalar. La prueba modifica etapa, preferencias e historial de la copia.

Ejecutar `CompanionEnduranceTest#alternatingVisitsRespectUnansweredInvitations` una vez por cada valor de `-e roomHour` (12, 17 y 22). Guardar `daily.csv` y `offers.csv` antes de la siguiente ejecución. Para persistencia ejecutar `CompanionEmotionsTest#processHandoff` con `-e emotionPhase` en orden `write`, `read`, `verify` y `CompanionContinuitySoakTest#answeredRitualSurvivesReopening` con `-e ritualProcess` en orden `write`, `read`. Cada paso requiere una invocación separada en la misma copia.

Sigue pendiente el [diario de convivencia](CONVIVENCIA-FASE-5.csv) de siete días reales por mascota. Registrar si se reconoce el gesto sin pistas, si la respuesta de Corgi llega antes de abandonar el escritorio y si la secuencia de invitaciones resulta insistente. La batería deteriorada del OnePlus limita las conclusiones de autonomía.
