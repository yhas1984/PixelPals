# Consolidación visual y proporcional de las doce mascotas

Las 12 mascotas se ven más pequeñas en bebé que en adulto en las siete muestras comparadas por especie. Las 84 parejas se midieron con la misma cámara para ambas edades. La silueta bebé ocupó entre el 42,1 % y el 81,6 % de los píxeles de la adulta. Las 168 muestras dejaron libre el borde de la ventana al contar píxeles con alfa de 128 o más.

## Comparativas visuales

Las vistas muestran al bebé a la izquierda y al adulto a la derecha. Cada pareja presenta la habitación completa y la vista de escritorio sobre fondo oscuro. En las láminas de poses, cada bebé está encima del adulto. Las capturas son locales y están en la carpeta de evidencias que Git ignora.

| Mascotas | Inicio y escritorio | Siete poses | Ciclos de sueño |
|---|---|---|---|
| Corgi, Ginger y Lumi | [Vistas](../../artifacts/consolidacion-visual/views-0.png) | [Poses](../../artifacts/consolidacion-visual/roster-0.png) | [Descanso](../../artifacts/consolidacion-visual/companion-rest.png) |
| Moki, Taro y Patito | [Vistas](../../artifacts/consolidacion-visual/views-1.png) | [Poses](../../artifacts/consolidacion-visual/roster-1.png) | [Descanso](../../artifacts/consolidacion-visual/second-rest.png) |
| Bloop, Angel y Diablillo | [Vistas](../../artifacts/consolidacion-visual/views-2.png) | [Poses](../../artifacts/consolidacion-visual/roster-2.png) | [Descanso](../../artifacts/consolidacion-visual/flyer-rest.png) |
| Yuki, Menta y Tela | [Vistas](../../artifacts/consolidacion-visual/views-3.png) | [Poses](../../artifacts/consolidacion-visual/roster-3.png) | [Descanso](../../artifacts/consolidacion-visual/fourth-rest.png) |

## Qué cambió

- **Crecimiento.** Antes, en la postura inicial del escritorio, Corgi bebé ocupaba el 107 % del área adulta, Ginger el 119 % y Lumi el 128 %. [PetArtworkScale](../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt) aplica factores lineales de 0,73, 0,70 y 0,76 respectivamente. Las áreas resultantes son el 57 %, el 58 % y el 74 %. En el [registro anterior](../../artifacts/consolidacion-visual/antes/roster.csv) y el [registro final](../../artifacts/consolidacion-visual/roster.csv) solo cambian las métricas de las 21 muestras de estos tres bebés. Se conservaron los atlas, las proporciones de especie y las escalas adultas.
- **Apoyo y movimiento.** Al reducir al primer trío alrededor del centro, las patas subían entre 24 y 43 px en el escritorio. [BaseBehavior](../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/BaseBehavior.kt) usa el apoyo de la cámara adulta al dibujar, detectar el toque y situar los cuidados. La diferencia vertical entre edades en reposo quedó en 0 px para Corgi, 3 para Ginger y 2 para Lumi. Las ventanas táctiles de las mascotas conservan sus dimensiones. La cadencia del paso de Corgi y Ginger tiene en cuenta el cuerpo más pequeño.
- **Contacto.** [En Inicio](../../artifacts/consolidacion-visual/room-contact.png), el tamaño de los juguetes de la habitación se conserva y cambia la distancia de aproximación. En el escritorio, la pelota de Corgi se apoya en el hocico al levantar la cabeza y el ovillo de Ginger queda al alcance al aterrizar. Se separó el tamaño del cuerpo del margen de la ventana y se usa la etapa del actor en cuidados. Véanse [Corgi bebé](../../artifacts/consolidacion-visual/contact-CORGI-BABY.png), [adulto](../../artifacts/consolidacion-visual/contact-CORGI-ADULT.png), [Ginger bebé](../../artifacts/consolidacion-visual/contact-GINGER-BABY.png), [adulta](../../artifacts/consolidacion-visual/contact-GINGER-ADULT.png) y la estrella de Lumi [bebé](../../artifacts/consolidacion-visual/lumi-desktop-star-baby.png) y [adulta](../../artifacts/consolidacion-visual/lumi-desktop-star.png).
- **Reacciones.** El emoji centrado ocultaba parte de la cara de [Moki y Taro](../../artifacts/consolidacion-visual/diagnostico/views-1.png). [PetView](../../app/src/main/java/com/pixelpals/app/PetView.kt) coloca las reacciones cortas en la esquina superior derecha y conserva un tamaño mínimo para las mascotas pequeñas. La comparación con y sin el emoji de ojos verifica en las 24 vistas de escritorio iniciales que este aparece, queda dentro de la ventana y deja libre el cuerpo visible. Los mensajes largos siguen centrados.

## Altura visible en píxeles

Cada celda indica **bebé / adulto**. Se midió el dibujo antes de añadir etiquetas o mobiliario, con una referencia de 208 px en Inicio y un sprite lógico de 192 px en escritorio. La altura varía por anatomía, postura y efectos. La comparación de área evita juzgar por la altura de una oreja, una chispa o una cola.

| Mascota | Inicio | Escritorio | Descanso en Inicio | Sueño en escritorio |
|---|---:|---:|---:|---:|
| Corgi | 106 / 145 | 98 / 134 | 72 / 90 | 66 / 83 |
| Ginger | 96 / 130 | 88 / 120 | 70 / 83 | 64 / 76 |
| Lumi | 115 / 165 | 114 / 151 | 83 / 119 | 77 / 110 |
| Moki | 110 / 163 | 116 / 152 | 73 / 99 | 67 / 91 |
| Taro | 97 / 127 | 86 / 110 | 58 / 76 | 53 / 70 |
| Patito | 75 / 95 | 96 / 123 | 47 / 61 | 43 / 56 |
| Bloop | 86 / 155 | 72 / 128 | 66 / 94 | 61 / 87 |
| Angel | 112 / 166 | 109 / 154 | 114 / 166 | 105 / 153 |
| Diablillo | 106 / 150 | 114 / 155 | 110 / 153 | 101 / 141 |
| Yuki | 121 / 164 | 120 / 155 | 115 / 151 | 106 / 139 |
| Menta | 115 / 166 | 105 / 146 | 93 / 106 | 85 / 99 |
| Tela | 51 / 68 | 52 / 66 | 45 / 68 | 41 / 57 |

## Verificación y límites

[Rasterización y vistas completas](../../app/src/androidTest/java/com/pixelpals/app/feature/home/RosterProportionTest.kt) compara la pose inicial, el paseo, el juego y el descanso en Inicio, y la pose inicial, el movimiento y el sueño en escritorio. Algunas especies reutilizan una pose para varios estados. El sueño aislado usa la geometría de descanso sin cama ni nube. La prueba de ciclos añade estos elementos. Las vistas completas usan HomeSceneView y PetView dibujadas en Android con preferencias aisladas.

Dos pruebas adicionales detectaron discrepancias en sus expectativas. [SecondGroupArtworkTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/SecondGroupArtworkTest.kt) encontraba diferencias de un nivel por canal premultiplicado al trasladar el lienzo 32 px. Se conserva el umbral de visibilidad y se comprueban los cuatro márgenes. En las [cuatro poses de Moki giradas 90°](../../artifacts/consolidacion-visual/group-clipping.png) quedaron cero píxeles con alfa superior a 16 fuera de la ventana. [CorgiScaleRenderingTest](../../app/src/androidTest/java/com/pixelpals/app/CorgiScaleRenderingTest.kt) exigía la celda 2 al adulto, que en ese atlas corresponde a una carrera. Ahora exige que se active el gesto de invitación y comprueba la postura apoyada correcta, 2 en bebé y 0 en adulto.

La [compilación de prueba](../../artifacts/consolidacion-visual/build.txt) se hizo en una copia aislada de Gradle 8.13 con los fuentes locales sobre `6926204`. Pasaron [680 pruebas JVM de debug](../../artifacts/consolidacion-visual/jvm-debug.csv), [669 de release](../../artifacts/consolidacion-visual/jvm-release.csv) y [107 pruebas instrumentadas de 40 clases](../../artifacts/consolidacion-visual/instrumentacion.csv), ejecutadas por clase en `emulator-5584`. Las verificaciones de cuidados de [Bloop, Angel y Diablillo](../../artifacts/consolidacion-visual/third-care.csv) y de [Yuki, Menta y Tela](../../artifacts/consolidacion-visual/fourth-care.csv) sumaron 18 162 muestras sin píxeles de alfa superior a 16 fuera del área prevista.

Las láminas muestran las vistas dibujadas fuera de pantalla en el emulador. La prueba de transición de cuidados sí abrió una ventana de superposición temporal. Se restauraron la escala de animación y el permiso, y se desinstalaron los dos paquetes temporales. Quedan fuera de esta revisión la batería instrumentada completa, el uso prolongado en el lanzador del OnePlus y la comprobación de todos los fotogramas, orientaciones y textos de reacción posibles.
