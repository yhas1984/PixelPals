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

## Segunda tanda · Moki, Taro y Patito

Completa **Jugar** en cuidados a una hora parecida en tres días distintos. Puedes alternar entre Inicio y escritorio y pasar de bebé a adulto. Consulta **Nuestras rutinas** en Inicio para ver el horario aprendido. En la siguiente fecha, deja a la mascota despierta en esa franja y espera una pausa natural antes de jugar. Se usa el mismo calendario local, puntuación mínima y periodo de dos semanas del primer grupo.

| Mascota | Ritual aprendido | Diferencia de edad |
| --- | --- | --- |
| Moki | Sigue al insecto, lo deja alejarse y espera a que vuelva para atraparlo. Al terminar asoma la lengua. | La vigilancia previa dura 1,8 s de bebé y 1,35 s de adulto, en tiempo de animación. |
| Taro | Visita el molinillo, sigue dos ráfagas separadas por una pausa y vuelve para saludar con la pata. | Las aspas giran menos para la cría. Si el molinillo taparía el saludo en Inicio, Taro busca un punto libre cerca. |
| Patito | Vuela, aterriza, gira en el suelo y vuelve volando al punto de partida. Abre las alas al llegar. | La cría viaja más bajo, recorre menos distancia y descansa más entre los dos vuelos. |

[SharedHabits](../../app/src/main/java/com/pixelpals/app/feature/home/SharedHabits.kt) reserva el día al empezar el gesto en una vista disponible. Hace falta energía de al menos 50 y una pausa de 90 minutos desde el último encuentro registrado. Los cuidados, las necesidades prioritarias, el descanso y el movimiento reducido tienen prioridad. Si abres cuidados o cambias de vista durante el ritual, se interrumpe y conserva la reserva del día. Un intento que no llegó a empezar deja el ritual disponible.

Las emociones pendientes tienen su propio turno. Un ritual sustituye una salida autónoma y conserva el capítulo pendiente de la historia. Los gestos no conceden premios ni enseñan hábitos. Si completas un juego en los dos minutos siguientes se registra la primera respuesta. Estos hábitos son locales y se eliminan al importar otra partida.

### Pruebas de la segunda tanda

- [InstinctRitualTest](../../app/src/test/java/com/pixelpals/app/feature/home/InstinctRitualTest.kt) cubre el regreso del insecto, las dos ráfagas, el espacio para saludar y el vuelo de ida y vuelta.
- [InstinctStoryRenderingTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/InstinctStoryRenderingTest.kt) prepara tres fechas de juego y dibuja cada ritual y su cierre en ambas vistas con las dos edades. La lámina `instinct-rituals.png` usa copias independientes del historial para comparar ambas vistas el mismo día.
- [SharedHabitsTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/SharedHabitsTest.kt) comprueba las reservas, la respuesta, el descanso, la restauración y el panel en español e inglés. Para comprobar la persistencia, ejecutar `CompanionContinuitySoakTest#answeredRitualSurvivesReopening` en procesos distintos con el argumento `ritualProcess` primero en `write` y luego en `read`.

## Tercera tanda · Bloop, Angel y Diablillo

En esta tanda, los rituales corresponden a la fase 5 del [plan](PLAN-VIDA-PROPIA.md). Para probarlos, completa **Jugar** con la misma mascota a una hora parecida en tres días consecutivos. Puedes alternar entre Inicio y escritorio. Abre **Nuestras rutinas** en Inicio para consultar el horario. Al día siguiente, deja que la mascota haga una pausa en esa franja antes de iniciar otro cuidado.

| Mascota | Bebé | Adulto |
| --- | --- | --- |
| Bloop | Se asoma con timidez. Dos burbujas se juntan y aparece un corazón que late. | Se vuelve translúcido un instante y se inclina mientras aparece el corazón. |
| Angel | Bate las alas dos veces y enciende tres estrellas. Acerca una a la mano. | Despliega las alas, forma un arco de cinco estrellas y ofrece una en la palma. |
| Diablillo | Prueba a soplar, vuelve a intentarlo y retrocede al lanzar una brasa que se abre en cinco chispas. | Mantiene el soplido y dibuja ocho chispas con menos retroceso. |

### Cuándo aparece

- Solo cuentan los juegos completados en días distintos. Se aplican las reglas de puntuación de las dos últimas semanas. El horario y la presentación diaria son comunes a las dos vistas y se conservan al crecer.
- Se necesitan al menos 60 de energía y 90 minutos desde el último encuentro registrado o invitación. El descanso, los cuidados, las necesidades prioritarias y las emociones pendientes tienen preferencia. Con movimiento reducido se omite la animación.
- El ritual ocupa el turno de un gesto autónomo. El capítulo de historia pendiente se conserva. Si el gesto no llega a empezar, sigue disponible. Si se interrumpe una vez iniciado, la mascota no celebra el final ni repite el ritual ese día.
- Solo el primer juego completado durante los dos minutos siguientes se anota como respuesta. Observar el gesto no otorga premios ni enseña horarios. Al importar otra partida se borran estos hábitos locales.

### Verificación de la tercera tanda

En una instalación temporal del OnePlus se simularon tres días de juego. Las vistas Android se dibujaron en lienzos de tamaño controlado. Las columnas de Inicio y escritorio parten de historiales independientes para poder comparar el mismo día. En otra comprobación se conservó el historial al pasar de bebé a adulto en la vista opuesta. El ritual siguió reservado y la historia continuó por el capítulo pendiente.

- [Comparación en las dos vistas](../../artifacts/tercera-tanda/fase-5/flight-rituals.png) y [seis momentos de cada vuelo](../../artifacts/tercera-tanda/fase-5/flight-sequence.png). Se reforzó el contorno de las estrellas sobre el suelo claro y se alejó el estallido de la cara de Diablillo. La prueba también revisa los cuatro bordes de la ventana de escritorio en cada paso de 32 ms.
- Panel de 320 dp en español e inglés para Bloop ([ES](../../artifacts/tercera-tanda/fase-5/routine-es-bloop.png), [EN](../../artifacts/tercera-tanda/fase-5/routine-en-bloop.png)), Angel ([ES](../../artifacts/tercera-tanda/fase-5/routine-es-angel.png), [EN](../../artifacts/tercera-tanda/fase-5/routine-en-angel.png)) y Diablillo ([ES](../../artifacts/tercera-tanda/fase-5/routine-es-diablillo.png), [EN](../../artifacts/tercera-tanda/fase-5/routine-en-diablillo.png)).
- La ejecución conjunta se interrumpió. En grupos pasaron [7 pruebas de historias y rituales](../../artifacts/tercera-tanda/fase-5/device.txt), [12 de hábitos](../../artifacts/tercera-tanda/fase-5/habits.txt) y [19 de gestos, emociones y descanso](../../artifacts/tercera-tanda/fase-5/emotions.txt). La prueba de persistencia verificó la [escritura](../../artifacts/tercera-tanda/fase-5/process-write.txt) y [lectura en otro proceso](../../artifacts/tercera-tanda/fase-5/process-read.txt) para las nueve mascotas.

Estas pruebas cubren una selección de casos. La convivencia prolongada con la superposición en el lanzador real queda para la fase 6.
