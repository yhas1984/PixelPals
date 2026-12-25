# Bloop Ilusionista · Fase 1

Diseño y revisión estática de ocho poses por etapa. Se usaron el [concepto](concepto.png) y las poses de Bloop que carga PixelPals. El vestuario se dibujó junto al personaje en cada pose. Estos archivos quedan fuera del APK.

![Comparación de las dos edades en el hogar de Bloop](inicio.png)

## Dirección artística

- **Bebé.** Silueta redonda, chistera pequeña inclinada, pajarita roja de gran tamaño con broche de estrella y capa corta con forro azul. El borde de la capa se abre al levantar los brazos. Al desaparecer, la chistera se eleva sobre el mechón.
- **Adulto.** Chistera azul noche con estrella, chaleco de dos botones y capa violeta de forro granate. El vuelo lateral de la capa deja visibles las tres puntas del cuerpo al flotar. Al dormirse, Bloop se recoge sobre una nube.
- **Ambos.** Conservar el blanco cálido, los ojos oscuros, las mejillas rosadas y el destello azul del lado derecho de la imagen. La estrella dorada del lazo sirve de referencia para alinear el eje horizontal del personaje.

## Láminas

| Etapa | Referencia del juego | Arte original del look | Prueba de 512 px por celda | Comparativa de expresiones |
| --- | --- | --- | --- | --- |
| Bebé | [Base](base-baby.png) | [Ilustración](ilusionista-baby.png) | [Prueba](prueba-baby.png) | [Antes y después](comparativa-baby.png) |
| Adulto | [Base](base-adult.png) | [Ilustración](ilusionista-adult.png) | [Prueba](prueba-adult.png) | [Antes y después](comparativa-adult.png) |

Las comparativas amplían el vestuario para examinar los detalles. Para comparar las proporciones, usar [el hogar](hogar.png) y [el escritorio sobre dos fondos](escritorio.png). Son montajes a escala de referencia. Las dos edades se muestran juntas para facilitar la revisión.

## Resultado de la revisión

Se comprobaron flotación, asomado, susto, risa, timidez, cariño, desaparición y sueño. En las láminas no se aprecian cortes en el sombrero, el bajo de la capa ni la nube. El lazo sigue siendo reconocible en pequeño. La estrella azul de la mejilla pierde definición en algunas expresiones, especialmente al asomarse.

| Medida en píxeles | Bebé | Adulto |
| --- | ---: | ---: |
| Margen mínimo en el original con alfa ≥ 16/255 | 26 | 8 |
| Margen mínimo en la celda de prueba con alfa visible | 64 | 57 |
| Altura estimada en Inicio al flotar | 130 | 237 |
| Altura estimada en escritorio al flotar | 98 | 176 |

[Medidas por pose](medidas.csv). Las estimaciones usan un tamaño de referencia de 290 px en Inicio y 240 px en escritorio, un factor de crecimiento de 0,55 para el bebé y 1 para el adulto, y conversiones de escala provisionales de 1,44 y 1,31, respectivamente. Incluyen sombrero y adornos. La altura del bebé quedó por debajo del 75 % de la adulta en cada pose de ambas vistas. Falta medir el resultado en Android.

## Preparación para animación

1. Las ilustraciones fuente terminan en sueño y desaparición. Las pruebas invierten esas dos celdas para seguir el orden de [FlightFrames](../../../../app/src/main/java/com/pixelpals/app/core/visuals/FlightFrames.kt#L16). [HomeLegacyClips](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLegacyClips.kt#L17) usa F6 en reposo y F7 para dormir.
2. En la referencia adulta, F6 repite flotación por los defectos del antiguo dibujo de desaparición. El look tiene su propia espiral. Revisar la transición F1 → F6 → F0, el contacto de la chistera adulta con el mechón y la separación de la chistera bebé. Comprobar la combinación con las partículas del juego y evitar aplicar al look las máscaras específicas de los dibujos antiguos.
3. Revisar el movimiento del bajo de la capa, la transición a la nube y la legibilidad del destello azul a tamaño de escritorio. Los centros verticales utilizados aquí son de presentación y aún requieren ajuste en movimiento.

## Reproducir la validación

Desde la raíz del proyecto, con Node.js, ImageMagick 7, librsvg y la fuente Lato instalados, ejecutar `node tools/bloop_ilusionista/fase1/revisar.mjs`. El [validador](../../../../tools/bloop_ilusionista/fase1/revisar.mjs) reconstruye las referencias, pruebas, montajes y CSV. Comprueba dimensiones, opacidad, márgenes, conservación del ancho y alto visibles, proporción entre edades y presencia del rojo del vestuario en cada celda de hogar y escritorio. La revisión de expresiones y pliegues es visual.
