# Lumi y el árbol luminoso

[Comparar las cuatro variantes en el OnePlus](../../../artifacts/lumi-arbol/lumi-arbol.mp4) · [Mediciones](../../../artifacts/lumi-arbol/medidas.csv) · [Repetir la prueba](../../../tools/animation_audit/README.md#lumis-golden-tree)

## Cómo jugar

Toca el árbol en Inicio o elige **Encender el árbol dorado**. Lumi toma impulso, salta hacia el árbol y se gira para acercar el orbe de la cola a una rama. La luz recorre las hojas y sale una estrella de la copa. Cuando Lumi se pone de frente y levanta la pata, tienes unos dos segundos para tocar la estrella. También está disponible la acción de accesibilidad **Tocar la estrella de Lumi**.

Si respondes, la estrella va a la pata levantada. El bebé da dos saltitos y el adulto da un salto más amplio. Si esperas, la estrella vuelve a la copa. Lumi regresa a su sitio en ambos casos. Mantener el dedo sobre la estrella o arrastrarlo cancela el toque. El juego conserva el descanso, la energía, el movimiento reducido y los recuerdos del mueble. No añade recompensas ni cambia la magia del escritorio.

## Cómo se coordinan el personaje y el árbol

- [HomeLocomotion](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt) proyecta el orbe del fotograma de contacto desde el atlas activo a la habitación y sigue la pata en la postura de saludo. Se reutilizan las imágenes originales y las de Guardián Astral.
- [LumiTreePlay](../../../app/src/main/java/com/pixelpals/app/feature/home/LumiTreePlay.kt) coordina el giro, los apoyos, la luz, la invitación y la respuesta con el reloj de la visita. Ajusta la posición de Lumi según el lado del cuarto, su tamaño y la ubicación del orbe.
- [LumiTreePainter](../../../app/src/main/java/com/pixelpals/app/feature/home/LumiTreePainter.kt) dibuja la rama detrás de la cola y la luz en primer plano. La maceta permanece quieta y la celebración se aleja de los ojos.
- [HomeSceneView](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) reserva para la estrella el gesto iniciado sobre ella, aunque caduque la invitación antes de soltar el dedo.

## Validación

Los cuatro recorridos utilizaron 22 poses distintas durante la acción. En las 46 muestras de contacto, la diferencia máxima entre las coordenadas del orbe y de la punta de la rama fue de 0,0001 unidades de la escena de 1000 × 760. La comprobación geométrica complementa la revisión visual de [la rama](../../../artifacts/lumi-arbol/contacto.jpg) y [la invitación](../../../artifacts/lumi-arbol/estrella.jpg). El toque fue automatizado al principio de la invitación.

| Vista en el OnePlus | Muestras del recorrido | Muestras de contacto | Duración observada de la acción |
| --- | ---: | ---: | ---: |
| [Bebé original](../../../artifacts/lumi-arbol/clips/BABY-BASE.mp4) | 429 | 12 | 9,32 s |
| [Bebé Guardián Astral](../../../artifacts/lumi-arbol/clips/BABY-LOOK.mp4) | 427 | 12 | 9,02 s |
| [Adulto original](../../../artifacts/lumi-arbol/clips/ADULT-BASE.mp4) | 380 | 11 | 8,62 s |
| [Adulto Guardián Astral](../../../artifacts/lumi-arbol/clips/ADULT-LOOK.mp4) | 386 | 11 | 8,61 s |

- [Ejecución en Inicio](../../../artifacts/lumi-arbol/live.log) y [eventos de cada recorrido](../../../artifacts/lumi-arbol/raw/progress.txt). La prueba lanzó la actividad de la copia de QA, seleccionó el atlas de cada variante y envió eventos táctiles a la vista. Se comprobó el acercamiento, el contacto, el toque de la estrella, la llegada a la pata, el regreso y la apertura posterior de cuidados. El vídeo conserva los tiempos de las muestras y comienza poco antes del primer salto. La frecuencia de muestreo no mide los FPS de pantalla.
- [Pruebas de encuadre y gestos](../../../artifacts/lumi-arbol/corners.log). Otras doce combinaciones de etapa, ropa y espacio en vistas de prueba en el teléfono, con 96 muestras. Se comprobó el árbol a la derecha de noche, una esquina estrecha a la izquierda y el último rincón libre. Se incluyeron espera sin tocar, pulsación larga, arrastre, acción de accesibilidad, interrupciones y recuperación del control.
- [Iniciativa](../../../artifacts/lumi-arbol/auto.csv) y [memoria al crecer](../../../artifacts/lumi-arbol/memory.csv). La prueba avanzó el reloj de las escenas de prueba en el dispositivo para comparar el ritmo de día y de noche y verificar que Lumi conserva el recuerdo de bebé al pasar a adulto.
- [Resultados JVM](../../../artifacts/lumi-arbol/jvm.csv). 753 pruebas correctas. En el teléfono se ejecutaron nueve pruebas instrumentadas dirigidas. La batería instrumentada completa queda fuera de esta revisión.

Se usó una compilación debug aislada con Gradle 8.13 y las dependencias disponibles en la caché local, incluidas ViewPager2 1.1.0-beta02 y sustituciones de dependencias de pruebas en el proyecto temporal. La validación no requiere superposición. La app habitual y sus datos quedaron intactos. La copia temporal y su paquete de pruebas se retiraron del OnePlus.
