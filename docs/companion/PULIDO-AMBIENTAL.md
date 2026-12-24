# La luz y los detalles de los hogares

[Galería del OnePlus](../../artifacts/pulido-ambiental/index.html) · [Revisión por mascota y edad](../../artifacts/pulido-ambiental/ambience.csv) · [Pruebas Android](../../artifacts/pulido-ambiental/instrumentacion.csv)

## Del amanecer a la noche

El hogar consulta la hora local una vez por minuto en el ciclo de dibujo que ya tenía. En los fondos ilustrados, la luz nocturna se retira entre las 06 y las 07 h y vuelve entre las 19 y las 20 h. El amanecer y la última luz de la tarde aportan reflejos desde lados opuestos. Las habitaciones de Bloop, Diablillo y Lumi conservan su iluminación propia. Durante la noche completa se reutiliza el fondo compuesto en memoria. Las transiciones parciales usan el mismo degradado, con opacidad variable.

El jardín conserva su cambio de paisaje de día y de noche, con los nuevos matices del amanecer y la tarde. El tema Noche mantiene la iluminación nocturna sea cual sea la hora. Los faroles de la habitación responden a la luz exterior. Las plantas flexibles oscilan desde la base y las setas conservan su forma. Los cambios se dibujan en el lienzo sin modificar las posiciones guardadas ni las zonas táctiles.

## Detalles por mascota

| Mascota | Detalle del hogar |
| --- | --- |
| Corgi | Hojas verdes y luz de la lámpara junto a la ventana |
| Ginger | Pétalos rosados y lámpara de la mesa lateral |
| Lumi | Luciérnagas doradas y turquesas, faroles y reflejo del agua |
| Moki | Mariposas turquesas en el invernadero |
| Taro | Abejas entre las plantas |
| Patito | Ondas en el agua del estanque |
| Bloop | Burbujas translúcidas y luz de luna |
| Querubín | Plumas claras con un trazo dorado |
| Diablillo | Brasas que ascienden entre dos faroles |
| Yuki | Nieve tras la ventana y luz cálida en el interior |
| Menta | Semillas ligeras que ascienden con el aire |
| Tela | Reflejos sobre los radios de la telaraña |

En la etapa bebé los detalles ambientales son más pequeños y lentos. El tiempo de los efectos avanza con la escena visible y se detiene durante el descanso, la edición, las pausas y los viajes. El modo de movimiento reducido y las postales conservan un instante fijo. La iluminación sigue la hora local. El editor oculta los detalles flotantes y mantiene quietas las alas de las moscas de Tela.

## Archivos y pruebas

- `HomeLight.kt` calcula la intensidad según la hora. `HomeLightTest` comprueba los 1.440 minutos del día, la continuidad al pasar la medianoche y el encendido gradual de las lámparas.
- `HomeAmbience.kt` y `HabitatDetails.kt` dibujan las luces y las formas con pinceles y geometrías reutilizables. `HomeSceneView.kt` integra la capa detrás de la mascota. `Home3dArtwork.kt` mezcla la iluminación del fondo durante el crepúsculo.
- `PetHabitatPainter.kt` y `HomeScenePainter.kt` restablecen la opacidad antes de dibujar el cielo. En Bloop, la última luz de la niebla podía dejar el siguiente cielo con un alfa de 179 sobre 255. `Home3dArtworkTest` incluye una comprobación de regresión para las doce especies.
- `HomeAmbienceReviewTest` monta la vista real en una copia de pruebas del OnePlus NE2213. Prepara una lámpara y un helecho de muestra, fija una semilla y toma ocho imágenes por caso. Se comparan las 07, 14, 19 y 22 h, una segunda imagen nocturna tras avanzar 1,6 s de escena, el movimiento reducido, el jardín y el tema Noche. Se verifica la estabilidad de la zona superior en edición y con movimiento reducido y de toda la vista al cambiar la hora en el tema Noche.
- `HomeInterfaceReviewTest.reviewRoomsAndCards` revisa por separado [Inicio completo](../../artifacts/pulido-ambiental/rooms.csv) con muebles iniciales. La prueba ambiental espera al primer cálculo de tamaño antes de dibujar. Los intentos preliminares se guardan en la carpeta local `historial`.

Las horas se simulan dentro de la vista. Las capturas son dibujos de las vistas Android en memoria. Los intervalos de animación se avanzan de forma controlada. Esta revisión no mide la autonomía ni el tiempo de cada fotograma en la GPU. Los archivos de la galería se guardan localmente fuera del control de versiones.

## Resultado de la revisión

- Las 24 combinaciones pasaron los controles de la escena. La galería reúne 192 imágenes ambientales de 800 × 608 y 24 vistas completas de Inicio.
- El [análisis de píxeles](../../artifacts/pulido-ambiental/pixels.csv) comprobó la opacidad de las 192 imágenes y detectó movimiento en la parte superior de cada escena entre las dos muestras nocturnas. La zona de Patito incluye el estanque. En cada pareja la luminancia media de esa zona fue menor a las 22 h que a las 14 h.
- [Compilación debug y de instrumentación](../../artifacts/pulido-ambiental/compilacion.log) en copia aislada con Gradle 8.13. Pasaron [701 pruebas JVM debug](../../artifacts/pulido-ambiental/jvm-debug.csv) y [690 release](../../artifacts/pulido-ambiental/jvm-release.csv). En el teléfono pasaron 26 pruebas seleccionadas. Android omitió `HomeScenePauseLifecycleTest.pausedSceneDoesNotAdvanceUntilExplicitResume` por su condición de ejecución exclusiva en emuladores. Sí pasó la prueba que oculta el contenedor y comprueba la reanudación del ciclo al mostrarlo.
- Se retiraron los dos paquetes temporales del OnePlus conservando las instalaciones originales.
