# Interacciones y respuestas emocionales

Una caricia en Inicio y un cuidado completado tienen efectos distintos. Al deslizar el dedo horizontalmente sobre una mascota quieta se obtiene una respuesta corporal y se puede guardar un recuerdo de cercanía. Ese gesto por sí solo no abre el panel ni concede recompensas de cuidado. En el escritorio, el desplazamiento del dedo sigue reservado al arrastre. Para acariciar se usa la acción de la nube.

## Qué cambia en cada grupo

| Mascotas | Respuesta visible |
|---|---|
| Corgi, Ginger y Lumi | Conservan sus gestos propios. Corgi mira, invita a jugar y olfatea. Ginger parpadea, mueve la cola y se asea. Lumi saluda, hace magia y enciende su orbe. |
| Moki, Taro y Patito | Usan sus poses de cercanía, entusiasmo y calma. El gesto al terminar de jugar puede concluir sin iniciar otra caza, excursión o salto. |
| Bloop, Ángel y Diablillo | Las respuestas usan sus expresiones de vuelo. Bloop bebé conserva la mirada baja para explorar. Ángel recupera la posición de vuelo antes de responder, sin emprender el regreso al centro. |
| Yuki, Menta y Tela | Usan los gestos de pausa de su propia edad. Menta se enrosca. Tela responde desde una parada de la telaraña en Inicio y puede quedarse colgada al terminar el cuidado en el escritorio. |

## Prioridad de las acciones

- `InteractionReply` gestiona una sola respuesta local para las nueve especies que antes dependían de su siguiente decisión autónoma. La espera máxima es de seis segundos. Una nueva acción sustituye a la anterior. Para esas especies se admite una caricia directa cada 1,2 segundos.
- `HomeInstinct` y `PetView` comprueban si la postura y las condiciones permiten responder. Los gestos de `InstinctExpression` y `PauseRoutine` reutilizan el arte existente. La respuesta local no consume el recuerdo que podrá reconocer la otra vista.
- El descanso y la medicina quedan fuera de esta nueva respuesta. Se evita una segunda reacción social cuando el propio cuidado acaba de despertar a la mascota. El movimiento reducido mantiene el aviso de texto del escritorio.
- En la revisión visual se vio que algunas confirmaciones se superponían a la cabeza. Con las animaciones activas se emplean símbolos breves en una esquina para los avisos genéricos de cariño, juego, comida y limpieza. Se conservan el anuncio de accesibilidad completo, los mensajes de vínculo y las respuestas textuales de cariño de Corgi y Ginger.

## Diagnóstico y pruebas

La [primera ejecución de desarrollo](../../artifacts/consolidacion-respuestas/diagnostico/responses.csv) dejó 24 respuestas sin identificar en el escritorio. En Ángel, Menta y Tela se revisó la postura a la que regresaban tras el cuidado. En Patito se corrigió la prueba para que la posición interna coincidiera con la ventana colocada en el suelo. Esa cifra incluye un problema de simulación y no estima la frecuencia de fallos en producción.

[RosterInteractionTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/RosterInteractionTest.kt) envía eventos táctiles a Inicio y entrega resultados de cuidado simulados a las vistas reales. Para Ginger se identifica el modo de aseo y su fotograma específico. Para Corgi se verifica la postura de invitación al juego. [InteractionReplyTest](../../app/src/test/java/com/pixelpals/app/feature/home/InteractionReplyTest.kt) comprueba caducidad, sustitución, repetición rápida y ausencia de un segundo juego autónomo al responder.

La [matriz final](../../artifacts/consolidacion-respuestas/responses.csv) contiene 144 casos con respuesta identificada. Se compararon 12 mascotas × 2 edades × 2 vistas × 3 acciones. La [misma clase](../../artifacts/consolidacion-respuestas/responses.txt) incluye otras 24 caricias por deslizamiento en Inicio. En las nueve especies incorporadas a la nueva ruta también se comprobaron resultados cancelados y la interrupción de la respuesta al abrir la nube. El estado de apertura de esa nube se simuló en la prueba.

## Revisión visual

Cada fila muestra una mascota. De izquierda a derecha se comparan Inicio bebé, Inicio adulto, escritorio bebé y escritorio adulto. La secuencia de 6,4 segundos muestra cariño, juego desde los 2,2 segundos y comida desde los 4,4 segundos. Se revisaron fotogramas de las tres reacciones en los cuatro grupos.

| Grupo | Evidencia local |
|---|---|
| Corgi, Ginger y Lumi | [Ver vídeo](../../artifacts/consolidacion-respuestas/responses-0.mp4) |
| Moki, Taro y Patito | [Ver vídeo](../../artifacts/consolidacion-respuestas/responses-1.mp4) |
| Bloop, Ángel y Diablillo | [Ver vídeo](../../artifacts/consolidacion-respuestas/responses-2.mp4) |
| Yuki, Menta y Tela | [Ver vídeo](../../artifacts/consolidacion-respuestas/responses-3.mp4) |

Los vídeos muestran las vistas de Android dibujadas fuera de pantalla en el emulador. Inicio se encuadra alrededor de la mascota y cada ventana del escritorio se ajusta al recuadro. Para comparar dimensiones absolutas se debe usar la [revisión de proporciones](CONSOLIDACION-VISUAL.md). Las pruebas activan la respuesta al terminar el cuidado y no reproducen la sesión de cuidado completa.

Para repetir la captura, ejecutar `RosterInteractionTest` con `-e recordResponses true` en la copia de pruebas y extraer de la caché los archivos `sequence-0.png` a `sequence-47.png`. Ejecutar `bash tools/companion/movement_video.sh ENTRADA SALIDA` y renombrar los resultados de `motion-N.mp4` a `responses-N.mp4`. Los vídeos tienen 64 muestras a 10 fps y una resolución de 1024 × 768.

## Alcance

Pasaron [690 pruebas JVM debug](../../artifacts/consolidacion-respuestas/jvm-debug.csv), [679 JVM release](../../artifacts/consolidacion-respuestas/jvm-release.csv) y [124 pruebas instrumentadas de 29 clases](../../artifacts/consolidacion-respuestas/instrumentacion.csv). La matriz de 144 respuestas y los 24 deslizamientos son casos internos de dos de esas pruebas.

Las clases instrumentadas se ejecutaron por separado en una copia aislada del emulador. Se repitieron en tandas más cortas las ejecuciones interrumpidas. Quedan fuera de esta comprobación la batería instrumentada completa en un solo proceso, el uso prolongado en el lanzador de un móvil físico y la fluidez a la frecuencia de la pantalla.

Se retiraron los paquetes temporales y se comprobó la restauración de la escala de duración de animaciones. Las evidencias de `artifacts/consolidacion-respuestas` son locales y están excluidas de Git.
