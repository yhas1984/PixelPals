# Microanimaciones y transiciones de la interfaz

[Galería del OnePlus](../../artifacts/pulido-movimiento-ui/index.html) · [Mediciones de las 24 combinaciones](../../artifacts/pulido-movimiento-ui/motion.csv) · [Pruebas instrumentadas](../../artifacts/pulido-movimiento-ui/instrumentacion.csv)

## Qué ve el usuario

| Interacción | Respuesta | Implementación |
| --- | --- | --- |
| Cambiar de pestaña | El contenido entrante aparece en 150 ms y sube 6 dp en 190 ms. La primera pantalla se abre directamente. | `MainActivity`, `root_fade_in.xml` |
| Pulsar un botón de Inicio o de las tarjetas de Compañeros | La escala baja hasta un 2,5 % durante 75 ms y se restablece en 135 ms al soltar o cancelar. El botón conserva su espacio en la fila. | `UiMotion`, `HomeUi`, `item_pet_catalog.xml` |
| Cambiar de mascota o crecer | La cabecera presenta el nuevo retrato y la etapa. Las barras no interpolan entre animales diferentes. | `LivingHomeFragment`, `HomeNeeds` |
| Actualizar el bienestar | Las barras avanzan desde el nivel que ya se ve durante 310 ms. Las cifras y el resumen accesible cambian al recibir el dato. Las actualizaciones repetidas no reinician el movimiento. | `HomeNeeds` |
| Abrir cuidados, volver a la habitación, abrir Decorar o desplegar el carácter | Un fundido breve de 180 ms acompaña la aparición. Los controles del editor suben 8 dp y el detalle del carácter sube 4 dp. Las acciones se ejecutan sin esperar a la animación. | `LivingHomeFragment`, `PersonalityView`, `UiMotion` |

La duración indicada es la configurada en el código. Los efectos nuevos se omiten cuando se activa el movimiento reducido en PixelPals o Android desactiva los animadores. Se conserva la respuesta táctil nativa. La navegación cierra o interrumpe los efectos pendientes sin guardar estados visuales en la partida.

## Validación en un OnePlus NE2213

Se utilizó una copia aislada de debug y un paquete de instrumentación. Ambos se retiraron al terminar. Las instalaciones originales se conservaron. Se usaron datos simulados y la preferencia de movimiento de la copia de prueba. No se modificó la escala global de animaciones del teléfono.

- `HomeInterfaceReviewTest.reviewInterfaceMotion` y `HomeMotionProbe` montan Inicio para cada una de las 12 mascotas en sus dos etapas. Cada caso comprueba la pulsación y su recuperación, la descripción accesible, un estado intermedio de las barras, la entrada y salida del editor, la apertura y cierre de cuidados y el resultado inmediato con movimiento reducido.
- Se capturaron cinco vistas por caso. Los cuatro niveles pasan de 24, 41, 30 y 32 a 86, 71, 95 y 58 como estímulo visual. La pulsación y el cambio de valores se provocan de forma independiente. La prueba compara el panel final de indicadores píxel a píxel con el resultado en modo reducido. Coincidieron los 24 casos.
- `reviewRoomsAndCards` aporta [96 referencias de Inicio, tarjetas, noche y editor](../../artifacts/pulido-movimiento-ui/rooms.csv). `AppJourneyRenderingReviewTest` añade ocho vistas de las pestañas en español e inglés y seis vistas de Inicio, Ajustes y Tienda en ambos temas. La galería contiene 230 PNG de las vistas dibujadas en Android. Las medidas del fundido de cuidados se registran en el CSV.
- `RootNavigationFlowTest` cubre el cambio de preferencia con la aplicación abierta, la respuesta del catálogo, el regreso y la reutilización de las pestañas. `HomeContentVisibilityTest` envía Atrás y espera al cierre efectivo del editor antes de validar posición y visibilidad.
- Pasaron 27 pruebas instrumentadas seleccionadas, [699 JVM debug](../../artifacts/pulido-movimiento-ui/jvm-debug.csv) y [688 JVM release](../../artifacts/pulido-movimiento-ui/jvm-release.csv). Se compiló la app debug y su instrumentación con Gradle 8.13 en la copia aislada.

## Incidencias y límites

Una primera tanda se interrumpió tras cuatro casos. En otra, Android había guardado el estado de la actividad antes de montar el siguiente fragmento. El recorrido definitivo mantiene una sola actividad de prueba visible y monta un fragmento nuevo por caso. También se corrigió la comprobación prematura de Atrás. Los intentos previos se conservan en la carpeta local `historial`.

Las imágenes representan instantes de la interfaz mediante `View.draw`. La prueba de movimiento toma muestras, sin medir la regularidad de todos los fotogramas de la GPU ni el consumo sostenido. El sistema mantuvo los animadores activos. Se probó el modo reducido de la propia app. La batería instrumentada completa queda fuera de esta revisión. Las capturas y registros residen en la carpeta local de artefactos.
