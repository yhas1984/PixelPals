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

La compilación de desarrollo se identifica como `2.7.17-debug (52)` y se distingue mediante el SHA-256 del informe. Los cambios siguen locales.
