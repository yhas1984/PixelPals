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

## Cuarta tanda · Yuki, Menta y Tela

Para enseñarles vuestra hora de jugar, completa **Jugar** con la misma mascota a una hora parecida en tres días consecutivos. Puedes alternar entre Inicio y escritorio. En **Nuestras rutinas** se ve la franja aprendida. Al día siguiente, deja a la mascota a la vista en esa franja antes de abrir los cuidados.

| Mascota | Bebé | Adulto |
|---|---|---|
| Yuki | Forma un pequeño muñeco de nieve. La segunda bola rebota y el muñeco saluda dos veces. | Coloca la cabeza de una vez. El muñeco saluda con un movimiento más lento. |
| Menta | Se inclina hacia un brote y acompaña dos vaivenes de una flor de cinco pétalos. | Hace florecer antes una ramita con siete pétalos y se mece una vez. |
| Tela | Teje una estrella con cinco puntadas y la balancea dos veces. | Termina de tejer antes y balancea la estrella con un solo movimiento más corto. |

### Cuándo aparece

El [horario](../../app/src/main/java/com/pixelpals/app/feature/home/HabitSchedule.kt) da un voto por día a los juegos completados y pierde fuerza con la ausencia. Se requieren al menos tres fechas, 27 puntos y 90 minutos desde el último encuentro registrado o invitación. La mascota espera a estar quieta con 60 de energía o más. El descanso, la atención a necesidades y las emociones pendientes tienen prioridad. El movimiento reducido suspende el ritual.

La [reserva diaria](../../app/src/main/java/com/pixelpals/app/feature/home/SharedHabits.kt) se comparte entre etapas y vistas desde el comienzo del gesto. Si se interrumpe, la mascota omite el saludo final y conserva la reserva. El capítulo de historia pendiente se mantiene en ambos casos. Solo se registra como respuesta el primer juego completado durante los dos minutos siguientes. Ver la animación no añade partidas, emociones ni premios. Los hábitos se guardan en el dispositivo y se borran al importar otra partida.

### Validación en el OnePlus

[PauseRitual](../../app/src/main/java/com/pixelpals/app/core/motion/PauseRitual.kt) coordina el ritmo y las poses con [el dibujo de los objetos](../../app/src/main/java/com/pixelpals/app/core/visuals/PauseRitualPainter.kt). El gesto dura 4,65 segundos en bebé y 4,1 en adulto, antes del saludo. Las dos vistas usan los mismos tiempos de animación.

- [Secuencias en Inicio](../../artifacts/cuarta-tanda/fase-5/ritual-inicio.png) y [en escritorio](../../artifacts/cuarta-tanda/fase-5/ritual-escritorio.png). Cada fila muestra el 16 %, 32 %, 45 %, 55 %, 68 % y 82 % del gesto. Se comparan las dos etapas de cada mascota.
- [PauseStoryRenderingTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/PauseStoryRenderingTest.kt) prepara tres fechas de juego alternando el origen. Cada recorrido comienza con su propia copia del historial. Tras el ritual de bebé, la prueba mantiene el historial, recrea la mascota como adulta en la vista opuesta y verifica que reanude la práctica. También interrumpe los gestos por calor, nube de cuidados, caza o pausa de la vista. Comprueba en escritorio los límites del dibujo cada 32 ms, con tamaño lógico de 192 px y alfa mínimo de 8.
- Panel de 320 dp para Yuki ([ES](../../artifacts/cuarta-tanda/fase-5/routine-es-yuki.png), [EN](../../artifacts/cuarta-tanda/fase-5/routine-en-yuki.png)), Menta ([ES](../../artifacts/cuarta-tanda/fase-5/routine-es-menta.png), [EN](../../artifacts/cuarta-tanda/fase-5/routine-en-menta.png)) y Tela ([ES](../../artifacts/cuarta-tanda/fase-5/routine-es-tela.png), [EN](../../artifacts/cuarta-tanda/fase-5/routine-en-tela.png)).
- [SharedHabitsTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/SharedHabitsTest.kt) simula una semana de juegos aceptados, ignorados y cancelados. [CompanionContinuitySoakTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/CompanionContinuitySoakTest.kt) comprueba para las doce especies la persistencia de la primera respuesta y la reserva al volver a abrir la aplicación en otro proceso.

En la [compilación aislada](../../artifacts/cuarta-tanda/fase-5/build.txt) pasaron 675 pruebas JVM de debug y 664 de release. En el OnePlus pasaron [6 de historias y rituales](../../artifacts/cuarta-tanda/fase-5/oneplus.txt), [13 de hábitos](../../artifacts/cuarta-tanda/fase-5/habits.txt) y la [escritura y lectura en procesos distintos](../../artifacts/cuarta-tanda/fase-5/reinicio.txt). La [regresión conjunta](../../artifacts/cuarta-tanda/fase-5/regresion.txt) terminó sin resultado completo. Las 19 clases pasaron por grupos con [22 pruebas de gestos, historias y emociones](../../artifacts/cuarta-tanda/fase-5/grupo-1.txt), [7 de restauración y recursos](../../artifacts/cuarta-tanda/fase-5/grupo-2.txt) y [40 de movimiento, interacción y descanso](../../artifacts/cuarta-tanda/fase-5/grupo-3.txt).

En las 72 capturas finales se revisó la formación del muñeco, el apoyo del tallo y la unión de la seda a una punta de la estrella. Los paneles y las secuencias se dibujaron en memoria con las vistas Android de la copia temporal y tiempo de animación simulado. La convivencia prolongada con el lanzador real queda para la fase 6.
