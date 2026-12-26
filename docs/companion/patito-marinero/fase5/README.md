# Patito Marinero · Fase 5

Integración en `feat/mejoras-onboarding-review` para bebé y adulto. Esta rama tiene la bienvenida y las valoraciones. El armario de los otros cinco looks está en `feat/extras-corgi`. Se ha mantenido la rama activa, sin fusionar. La fase 6 debe conectar compra, probador y armario.

## Cómo probarlo

En una compilación debug con Patito seleccionado, activar **DEBUG · Patito Marinero** en Inicio, junto al selector de etapa. Desactivarlo recupera el arte original si no hay traje equipado. La vista previa se guarda por separado de la elección de armario (`pixelpals_wardrobe`, clave `patito_marinero`). No concede propiedad ni consume monedas. La recarga solicita al servicio actualizar la mascota si está en marcha.

## Qué se integró

- `PatitoSailor` comprueba los manifiestos y las dimensiones de ambas etapas antes de elegir el conjunto. Si falta un archivo requerido se usa el arte base. Los 10 archivos de `app/src/main/assets/looks/patito_marinero` suman 1.013.961 bytes antes de empaquetar. Cada etapa aporta 16 poses de movimiento, 24 de cuidados y una imagen de evolución.
- `HomeLocomotion`, `HomeRestArtwork` y `BaseBehavior` comparten la hoja de movimiento mientras siga en uso. La selección de la máscara táctil sigue la ruta del atlas. [Cambio de aspecto](oneplus/switch.jpg) · [Descanso](oneplus/rest.png) · [Inicio en vuelo](oneplus/home-flight.jpg) · [Escritorio en vuelo](oneplus/desktop-flight.png).
- `SignatureVisit` y `SignaturePainter` coordinan la entrada al agua, el chapuzón y la recuperación con el borde del estanque. [Estanque](oneplus/estanque.png) · [Resultados de interacción](oneplus/signature.csv) · [Otros objetos](oneplus/objects.csv) · [Emociones](oneplus/emociones.png).
- `CareScenePanel` aplaza la carga del conjunto completo del marinero hasta que el panel se hace visible. `SpeciesDesktopCare` solicita solo la franja de cada acción. El descanso incluye la pose de despertar. [Cuidados en vídeo](oneplus/cuidados.mp4) · [Variantes de tamaño](oneplus/sizes.png).
- `EvolutionSpritesLoader` utiliza dos retratos de 384 × 384. Se verificaron el cambio único de etapa, el rechazo de una segunda evolución y la selección posterior del arte adulto en Inicio y cuidados. [Secuencia](oneplus/evolution.jpg) · [Resultado](oneplus/growth.csv).

## Memoria medida en el OnePlus

MiB calculados a partir de `Bitmap.allocationByteCount`. La prueba de vuelo comprueba que Inicio y escritorio tienen la misma instancia de movimiento. Las filas corresponden a recursos con ciclos de vida distintos. No se midieron la memoria total del proceso, las texturas del controlador gráfico ni el pico de la GPU.

| Recurso | Bebé | Adulto |
| --- | ---: | ---: |
| Movimiento compartido | 2,25 | 3,06 |
| Descanso de Inicio | 0,42 | 0,57 |
| Movimiento + descanso, sin panel | **2,67** | **3,64** |
| Panel de cuidados abierto | 3,38 | 4,59 |
| Una acción de escritorio salvo descanso | 0,56 | 0,77 |
| Descanso de escritorio con despertar | 1,13 | 1,53 |
| Retrato individual de evolución | 0,56 | 0,56 |

[Medidas por acción](oneplus/memory.csv) · [Carga del panel](oneplus/panel.csv) · [Vuelo y hoja compartida](oneplus/flight.csv). El test del panel comprueba que no inicia la carga oculto, muestra la etapa correcta al abrir y descarta la referencia al cerrar. La recogida efectiva de memoria la decide Android.

## Alcance de las pruebas

- [731 pruebas JVM debug en 148 suites](jvm.csv) y [10 pruebas instrumentadas dirigidas](oneplus/tests.log) en OnePlus NE2213. Se usó una copia aislada con sufijo `.backupqamarino5`, retirada junto con su APK de pruebas. No se ejecutó toda la batería instrumentada.
- [1.056 muestras de cuidados](oneplus/samples.csv), incluidas 72 de movimiento reducido, sin píxeles de alfa ≥ 32 en el borde del lienzo. [36 comprobaciones adicionales](oneplus/sizes.csv) con tamaños y modalidades distintos. [32 máscaras](oneplus/touch.csv) comparadas con la referencia, con solapamiento mínimo superior al 98 %.
- Las hojas capturadas con aceleración gráfica de [bebé](oneplus/BABY-hardware.png) y [adulto](oneplus/ADULT-hardware.png) coinciden byte a byte con la fase 4. Las capturas de las vistas y del renderizador de escritorio se tomaron dentro de las pruebas. Queda por probar la ventana superpuesta sobre el lanzador real, la pulsación del interruptor y la compra completa. Los tests activan la misma preferencia de vista previa directamente.

## Reproducción

Desde la raíz, `tools/patito_marinero/fase5/pack.sh` empaqueta las hojas de la fase 4 y los retratos. Para repetir la validación hace falta preparar una copia de compilación Android en `build/patito-marinero/fase5/android` con sufijo debug `.backupqamarino5`. El script `stage.sh` de la misma carpeta de herramientas sincroniza los fuentes y añade las referencias de comparación al APK de pruebas. Compilar en esa copia con las tareas `:app:assembleDebug`, `:app:assembleDebugAndroidTest` y `:app:testDebugUnitTest`. El script `oneplus.sh` comprueba la ausencia del paquete temporal, instala ambas APK, ejecuta las pruebas en el dispositivo configurado y retira la copia. Finalmente `proof.sh` monta la evidencia y compara las tablas con la fase 4.
