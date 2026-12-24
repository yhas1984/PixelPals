# Hogares e interfaz de PixelPals

[Galería local del OnePlus](../../artifacts/pulido-hogares/index.html) · [Casos por edad](../../artifacts/pulido-hogares/rooms.csv) · [Pruebas del dispositivo](../../artifacts/pulido-hogares/instrumentacion.csv)

## Qué cambia

- **Hogares.** En el primer encuadre el plato podía tapar el pecho y las patas. `CompanionRepository.ensureHome` deja libre el centro al crear la habitación y coloca el plato a la derecha. Si ya hay muebles guardados conserva todas sus coordenadas. En ese caso `HomeDepth` dibuja el cuenco detrás de la mascota cuando coinciden en el suelo, con un margen de una unidad del lienzo. Los objetos que están más cerca de la cámara siguen en primer plano.
- **Luz y decoración.** En los fondos 3D del hogar, `Home3dArtwork` oscurece los bordes por la noche y deja más luz en el centro. `HomeSceneView` añade luz local a las lámparas y delimita las casillas de colocación. La vista previa de decoración usa la paleta del compañero. Atrás cierra el editor y conserva la habitación visible. La gestión de Atrás se desactiva al salir de Inicio, incluso si la pestaña queda en memoria.
- **Inicio y Compañeros.** `CompanionStyle` combina el retrato y la etapa de cada mascota con su paleta. Querubín, Bloop y Yuki tienen fondos más fríos para separar los tonos claros del retrato. La ficha seleccionada conserva el texto de estado además del contorno. Las fichas bloqueadas conservan precio y acción.
- **Bienestar.** `HomeNeeds` acerca saciedad, energía, higiene y vínculo a «Pasar tiempo juntos». Los iconos, barras y cifras comparten un resumen accesible. Las filas pasan a una columna cuando falta ancho. `HomeUi` aplica los estilos compartidos a tarjetas y botones, incluidos los que usan Aventuras y Tienda.

## Cómo se revisó

1. En un OnePlus NE2213 se utilizó una instalación de pruebas independiente. `HomeInterfaceReviewTest` requiere un paquete de pruebas desechable y el argumento `disposablePackage` coincidente. Prepara hogares nuevos y presenta ambas edades de las doce mascotas con movimiento reducido y niveles fijos de 81, 64, 95 y 32. Los datos se inyectan en la vista de prueba, sin comprar ni desbloquear mascotas en la cuenta personal.
2. En cada caso se dibujaron en el teléfono el contenido desplazable completo de Inicio a las 14 h, la tarjeta del catálogo, el hogar a las 22 h y la cuadrícula de decoración. La prueba comprueba la mascota, la etapa, la descripción de bienestar y la casilla de llegada. Los 96 PNG permiten revisar el resultado visual. Otras 12 imágenes anteriores muestran Inicio y la tarjeta de Corgi, Ginger y Querubín en ambas edades.
3. `AppJourneyRenderingReviewTest` capturó las cuatro pestañas en español e inglés y las pantallas de Inicio, Ajustes y Tienda en español con ambos temas. Son 14 vistas adicionales de la ventana de la aplicación. La marca roja de idioma y el selector de etapa de debug pertenecen a la prueba.
4. [Compilación](../../artifacts/pulido-hogares/compilacion.log) de debug e instrumentación y pruebas JVM en copia aislada con Gradle 8.13. Pasaron [699 pruebas debug](../../artifacts/pulido-hogares/jvm-debug.csv) y [688 release](../../artifacts/pulido-hogares/jvm-release.csv). En el OnePlus pasaron las 32 pruebas seleccionadas de 14 clases, ejecutadas por separado. La selección incluye el cambio de pestaña con el editor abierto, la colocación inicial y la reapertura de habitaciones personalizadas. Los intentos preliminares y una incidencia de registro del servicio UiAutomation se conservan en la carpeta local `historial`.

Se retiraron la instalación de pruebas y su instrumentación. Se conservaron las instalaciones originales del OnePlus.

## Alcance

Las capturas usan el dibujo de las vistas Android sobre un lienzo en memoria. Las horas y los valores son de prueba. No miden fluidez ni cubren todas las combinaciones de muebles, lámparas o tamaños de pantalla. El editor permite seguir colocando muebles en el centro. La galería y los registros viven en la carpeta local de artefactos, excluida del control de versiones.
