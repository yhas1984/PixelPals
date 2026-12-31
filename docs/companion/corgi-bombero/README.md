# Corgi Bombero · Uniforme azul marino y casco amarillo

[Fase 7 · Validación final en el OnePlus](fase-7/README.md) · [Tienda y escritorio](fase-7/oneplus/prendas.png)

[Fase 6 · Tienda, probador y armario](fase-6/README.md) · [Ver las dos edades](fase-6/oneplus/prendas.png) · [Compra y cambio de traje](fase-6/oneplus/cambio.png)

[Fase 5 · Ver la integración en ambas edades](fase-5/index.html) · [Pruebas de Inicio, escritorio y evolución](fase-5/README.md)

[Fase 4 · Comparar el original y la versión compacta](fase-4/index.html) · [Peso, memoria y pruebas del OnePlus](fase-4/README.md)

[Fase 3 · Cuidados, saltos y juego en el OnePlus](fase-3/index.html) · [Informe y muestras del dispositivo](fase-3/README.md)

[Fase 2 · Ver las animaciones](fase-2/index.html) · [Ajustes y validación del movimiento](fase-2/README.md)

[Comparar las doce poses](index.html) · [Concepto elegido](concepto-rescate.png) · [Bebé](poses-rescate-bebe.png) · [Adulto](poses-rescate-adulto.png) · [Instrucciones de arte](PROMPTS.md#fase-1--uniforme-elegido)

**Fase 1 completada.** Seis dibujos de referencia para cada etapa, basados en las poses actuales de PixelPals. La validación es visual y estática. La compra y el equipamiento se incorporaron en la fase 6. El [uniforme rojo](estudio-rojo.md) se conserva como alternativa.

![Las doce poses en el visor local](revision-rescate.png)

## Cómo revisar el diseño

En el visor, cada tarjeta muestra al bebé a la izquierda y al adulto a la derecha. Pulsa una pose para ampliarla. En móvil, la ampliación pone al bebé arriba. **Comparar** coloca el Corgi original encima del vestido. **Hogar** usa el fondo de Inicio. **80 dp** simula la escala de escritorio. **Mirar a la izquierda** refleja las siluetas completas.

- **Bebé.** Chaleco corto sin mangas, cremallera, banda amarilla y plateada y pañuelo rojo anudado a un lado. Se ven las patas, el pecho y la cola.
- **Adulto.** Chaqueta con cuello de borde rojo, mangas cortas, bolsillo lateral y bandas reflectantes. Lleva la linterna apagada en el casco. La linterna se dibuja junto a la sien en las cinco vistas despiertas.
- **Ambos.** Casco entre las orejas, visera por encima de los ojos y escudo rojo con llama blanca. Al dormir mantienen la ropa y se quitan el casco. En la vista reducida el casco y las bandas identifican el uniforme. La llama y el tirador de la cremallera pierden detalle.

## Resultado por pose

M indica movimiento y C cuidados. Las alturas corresponden al ajuste estático en una celda de 256 px antes de aplicar la escala de edad. Cada columna muestra la altura original y la altura del nuevo uniforme en píxeles.

| Pose | Bebé | Adulto | Observación visual |
|---|---:|---:|---|
| M0 · Alerta | 180 → 180 | 180 → 180 | Ojos y puntas de las orejas despejados. El pañuelo y la linterna se distinguen. |
| M20 · Medio giro | 174 → 174 | 174 → 174 | El escudo sigue la frente. El bolsillo se ve más estrecho en el adulto. |
| M22 · De frente | 181 → 181 | 181 → 181 | El escudo queda centrado. La linterna y el nudo cambian de lado al reflejar la imagen. |
| M11 · Marcha | 220 → 214,1 | 220 → 220 | Se distinguen cuatro patas. La pata delantera queda por delante del costado. Margen mínimo de las hojas en esta pose. |
| M3 · Olfateo | 124 → 122,8 | 124 → 116,4 | Se ve el hocico. El dibujo adulto omite el montículo de tierra del fotograma original. El punto de agarre original cae alto en el hocico adulto. |
| C19 · Descanso | 129 → 123,3 | 115 → 112,8 | Tras redondear el lomo, la diferencia se redujo desde 9,2 y 12,5 px respectivamente. La cola y ambas orejas quedan dentro de la celda. |

## Validación reproducible

1. Ejecutar `python3 docs/companion/corgi-bombero/validar.py` desde la raíz con Pillow instalado. Genera [medidas-rescate.js](medidas-rescate.js). Se cotejan las referencias de [bebé](../corgi-explorador/base-bebe.png) y [adulto](../corgi-explorador/base-adulto.png) con los atlas actuales en RGBA premultiplicado.
2. Las [dos hojas transparentes](transparencia-rescate.json) miden 1536 × 1024 px, con seis celdas de 512 px cada una. A partir de alfa 8/255 quedan al menos 27 px de margen en bebé y 16 en adulto. El máximo de alfa en el borde tras corregir el velo del bebé es 1/255. Cada dibujo tiene una sola región conectada con alfa ≥ 128/255. Se revisaron las siluetas en claro y oscuro.
3. El visor ajusta cada dibujo a la caja del original con una escala uniforme y alinea su base. Aplica la [escala de crecimiento de 0,73](../../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt#L22) del bebé y las [escalas de marcha y descanso](../../../app/src/main/java/com/pixelpals/app/core/motion/CorgiArtworkScale.kt). En las seis parejas, el bebé ocupa menos ancho, alto y área visible. El ajuste individual sirve para el estudio estático. Para animar, se necesita una cámara estable por secuencia.
4. El [fondo del hogar](../../../app/src/main/assets/home3d/backdrops/corgi_cozy.webp) mide 1000 × 760 y la referencia de Inicio es de [290 unidades](../../../app/src/main/java/com/pixelpals/app/feature/home/CompanionRestPreview.kt#L12). El escritorio toma [80 dp](../../../app/src/main/java/com/pixelpals/app/PetService.kt#L127) a razón de un píxel CSS por dp. Chrome local sin conexión pasó las 36 combinaciones de tres anchos (360, 768 y 1280 px), tres vistas y cuatro fondos o escalas. También se probaron reflejo, ampliaciones, navegación y marcadores.

## Puntos de partida para la fase 2

- Al girar, conservar la posición física de la linterna y el nudo. La inversión directa de M22 puede producir un salto lateral. Dibujar las vistas intermedias de cada sentido y comprobar el cruce frontal.
- Probar la altura de las patas y la continuidad de las bandas en los cuatro pasos. Ajustar la bajada al descanso y la retirada del casco antes de cerrar los ojos.
- En **Anclaje del hueso**, el círculo señala las coordenadas de [CorgiBonePlay](../../../app/src/main/java/com/pixelpals/app/feature/home/CorgiBonePlay.kt#L123) antes de mover la mandíbula. Recalibrar el agarre en M3 y revisar la marcha con el juguete. La animación, el dibujo en Android y la prueba en OnePlus quedan fuera de esta fase.
