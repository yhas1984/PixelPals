# Pulido artístico individual

[Galería del OnePlus](../../artifacts/pulido-individual/index.html) · [Recorridos](../../artifacts/pulido-individual/roster-windows.csv) · [Ventanas](../../artifacts/pulido-individual/ventanas.csv) · [Comparativa de color](../../artifacts/pulido-individual/contraste.csv)

Se conservan los dibujos, los atlas y los gestos de las dos edades. El acabado se aplica al dibujar. La variante bebé suaviza los tonos más oscuros y usa un poco más del color de la mascota en el fondo de la reacción. El adulto conserva sombras más profundas. El tamaño y la zona táctil siguen dependiendo de la calibración existente.

## Decisiones para cada mascota

| Mascota | Acabado del personaje y las reacciones | Integración en Inicio |
| --- | --- | --- |
| Corgi | Pelaje miel, blancos crema y detalles coral | Luz cálida, apoyo ancho bajo las patas |
| Ginger | Reflejos melocotón y detalles rosa | Tono ciruela para separar el pelaje naranja del parquet |
| Lumi | Dorado con sombras violetas y detalles turquesa | Reflejo frío más marcado de noche junto al orbe |
| Moki | Verde agua con detalles jade | Reflejo suave de vegetación y apoyo ancho para la cola |
| Taro | Verdes cálidos y detalles lima | Luz pajiza y base amplia bajo el caparazón |
| Patito | Amarillo mantequilla con detalles ámbar | Reflejo azulado del estanque para distinguir el plumón de la madera |
| Bloop | Blanco lavanda y detalles violeta | Luz difusa fría, sin sombra de patas |
| Ángel | Marfil con detalles oro | Luz azul violácea tras las alas contra el suelo claro |
| Diablillo | Sombras rojizas y detalles carmesí | Resplandor de brasas detrás de las alas oscuras |
| Yuki | Blancos azulados y detalles celestes | Reflejo frío alrededor de la nieve |
| Menta | Verde hoja con detalles de brote | Reflejo de hojas y base ancha bajo el cuerpo enroscado |
| Tela | Sombras moradas y detalles malva | Luz violeta que sigue el hilo sin proyectar una sombra de suelo |

## Dónde se aplica

- `CompanionPalette` conserva los filtros de día y noche por especie y etapa. Los filtros dejan intacto el canal alfa de entrada. La selección de colores se reutiliza en las dos vistas.
- `HomeSceneView` y `RoomLight` aplican la luz de la habitación detrás del personaje, siguiendo su altura y posición. La sombra de contacto se adapta al apoyo. La luz ambiental queda fuera de las previsualizaciones transparentes.
- `BaseBehavior` da prioridad a los efectos de animación, cosméticos y estados como enfermedad o sueño. `ScheduledPetSleep` usa el acabado de la mascota cuando no hay tinte personalizado. `PetView` y `ContextPainter` coordinan el borde de las reacciones breves y los corazones de respuesta.

## Comprobación en el teléfono

Se usó un OnePlus NE2213 con Android 16, conectado por USB y con una instalación temporal separada. Cada recorrido abrió la habitación, volvió al lanzador, comprobó la ventana de superposición y probó la apertura y el cierre de los cuidados. Los 24 recorridos terminaron con cero ventanas de mascota y cero nubes de cuidados. Durante cada muestra hubo una sola ventana de mascota, oculta al mostrar Inicio.

En `LauncherContinuityTest#rosterWindowsAndProcessCost` la opción `captureArt=true` registra únicamente las vistas de la aplicación cuando están adjuntas y visibles. Se obtuvieron 24 habitaciones de 1080 × 820 y 24 ventanas transparentes de 300 × 300 o 333 × 333. Ningún píxel con alfa de 128 o más alcanzó el borde de las ventanas muestreadas. Los fondos que alterna la galería son de prueba. Se excluyeron los iconos, las notificaciones y el fondo personal.

La prueba controlada de `RosterProportionTest` usa las 14 h y las 22 h para poder comparar siempre las mismas condiciones. La galería muestra por separado las vistas activas y esos paneles de comparación. Los artefactos quedan en `artifacts/pulido-individual/`, excluido de Git.

### Resultados y límites

- En las 84 parejas de referencia el bebé conserva un área opaca inferior a la del adulto, entre el 42,1 % y el 81,4 %. En las 168 muestras no hay contacto con el borde. Al comparar con la primera ejecución del OnePlus, la diferencia máxima de anchura, altura o apoyo al umbral alfa de 128 fue de un píxel. El área cambió menos del 0,2 % por muestra.
- Se comparó la distancia euclídea media en RGB al fondo crema de la lámina nocturna sobre píxeles de la mascota que permanecían opacos al cambiar el fondo. Se excluyó la esquina de la reacción. En Bloop pasó de 59,1 a 69,2 en bebé y de 39,4 a 53,4 en adulto. En Ángel pasó de 75,4 a 102,0 y de 64,9 a 95,3, respectivamente. Esta medida describe la separación de color en esa escena. No evalúa la legibilidad sobre cualquier fondo ni sustituye una prueba de accesibilidad.
- El acabado aclara parte de los tonos oscuros y puede reducir su separación del crema, como ocurre con Diablillo. Las muestras cubren las poses registradas, un dispositivo y la selección de pruebas indicada. La ejecución con cable no mide autonomía.

### Regresión de movimiento

El control de líneas sueltas sobre las orejas de Ginger bebé detectó el degradado de la habitación en una extracción del personaje con fondo transparente. Se separó el paso de luz de la habitación de la extracción de siluetas y se mantuvo el umbral original. Pasaron las pruebas de movimiento y de continuidad de Corgi. Las [384 muestras de movimiento](../../artifacts/pulido-individual/movement.csv) cubren ocho instantes por mascota, etapa y vista, con área visible y sin píxeles de alfa 128 o superior en el borde de la muestra.

Los recorridos del lanzador se realizaron antes de separar las capas. Después del ajuste se repitieron en el OnePlus las pruebas de movimiento, continuidad de Corgi, proporciones y descanso. Las ocho láminas de día y noche resultantes fueron idénticas a las de control. Se retiraron los dos paquetes temporales del dispositivo.

Pasaron [42 pruebas instrumentadas dirigidas de 14 clases](../../artifacts/pulido-individual/instrumentacion.csv), ejecutadas por separado, [698 pruebas JVM de debug](../../artifacts/pulido-individual/jvm-debug.csv) y [687 de release](../../artifacts/pulido-individual/jvm-release.csv). Se cuenta el último resultado de cada prueba. No se ejecutó toda la batería instrumentada.
