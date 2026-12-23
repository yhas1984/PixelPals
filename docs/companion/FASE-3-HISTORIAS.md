# Fase 3 · Historias emergentes

[Volver al plan](PLAN-VIDA-PROPIA.md) · [Lámina de Inicio y escritorio](../../artifacts/historias-inicio-escritorio.png) · [Resultados de pruebas](../../artifacts/qa-historias.txt)

## Cómo probarlas

En Inicio, deja a la mascota despierta, con energía suficiente y sin necesidades urgentes. Coloca la pelota para Corgi o el ovillo para Ginger. Lumi puede descubrir una estrella sin una decoración. En el escritorio se utiliza la ventana habitual de la mascota. Las dos vistas respetan el movimiento reducido y los horarios de descanso.

El juego aprovecha las invitaciones espontáneas existentes. Tras al menos 20 segundos visibles, la mascota puede invitar cuando esté libre. Su personalidad, la hora, sus hábitos y otras iniciativas influyen en la elección. Entre invitaciones hay una pausa de al menos 150 segundos. Si una queda sin respuesta, aumenta el intervalo siguiente.

| Mascota | Qué observar | Al tocar el objeto | Si dejas pasar el momento |
| --- | --- | --- | --- |
| Corgi | Olfatea la pelota, se separa de ella al rodar y hace el gesto de juego. | Persigue la pelota y vuelve a mirarte. | Se acomoda para descansar. |
| Ginger | Observa el ovillo, mueve la cola y acecha. | Juega con el ovillo en Inicio y hace un salto corto en el escritorio. | Se acicala. |
| Lumi | El orbe se ilumina y aparece una estrella junto a la cola. | La estrella se convierte brevemente en un corazón. | La luz se desvanece. |

Toca el **objeto** para jugar directamente. Tocar la mascota o el botón de la habitación conserva el acceso habitual a cuidados. El juego directo puede dejar un recuerdo emocional cuando termina. No concede premios ni completa cuidados. Ginger también admite la pelota si falta el ovillo. Sin un juguete compatible en Inicio, las invitaciones nuevas pueden usar el gesto habitual.

## Continuidad y límites

[PlayStory](../../app/src/main/java/com/pixelpals/app/feature/home/PlayStory.kt) calcula la preparación, acción, espera y cierre a partir del tiempo restante. La edad y la personalidad ajustan el ritmo. [CompanionInitiative](../../app/src/main/java/com/pixelpals/app/feature/home/CompanionInitiative.kt) comparte un único plazo de diez segundos por invitación. La historia solo vive en memoria mientras se ejecuta la app.

Al cambiar de vista durante la invitación, la nueva vista reconstruye la posición de los objetos y salta los gestos que ya pasaron. Solo la vista que conserva la invitación puede aceptarla. Si faltan el juguete o el espacio necesarios, o quedan menos de 700 ms, se cierra sin volver a ofrecer el juego. Una partida ya aceptada se interrumpe al ocultar la vista. El progreso físico de una persecución no se traslada.

[Inicio](../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) mueve una única copia del juguete y reutiliza los juegos de pelota y ovillo. [PetView](../../app/src/main/java/com/pixelpals/app/PetView.kt) dibuja y detecta el toque en la propia ventana. [DailyRoutine](../../app/src/main/java/com/pixelpals/app/feature/home/DailyRoutine.kt) encadena los movimientos tras aceptar. El menú de cuidados, el sueño y la edición tienen prioridad. Los toques pendientes se comprueban al soltar.

## Verificación y alcance

- [PlayStoryTest](../../app/src/test/java/com/pixelpals/app/feature/home/PlayStoryTest.kt) cubre los gestos de bebés y adultos, la respuesta y la interrupción en cada paso, la caducidad, la transferencia en ambos sentidos y la ausencia de objeto o espacio.
- [OverlayVisibilityPolicyTest](../../app/src/test/java/com/pixelpals/app/feature/overlay/behavior/OverlayVisibilityPolicyTest.kt) comprueba el orden de las señales de visibilidad y las causas de ocultación que impiden transferir la historia.
- [SignalRenderingTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/SignalRenderingTest.kt) usa las vistas Android del proyecto, un reloj controlado y preferencias aisladas. Prueba los toques con las tres especies en ambas vistas, la pausa de Inicio y continuación en el escritorio, la retirada del juguete, la edición, la caducidad durante un toque y la limpieza de efectos. La lámina muestra las dos primeras poses en Inicio y la espera y el cierre en el escritorio.
- La selección instrumentada incluye regresiones de cuidados, memoria, crecimiento, movimiento y descanso. La naturalidad de los intervalos y las transiciones al usar distintos lanzadores Android requieren observación cotidiana. No se ha ejecutado toda la batería instrumentada.

La primera validación del grupo de Corgi, Ginger y Lumi corresponde a `2.7.17-debug (52)`.

## Segunda tanda · Moki, Taro y Patito

Deja a la mascota despierta y sin necesidades urgentes. La primera oportunidad llega tras 8–14 segundos disponibles, cuando se detiene. Las siguientes esperan al menos 32 segundos para Moki y Patito o 50 para Taro. Una pausa de cuidado, un paseo o una emoción pendiente pueden alargar la espera. Para comprobar la continuidad, deja que termine una escena y cambia de vista antes de la siguiente.

| Mascota | Descubrimiento | Práctica | Confianza |
| --- | --- | --- | --- |
| Moki | Sigue con los ojos un insecto que se aleja. | Lanza la lengua y el insecto escapa. | Atrapa el insecto y asoma la lengua. |
| Taro | Observa cómo las aspas oscilan y vuelven al origen. | Sigue media vuelta del molinillo. | Mira una vuelta y media, vuelve y saluda. |
| Patito | Levanta las patas y ensaya con las alas en el suelo. | Hace un vuelo corto. | Vuela más lejos, aterriza y abre las alas. |

**Práctica después de jugar juntos.** Completa un juego después del descubrimiento. Para probarlo, deja pasar 45 segundos con la mascota en pausa y abre la otra vista. En la vista original el entusiasmo puede expresarse a partir de los tres minutos. Si la siguiente salida empieza con ese entusiasmo, Moki se toma un instante extra para apuntar y ya consigue atrapar al insecto durante la práctica. Taro sigue una vuelta completa y Patito vuela al 78 % de su alcance en lugar del 54 %. En ambas variantes queda el capítulo de confianza. Los tres pueden añadir un gesto de cercanía al terminar un capítulo tras jugar contigo. Este gesto también cierra la historia. Las escenas autónomas no generan cuidados, emociones persistentes ni premios.

Moki bebé observa más tiempo. Taro visita el molinillo colocado en Inicio, su juguete inicial o uno temporal cuando no tiene ninguno. En el escritorio usa el temporal. Se espera a que vuelva al punto de partida. Patito bebé vuela más bajo y recorre menos distancia que el adulto. El espacio disponible limita el recorrido.

[InstinctStory](../../app/src/main/java/com/pixelpals/app/feature/home/InstinctStory.kt) conserva el último capítulo terminado y su fecha en las preferencias locales de cada especie. Se comparten entre edades y vistas. Una escena interrumpida por el cambio de vista, la edición, el descanso o la nube se vuelve a intentar desde el principio. Seis horas después del final se puede iniciar otra historia. Mientras tanto continúan las salidas normales. Tras 24 horas sin avanzar en una historia incompleta se vuelve al descubrimiento. Al importar una partida se descartan estos marcadores locales.

[InstinctStoryTest](../../app/src/test/java/com/pixelpals/app/feature/home/InstinctStoryTest.kt) verifica los movimientos y los plazos. [InstinctStoryRenderingTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/InstinctStoryRenderingTest.kt) alterna entre las vistas Android sobre lienzos de prueba, comprueba los dos sentidos, las interrupciones y el cambio de edad. Genera `room-story.png` y `desktop-story.png` en la caché de la copia de prueba.
