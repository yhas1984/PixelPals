# Mobiliario en la pantalla del OnePlus

[Comparativa de 69 segundos](../../../artifacts/muebles-pantalla/mobiliario.mp4) · [Galería de 52 clips](../../../artifacts/muebles-pantalla/index.html) · [Antes y después](../../../artifacts/muebles-pantalla/cambios.jpg) · [Mediciones por recorrido](../../../artifacts/muebles-pantalla/metrics.csv)

Se probaron en Inicio las doce mascotas en bebé y adulto, con su aspecto original y con el look equipado. Las 48 combinaciones dieron 52 recorridos porque Taro usa dos objetos. En las 44 interacciones con invitación se aceptó el segundo toque. El trepador de Ginger y el riego de Taro se completan sin ese toque. Todos los recorridos medidos terminaron con la mascota de vuelta y la escena activa.

## Qué se corrigió

- **Yuki**. El cuenco y los juguetes asomaban cortados por la pista. [YukiSledPlay](../../../app/src/main/java/com/pixelpals/app/feature/home/YukiSledPlay.kt) calcula cuándo recoger las piezas del suelo y las situadas bajo la pendiente. [HomeSceneView](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) aplica la escala alrededor del apoyo y excluye las piezas recogidas de la detección de toques. Los objetos vuelven al despejarse la nieve. Sus posiciones guardadas permanecen intactas.
- **Taro**. El brote se confundía con las macetas del fondo y las gotas salían de un punto fijo. [SignatureVisit](../../../app/src/main/java/com/pixelpals/app/feature/home/SignatureVisit.kt) reserva suelo despejado si hay espacio, mantiene la posición original en habitaciones ocupadas y ajusta la distancia de Taro por edad. [SignaturePainter](../../../app/src/main/java/com/pixelpals/app/feature/home/SignaturePainter.kt) calcula la salida del agua con el mismo pivote de la regadera. El tallo, las hojas y la flor aparecen por etapas. Se repitieron también las cuatro variantes del molinillo.

## Fluidez en la ventana de Inicio

Cada enlace de la tabla abre seis momentos de la interacción por variante. Las filas de las láminas corresponden a bebé original, bebé con look, adulto original y adulto con look. El máximo se refiere al intervalo entre dibujos. La última columna cuenta los fotogramas cuyo tiempo total superó el plazo individual comunicado por Android.

| Mascota y objeto | Recorridos | Intervalo máximo | Fuera de plazo |
|---|---:|---:|---:|
| [Corgi y el hueso](../../../artifacts/muebles-pantalla/sheets/CORGI.jpg) | 4 | 22 ms | 0 |
| [Ginger y el trepador](../../../artifacts/muebles-pantalla/sheets/GINGER.jpg) | 4 | 28 ms | 0 |
| [Lumi y el árbol](../../../artifacts/muebles-pantalla/sheets/LUMI.jpg) | 4 | 20 ms | 2 |
| [Moki y el terrario](../../../artifacts/muebles-pantalla/sheets/MOKI.jpg) | 4 | 20 ms | 4 |
| Taro, [molinillo](../../../artifacts/muebles-pantalla/sheets/TARO.jpg) y [regadera](../../../artifacts/muebles-pantalla/sheets/TARO_WATER.jpg) | 8 | 28 ms | 5 |
| [Patito y el estanque](../../../artifacts/muebles-pantalla/sheets/PATITO.jpg) | 4 | 20 ms | 2 |
| [Bloop y el farol](../../../artifacts/muebles-pantalla/sheets/BLOOP.jpg) | 4 | 22 ms | 5 |
| [Ángel y el arpa](../../../artifacts/muebles-pantalla/sheets/ANGEL.jpg) | 4 | 21 ms | 4 |
| [Diablillo y la caja](../../../artifacts/muebles-pantalla/sheets/DIABLILLO.jpg) | 4 | 20 ms | 1 |
| [Yuki y el trineo](../../../artifacts/muebles-pantalla/sheets/YUKI.jpg) | 4 | 28 ms | 4 |
| [Menta y la piedra](../../../artifacts/muebles-pantalla/sheets/MENTA.jpg) | 4 | 26 ms | 5 |
| [Tela y la telaraña](../../../artifacts/muebles-pantalla/sheets/TELA.jpg) | 4 | 21 ms | 0 |

## Método y límites

- OnePlus NE2213 conectado por USB, Android API 36, pantalla a 120 Hz, habitación de 960 × 729 px y animación normal. Se utilizó una copia debug aislada con el descanso programado desactivado solo para la prueba. Se alternó la iluminación de día y noche entre variantes. El proyecto de pruebas usó Gradle 8.13, ViewPager2 1.1.0-beta02 y annotation-experimental 1.5.0.
- [FurnitureScreen](../../../tools/animation_audit/FurnitureScreen.kt) comprobó la especie, la etapa, el look, la visibilidad y la aceleración gráfica. Envió eventos táctiles a la actividad y comprobó el resultado en la vista. Esto mide la respuesta de la aplicación. La latencia física del panel táctil queda fuera de esta prueba.
- Las 52 mediciones se hicieron **sin capturas**, desde la aproximación hasta el regreso, durante 911,42 segundos acumulados. Hubo entre 59,89 y 60,02 dibujos por segundo de media por recorrido. El percentil 95 del intervalo entre dibujos estuvo entre 18 y 19 ms. Se observaron 32 fotogramas fuera de plazo de 54.405 identificados por su VSYNC previsto (0,059 %). Se conservó el plazo más estricto cuando Android duplicó un informe. Android notificó la pérdida de un informe de métricas. Los intervalos entre llamadas a dibujo de la ventana y los tiempos de FrameMetrics no permiten contar directamente los fotogramas presentados por el panel.
- Las pasadas visuales guardaron 5.472 capturas de la habitación con PixelCopy. En 41 clips se omitieron los trayectos de ida y vuelta para aprovechar los intervalos libres del móvil. La interacción central transcurrió a velocidad normal. Los otros 11 clips incluyen el recorrido completo. El vídeo combina muestras por tiempo y sirve para revisar poses y contactos. La cadencia se evaluó por separado. El [registro](../../../artifacts/muebles-pantalla/final-events.txt) conserva los intentos interrumpidos y las repeticiones. La tabla solo usa recorridos terminados.
- [775 pruebas JVM](../../../artifacts/muebles-pantalla/jvm.csv) y [cuatro pruebas instrumentadas específicas](../../../artifacts/muebles-pantalla/edges.log) superadas. Se verificaron también [interrupciones y disposición invertida](../../../artifacts/muebles-pantalla/check-geometry.csv) en Yuki y Taro. La batería instrumentada completa y otros dispositivos quedan fuera de esta sesión.
- Se retiraron los paquetes temporales y sus registros del móvil. Se conservó la instalación habitual. Las capturas, vídeos y CSV de este informe están en la carpeta local de artefactos, excluida de Git. [Procedimiento reproducible](../../../tools/animation_audit/README.md#furniture-on-a-real-display).
