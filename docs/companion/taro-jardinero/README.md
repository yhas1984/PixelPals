# Taro Jardinero · Fase 1

[Comparador interactivo](index.html) · [Concepto](concepto.png) · [Bebé](jardinero-bebe.png) · [Adulto](jardinero-adulto.png) · [Instrucciones de generación](prompts.md)

![Las seis poses de Taro Jardinero en las dos etapas](previa.png)

## Del brote a la cosecha

El bebé lleva un brote en el peto claro y una margarita sobre el lazo azul. El sombrero le queda un poco grande. Al crecer, la zanahoria asoma del bolsillo, el peto se oscurece y un girasol ocupa el lugar de la margarita. La margarita se conserva en el caparazón. Las patas más largas y la zancada amplia ayudan a reconocer al adulto incluso de perfil.

El pañuelo amarillo y el ribete dorado del caparazón unen las dos edades. El vestuario está dibujado en cada pose. La propuesta de precio es **250 monedas por ambas edades**. Estos archivos solo forman parte de la documentación de diseño. El catálogo y la aplicación siguen sin cambios en esta fase.

## Poses y revisión visual

Las [referencias de bebé](base-bebe.png) y [de adulto](base-adulto.png) proceden de los atlas de movimiento de [bebé](../../../app/src/main/assets/pets/taro/baby/taro_motion_v2.png) y [adulto](../../../app/src/main/assets/pets/taro/taro_motion_v2.png). M indica el índice de celda desde cero por filas. Las referencias usan celdas de 384 px y las láminas de diseño, de 512 px.

| Pose | Celda | Observación |
| --- | --- | --- |
| De frente | M24 | Se ven los dos ojos y el bolsillo. Se corrigió la posición de la margarita del caparazón del adulto. |
| En marcha | M4 | La pata adelantada queda libre del peto. La zancada del adulto es más larga que en la base. |
| Saludo | M25 | Una de las dos patas delanteras se eleva. Quedan tres patas abajo en ambas edades. |
| Escondido | M19 | El sombrero descansa en el caparazón. Se corrigió aquí también la margarita del adulto para mantenerla a la izquierda de la imagen. |
| Asomándose | M21 | El ala del sombrero se inclina hacia la cabeza sin tapar el ojo visible. |
| Descanso | M33 | Se distingue el párpado cerrado. El sombrero vuelve a la cabeza y deja a la vista el borde del caparazón. |

## Validación estática

Se revisaron capturas del comparador en Chrome sobre fondo [oscuro](previa.png), [claro](claro.png) y [del hogar](hogar.png) a 1200 px de ancho, la [vista de 390 px](movil.png) y las dos comparaciones con los originales. El [fondo del hogar](../../../app/src/main/assets/home3d/backdrops/taro_cozy.webp) permite juzgar el contraste. El comparador aplica el [factor de crecimiento del 74 %](../../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt#L26) a la celda del bebé y alinea los extremos inferiores al mostrar ambas edades. «Antes y después» compara las celdas de la misma etapa a igual escala.

- En las doce poses vestidas no se ven recortes ni halos blancos. Los adornos del bolsillo pierden detalle a tamaño pequeño. El lazo y el girasol ayudan a distinguir las edades.
- Las [mediciones](medidas.csv) dan un margen mínimo de 12 px en el bebé al asomarse y de 21 px en el adulto. Ningún píxel del perímetro tiene alfa distinto de cero. Cada pose forma una región conectada con ocho vecinos a alfa superior a 12/255.
- El bebé queda por debajo del adulto en anchura y altura en las seis parejas al aplicar el factor de crecimiento. La desviación máxima del extremo inferior respecto a la base es de 0,25 px en la escala de 384 px. Esta medida no determina el contacto de cada pata durante la marcha.

Para repetir la comprobación desde esta carpeta con Node.js e ImageMagick 7, ejecutar

```sh
node verificar.mjs | diff -u medidas.csv -
```

## Siguiente revisión

La menor coincidencia de siluetas con la base se da en el adulto escondido (58,00 %) y caminando (58,08 %). El sombrero aumenta la altura y la zancada cambia la posición de las patas. Al animar, revisar primero el paso del sombrero al caparazón y de vuelta, el apoyo de las patas y la continuidad de las flores durante el giro. Esta prueba cubre poses fijas en navegador. Quedan pendientes las secuencias animadas y la verificación en el OnePlus.
