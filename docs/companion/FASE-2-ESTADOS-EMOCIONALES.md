# Fase 2 · Estados emocionales persistentes

Corgi, Ginger y Lumi conservan una experiencia reciente entre Inicio y escritorio. Puede orientar una sola rutina autónoma. La etapa de crecimiento y el carácter aprendido siguen determinando cómo se ejecuta. El estado se aprecia en la acción de la mascota, sin indicadores ni mensajes nuevos.

## Qué deja cada encuentro

| Encuentro confirmado | Estado | Vigencia máxima | Efecto cuando sigue intenso |
| --- | --- | --- | --- |
| Juego de cuidados, juego solicitado terminado o estrella atrapada | Entusiasmo | 30 min | Corgi busca contacto y propone jugar. Ginger observa y juega. Lumi se desplaza y hace magia. |
| Caricia completada o gesto de caricia reconocido en Inicio | Cercanía | 60 min | Corgi se acerca antes de saludar. Ginger inicia el contacto desde donde está y luego se acomoda. Lumi inspecciona el entorno y se acerca. |
| Alimentación, limpieza o descanso completados | Serenidad | 30 min | Paseo más corto, inspección tranquila y pausa de descanso. |
| Alcanzar un objeto señalado en Inicio o interactuar con un objeto visible del escritorio | Curiosidad | 15 min | Explora, inspecciona y busca contacto. Si falta el objeto puede explorar un punto del entorno. |

El evento más reciente sustituye al anterior. La ausencia de información equivale al estado neutro. Una invitación ignorada, un menú abierto, una animación autónoma o un cuidado cancelado no generan emoción. La medicina y el despertar de la hibernación también quedan fuera. Este estado describe a la mascota y no atribuye emociones a la persona.

## Cuándo se nota

1. Durante los primeros **45 segundos** se conserva la respuesta breve que ya existía. Un agradecimiento puede mostrarse una vez. La otra vista puede mostrar el recuerdo breve correspondiente.
2. En la otra vista, la primera rutina compatible puede utilizar el estado a partir de esos 45 segundos. En la vista original espera **tres minutos**. Son plazos mínimos. La postura, los cuidados, los hábitos, el teclado y el descanso pueden retrasar la decisión.
3. La intensidad inicial es 1 cuando el usuario responde a una propuesta, 0,8 en otras interacciones y 0,85 en una exploración compartida. Desciende linealmente hasta cero. Por debajo de 0,4 el juego deja paso a una visita tranquila. Los recorridos generales también se ajustan a la intensidad y a la etapa.
4. Si hay poca energía, una necesidad prioritaria, una rutina de descanso o un gesto explícito, se conserva la decisión pendiente mientras siga vigente. Se evita encadenar dos juegos. La mascota puede elegir una alternativa tranquila para evitar repetir una secuencia reciente.
5. Cuando se inicia la rutina, el estado pendiente se consume para las dos vistas. Si después se interrumpe, la decisión queda tomada. La intensidad se calcula al decidir y la secuencia ya iniciada termina según las reglas habituales.

Estos tiempos son decisiones de diseño iniciales. No se programan trabajos de fondo ni se modifica el estado de salud, el hambre, la higiene, la energía, el vínculo o las recompensas.

## Segunda tanda · Moki, Taro y Patito

Las tres especies también conservan una emoción por mascota, compartida entre ambas edades y vistas. El juego, la caricia, la comida, la limpieza y el descanso deben haber terminado correctamente. Para despertar curiosidad, señala una planta o lámpara colocada en Inicio y espera a que la mascota llegue. Si retiras el objeto o interrumpes el paseo antes de llegar, el estado anterior permanece. La exploración espontánea y los gestos de la propia mascota nunca escriben en el registro.

| Estado | Moki | Taro | Patito |
| --- | --- | --- | --- |
| Entusiasmo | Mira rápidamente a ambos lados y caza | Celebra y visita el molinillo | Abre las alas y despega |
| Cercanía | Mira de frente y asoma la lengua | Saluda con una pata | Abre las alas y se sienta |
| Serenidad | Mantiene una mirada tranquila | Hace una pausa de perfil | Se sienta un momento |
| Curiosidad | Busca con la mirada | Levanta la cabeza | Levanta una pata y vuelve a apoyarla |

[InstinctExpression](../../app/src/main/java/com/pixelpals/app/feature/home/InstinctExpression.kt) selecciona las poses de cada atlas. Las crías las mantienen un 12 % más de tiempo. Por debajo de 0,4 de intensidad el entusiasmo se expresa con una pausa serena. En el escritorio Moki mantiene la orientación de la superficie a la que está agarrado, incluido el borde superior.

El primer gesto autónomo compatible puede utilizar la emoción tras 45 segundos en la otra vista o tres minutos en la de origen. Se espera a que la mascota esté apoyada, visible, sana, con al menos 45 de energía y sin una necesidad prioritaria. Abrir la nube, iniciar cuidados, descansar o activar movimiento reducido impide iniciar el gesto. Una vez iniciado se da por utilizado aunque se interrumpa. Se mantienen independientes las preferencias sociales, las historias y los rituales del primer grupo.

Para comprobar ambas direcciones, [InstinctEmotionRenderingTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/InstinctEmotionRenderingTest.kt) utiliza las vistas de Android con estados de prueba y genera `emotions.png` y `reverse.png`. [InstinctExpressionTest](../../app/src/test/java/com/pixelpals/app/feature/home/InstinctExpressionTest.kt) comprueba las secuencias, las interrupciones y el paso del entusiasmo al reposo. Para comprobar el reinicio, ejecutar `CompanionEmotionsTest#processHandoff` tres veces con el argumento `emotionPhase` en orden `write`, `read` y `verify`.

## Tercera tanda · Bloop, Angel y Diablillo

Las dos edades y las dos vistas usan el mismo registro por mascota. El juego, la caricia, la comida, la limpieza y el descanso generan una emoción cuando termina el cuidado. La curiosidad nace al llegar a una planta o lámpara señalada en Inicio. Allí la mascota reacciona inmediatamente con un gesto suave. El recuerdo queda disponible para una pausa posterior en cualquiera de las vistas.

| Estado | Bloop | Angel | Diablillo |
| --- | --- | --- | --- |
| Serenidad | La cría se retrae y el adulto pone una mirada tierna. | Recoge las alas en oración. El adulto mantiene la pose. | La cría aquieta las alas. El adulto añade una sonrisa. |
| Cercanía | La cría pasa de tímida a tierna. El adulto termina riendo. | La cría extiende la mano y el adulto ofrece una bendición. | La cría sonríe dos veces y el adulto sostiene la sonrisa. |
| Curiosidad | La cría se asoma dos veces con timidez. El adulto ensaya un susto. | La cría trata de alcanzar el halo y el adulto despliega las alas. | La cría infla dos veces las mejillas y el adulto termina sonriendo. |
| Entusiasmo | La cría se ríe y vuelve a asomarse. El adulto sorprende y ríe. | La cría da un doble aleteo y el adulto muestra el halo. | La cría ensaya el soplido y sonríe. El adulto prepara el soplido. |

La primera pausa compatible puede usar la emoción a partir de 45 segundos en la otra vista o de tres minutos en la original. El gesto usa la etapa actual, incluso si la mascota creció tras el encuentro. Al comenzar se consume el registro en ambas vistas. Abrir la nube, descansar, activar movimiento reducido o atender una necesidad prioritaria bloquea el inicio. La espera cuenta dentro de la vigencia.

Con entusiasmo de al menos 0,4 se enlaza el gesto de juego de la fase 2 incluso si tocaba alternar a uno suave. Con 45–59 de energía el vuelo posterior siempre es suave. Por debajo de 45 se espera. El entusiasmo más tenue se convierte en una pausa serena. La acción autónoma no vuelve a generar entusiasmo.

[FlightEmotionTest](../../app/src/test/java/com/pixelpals/app/feature/home/FlightEmotionTest.kt) comprueba las 24 secuencias de poses, la elección de vuelo y la continuidad con un reloj controlado y preferencias en memoria. [InstinctEmotionRenderingTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/InstinctEmotionRenderingTest.kt) añade las dos direcciones de cambio de vista para las seis combinaciones de etapa y especie. Al ejecutarse en Android genera `flight-emotions.png` y `flight-reverse.png`. Para comprobar el reinicio real se usa el mismo procedimiento de tres procesos de la segunda tanda.

## Cuarta tanda · Yuki, Menta y Tela

La fase 3 de estas especies usa una sola experiencia pendiente por mascota. El cuidado completado en Inicio puede influir en el escritorio y viceversa. Si la mascota crece durante la espera, se interpreta la emoción con el cuerpo adulto y la antigüedad original. El formato de progreso v3 admite las doce mascotas.

| Estado | Yuki | Menta | Tela |
|---|---|---|---|
| Serenidad | Se inclina y sonríe con los ojos cerrados. | Se recoge y mantiene una inclinación leve. | Hace una pausa sobre el hilo. |
| Cercanía | El bebé levanta las dos ramas y el adulto saluda con una. | Se inclina hacia un corazón mientras mantiene la base enroscada. | Cambia de postura sobre el mismo hilo. El corazón conserva su orientación incluso si la araña cuelga boca abajo. |
| Curiosidad | Observa el copo a la altura de su gorro. | Sigue una hoja suspendida con la cabeza. | Examina una gota sobre una hebra. |
| Entusiasmo | Abre los brazos y devuelve el copo. | Se prepara y sigue la caída de la hoja. | Se prepara y teje dos hebras de bebé o tres de adulta. |

En Inicio, señala una planta o lámpara colocada. Yuki y Menta se acercan al objeto. Tela sigue los hilos hasta el nudo más próximo y una caza puede interrumpirla. La curiosidad queda guardada únicamente al llegar. Cancelar la visita o retirar la decoración antes de llegar conserva el estado anterior.

La respuesta de [PauseGesture](../../app/src/main/java/com/pixelpals/app/core/motion/PauseGesture.kt) empieza en una parada segura. La intensidad determina su duración. Con entusiasmo de al menos 0,4 le sigue el juego propio de la mascota, suave si la energía está entre 45 y 59. Por debajo de 0,4 responde con serenidad. La vista previa, el calor de Yuki, las necesidades urgentes, la nube de cuidados, el movimiento reducido y el descanso dejan pendiente la decisión mientras siga vigente. Si Menta está atravesando la pantalla esperará a enroscarse.

### Validación de la cuarta tanda

Pasaron 670 pruebas JVM en debug y 659 en release. En una copia temporal aislada del OnePlus pasaron las tres pruebas de dibujo y exploración, las 59 de regresión seleccionadas y la secuencia de escritura, lectura y comprobación en tres procesos. Queda para la fase 6 observar los tiempos en el lanzador real durante el uso cotidiano.

[Inicio](../../artifacts/cuarta-tanda/fase-3/emotion-Inicio.png) · [Escritorio](../../artifacts/cuarta-tanda/fase-3/emotion-Escritorio.png) · [Pruebas de dibujo](../../artifacts/cuarta-tanda/fase-3/oneplus.txt) · [Reinicio](../../artifacts/cuarta-tanda/fase-3/reinicio.txt) · [JVM](../../artifacts/cuarta-tanda/fase-3/build.txt) · [Regresión](../../artifacts/cuarta-tanda/fase-3/regresion.txt)

[PauseEmotionTest](../../app/src/test/java/com/pixelpals/app/feature/home/PauseEmotionTest.kt) compara las 24 secuencias por especie, etapa y estado. [PauseEmotionRenderingTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/PauseEmotionRenderingTest.kt) ejercita las 48 combinaciones de esas secuencias y las dos vistas Android. La quinta columna muestra la continuación del entusiasmo. Las pruebas usan encuentros con fecha simulada y dibujan las vistas en memoria en el OnePlus. La exploración real de una planta se comprueba por separado en Inicio. [CompanionEmotionsTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/CompanionEmotionsTest.kt) comprueba crecimiento y restauración. En tres procesos distintos también se verificó que el primer proceso pudiera guardar la emoción, el segundo utilizarla y el tercero encontrarla ya consumida.

## Persistencia y restauración

[CompanionEmotions](../../app/src/main/java/com/pixelpals/app/feature/home/CompanionEmotions.kt) guarda por especie un único registro en las preferencias locales del compañero. Incluye la emoción, la intensidad inicial, el origen, el instante y el identificador del evento. Las comprobaciones y la escritura se coordinan entre las dos vistas. Una repetición del último identificador no vuelve a crear un estado ni vuelve a sumar la preferencia. La etapa no forma parte de la clave.

[CompanionResponses](../../app/src/main/java/com/pixelpals/app/feature/home/CompanionResponses.kt) conserva la memoria breve y registra los cuidados confirmados. Para las tres primeras mascotas, [DailyRoutine](../../app/src/main/java/com/pixelpals/app/feature/home/DailyRoutine.kt) decide cuándo utilizar la experiencia. Las otras nueve esperan una pausa de [HomeInstinct](../../app/src/main/java/com/pixelpals/app/feature/home/HomeInstinct.kt) o de `PetView`. [Inicio](../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) y [escritorio](../../app/src/main/java/com/pixelpals/app/PetView.kt) comparten el mismo registro.

El [formato de progreso v3](../../app/src/main/java/com/pixelpals/app/data/backup/ProgressBackup.kt) admite un bloque opcional de estados pendientes. Se conserva el instante original. El [restaurador](../../app/src/main/java/com/pixelpals/app/data/backup/ProgressBackupManager.kt) descarta estados vencidos, futuros o ya consumidos en ese dispositivo. Las copias antiguas sin ese bloque arrancan en neutro. Los agradecimientos breves no se exportan y se retira la referencia al encuentro local anterior al restaurar.

La vigencia usa la hora del dispositivo. Si la fecha del evento está en el futuro o el reloj retrocede respecto a la última comprobación guardada, se descarta el estado pendiente. Una copia creada antes de consumir el estado y abierta en otro dispositivo solo conoce los datos que contenía al exportarse.

## Cómo probarlo

- Termina un juego con una mascota sana en Inicio. Pasa al escritorio y observa su siguiente rutina disponible tras 45 segundos. Repite con una caricia desde el escritorio y vuelve a Inicio.
- Cambia de mascota antes de que llegue la rutina y regresa mientras el estado siga vigente. La mascota intermedia conserva su propia experiencia.
- Tras el primer uso, cambia de vista de nuevo. Puede haber movimientos parecidos por la personalidad y las rutinas normales. El mismo evento no se consume dos veces.
- Para aislar la prueba del cansancio, utiliza una mascota con energía de al menos 50 y sin cuidados pendientes.

Las pruebas de [decisión y caducidad](../../app/src/test/java/com/pixelpals/app/feature/home/EmotionalStateTest.kt) usan un reloj controlado. Las de [cambio de vista](../../app/src/androidTest/java/com/pixelpals/app/feature/home/SignalRenderingTest.kt) inyectan encuentros confirmados con fechas anteriores y comprueban las decisiones en las vistas reales. Las de [persistencia](../../app/src/androidTest/java/com/pixelpals/app/feature/home/CompanionEmotionsTest.kt) incluyen tres ejecuciones de instrumentación con procesos distintos. Las de [restauración](../../app/src/androidTest/java/com/pixelpals/app/data/backup/ProgressBackupManagerTest.kt) usan preferencias aisladas y una base de datos en memoria. Queda por evaluar la naturalidad de los intervalos en el uso cotidiano.
