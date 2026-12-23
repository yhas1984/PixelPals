# Fase 1 · Cómo reconocer a Corgi, Ginger y Lumi

Esta entrega amplía la versión local 2.7.17-debug (52) sobre `e373db8` y los cambios locales anteriores. Abarca Inicio y escritorio, con bebé y adulto. El número de versión por sí solo no identifica esta compilación.

## Qué se puede comprobar

En el equipo de pruebas se guardan las [capturas anteriores](../../artifacts/identidad/antes/) y las [capturas posteriores](../../artifacts/identidad/despues/). Cada hoja muestra Inicio encima del escritorio. Las seis columnas corresponden a 0,3, 0,9, 1,6, 2,5, 3,6 y 4,8 segundos de cada situación. La fila WAIT comienza cuando caduca la invitación. La elección de movimientos ambientales puede variar entre ejecuciones.

Los vídeos comparan las tres mascotas, con bebés arriba y adultos abajo. Cada recuadro incluye la habitación y, debajo, el escritorio. Se registraron 96 fotogramas por escena a 20 pasos de simulación por segundo. El vídeo de juego muestra la invitación hasta el momento en que la prueba pulsa el botón. El de espera muestra la reacción al terminar los diez segundos.

| Situación | Qué observar |
| --- | --- |
| [Reencuentro](../../artifacts/identidad/WELCOME.mp4) | La inclinación, la pausa de observación y el saludo de Lumi. |
| [Invitación a jugar](../../artifacts/identidad/GAME.mp4) | El orden de los gestos y la espera junto al objeto. |
| [Dos caricias](../../artifacts/identidad/CUDDLE.mp4) | La cola, el parpadeo con aseo y el pulso del orbe. |
| [Juego sin respuesta](../../artifacts/identidad/WAIT.mp4) | Cómo se retiran los gestos de invitación sin iniciar cuidados. |
| [Cansancio](../../artifacts/identidad/TIRED.mp4) | La pausa, la búsqueda de un rincón y el descenso de brillo. |

### Corgi

- **Antes.** Ya podía inclinarse, dirigir la mirada al usuario y mover la cola tras dos caricias. Al agotarse el plazo de juego, la rutina habitual decidía qué hacía después.
- **Ahora.** Se inclina, mira y vuelve a comprobar si le prestas atención. En escritorio se ve la pelota dentro de la ventana actual. En Inicio, si hay una pelota compatible colocada, da un pequeño giro hacia Corgi. Tocar el juguete conserva la persecución existente.
- **Vínculo.** Al regresar busca un punto cercano y puede mover la cola al terminar el saludo. La distancia máxima de aproximación es el 10 % del recorrido en bebé y el 16 % en adulto. Dos caricias mantienen la respuesta de cola. Si nadie responde al juego o se cansa, hace una pausa de descanso sin activar el cuidado de dormir.

### Ginger

- **Antes.** Movía la cola al proponer juego y podía marcharse mientras esperaba. La doble caricia acababa en un parpadeo con cualquier nivel de confianza.
- **Ahora.** Observa primero y mueve la cola después. Permanece sentada mientras espera el juego. El acecho con desplazamiento se conserva para el juego con el ovillo. Al caducar la invitación se asea.
- **Vínculo.** Observa y parpadea al recibirte. Para acercarse por ese saludo necesita un sitio conocido y vínculo de confianza, a partir de 35. El trayecto se limita al 10 % en bebé y al 20 % en adulto. Una segunda caricia con confianza añade aseo. Con poca energía bosteza y busca un rincón. El bebé avanza como máximo un 18 % del recorrido hacia ese rincón.
- **Detalle visual.** El atlas de 19 poses de Ginger bebé dejaba una línea al asearse en el escritorio. Se ocultan las franjas laterales de 16 píxeles de esa celda durante el dibujo. La silueta y la escala se mantienen. Comparar [antes](../../artifacts/identidad/detalle/aseo-antes.jpg) y [después](../../artifacts/identidad/detalle/aseo-despues.jpg).

### Lumi

- **Antes.** Ya podía invocar una estrella y saludar. Una nueva demostración de magia podía aparecer poco después de haber terminado la anterior.
- **Ahora.** Propone seguir la estrella y hace una pausa. Sin respuesta, baja el brillo del orbe. La pausa de magia tras atenuarse pasa de 4,5 a 11 segundos en escritorio. La magia ambiental espera mientras la energía sea inferior a 50.
- **Vínculo.** Saluda desde su posición. Dos caricias producen un pulso suave de luz que vuelve al nivel habitual. El cansancio atenúa el orbe. Las acciones del usuario conservan prioridad.

## Reglas compartidas

[CompanionInitiative](../../app/src/main/java/com/pixelpals/app/feature/home/CompanionInitiative.kt) conserva la elección de juego o cariño según hábitos, energía y personalidad. La especie decide los dos gestos del juego. El segundo espera una postura compatible y se descarta después de cinco segundos. El bebé acorta la pausa un 12 %. El ajuste aprendido queda entre 0,90 y 1,15 veces la duración inicial. El usuario siempre dispone de los mismos diez segundos.

[ContextReactions](../../app/src/main/java/com/pixelpals/app/feature/home/ContextReactions.kt) distingue el fin del plazo de una interrupción. Solo un juego ordinario que caduca en condiciones válidas solicita el gesto de cierre. Si no encuentra una postura disponible en tres segundos, lo descarta. El cansancio diurno se expresa una vez con energía inferior a 50, cuando las reglas de salud y disponibilidad lo permiten. Vuelve a habilitarse al llegar a 55. Las necesidades prioritarias, el descanso y los movimientos reducidos conservan sus propios controles.

Los recuerdos de infancia, los rituales y los reencuentros que recuperan una actividad concreta conservan su gesto. Las pausas son locales a cada vista. El cambio de vista cancela la animación y se conserva la espera compartida entre invitaciones. No se crean ventanas táctiles, recompensas ni campos persistentes.

## Cómo verificar

- [SpeciesIdentityTest](../../app/src/test/java/com/pixelpals/app/feature/home/SpeciesIdentityTest.kt) compara ritmo, confianza, recorridos, caducidad, cancelación, caricias, brillo y recuperación con reloj controlado.
- [SpeciesIdentityRenderingTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/SpeciesIdentityRenderingTest.kt) usa los dos lienzos reales de Android en una instalación aislada. Fija hora 14, vínculo 55, energía 75 o 42 y cinco juegos previos. Inyecta el evento de bienvenida y dos caricias separadas por 750 ms. Comprueba los eventos activos, el cierre y la respuesta a los botones. Son 60 combinaciones en un solo método instrumentado. Las pruebas de interacción y de juguetes cubren los controles por separado.
- Las capturas son de las vistas dibujadas sobre un lienzo. El fondo oscuro representa el área de escritorio. No reproduce otras aplicaciones, teclados reales ni el coste de renderizado de una sesión larga.

## Evaluación humana pendiente

Abrir la [prueba de reconocimiento](../../artifacts/identidad/reconocimiento.html) antes de enseñar las fichas. Contiene 15 descripciones mezcladas sin imágenes ni nombres en las pistas. Quien evalúa puede marcar «No lo distingo». Registrar las confusiones por especie y situación, especialmente entre cansancio y falta de respuesta. El resultado se muestra al final y se borra al recargar. Falta contrastar si el gesto se reconoce a tamaño real sin depender del juguete.
