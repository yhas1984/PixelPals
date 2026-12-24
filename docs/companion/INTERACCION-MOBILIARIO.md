# Mobiliario de Inicio y trepador de Ginger

[Galería del OnePlus](../../artifacts/interaccion-mobiliario/index.html) · [24 recorridos](../../artifacts/interaccion-mobiliario/furniture.csv) · [Pruebas Android](../../artifacts/interaccion-mobiliario/instrumentacion.csv)

## Cómo probarlo

Con la mascota despierta, mantén pulsado el mueble y suelta el dedo o abre **Explorar muebles** y elige una acción. El toque breve mantiene el acceso a los cuidados de descanso o a los tesoros. El selector solo ofrece los muebles compatibles que ya están colocados.

- En la cama la mascota se acomoda, descansa y despierta. La siesta dura 4,8 segundos en bebé y 3,8 segundos en adulto, además del tiempo de acercamiento y de salida. La animación no concede recompensas de cuidado.
- En una estantería, una vitrina o un cofre se acerca por el lado disponible, se oculta en parte y se asoma. Corgi gana espacio para olfatear y Taro para estirar el cuello. Tela sigue los hilos hasta un punto de la red, desciende y vuelve a subir.
- Al completar una visita solicitada, la mascota recuerda ese mueble al cambiar de etapa. Las visitas espontáneas aprovechan pausas visibles, alternan destinos cuando es posible y dan prioridad a la cama si baja la energía. Una visita interrumpida no sustituye la preferencia.
- La edición, los cuidados, la ausencia de la mascota y el movimiento reducido interrumpen o impiden estas acciones. Un mueble retirado deja de ser un destino válido.

## El trepador sigue siendo exclusivo de Ginger

Toca una zona libre del trepador o pulsa **Trepar**. Ginger elige el despegue según los objetos del suelo. El ovillo y el cuenco quedan detrás durante la excursión. En la plataforma central levanta la pata y el pompón oscila con amplitud decreciente. La cuerda y el pompón se dibujan detrás de la cara incluso al aterrizar. La cría tarda más en subir y el balanceo es más suave. En la cesta se asea antes de bajar y retomar el movimiento desde el punto de partida.

Se reutilizan los fotogramas de salto, aterrizaje y aseo de los dos atlas de Ginger. El balanceo se sincroniza con la pata levantada mediante el tiempo del clip. No hay un motor de colisiones para las distintas partes del cuerpo.

## Validación

- FurnitureVisitTest recorre 720 casos de lógica por variante, con las 12 mascotas, dos etapas, 15 casillas y dos muebles. También comprueba destinos inválidos, preferencias, amplitud del pompón y retorno de Ginger.
- FurnitureReviewTest usa la vista Android montada en el OnePlus NE2213. Recorre las 24 combinaciones con la cama inicial, la estantería de roble, un cuenco y un helecho. Comprueba los dos tipos de pulsación, la retirada del mueble, edición, movimiento reducido, inicio autónomo e interrupción por cuidados.
- GingerClimbReviewTest comprueba el toque sobre el trepador, una petición repetida, el recorrido completo y los bloqueos por edición y energía baja. La galería incluye 17 capturas actuales y 15 anteriores por etapa, además de siete tomas de mobiliario por combinación.
- Los primeros ensayos identificaban los muebles por índice y la vista los ordena por fila. Ahora se buscan por identificador. En dos reintentos iniciales se destruyó la actividad o terminó el proceso de prueba. Los recorridos se repitieron correctamente. Los registros iniciales quedan separados en la carpeta historial.

Las imágenes de 800 × 608 proceden de la vista del hogar con reloj controlado a las 14 h y datos de prueba. El último ajuste solo afectó a las capas del trepador y se repitió el grupo de Ginger, Corgi y Lumi. Se comprobó el gesto en la vista, sin automatizar el diálogo del selector. Quedan fuera de esta revisión la observación prolongada en tiempo real, las combinaciones de todos los modelos de mueble y la batería instrumentada completa.

La [compilación aislada](../../artifacts/interaccion-mobiliario/compilacion.log) generó las APK de depuración e instrumentación. Pasaron [710 pruebas JVM debug](../../artifacts/interaccion-mobiliario/jvm-debug.csv) y [699 release](../../artifacts/interaccion-mobiliario/jvm-release.csv). En el teléfono se completaron 46 ejecuciones de prueba en 19 tandas. La prueba de pausa explícita de HomeScenePauseLifecycleTest está restringida al emulador y se omitió. Al terminar se retiraron las dos APK temporales del OnePlus.
