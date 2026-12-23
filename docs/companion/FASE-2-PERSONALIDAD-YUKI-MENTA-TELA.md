# Fase 2 · Personalidad de Yuki, Menta y Tela

Las tres mascotas aprovechan las pausas de su movimiento habitual. La etapa cambia la interpretación del gesto y conserva los tamaños de la [fase 1.1](FASE-1.1-YUKI-MENTA-TELA.md). El jugador puede interrumpirlo sin perder recompensas ni tener que pulsar en el objeto.

| Mascota | Bebé | Adulto | Cuándo deja paso |
|---|---|---|---|
| Yuki | Inclina la cabeza y levanta ambos brazos para devolver un copo. Dura 2,85 s. | Saluda con una rama y devuelve el copo antes. Dura 2,35 s. | Con calor, vuelve a su animación térmica. |
| Menta | Sigue dos vaivenes de una hoja con el cuerpo enroscado. Dura 2,55 s. | Sigue un único vaivén más lento. Dura 3,10 s. | En el escritorio frena antes de enroscarse y retoma el trayecto al terminar. |
| Tela | Tensa dos hilos con pequeños tirones y deja caer gotas. Dura 2,95 s. | Une tres hebras de forma regular. Dura 3,35 s. | En Inicio se detiene en un nudo y cede ante la caza. En el escritorio espera una pausa en la ruta. |

## Decisión compartida

[PauseRoutine y PauseGesture](../../app/src/main/java/com/pixelpals/app/core/motion/PauseGesture.kt) usan el [reloj de iniciativa](../../app/src/main/java/com/pixelpals/app/core/motion/SpeciesInstinct.kt). El primer gesto puede empezar tras 8–14 s disponibles, y los siguientes tras otros 32–56 s. Siempre se espera una parada segura. Desde la fase 6 Menta puede hacer una parada intermedia sin cambiar de destino. Después de ocultar la vista quedan al menos cinco segundos de espera.

Con 60 puntos de energía o más se alternan gestos completos y suaves al terminarlos. Entre 45 y 59 solo aparecen las variantes suaves, con un copo más pequeño, un balanceo corto o una única hebra. Por debajo de 45, durante el descanso y con movimiento reducido se suspenden. Los estados de salud y las necesidades tienen prioridad. La alternancia es local a la vista. La [fase 3](FASE-2-ESTADOS-EMOCIONALES.md#cuarta-tanda--yuki-menta-y-tela) añade los estados persistentes. La [fase 4](FASE-3-HISTORIAS.md#cuarta-tanda--yuki-menta-y-tela) incorpora historias. La [fase 5](FASE-4-RITUALES.md#cuarta-tanda--yuki-menta-y-tela) añade los rituales a la hora de jugar.

[Inicio](../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) y [escritorio](../../app/src/main/java/com/pixelpals/app/PetView.kt) comparten el [dibujo de los objetos](../../app/src/main/java/com/pixelpals/app/core/visuals/PauseGesturePainter.kt). En el escritorio se conserva la ventana táctil y se usa la pose visible para detectar toques. En Yuki adulto se iguala la cámara de las poses alegres de 205–208 px a la referencia de 228 px, con el apoyo en la fila 233 del atlas de 256 px.

## Cómo comprobarlo

En la copia aislada pasaron 665 pruebas JVM en debug y 654 en release. En el OnePlus pasaron las dos pruebas de dibujo y 41 de regresión seleccionadas, incluida la revisión de las 9.072 muestras de cuidados.

- [PauseGestureTest](../../app/src/test/java/com/pixelpals/app/core/motion/PauseGestureTest.kt) verifica las secuencias por edad, las pausas seguras, la alternancia y los umbrales de energía.
- [PauseGestureRenderingTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/PauseGestureRenderingTest.kt) carga las vistas Android con preferencias aisladas, simula el tiempo y espera la iniciativa de cada mascota. En el escritorio fija el tamaño lógico en 192 px, comprueba posición y visibilidad cada 32 ms hasta el 98 % del gesto y descarta desbordamientos con alfa de 8 o más. Prueba interrupciones por calor, caza, movimiento reducido y apertura de la nube de cuidados, además de la finalización de las versiones suaves.
- En las hojas del OnePlus cada pareja de filas muestra primero bebé y luego adulto. Las tres columnas izquierdas corresponden a Inicio y las tres derechas al escritorio. Se muestran tres instantes del gesto, al 24 %, 54 % y 75 %. Las vistas se dibujan en memoria, fuera del lanzador. Esta prueba no mide consumo ni convivencia prolongada.

[Gestos completos](../../artifacts/cuarta-tanda/fase-2/pauses.png) · [Gestos suaves](../../artifacts/cuarta-tanda/fase-2/gentle.png) · [JVM](../../artifacts/cuarta-tanda/fase-2/build.txt) · [Pruebas de dibujo](../../artifacts/cuarta-tanda/fase-2/oneplus.txt) · [Regresión](../../artifacts/cuarta-tanda/fase-2/regresion.txt)
