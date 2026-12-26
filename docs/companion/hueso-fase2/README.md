# Corgi y su hueso de juguete

[Ver los cuatro recorridos en el OnePlus](../../../artifacts/hueso-fase2/hueso-corgi.mp4) · [Mediciones](../../../artifacts/hueso-fase2/medidas.csv) · [Cómo repetir la prueba](../../../tools/animation_audit/README.md)

## Cómo jugar

En Inicio, toca el hueso de extremos claros y centro turquesa o pulsa **Buscar el hueso de juguete**. Con Corgi disponible, se acerca a su rincón, baja el hocico, olfatea, muerde el juguete y camina con él hacia el centro. Cuando se pone de frente e inclina la cabeza puedes tocar el hueso para recibir un tironcito de vuelta. Si dejas pasar la invitación, lo lleva a su rincón igualmente. Al terminar el recorrido se recupera el toque habitual.

El hueso sustituye al disco del hogar. La pelota, el tesoro «Huesito de la suerte», la tienda y los gestos del escritorio siguen siendo independientes. No hay compra, premio extra ni migración de la partida. Se conservan las reglas de energía, descanso, movimiento reducido, edición, uso autónomo y memoria del mueble.

## Qué se comprobó en el OnePlus

Las grabaciones se obtuvieron de la vista real de Inicio montada en la actividad de la copia temporal. La prueba envió eventos táctiles, primero al rincón del juguete y luego al hueso que Corgi sostenía. Se verificó una respuesta durante la invitación, una sola recogida y devolución, el regreso y la apertura posterior del panel de cuidados. El vídeo usa el tiempo de las capturas y empieza justo antes del olfateo. No mide la frecuencia de refresco de la pantalla.

| Recorrido completo del gesto | Poses de atlas en acción | Tiempo de frente observado |
| --- | ---: | ---: |
| [Bebé original](../../../artifacts/hueso-fase2/clips/BABY-BASE.mp4) | 10 | 2,25 s |
| [Bebé Explorador](../../../artifacts/hueso-fase2/clips/BABY-LOOK.mp4) | 10 | 2,43 s |
| [Adulto original](../../../artifacts/hueso-fase2/clips/ADULT-BASE.mp4) | 9 | 2,38 s |
| [Adulto Explorador](../../../artifacts/hueso-fase2/clips/ADULT-LOOK.mp4) | 9 | 2,39 s |

- [Grabación con la app abierta](../../../artifacts/hueso-fase2/live.log) y [resultado de cada recorrido](../../../artifacts/hueso-fase2/raw/progress.txt). Las cuatro combinaciones reconocieron el toque y recuperaron los cuidados.
- [Esquinas y gestos](../../../artifacts/hueso-fase2/corners.log). Otras doce combinaciones de etapa, ropa y espacio en la vista de pruebas, con 84 muestras. Incluyen la esquina derecha de noche, una esquina estrecha y el último hueco de la habitación. Se comprobaron también interrupción, edición, regreso y controles de agarre.
- [Iniciativa](../../../artifacts/hueso-fase2/auto.csv) y [memoria](../../../artifacts/hueso-fase2/memory.csv). Se usaron horas y días simulados en el teléfono para las pruebas de rutina y crecimiento.
- [Pruebas JVM](../../../artifacts/hueso-fase2/jvm.csv). 751 pruebas correctas. En el teléfono se ejecutaron nueve pruebas instrumentadas dirigidas. La batería instrumentada completa queda fuera de esta comprobación.

Se usó una compilación debug aislada con Gradle 8.13 y las dependencias disponibles en la caché local. El proyecto temporal usa ViewPager2 1.1.0-beta02 y sustituciones de dependencias de pruebas. Se retiraron la aplicación temporal y su paquete de pruebas. La instalación habitual del teléfono permanece sin actualizar.

## Implementación

[CorgiBonePlay](../../../app/src/main/java/com/pixelpals/app/feature/home/CorgiBonePlay.kt) coordina el giro, los pasos, el agarre y la respuesta con el reloj de la visita. El cachorro tiene un hueso menor y una postura de invitación propia. En el adulto se evita usar una zancada como reverencia. [HomeLocomotion](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt) transforma la posición de la boca en cada postura, incluyendo las articulaciones y el reflejo entre lados de la habitación.

[CorgiBoneNose](../../../app/src/main/java/com/pixelpals/app/feature/home/CorgiBoneNose.kt) conserva la tierra en el dibujo de olfateo normal y la excluye solo de esta interacción. [CorgiBonePainter](../../../app/src/main/java/com/pixelpals/app/feature/home/CorgiBonePainter.kt) prepara un único dibujo para el suelo y la boca. No se añade otro atlas. La lengua del adulto puede asomar bajo el centro del juguete al inclinar la cabeza.
