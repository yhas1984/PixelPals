# Ginger Coquette · Diseño artístico

[Comparador interactivo](index.html) · [Bebé](bebe.png) · [Adulta](adulta.png) · [Detalle del aseo corregido](aseo.png)

[Fase 2 · Marcha, giro y descanso](fase2/README.md) · [Fase 3 · Trepador, ovillo, saltos y cuidados](fase3/README.md)

[Fase 4 · Peso, memoria gráfica y ajuste del lazo](fase4/README.md) · [Comparativa del OnePlus](fase4/index.html)

[Fase 5 · Integración en debug y comprobaciones en el OnePlus](fase5/README.md)

[Fase 6 · Probador, compra y armario](fase6/README.md)

[Fase 7 · Validación de tienda, escritorio real y memoria en el OnePlus](fase7/README.md)

**Fase 1.** Se proponen un vestido rosa con cuello marfil y una margarita bordada, un lazo de satén junto a la oreja y un pequeño corazón dorado. En la bebé, el lazo es más grande respecto a la cabeza y la falda tiene más vuelo. La adulta lleva un rosa más profundo y un corte más entallado. Las patas y la raíz de la cola quedan libres.

![Ginger bebé y adulta en su hogar](hogar.png)

**Propuesta inicial de tienda.** 200 monedas por el conjunto completo para las dos edades. Prueba gratuita en el probador y cambio de etapa sin coste adicional. El precio se implementó en la fase 6. El APK incluye el paquete optimizado y excluye las láminas de diseño.

## Referencias

- [Bebé original](base-bebe.png) a partir de [ginger_motion_v2](../../../app/src/main/assets/pets/ginger/baby/ginger_motion_v2.json) de 19 poses. [Lámina Coquette bebé](coquette-bebe.png).
- [Adulta original](base-adulta.png) a partir de [ginger_turn_v2](../../../app/src/carePreview/assets/pets/ginger/ginger_turn_v2.json) de 24 poses, la variante que prioriza [Inicio](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt#L532). [Lámina Coquette adulta](coquette-adulta.png).
- Cada referencia conserva seis celdas de 384 × 384 px. Los estudios de vestuario usan seis celdas de 512 × 512 px. Se ajustó el encuadre de cada pose de forma independiente, manteniendo sus proporciones. [Instrucciones enviadas al generador integrado](prompts.md).

## Revisión visual

| Pose | Observación |
|---|---|
| M0 · Sentada | Dos patas delanteras y dos traseras en el suelo. Se leen el lazo, el corazón de la frente y el cuello. |
| M1 · Aseo | La primera propuesta de bebé duplicaba una pata delantera. La [pose corregida](aseo.png) muestra la pata levantada junto al hocico, la delantera de apoyo en el centro y las dos traseras a los lados. La adulta enseña las almohadillas de la pata levantada. |
| M18 · De pie | La referencia de bebé tiene blanco entre la cola y la cabeza. En la propuesta se ve el fondo. También cambia la separación de las patas y la posición de la cola. Esta pose requiere la mayor atención al preparar los siguientes fotogramas. |
| M4 · Marcha | Se distinguen cuatro patas. La delantera extendida pasa por delante del vestido. Revisar la sisa y el lado del lazo al girar. |
| M12 · Salto | Dos patas delante y dos detrás. La falda queda por encima del vientre y deja libre la cola. |
| M2 bebé y M21 adulta · Descanso | Las delanteras descansan bajo el hocico y la cola oculta las traseras. Se mantienen los ojos cerrados. Verificar la continuidad al tumbarse. |

En Chrome local se revisaron las dos edades sobre [fondo oscuro](previa.png), [fondo claro](claro.png) y el [hogar](hogar.png). Se comprobó el comparador a 360, 412, 768 y 1200 px de ancho. La comparación conjunta aplica a la celda de bebé el [factor 0,70](../../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt#L23). Es una simulación estática del tamaño relativo. El fondo del hogar es el recurso real de la app.

## Control de las láminas

[Mediciones](medidas.csv) · [Verificador](verificar.cpp)

- Las doce celdas de Coquette tienen el borde exterior totalmente transparente. El margen mínimo con alfa superior a 12/255 es de 5 px a resolución de 512 px.
- La diferencia máxima del extremo inferior respecto al original es de 3,75 px en unidades de 384 px, en el descanso de la bebé. En la adulta es de 0,50 px. El extremo inferior puede corresponder a la cola o al cuerpo.
- La coincidencia de siluetas varía entre 72,82 % y 93,11 %. Incluye los cambios de ropa y la eliminación del relleno blanco de la referencia. La anatomía se revisó visualmente.
- Las fases 2 a 4 incluyen ensayos aislados en Android. El paquete optimizado de ambas edades ocupa 1,95 MiB. Queda pendiente integrar el conjunto en PixelPals, incluida la evolución.

Para repetir las mediciones desde esta carpeta con libpng disponible, ejecutar

```sh
g++ -std=c++17 verificar.cpp -lpng -o /tmp/verificar-ginger
/tmp/verificar-ginger
```
