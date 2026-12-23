# Movimiento y naturalidad corporal

La prueba recorre las doce mascotas, sus dos etapas y las dos vistas. En Inicio sigue a cada mascota hasta un punto de la habitación. Para Tela sigue una caza por la telaraña. En escritorio empieza a registrar en cuanto la ventana acumula cuatro píxeles de recorrido.

## Revisión visual

Cada vídeo tiene cuatro columnas. De izquierda a derecha se ven Inicio bebé, Inicio adulto, escritorio bebé y escritorio adulto. La cámara sigue al personaje para que se puedan comparar los apoyos, las alas y la orientación. Cada fila tiene su propio reloj de partida. Para comparar desplazamientos en pantalla se usan las coordenadas del registro.

| Mascotas | Vídeo de 6,4 s | Inicio | Escritorio |
|---|---|---|---|
| Corgi, Ginger y Lumi | [Reproducir](../../artifacts/consolidacion-movimiento/motion-0.mp4) | [Poses](../../artifacts/consolidacion-movimiento/motion-home-0.png) | [Poses](../../artifacts/consolidacion-movimiento/motion-desktop-0.png) |
| Moki, Taro y Patito | [Reproducir](../../artifacts/consolidacion-movimiento/motion-1.mp4) | [Poses](../../artifacts/consolidacion-movimiento/motion-home-1.png) | [Poses](../../artifacts/consolidacion-movimiento/motion-desktop-1.png) |
| Bloop, Angel y Diablillo | [Reproducir](../../artifacts/consolidacion-movimiento/motion-2.mp4) | [Poses](../../artifacts/consolidacion-movimiento/motion-home-2.png) | [Poses](../../artifacts/consolidacion-movimiento/motion-desktop-2.png) |
| Yuki, Menta y Tela | [Reproducir](../../artifacts/consolidacion-movimiento/motion-3.mp4) | [Poses](../../artifacts/consolidacion-movimiento/motion-home-3.png) | [Poses](../../artifacts/consolidacion-movimiento/motion-desktop-3.png) |

## Cambios observables

- **Inicio.** El paso y la inclinación comparten la distancia recorrida y el tamaño físico. Se mantiene la zancada propia de Corgi y Patito. La corrección de cámara del dibujo de Patito bebé solo afecta al encuadre. La frenada reserva espacio para el último avance y cuenta la fracción de píxel al llegar.
- **Corgi, Ginger y Lumi.** Corgi conserva el apoyo al solicitar explícitamente la marcha. Ginger bebé oculta la franja del atlas que aparecía encima de las orejas al caminar y al sentarse. Se protege el margen de las poses 4 a 18 del banco de 19 dibujos. El recorte solo afecta al margen superior vacío de la celda. Lumi alinea el reposo, el giro y el orbe con la dirección de marcha. En escritorio frena antes del destino y usa su giro antes de salir en sentido contrario.
- **Moki, Taro y Patito.** Moki mueve las patas según su avance al acercarse al descanso. Taro acelera y frena en rampas breves. En el recorrido de escritorio de 88 px, el bebé pasó por las ocho poses de marcha y el adulto por seis. Antes ambos usaban la misma secuencia. Patito balancea el cuerpo al ritmo de los pasos en las dos etapas.
- **Bloop, Angel y Diablillo.** La oscilación vertical se adapta al crecimiento. En Inicio el aleteo sigue el reloj aunque la mascota avance despacio. La elevación cambia gradualmente al dormir y despertar. Diablillo acumula desplazamientos fraccionarios al trepar y salir disparado. La prueba simula 30, 60, 120 y 144 actualizaciones por segundo y comprueba 120 px en un segundo de trepa y 280 px en medio segundo de impulso con tolerancia de un píxel.
- **Yuki, Menta y Tela.** Yuki usa la distancia real para alternar los pies. Menta alcanza la velocidad de crucero en 0,8 s en trayectos largos. En las ocho capturas de escritorio, el desplazamiento neto entre la primera y la última aumentó de 2,8 a 35 px en 1,05 s. Tela sincroniza inclinación y marcha en escritorio y ajusta la cadencia a su tamaño en la red.

## Evidencia y límites

Las capturas proceden de una copia de pruebas aislada en el emulador Android. Se dibujó el actor de HomeSceneView y el comportamiento de escritorio en una ventana de prueba con TestPetBridge. La prueba evalúa imágenes y coordenadas bajo condiciones reproducibles. Quedan fuera el rendimiento del lanzador real, los fotogramas perdidos en el dispositivo y la autonomía.

- [Referencia anterior](../../artifacts/consolidacion-movimiento/antes/movement.csv) y [recorrido final](../../artifacts/consolidacion-movimiento/movement.csv). Cada registro incluye ocho muestras por combinación. En Inicio se toman en momentos del recorrido y en escritorio cada 150 ms. El valor -1 en la columna frame de Inicio indica que el renderizador selecciona internamente la pose.
- [Secuencias](../../artifacts/consolidacion-movimiento/playback.csv). Cada vídeo presenta 64 muestras por combinación cada 100 ms. La simulación interna utiliza pasos de 20 ms en Inicio y 1/60 s en escritorio. Los vídeos reproducen los dibujos de Android a 10 imágenes por segundo sin interpolación.
- Los archivos de evidencia están en la carpeta local artifacts, excluida de Git. Para regenerarlos se ejecuta RosterMovementTest y se repite compareMovementOnBothSurfaces con el argumento de instrumentación motionPlayback=true. Tras extraer de la caché los 48 PNG sequence-0 a sequence-47, se ejecuta `bash tools/companion/movement_video.sh DIRECTORIO_PNG DIRECTORIO_MP4` con FFmpeg.

## Resultado de la regresión

Las 384 capturas por eventos y las 3.072 muestras temporales cubrieron las 48 combinaciones. Todas contienen una silueta y ninguna toca el borde del lienzo con alfa de 128 o más. En Ginger bebé se comprobó también la banda situada más de seis píxeles por encima de las orejas con umbral de alfa 12. La inspección de las secuencias finales confirmó que desapareció la línea al caminar y al sentarse. Estos umbrales evalúan el encuadre y los restos aislados. No miden por sí solos la fluidez.

Pasaron 687 pruebas JVM en [debug](../../artifacts/consolidacion-movimiento/jvm-debug.csv) y 676 en [release](../../artifacts/consolidacion-movimiento/jvm-release.csv). La [regresión instrumentada seleccionada](../../artifacts/consolidacion-movimiento/instrumentacion.csv) incluye 120 pruebas distintas en 39 clases y una segunda ejecución del recorrido para generar los vídeos. Se ejecutaron las clases por separado, se reintentaron las interrumpidas por la desconexión de ADB y se repitieron las afectadas por los últimos ajustes de Corgi y Ginger. La batería instrumentada completa sigue pendiente.
