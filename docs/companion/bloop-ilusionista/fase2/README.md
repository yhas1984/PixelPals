# Bloop Ilusionista · Fase 2

[Vídeo completo](normal.mp4) · [Transiciones al 25 %](lento.mp4) · [Vista previa](previa.png) · [Inicio](inicio.png) · [Escritorio](escritorio.png) · [Mediciones](medidas.csv)

El estudio reúne 24 dibujos. Las [fuentes](fuentes/) conservan las ilustraciones de partida. Para usar las versiones revisadas, abrir los atlas de [bebé](atlas-bebe.png) y [adulto](atlas-adulto.png). Cada uno contiene cuatro columnas por tres filas de 384 px, con fondo transparente. Todo el material de esta fase queda fuera del APK.

## Ajustes artísticos

- La estrella azul de cuatro puntas conserva un centro claro y un contorno más saturado junto al rubor. Se revisó especialmente al asomarse y dormir. En las pruebas de escritorio se detectaron al menos 21 píxeles azules en la zona de la mejilla del bebé y 30 en el adulto. El recuento sirve de aviso si se pierde el detalle al reducir el dibujo.
- La chistera acompaña al mechón salvo en la espiral. En esa pose se elevó 6 px en la fuente del bebé y 11 px en la del adulto antes de convertirla a la escala del atlas. Se compensó la reducción de la cara en el dibujo de espiral con una calibración fija para esa celda.
- La capa corta del bebé se abre al ganar velocidad. La del adulto levanta el extremo bordado y deja ver el forro. El broche fija el eje horizontal en vez de centrar la silueta por el ancho de la tela. Durante el vuelo está en x = 192 y su altura varía como máximo 1 px respecto al valor de referencia.
- La selección por componentes quitó las dos manchas de luz aisladas del bebé y el resto de partícula inferior del adulto. Se conservaron los corazones, los signos del susto, las estelas y los destellos intencionados.

## Secuencias del ensayo

| Acción | Dibujos | Comprobación |
| --- | --- | --- |
| Flotación | 8 y 0 | Balanceo del cuerpo y pequeña ondulación de la capa. |
| Desplazamiento | 0 → 8 → 9 → 8 → 0 | Aceleración y frenada con el tejido orientado hacia atrás. La lámina de escritorio enseña el vuelo reflejado. |
| Desaparición | 1 → 6 | La espiral se desvanece en 320 ms. El cambio de posición sucede con opacidad cero durante 550 ms. |
| Aparición | 6 → 2 → 3 → 5 | Recuperación en 280 ms, susto, risa y cariño. La chistera vuelve a su sitio junto con la pose de susto. |
| Descanso | 10 → 7 → 11 y vuelta | Una entrada cada 400 ms. La base de la nube se conserva en y = 320 en los seis dibujos de descanso. |

Los índices 0–7 mantienen el orden de [FlightFrames](../../../../app/src/main/java/com/pixelpals/app/core/visuals/FlightFrames.kt#L16). El 4 corresponde a timidez y se revisa en las láminas. Los índices 8–11 son nuevas claves de este estudio. La pose 6 del adulto es propia del look. El adulto original sustituye esa pose por flotación.

## Validación y límites

Se revisaron las láminas de las dos edades y fotogramas extraídos de los vídeos H.264 de 1280 × 720 a 30 fps. El vídeo normal dura 19,57 s. La selección lenta dura 32,5 s y vuelve a muestrear las transiciones a un cuarto de velocidad. Ambos se decodificaron completos sin errores. Los personajes se muestran juntos y ampliados 1,48 veces sobre el fondo del hogar para facilitar la inspección.

| Medida en píxeles | Bebé | Adulto |
| --- | ---: | ---: |
| Margen mínimo en cualquier celda | 33 | 47 |
| Altura de flotación F0 en Inicio | 131 | 240 |
| Altura de flotación F0 en escritorio | 99 | 179 |
| Ventana de escritorio estimada | 300 | 333 |
| Margen mínimo simulado en la ventana | 69,1 | 45,5 |

El ensayo usa [PetArtworkScale](../../../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt) compilado con un sprite de escritorio de 240 px. La cámara de Inicio toma un actor de 290 unidades, crecimiento de 0,55 y 1, extensión de bebé de 252 px en la [referencia de media resolución](../fase1/base-baby.png) y la [calibración adulta](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt#L629). La comprobación de ventana transforma los rectángulos visibles a 120 muestras por segundo en ambos sentidos. También comprueba opacidad, proporción entre edades, apoyo de la nube y márgenes de los dibujos.

El comparador lee las duraciones de [BloopBehavior](../../../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/BloopBehavior.kt) y reproduce sus gestos principales con un recorrido determinista. La entrada al descanso sigue la cadencia de [HomeRestArtwork](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeRestArtwork.kt). La ruta, las claves de movimiento y la cámara fija son propuestas para el look. La app actual sigue utilizando [HomeLegacyClips](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLegacyClips.kt#L17) y sus recursos originales.

Al integrar habrá que conservar el eje del broche en Inicio, orientar la capa según la velocidad, comprobar el retorno de la chistera con las partículas activas y probar la ventana táctil en Android. En esta fase no se ejecutó el servicio ni se instaló una versión en el teléfono.

## Reproducción

Con JDK 17, Lato, ImageMagick 7, FFmpeg y una compilación debug local, ejecutar desde la raíz del proyecto. El [script](../../../../tools/bloop_ilusionista/fase2/revisar.sh) admite `DEBUG_ROOT=.` para seleccionar la compilación del proyecto. Si encuentra la compilación aislada compara antes las fuentes de escala, etapa y especie. El [comparador](../../../../tools/bloop_ilusionista/fase2/Ilusionista.java) genera los atlas, las láminas y el CSV en ambos modos.

```sh
bash tools/bloop_ilusionista/fase2/revisar.sh --check
bash tools/bloop_ilusionista/fase2/revisar.sh
```
