# Corgi Explorador · Fase 2

[Visor con avance por fotograma](index.html) · [Vídeo comparativo de 30 s](corgi-explorador.mp4) · [Primera toma a un cuarto de velocidad](camara-lenta.mp4)

![Prueba de marcha en el OnePlus](marcha.png)

**Resultado.** El prototipo de vestuario conserva la silueta y el apoyo de las 46 poses evaluadas en el OnePlus. Recomiendo pasar a la preparación del resto de dibujos. Quedan 24 celdas por edad para completar las 94 del plan original. El precio propuesto de 200 monedas incluye ambas etapas. La venta sigue desactivada.

## Qué se probó

Prueba instrumentada aislada sobre un OnePlus NE2213. Android dibujó simultáneamente el original y Explorador en un Canvas fuera de pantalla. Se usaron los atlas originales de la app, cuatro láminas de vestuario y las clases de movimiento del proyecto. La copia temporal se retiró al terminar. Las grabaciones son secuencias de dibujos de la prueba, sin capturas del escritorio del usuario.

| Intervalo en el vídeo | Revisión |
|---|---|
| 0–4,24 s | Tres ciclos M10–13 de ida, giro de siete pasos en 560 ms, vuelta y segundo giro. La pata avanza delante del chaleco. La montura se estrecha al cambiar de perspectiva. |
| 4,24–5,8 s | Movimiento de cola y orejas con CorgiIdle. Se conserva el apoyo durante el gesto. |
| 5,8–10 s | Sentarse, entrar en descanso C16–19 a intervalos de 400 ms, despertar en sentido inverso y levantarse. Se mantienen las gafas sobre los párpados. |
| 10–20 s | Repetición a la inversa sobre fondo claro. Cada índice coincide con la toma oscura y cambia la orientación. |
| 20–30 s | Parpadeo sentado, caricias, deformaciones de BodyLanguage, olfateo y M2. Esta última pose muestra la invitación en el bebé y una zancada del adulto. |

Se inspeccionaron las láminas y muestras consecutivas de los vídeos general y lento. Las comprobaciones automáticas recorrieron los 1.500 instantes de cada edad. Los 50 fotogramas por segundo son la frecuencia de muestreo del vídeo. La prueba no mide la fluidez del dispositivo en uso real.

## Correcciones aplicadas al prototipo

- [Frames.kt](../../../../tools/corgi_explorer/Frames.kt) prepara la textura una vez por pose, ajusta la referencia de vestuario a la celda original y mantiene su canal alfa, los extremos de las patas y las zonas de apoyo. El movimiento dibuja la textura ya preparada. Durante el parpadeo conserva el cuerpo de M17 fuera del área de las gafas.
- El descanso C19 del adulto recupera el extremo inferior original de 238 px. La diferencia respecto a la base pasa de 2,5 px en la lámina de fase 1 a 0 px en el prototipo. Las 46 celdas tienen cero píxeles de borde con alfa y cero diferencias de alfa respecto a su original. La medición es por celda antes de transformaciones. No implica que cada píxel interior de pelo sea idéntico.
- Dos fallos iniciales del ensayo quedaron corregidos. La prueba ahora admite el pelaje casi opaco del bebé y conserva la opacidad original. La distancia y la talla que recibe CorgiGait se expresan en píxeles para evitar que una zancada normalizada se limite al mínimo de un píxel. Se añadió una comprobación independiente de las cuatro fases de marcha.

[Poses del bebé](qa-bebe-main.png) · [Poses del adulto](qa-adulto-main.png) · [Gestos del bebé](qa-bebe-extra.png) · [Gestos del adulto](qa-adulto-extra.png)

## Evidencias y límites

- [Mediciones de las 46 celdas](control.csv), [traza de 3.000 muestras](frames.csv) y [resultado de instrumentación](instrument.log). Desde la raíz del proyecto se pueden comprobar con `node tools/corgi_explorer/check.mjs docs/companion/corgi-explorador/fase2`.
- El [ensayo](../../../../tools/corgi_explorer/Review.kt) usa CorgiGait, CorgiTurnMotion, CorgiPostureMotion, CorgiIdle, BodyLanguage y las escalas de la app. El guion reproduce la entrada al sueño y el despertar a partir de [HomeLocomotion](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt#L447) y [HomeRestArtwork](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeRestArtwork.kt#L18). La copia aislada usa identificadores mínimos de especie y cuidados. [Compilación local del ensayo](../../../../tools/corgi_explorer/build.sh).
- [Instrucciones artísticas y fuentes](prompts.md). Las láminas de entrada y el comparador de fase 1 permanecen como referencia. Las imágenes de revisión con prefijo qa muestran el resultado de la preparación en Android. Ninguno de estos archivos se empaqueta con la app comercial.
- El ensayo cubre ciclos específicos. Pendientes la revisión del ajuste fino del bolsillo entre poses, la comprobación de la cama y demás objetos reales de Inicio, la ventana táctil, la ejecución dentro de la app completa y las medidas de tamaño y rendimiento. La prueba genera texturas privadas en memoria para comparar ambas versiones. No se debe trasladar ese coste de revisión al producto sin evaluar el formato de distribución.
