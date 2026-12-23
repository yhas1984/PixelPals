# Fase 4 · Rituales exclusivos

[Plan de trabajo](PLAN-VIDA-PROPIA.md) · [Lámina de Inicio y escritorio](../../artifacts/rituales-inicio-escritorio.png) · [Informe de pruebas](../../artifacts/qa-rituales.txt)

## Cómo reconocerlos

| Mascota | Qué aprende | Qué ocurre en Inicio y escritorio |
| --- | --- | --- |
| Corgi | Juegos compartidos por la tarde, desde las 14 hasta antes de las 20. | Espera a que se acerque la pelota, hace una reverencia y deja que decidas. Puedes tocar la pelota para iniciar el juego. En una habitación sin pelota utiliza el gesto de invitación. |
| Ginger | Caricias repetidas a una hora parecida. | Busca el rincón de esa vista y parpadea sin abrir un menú. Si no tiene un rincón, se queda donde está. Al detectar un lugar nuevo lo observa antes de parpadear. Una segunda caricia confirmada cerca de ese punto consolida el cambio. |
| Lumi | Caricias o descansos en los 90 minutos previos al inicio del descanso programado. | El orbe pierde intensidad, emite un destello y recupera su luz en 2,4 segundos. No hay una estrella para atrapar. La despedida requiere un horario habilitado y se omite si ya está descansando. |

En **Carácter → Nuestras rutinas** se explica el gesto cuando hay datos suficientes. La ficha conserva el recuerdo de infancia al evolucionar. Los horarios son locales y el aprendizaje se comparte entre etapas. Las posiciones se guardan por separado para cada vista.

## Reglas que se pueden ajustar

- [HabitSchedule](../../app/src/main/java/com/pixelpals/app/feature/home/HabitSchedule.kt) considera los últimos 14 días. Usa franjas de media hora y acepta una franja adyacente a cada lado. Cada actividad aporta como máximo un voto por día. Se exigen tres días distintos y al menos uno en la última semana. En caso de empate, la mascota se abstiene.
- Cada fecha aporta 14 puntos menos los días transcurridos y un punto adicional si coincide la franja exacta. [CompanionRitual](../../app/src/main/java/com/pixelpals/app/feature/home/CompanionRitual.kt) y [SharedHabits](../../app/src/main/java/com/pixelpals/app/feature/home/SharedHabits.kt) requieren 27 puntos para la presentación especial. Por eso tres días seguidos suelen bastar y tres fechas muy separadas pueden no bastar. Las muestras que quedan hasta dos días por delante tras un cambio de zona se conservan sin votar hasta que vuelve a llegar su fecha.
- [CompanionInitiative](../../app/src/main/java/com/pixelpals/app/feature/home/CompanionInitiative.kt) comparte el límite de una presentación por mascota y día local. Mantiene el tiempo de espera de las invitaciones, los 90 minutos de pausa después de un encuentro y el límite de energía para jugar. La salud, el descanso y el reencuentro tienen prioridad. Un aniversario disponible precede a una invitación de juego o caricias. Una rutina tranquila de comida o descanso sigue teniendo prioridad sobre la celebración.
- [CompanionResponses](../../app/src/main/java/com/pixelpals/app/feature/home/CompanionResponses.kt) aporta las acciones confirmadas. La presentación solo reserva el día. Se registra por separado la primera acción coincidente completada en los dos minutos siguientes, como indicio de respuesta. Una animación, una cancelación o abrir el menú no aportan votos. Ningún ritual concede recompensas por sí mismo.
- La pelota conserva la espera de diez segundos de [las historias](FASE-3-HISTORIAS.md) al cambiar de vista. La reverencia no se repite al continuar. El parpadeo y la despedida terminan al ocultar la vista y conservan la reserva del día.

## Qué se comprobó

[CompanionRitualTest](../../app/src/test/java/com/pixelpals/app/feature/home/CompanionRitualTest.kt) simula aprendizaje, pérdida de interés, horarios cambiantes, sustitución de preferencias y un descanso que empieza después de medianoche. [SharedHabitsTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/SharedHabitsTest.kt) comprueba preferencias aisladas, cambio de zona y horario de verano, respuesta confirmada, conservación de los rincones, prioridades y textos en español e inglés.

[SignalRenderingTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/SignalRenderingTest.kt) ejecuta las vistas Android del proyecto en el móvil. La lámina muestra el mismo patrón aprendido en dos días simulados consecutivos. Se verifica la reverencia, el parpadeo y la despedida sin estrella jugable, así como la ausencia de acciones aprendidas por observar la animación.

La selección instrumentada cubre regresiones concretas. Sigue pendiente la evaluación en convivencia diaria de la fase 5. No se inyectaron hábitos en la instalación personal del móvil.
