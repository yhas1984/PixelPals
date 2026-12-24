# Historias emergentes, rituales exclusivos y momentos especiales

La misma mascota comparte sus recuerdos en Inicio y escritorio. Cambiar de vista o crecer conserva el progreso. El gesto concreto depende de la especie, de la etapa y de la actividad que estaba realizando.

## Qué puede ocurrir

| Mascota | Historia o juego | Ritual aprendido |
|---|---|---|
| Corgi | Olfatea, propone jugar y espera junto a la pelota | Trae la pelota por la tarde, entre las 14 y las 20 h |
| Ginger | Observa el ovillo y se agazapa para atraparlo | Vuelve al rincón de las caricias y parpadea |
| Lumi | Prepara la magia y ofrece una estrella | Atenúa su luz para despedirse durante los 90 minutos previos al descanso programado |
| Moki | Sigue al insecto y practica la captura | Vigila desde su puesto de observación |
| Taro | Descubre y practica con el molinillo | Vuelve a hacerlo girar |
| Patito | Practica el desplazamiento y el vuelo | Hace un recorrido de ida y vuelta |
| Bloop | Explora las burbujas | Forma una burbuja con corazón |
| Ángel | Juega con destellos en vuelo | Traza un arco de estrellas |
| Diablillo | Ensaya chispas en vuelo | Enciende fuegos artificiales |
| Yuki | Practica con copos | Construye un muñeco de nieve |
| Menta | Aprende a mover las hojas | Hace florecer una planta |
| Tela | Teje figuras sobre la red | Teje una estrella de seda |

Los rituales se aprenden en franjas de media hora a partir de al menos tres días distintos de las últimas dos semanas. Se ponderan la cercanía al horario y la antigüedad. Debe haber un patrón reciente que destaque frente a los demás. La fecha de presentación se comparte entre vistas. Ver un ritual por sí solo no enseña otra rutina.

## Qué se ha consolidado

- **Juegos recuperados.** Corgi, Ginger y Lumi pueden volver a proponer un juego practicado en dos días distintos, si el último fue hace entre 4 y 14 días. Cuando hay un juguete disponible, el traspaso conserva la identidad de la invitación y el plazo original de diez segundos. La vista anterior pierde su zona táctil. El objeto y la posición se calculan de nuevo en el destino. Un toque que termina fuera de plazo se descarta.
- **Historias por capítulos.** Las otras nueve mascotas conservan el descubrimiento, la práctica y la confianza. Si se responde a su ritual con un juego confirmado en los dos minutos siguientes, una práctica que comienza durante los próximos 90 minutos puede ser compartida. Se mantiene el descubrimiento inicial. Cancelar un capítulo permite volver a intentarlo. Un capítulo completado en una vista evita que otra avance dos veces.
- **Momentos especiales.** Las doce especies comparten el calendario de adopción. Se consideran los días 7, 30, 90, 180 y los múltiplos de 365. Hay gestos de cariño según el vínculo y el temperamento. Se usa el día local, entre las 7 y las 21 h inclusive, con una separación mínima de 18 horas. Se comprueba la identidad de la mascota y se descartan fechas de adopción desconocidas o futuras. Al importar otra partida se limpian las marcas locales de celebración y de último juego ofrecido.
- **Expresión propia.** Corgi, Ginger y Lumi conservan la huella, el ovillo y las estrellas. Las otras nueve usan sus poses nativas y un corazón con un motivo propio. El borde dorado con confeti celebra un aniversario, el rosa expresa cariño y el turquesa recuerda un juego. Este último es un gesto visual para esas nueve especies. El corazón de Moki queda por debajo de la cola en el escritorio y el de Tela se amplía y se mantiene vertical aunque el cuerpo gire en la red.
- **Prioridades.** Las nueve esperan una pausa con energía suficiente y respetan las respuestas emocionales, los rituales y los recuerdos de infancia pendientes. Se comprueban los cuidados recientes y la última propuesta. Los gestos especiales no avanzan capítulos ni conceden recompensas. Una necesidad de cuidado o un descanso pueden aplazar o impedir que aparezca una celebración.

## Validación visual

[Abrir la galería local de 29 láminas](../../artifacts/consolidacion-historias/index.html). Las láminas muestran las vistas Android dibujadas sobre lienzos de prueba. Se usaron horas y diarios controlados para provocar cada caso. Las etiquetas de revisión están en español y las cadenas de la aplicación siguen el idioma inglés del emulador.

| Prueba | Comprobación |
|---|---|
| `RosterBondTest.specialMoments` | 48 casos de aniversario y 48 de cariño. Otros 36 muestran el juego recordado en las nueve especies que se expresan mediante una pausa. Se comprueba que el gesto sigue activo al segundo y que una segunda consulta no lo repite. |
| `SignalRenderingTest` | Ritual, historia y juego recuperado de Corgi, Ginger y Lumi en ambas etapas. Se prueba el recorrido de Inicio al escritorio con toques válidos y la caducidad de la oferta ordinaria. |
| `InstinctStoryRenderingTest` | Historias en ambos sentidos, objetos, rituales y cancelaciones de Moki, Taro, Patito, Bloop, Ángel y Diablillo. |
| `PauseStoryRenderingTest` | Secuencias de Yuki, Menta y Tela en las dos vistas, con práctica compartida, dominio y rituales exclusivos. |
| `SpecialMomentTest` y `SharedHabitsTest` | Reloj, restauración, propiedad del juego, prácticas tras una respuesta confirmada y ausencia de aprendizaje tras cancelar. |

Pasaron 696 pruebas JVM en debug y 685 en release, además de 102 pruebas instrumentadas seleccionadas de 18 clases en procesos separados. La batería instrumentada completa queda fuera de esta ejecución.

Se utilizaron una compilación aislada y un emulador Android. La prueba de escritorio utiliza `PetView` con las dimensiones de ventana de prueba. Queda pendiente comprobar la convivencia prolongada con el lanzador real, incluyendo los cambios de día y el consumo de batería.

[Resultados Android](../../artifacts/consolidacion-historias/instrumentacion.csv) · [JVM debug](../../artifacts/consolidacion-historias/jvm-debug.csv) · [JVM release](../../artifacts/consolidacion-historias/jvm-release.csv). La evidencia local está excluida de Git.
