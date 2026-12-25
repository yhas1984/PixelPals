# Moki Ninja de Bambú · Fase 1

[Comparador interactivo](index.html) · [Boceto inicial](concepto.png) · [Bebé](ninja-bebe.png) · [Adulto](ninja-adulto.png)

![Seis poses de Moki por edad sobre fondo oscuro](previa.png)

## Dirección artística

El aprendiz conserva la cabeza grande, las patas cortas y la cola compacta. El maestro tiene el cuerpo más largo, con espacio para que se lean el bordado de bambú y el rollo del cinturón. La espiral de la diadema repite la curva de la cola. Las muñequeras dejan libres las almohadillas y la bufanda coral contrasta con el verde del invernadero. La ropa se dibuja con cada pose.

Se propone una compra de **250 monedas** para las dos etapas. Esta carpeta contiene un estudio estático. El catálogo, los recursos de Android y las compras siguen intactos.

## Referencias y revisión

Las hojas [base de bebé](base-bebe.png) y [base de adulto](base-adulto.png) usan celdas de 384 px. Las hojas vestidas usan celdas de 512 px. Las dos series siguen el mismo orden de lectura.

| Pose | Referencia | Revisión visual |
| --- | --- | --- |
| Alerta | M0 | El emblema queda entre los ojos y la cresta. Se distingue la espiral interior de la cola. |
| Marcha | M5 | La túnica deja visibles las patas y la bufanda sale hacia atrás. |
| Trepada | M10 | Se quitaron las vendas de las patas posteriores del adulto. Revisar los apoyos durante el ascenso. |
| Lengua | M14 | Se ajustó el encuadre vertical del adulto. Queda por comprobar el contacto en la secuencia completa. |
| Arrastre | M17 | Se ven los dedos extendidos y la cola suelta. Comprobar la trayectoria al entrar y salir del arrastre. |
| Descanso | C19 | Se eliminó la marca dorada junto al ojo cerrado del bebé y se separaron visualmente la mano y la cola. |

M corresponde al atlas de movimiento de [bebé](../../../app/src/main/assets/pets/moki/baby/moki_sheet_v1.png) o [adulto](../../../app/src/main/assets/pets/moki/moki_sheet_v1.png). C19 procede de cuidados de [bebé](../../../app/src/main/assets/pets/moki/baby/care_v1.png) y de [adulto en carePreview](../../../app/src/carePreview/assets/pets/moki/care_v1.png), con la celda original de 256 px ampliada a 384 px. La imagen base muestra los PNG antes del tratamiento de [MokiMatte](../../../app/src/main/java/com/pixelpals/app/core/visuals/MokiMatte.kt).

## Validación estática

Se revisaron las capturas del comparador a 1200 px de ancho en [oscuro](previa.png), [claro](claro.png) y sobre el [invernadero](hogar.png), además de la [vista de 390 px](movil.png). No se aprecian halos blancos en las espirales del traje ni partes cortadas. El comparador usa el [fondo del hogar](../../../app/src/main/assets/home3d/backdrops/moki_cozy.webp) y el [factor de crecimiento del 72 %](../../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt#L25) para la celda del bebé. Al comparar edades se alinea el suelo de las cuatro poses apoyadas. En «Antes y después» se conserva la posición de cada imagen en su celda. Las capturas proceden de un navegador, sin ejecución en el OnePlus.

Las [mediciones](medidas.csv) de las doce poses vestidas dan un margen mínimo de 13 px, cero píxeles con alfa en los bordes y una sola región conectada por pose. Para la silueta se usa alfa superior a 12/255 y ocho vecinos. El extremo inferior difiere como máximo 0,25 px en la escala original de 384 px. Esta medida puede corresponder a la cola y por sí sola no comprueba el apoyo de cada dedo. La dimensión visible más larga del bebé es menor en las seis comparaciones tras aplicar la escala. La superposición de siluetas (IoU) es menor en la trepada y el arrastre del adulto (64,76 %). Conviene revisar estas dos transiciones primero.

**Lengua.** En M14 se comparó el centro de la última columna rojiza visible de la punta en una cuadrícula de 512 px. La coordenada horizontal se conserva. En el bebé pasa de (487, 320) a (487, 309) y en el adulto de (451, 354,5) a (451, 347,5). La punta queda 11 y 7 px más alta, respectivamente. Antes de integrar el traje, verificar la extensión y el contacto en M13–M16, además del movimiento de la bufanda durante el giro.

Para repetir las comprobaciones desde esta carpeta con Node.js 22 e ImageMagick 7, ejecutar el siguiente comando. Las coordenadas de la lengua salen por el canal de diagnóstico.

```bash
set -o pipefail
node verificar.mjs | diff - medidas.csv
```

[Instrucciones de arte para reproducir el estilo](prompts.md)
