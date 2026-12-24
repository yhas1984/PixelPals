# Jugar con los objetos de Inicio

[Galería del OnePlus](../../artifacts/interaccion-objetos/index.html) · [Recorridos](../../artifacts/interaccion-objetos/objects.csv) · [Pruebas Android](../../artifacts/interaccion-objetos/instrumentacion.csv)

En Inicio, toca un juguete colocado en la habitación. La mascota utiliza la posición del objeto y su propia forma de desplazarse. Cuando termina, el objeto queda en su sitio. Con dos juguetes colocados puedes probar cómo aprende a elegir entre ellos.

| Mascota | Juguete inicial | Segundo juguete de la revisión |
| --- | --- | --- |
| Corgi | Persigue la pelota y puede volver a golpearla | Ovillo |
| Ginger | Acecha y golpea el ovillo | Estrella |
| Lumi | Invita a atrapar una estrella | Ovillo |
| Moki | Hace oscilar la hoja sobre el resorte | Estrella |
| Taro | Sopla para mover las aspas sin girar el tiesto | Estrella |
| Patito | Hace que el velero se balancee | Molinillo |
| Bloop | Eleva su juguete al flotar | Molinillo |
| Ángel | Abre las alas y eleva el aro | Estrella |
| Diablillo | Imprime al juguete un impulso con rebote | Molinillo |
| Yuki | Hace rodar la bola | Ovillo |
| Menta | Balancea el aro de hojas | Ovillo |
| Tela | Tira del carrete desde la red | Molinillo |

## Cómo se elige el juguete

La preferencia se guarda por mascota y se mantiene al crecer. Hace falta completar dos juegos seguidos iniciados por el usuario con el mismo juguete. Los intentos interrumpidos y los juegos autónomos quedan fuera de ese registro. No se toca el contador de cuidados ni se concede una recompensa.

Cuando la habitación está activa y la mascota está libre, el nuevo comportamiento busca primero el juguete aprendido entre los que siguen colocados. Después considera el favorito de cuidados y la afinidad de la especie. En la tercera elección, si hay alternativas, evita el juguete anterior. Tras jugar hay una espera mínima de 47 segundos de escena para los bebés y de 61 para los adultos antes de otra elección de este tipo. Las rutinas y los juegos que ya existían mantienen sus propios tiempos.

## Movimiento y convivencia

- Se conservan las secuencias de pelota, ovillo y magia del primer grupo. Para los demás juegos, `RoomObjectPlay` coordina la ruta, el gesto, el impulso y el retorno. Los bebés aplican menos fuerza. El molinillo da una vuelta en bebé y dos en adulto.
- El punto de llegada se elige a un lado del objeto. Tela utiliza un nudo superior y un hilo que conecta con el juguete. `RoomContactPainter` dibuja el hilo y las ráfagas. El cambio de posición es visual y no desplaza las casillas guardadas.
- Las visitas al helecho y a la lámpara usan las rutas de inspección. Para las nueve mascotas que antes solo reaccionaban con el cuerpo, ahora también se mueve la planta o se ilumina la lámpara al llegar. Camas, comederos y expositores conservan su función anterior.
- El editor, la retirada del juguete y la apertura de cuidados interrumpen la interacción. El movimiento reducido impide iniciar el juego. La fase se limita a Inicio.

## Validación

`RoomObjectPlayTest` comprueba la geometría del controlador en las 15 casillas, las 12 especies y las dos edades, la intensidad según etapa y la selección con alternativas. Los juegos especializados del primer grupo se revisan además en Android.

`RoomObjectReviewTest` monta la vista de Inicio en una actividad de la copia temporal del OnePlus NE2213. Se toca el juguete inicial, se completa el segundo juego dos veces, se comprueba la preferencia y se prueban retirada, edición, movimiento reducido, planta, lámpara y elección espontánea. La apertura de cuidados cancela esa última elección. La prueba usa tiempo simulado, una distribución de muebles, hora de escena a las 14 h y temperatura de prueba de 25 °C para Yuki. Las imágenes son capturas del dibujo de la vista. No miden la fluidez de una sesión prolongada ni cubren todas las distribuciones posibles.

Durante la revisión, Tela tapaba parte de los juguetes y un toque repetido podía interrumpir la ruta. Se ajustaron los nudos de destino y la gestión de toques. Android registró cierres forzados en dos intentos y en otro se agotó la espera del primer dibujo de la vista. Se repitieron los grupos afectados.

## Resultados

Se revisaron 192 imágenes de 800 × 608 px, ocho por recorrido. Se completaron las 24 combinaciones de especie y etapa. Los juguetes de Corgi y Ginger pueden pasar por delante de la cama al rodar si los objetos están en casillas contiguas. Los desplazamientos están animados y no se simulan colisiones entre todos los muebles.

Pasaron [707 pruebas JVM de debug](../../artifacts/interaccion-objetos/jvm-debug.csv) y [696 de release](../../artifacts/interaccion-objetos/jvm-release.csv). En el teléfono pasaron 45 ejecuciones instrumentadas. Este recuento incluye seis ejecuciones de la misma prueba visual, tres por grupos y tres individuales. Se omitió un caso de pausa exclusivo de emulador. La selección de regresión cubre juguetes, rutinas, iniciativa, instintos, inspección, edición, ciclo de vida, postales y la red de Tela. Se retiraron los dos paquetes temporales.
