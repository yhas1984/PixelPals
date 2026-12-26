# Nube de cuidados en el lanzador del OnePlus

PixelPals 2.7.28-debug (63) con cambios locales. OnePlus NE2213, Android 16, 1080 × 2412 px, densidad 3, orientación vertical. La sesión final completó los 24 casos en 81,71 segundos en la copia aislada `com.pixelpals.app.backupqacloud24`.

| Etapa | Movimiento y medicina atenuada | Esquina superior, medicina disponible y sugerencia |
| --- | --- | --- |
| Bebé | [12 mascotas](BABY-live.jpg) | [12 mascotas](BABY-edge.jpg) |
| Adulta | [12 mascotas](ADULT-live.jpg) | [12 mascotas](ADULT-edge.jpg) |

## Correcciones observadas

- Los avisos breves quedan a un lado de los puntos de la nube. El indicador salta al lado opuesto si se saldría por la derecha. Ver [Ángel antes](before-ANGEL-ADULT-live.png), [Ángel después](ANGEL-ADULT-live.png), [Corgi antes](before-CORGI-BABY-edge.png) y [Corgi después](CORGI-BABY-edge.png). Las reacciones varían entre toques.
- El borde de los objetos de Bloop, Ángel y Yuki mejora el contraste sobre fondo claro. En tema oscuro se refuerza el de Diablillo. Ver [Bloop antes](before-BLOOP-BABY-live.png), [Bloop después](BLOOP-BABY-live.png) y [temas alternados en una actividad de prueba](temas.png).
- La nube se orienta hacia la mascota antes de entrar en pantalla. El aro deja margen para las animaciones de la acción sugerida. Ver [Taro con caricia sugerida](TARO-BABY-edge.png).

## Qué se comprobó

`LauncherContinuityTest.careCloudOnLauncher` activa una mascota y una etapa en el servicio de escritorio. Comprueba el lanzador en primer plano y que las dos ventanas sean de tipo `TYPE_APPLICATION_OVERLAY`. Abre la nube con `performClick()`, comprueba el cierre mediante `ACTION_OUTSIDE`, la vuelve a abrir y verifica que al detener el servicio desaparezcan las dos ventanas. Los eventos se inyectan sobre las vistas de la prueba.

Se guardaron 48 composiciones de las vistas de PixelPals usando sus coordenadas reales. Las láminas presentan un fondo uniforme para no incluir el escritorio personal. En las esquinas se pausó el movimiento de la mascota, se alternó el lado entre etapas y se simuló la salud y la acción recomendada. Los tonos de enfermedad son intencionados. No se administró medicina. El recorrido usó el arte base. Las pruebas de tema oscuro se hicieron en la actividad de prueba.

El [registro de posiciones en píxeles](cloud.csv) contiene 24 muestras en movimiento y 24 en esquinas, 12 por lado. Cada acción se destacó cuatro veces. Las filas `closed` indican que el servicio y ambas ventanas ya habían desaparecido. Las 48 nubes de 456 × 408 px quedaron dentro de pantalla. Se comprobaron seis botones de 48 × 48 dp, con descripción accesible y sin intersecciones. Las coordenadas negativas de algunas ventanas de mascota corresponden al margen transparente del sprite.

Pasaron 20 pruebas instrumentadas adicionales de legibilidad, cierre, reproducción de cuidados y gestos, además de 751 pruebas JVM de debug y 740 de release. Una ejecución intermedia perdió la conexión ADB y se repitió completa. La copia temporal y su instrumentación se desinstalaron. La actualización de la debug habitual se verificó por SHA-256 sin borrar datos.
