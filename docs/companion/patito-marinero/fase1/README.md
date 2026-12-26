# Patito Marinero · Fase 1

Estudio de vestuario de las dos edades de Patito. El conjunto parte del [concepto](concepto.png) y conserva el amarillo del plumaje, el pico naranja y la forma de las alas. La camiseta de rayas sigue la curva del pecho. El pañuelo rojo sustituye al azul y va anudado sobre el cuello marinero. El bebé lleva el gorro inclinado detrás del mechón y el adulto tiene una visera con cordón dorado. El precio propuesto de **1.500 monedas** incluye ambas edades. La tienda y los recursos de Android se mantienen intactos.

## Revisión visual

[Escala de escritorio en fondos claro y oscuro](escritorio.png) · [Inicio en el hogar de Patito](inicio.png) · [Seis poses en el hogar](hogar.png) · [Mediciones](medidas.csv)

| Etapa | Referencia del juego | Ilustración fuente | Muestra con margen | Comparación |
|---|---|---|---|---|
| Bebé | [Original](base-bebe.png) | [Seis dibujos](marinero-bebe.png) | [PNG](prueba-bebe.png) | [Antes y después](comparativa-bebe.png) |
| Adulto | [Original](base-adulto.png) | [Seis dibujos](marinero-adulto.png) | [PNG](prueba-adulto.png) | [Antes y después](comparativa-adulto.png) |

Las filas de las hojas se leen de izquierda a derecha. M identifica el atlas de movimiento y C el de cuidados. Los índices empiezan en cero.

| Pose | Observación |
|---|---|
| M8 · De pie | La inclinación del gorro y el mechón identifican al bebé. El botón inferior del adulto se confunde con el bajo de la camiseta. |
| M14 · Paso | La pata queda libre del dobladillo. La membrana adelantada del adulto se ve estrecha. Revisar la pisada con los seis pasos consecutivos. |
| M4 · Despegue | Las alas pasan por delante del cuello. El guiño del adulto se conserva. Verificar el paso a M9 y el regreso sin saltos de volumen. |
| M1 · Nado | La franja de agua cruza el pecho por delante del pañuelo. Es una prueba del dibujo del atlas, independiente de la marcha por tierra. |
| M7 · Aterrizaje | Se ven dos plantas delante del cuerpo. Revisar el contacto entre las patas y el bajo al pasar de M6 a M8. |
| C18 · Sueño | La gorra acompaña la inclinación de la cabeza y deja libres los párpados. En la postura recogida se ve sobre todo el cuello. Comprobar la continuidad de las rayas desde C16. |

## Encuadre y comprobación

Las hojas de origen tienen 3 × 2 celdas de 512 px. Al exportar las muestras se descartan residuos de alfa de 1 a 12 sobre 255. El encuadre se ajusta con escala uniforme por dibujo, sin estirar los ejes. M8 y M14 comparten escala por edad. Se alinea el centro horizontal de la silueta y su extremo inferior con el original. Las doce muestras tienen **0 px de diferencia inferior** con alfa mayor de 12 y **11 px o más de margen** contando cualquier píxel visible en la exportación.

Las celdas de ensayo miden 288 px, con 16 px adicionales por lado respecto a los 256 px del juego. En M14 bebé el gorro perdería unos 5 px al recortar directamente al tamaño anterior. Antes de integrar el look habrá que resolver el encuadre común de todo el ciclo y compensar el margen al dibujar, conservando el tamaño corporal y los pivotes. Las muestras son comparaciones estáticas, no atlas para sustituir directamente los del juego.

Las simulaciones usan el fondo de Patito de 1000 × 760, un actor de 290 unidades en Inicio y un tamaño de referencia de 240 px para el escritorio. Se aplican los factores de especie 0,72, crecimiento bebé 0,78 y cámara bebé 0,822 de [PetArtworkScale](../../../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt), con 0,94 en Inicio y 1,317 en escritorio. La altura de pie con gorro es de 112 y 146 px en Inicio, y de 130 y 170 px en escritorio, respectivamente. Las dos edades aparecen juntas para comparar. Las láminas no representan una sesión en el dispositivo.

Desde la raíz del proyecto, ejecutar con Node.js, ImageMagick 7, librsvg y fuente Lato.

```sh
node tools/patito_marinero/fase1/revisar.mjs
```

El [script](../../../../tools/patito_marinero/fase1/revisar.mjs) lee las hojas del juego y las ilustraciones de esta carpeta, comprueba los márgenes, el alineamiento y la relación de tamaños y genera las comparaciones y el CSV. La continuidad entre fotogramas se evaluará en la fase de animación.
