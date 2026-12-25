# Lumi Guardián Astral · Fase 1

[Comparador interactivo](index.html) · [Boceto inicial](concepto.png) · [Bebé](bebe.png) · [Adulto](adulto.png)

La capa azul noche nace detrás del cuello y se abre sobre las caderas para dejar libre la cola. El broche turquesa repite la estrella del orbe. La media luna se apoya entre las orejas, por detrás del mechón blanco. Los brazaletes van en las patas delanteras. La tela, sus pliegues y el contacto con el pelaje forman parte de cada dibujo.

![Las seis poses de bebé y adulto en el hogar de Lumi](hogar.png)

**Bebé.** Patas más cortas, cabeza redondeada y capa corta con estrellas sueltas. **Adulto.** Silueta más esbelta, chaleco entallado, capa con forro violeta y constelación bordada. El comparador usa el [factor de crecimiento de Lumi](../../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt#L24) de 0,76 para la celda de bebé. La opción «Antes y después» compara cada edad a igual escala.

**Precio propuesto de 250 monedas** por las dos edades. El estudio y las referencias se guardan en documentación, fuera del APK. No se habilitan compras ni cambios en la app.

## Revisión por pose

| Pose | Observación |
|---|---|
| M0 · De pie | La media luna queda dentro del perfil de las orejas. Los dos brazaletes y la estrella se distinguen a tamaño pequeño. |
| M9 · Marcha | Se recuperó la pata delantera que quedaba oculta en el primer dibujo de bebé y el brazalete de la pata flexionada del adulto. Se distinguen cuatro patas y una cola en cada edad. |
| M14 · Giro | Se ven el broche y el orbe por separado. La postura del adulto se acerca más a tres cuartos que en la referencia frontal. Al completar el giro habrá que revisar el cambio de lado y el eje de la cabeza. |
| M29 · Salto | Las patas delanteras pasan por delante del chaleco. El adulto extiende más las traseras y lleva la capa levantada. Es la mayor variación de silueta, con 78,34 % de solapamiento. Revisar la trayectoria de pies y orbe entre impulso y aterrizaje. |
| M34 · Descanso | El hocico descansa sobre las patas. La cola pasa por delante del cuerpo y el broche queda oculto. Los brazaletes apenas asoman bajo el hocico. |
| M37 · Magia | Se corrigió el brazalete de la pata elevada del bebé. Se reconocen una pata delantera levantada, tres apoyos y un único orbe en la cola. Falta validar la distancia de la pata al orbe durante el hechizo y la posición del resplandor. |

## Material y validación

- Los atlas [de bebé](../../../app/src/main/assets/pets/lumi/baby/lumi_motion_v2.json) y [de adulto](../../../app/src/main/assets/pets/lumi/lumi_motion_v2.json) tienen 40 fotogramas de 384 × 384 px por edad, con pivote en (192, 368). Las referencias [base bebé](base-bebe.png) y [base adulto](base-adulto.png) proceden de los PNG de origen, antes de las correcciones y efectos de Android.
- Las láminas [Astral bebé](astral-bebe.png) y [Astral adulto](astral-adulto.png) tienen tres columnas y dos filas de 512 × 512 px en el orden de la tabla. El [generador integrado](prompts.md) creó el vestuario y las correcciones. Para el montaje se normalizó el alfa residual de las hojas y se encajó cada pose con escala uniforme y alineación al extremo inferior de su referencia.
- Se revisaron las capturas del comparador local en Chrome sobre [fondo oscuro](previa.png), [fondo claro](claro.png) y el [escenario del hogar](hogar.png). Se comprobó la presentación a 360, 768 y 1200 px de ancho. El escenario usa el [fondo original de Lumi](../../../app/src/main/assets/home3d/backdrops/lumi_cozy.webp).
- Las [mediciones](medidas.csv) dan cero píxeles con alfa en los cuatro bordes de las doce celdas. Con alfa superior a 12/255, el margen mínimo es de 17 px y la diferencia máxima del extremo inferior es de 0,25 px en unidades de 384 px. Ese extremo puede corresponder al cuerpo o la cola. La intersección sobre unión de las siluetas mide el cambio de contorno, no la calidad del dibujo. Se comprobó también que cada pose tiene una sola región conectada con alfa superior al 5 %.
- Esta fase es una revisión estática. Se evaluaron seis poses por edad. No se han probado animaciones en el teléfono ni se ha medido el peso de un paquete de ejecución.

Para repetir la comprobación de márgenes, extremos inferiores y siluetas desde esta carpeta con libpng disponible, ejecutar

```sh
g++ -std=c++17 verificar.cpp -lpng -o /tmp/verificar-lumi
/tmp/verificar-lumi | diff - medidas.csv
```
