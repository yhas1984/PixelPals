# Prompts de arte de evolución — PixelPals

> **Nota posterior:** todos los prompts de este documento se generaron e integraron el 2026-12-19; se conserva como referencia histórica del pipeline.

Fecha: 2026-12-19. Rama: feat/bebes-evolucion.

Este documento contiene los 15 prompts que faltan para completar los packs bebé 2D:
- 5 hojas de cuidados (4×6, 24 poses): Diablillo, Lumi, Moki, Yuki y Tela.
- 10 hojas de movimiento/overlay: Patito, Angel, Diablillo, Ginger, Lumi, Menta, Moki, Taro, Tela y Yuki.

## Referencias y estilo
- Identidad oficial de cada mascota ya está en tools/<pet>_baby/raw/identity-<pet>-baby.png.
- Estilo de cuidados aprobado: tools/corgi_baby/raw/care-board.png.
- Estilo de identidad/proporciones bebé: tools/corgi_baby/raw/identity-corgi-baby.png.
- Hoja de referencia de los 10 frames legacy de Diablillo: tools/diablillo_baby/raw/reference-diablillo-frames.png.
- Atlas de cuidados adulto: app/src/carePreview/assets/pets/<pet>/care_v1.png.
- Hojas adultas de movimiento:
  - Patito: app/src/carePreview/assets/pets/patito/patito_motion_v2.png
  - Ginger: app/src/carePreview/assets/pets/ginger/ginger_motion_v2.png
  - Angel: app/src/main/assets/pets/angel/angel_sheet_v4.png
  - Lumi: app/src/main/assets/pets/lumi/lumi_motion_v2.png
  - Menta: app/src/main/assets/pets/menta/menta_sheet_v1.png
  - Moki: app/src/main/assets/pets/moki/moki_sheet_v1.png
  - Taro: app/src/main/assets/pets/taro/taro_motion_v2.png
  - Tela: app/src/main/assets/pets/tela/tela_motion_v2.png
  - Yuki: app/src/main/assets/pets/yuki/yuki_sheet_v1.png

## Cómo entregarme las imágenes
1. PNG a la máxima resolución que te dé el generador (no JPEG). Mejor fondo transparente o blanco puro; si sale casi blanco, no pasa nada.
2. No recortes, no quites fondos, no añadas texto ni rejillas: yo me encargo de trocear, limpiar, normalizar y montar los JSON/atlas.
3. Nombra cada archivo como se indica en cada prompt y mándamelo por aquí. Si el generador no respeta el número de celdas, pásame lo que salga y lo revisamos.
4. Para las hojas de 40 celdas (Lumi, Taro, Tela), si el generador no puede hacerlas de una vez, pide dos tiras con las mismas 8 columnas: filas 1-3 (24 celdas) y filas 4-5 (16 celdas), en ese orden, y nómbralas <archivo>_parte1.png y <archivo>_parte2.png.

## Prompts de cuidados

### Diablillo — cuidados (salida: tools/diablillo_baby/raw/care-sheet.png)

    Crea una hoja de sprites 2D pintada para el juego PixelPals: la HOJA DE CUIDADOS de Diablillo BEBÉ. Adjunto tres imágenes de referencia:
      1) identidad obligatoria de Diablillo bebé: tools/diablillo_baby/raw/identity-diablillo-baby.png
      2) atlas de cuidados adulto de Diablillo: app/src/carePreview/assets/pets/diablillo/care_v1.png. Úsalo SOLO para el orden de acciones y la intención de cada pose; NO copies su diseño adulto.
      3) tablero de cuidados aprobado de Corgi bebé: tools/corgi_baby/raw/care-board.png. Úsalo SOLO como referencia de estilo de ilustración 2D pintada y proporciones infantiles; no copies su especie.
    
    Salida: PNG vertical 1024x1536, exactamente 4 columnas x 6 filas (24 figuras completas, una por celda implícita), sin líneas de rejilla, texto, números ni marcas de agua. Fondo blanco puro uniforme o transparente, sin sombra de suelo ni escenario. Centra cada figura con margen, mantén la misma escala y encuadre en las 24 celdas y muestra el personaje completo.
    
    Orden de filas, de izquierda a derecha, 4 poses por fila:
      1. FEED: se acerca con curiosidad; come o lame; saborea con expresión complacida; sonríe satisfecho.
      2. PLAY: se inclina juguetón; se impulsa; se estira o juega con alegría; salta contento.
      3. PET: se sonroja tímido; cierra los ojos disfrutando; se acurruca con cariño; sonríe feliz.
      4. CLEAN: se deja asear; cierra los ojos relajado; se sacude suavemente; queda reluciente y sonriente.
      5. REST: se adormila; se tumba; duerme; sigue durmiendo (opcional una burbuja de sueño pequeña).
      6. MEDICINE: duda o se contraria; abre la boca; traga con esfuerzo; se recupera con una sonrisa.
    
    Tu personaje es Diablillo bebé. Diablillo es un pequeño diablillo naranja-rojo con cuernos marrones, orejas puntiagudas, ojos marrones, dos colmillitos, alas de murciélago, cola con punta de flecha, chaleco marrón y collar de cuentas oscuras con dije dorado. Conserva exactamente esa anatomía, vestuario y paleta en las 24 poses. No añadas accesorios nuevos ni cambies la especie, proporciones, paleta o marcas. Sin herramientas, comida, cuencos, cucharas, juguetes, ropa ajena ni otros props; solo se permite la burbuja de sueño opcional de REST. Estilo ilustración 2D pintada coherente con el adulto y con las referencias bebé aprobadas; sin render 3D, sin plástico, sin pelo realista y sin vectores planos.

### Lumi — cuidados (salida: tools/lumi_baby/raw/care-sheet.png)

    Crea una hoja de sprites 2D pintada para el juego PixelPals: la HOJA DE CUIDADOS de Lumi BEBÉ. Adjunto tres imágenes de referencia:
      1) identidad obligatoria de Lumi bebé: tools/lumi_baby/raw/identity-lumi-baby.png
      2) atlas de cuidados adulto de Lumi: app/src/carePreview/assets/pets/lumi/care_v1.png. Úsalo SOLO para el orden de acciones y la intención de cada pose; NO copies su diseño adulto.
      3) tablero de cuidados aprobado de Corgi bebé: tools/corgi_baby/raw/care-board.png. Úsalo SOLO como referencia de estilo de ilustración 2D pintada y proporciones infantiles; no copies su especie.
    
    Salida: PNG vertical 1024x1536, exactamente 4 columnas x 6 filas (24 figuras completas, una por celda implícita), sin líneas de rejilla, texto, números ni marcas de agua. Fondo blanco puro uniforme o transparente, sin sombra de suelo ni escenario. Centra cada figura con margen, mantén la misma escala y encuadre en las 24 celdas y muestra el personaje completo.
    
    Orden de filas, de izquierda a derecha, 4 poses por fila:
      1. FEED: se acerca con curiosidad; come o lame; saborea con expresión complacida; sonríe satisfecho.
      2. PLAY: se inclina juguetón; se impulsa; se estira o juega con alegría; salta contento.
      3. PET: se sonroja tímido; cierra los ojos disfrutando; se acurruca con cariño; sonríe feliz.
      4. CLEAN: se deja asear; cierra los ojos relajado; se sacude suavemente; queda reluciente y sonriente.
      5. REST: se adormila; se tumba; duerme; sigue durmiendo (opcional una burbuja de sueño pequeña).
      6. MEDICINE: duda o se contraria; abre la boca; traga con esfuerzo; se recupera con una sonrisa.
    
    Tu personaje es Lumi bebé. Lumi es una zorrita dorada con orejas grandes, ojos turquesa, copete crema, pecho crema con estrella turquesa, patas crema y una cola esponjosa que envuelve una esfera mágica turquesa (parte integral de su identidad). Conserva exactamente su diseño, colores y anatomía de zorro bebé en las 24 poses. No añadas accesorios nuevos ni cambies la especie, proporciones, paleta o marcas. Sin herramientas, comida, cuencos, cucharas, juguetes, ropa ajena ni otros props; solo se permite la burbuja de sueño opcional de REST. Estilo ilustración 2D pintada coherente con el adulto y con las referencias bebé aprobadas; sin render 3D, sin plástico, sin pelo realista y sin vectores planos.

### Moki — cuidados (salida: tools/moki_baby/raw/care-sheet.png)

    Crea una hoja de sprites 2D pintada para el juego PixelPals: la HOJA DE CUIDADOS de Moki BEBÉ. Adjunto tres imágenes de referencia:
      1) identidad obligatoria de Moki bebé: tools/moki_baby/raw/identity-moki-baby.png
      2) atlas de cuidados adulto de Moki: app/src/carePreview/assets/pets/moki/care_v1.png. Úsalo SOLO para el orden de acciones y la intención de cada pose; NO copies su diseño adulto.
      3) tablero de cuidados aprobado de Corgi bebé: tools/corgi_baby/raw/care-board.png. Úsalo SOLO como referencia de estilo de ilustración 2D pintada y proporciones infantiles; no copies su especie.
    
    Salida: PNG vertical 1024x1536, exactamente 4 columnas x 6 filas (24 figuras completas, una por celda implícita), sin líneas de rejilla, texto, números ni marcas de agua. Fondo blanco puro uniforme o transparente, sin sombra de suelo ni escenario. Centra cada figura con margen, mantén la misma escala y encuadre en las 24 celdas y muestra el personaje completo.
    
    Orden de filas, de izquierda a derecha, 4 poses por fila:
      1. FEED: se acerca con curiosidad; come o lame; saborea con expresión complacida; sonríe satisfecho.
      2. PLAY: se inclina juguetón; se impulsa; se estira o juega con alegría; salta contento.
      3. PET: se sonroja tímido; cierra los ojos disfrutando; se acurruca con cariño; sonríe feliz.
      4. CLEAN: se deja asear; cierra los ojos relajado; se sacude suavemente; queda reluciente y sonriente.
      5. REST: se adormila; se tumba; duerme; sigue durmiendo (opcional una burbuja de sueño pequeña).
      6. MEDICINE: duda o se contraria; abre la boca; traga con esfuerzo; se recupera con una sonrisa.
    
    Tu personaje es Moki bebé. Moki es un camaleón menta/turquesa con ojos saltones de iris ámbar, cresta redondeada en la cabeza, manchas coral en el hombro, pecas/escamas claras y cola en espiral. Conserva exactamente su diseño, colores y anatomía de camaleón bebé en las 24 poses. No añadas accesorios nuevos ni cambies la especie, proporciones, paleta o marcas. Sin herramientas, comida, cuencos, cucharas, juguetes, ropa ajena ni otros props; solo se permite la burbuja de sueño opcional de REST. Estilo ilustración 2D pintada coherente con el adulto y con las referencias bebé aprobadas; sin render 3D, sin plástico, sin pelo realista y sin vectores planos.

### Yuki — cuidados (salida: tools/yuki_baby/raw/care-sheet.png)

    Crea una hoja de sprites 2D pintada para el juego PixelPals: la HOJA DE CUIDADOS de Yuki BEBÉ. Adjunto tres imágenes de referencia:
      1) identidad obligatoria de Yuki bebé: tools/yuki_baby/raw/identity-yuki-baby.png
      2) atlas de cuidados adulto de Yuki: app/src/carePreview/assets/pets/yuki/care_v1.png. Úsalo SOLO para el orden de acciones y la intención de cada pose; NO copies su diseño adulto.
      3) tablero de cuidados aprobado de Corgi bebé: tools/corgi_baby/raw/care-board.png. Úsalo SOLO como referencia de estilo de ilustración 2D pintada y proporciones infantiles; no copies su especie.
    
    Salida: PNG vertical 1024x1536, exactamente 4 columnas x 6 filas (24 figuras completas, una por celda implícita), sin líneas de rejilla, texto, números ni marcas de agua. Fondo blanco puro uniforme o transparente, sin sombra de suelo ni escenario. Centra cada figura con margen, mantén la misma escala y encuadre en las 24 celdas y muestra el personaje completo.
    
    Orden de filas, de izquierda a derecha, 4 poses por fila:
      1. FEED: se acerca con curiosidad; come o lame; saborea con expresión complacida; sonríe satisfecho.
      2. PLAY: se inclina juguetón; se impulsa; se estira o juega con alegría; salta contento.
      3. PET: se sonroja tímido; cierra los ojos disfrutando; se acurruca con cariño; sonríe feliz.
      4. CLEAN: se deja asear; cierra los ojos relajado; se sacude suavemente; queda reluciente y sonriente.
      5. REST: se adormila; se tumba; duerme; sigue durmiendo (opcional una burbuja de sueño pequeña).
      6. MEDICINE: duda o se contraria; abre la boca; traga con esfuerzo; se recupera con una sonrisa.
    
    Tu personaje es Yuki bebé. Yuki es un muñeco de nieve con gorro rojo de invierno con motivos nórdicos blancos y pompón, bufanda roja y blanca a rayas con copos de nieve, nariz de zanahoria, ojos azules, mejillas rosadas, tres botones de carbón y brazos de ramita marrón. El gorro y la bufanda forman parte de su identidad; no añadas más prendas. Conserva su diseño bebé en las 24 poses. No añadas accesorios nuevos ni cambies la especie, proporciones, paleta o marcas. Sin herramientas, comida, cuencos, cucharas, juguetes, ropa ajena ni otros props; solo se permite la burbuja de sueño opcional de REST. Estilo ilustración 2D pintada coherente con el adulto y con las referencias bebé aprobadas; sin render 3D, sin plástico, sin pelo realista y sin vectores planos.

### Tela — cuidados (salida: tools/tela_baby/raw/care-sheet.png)

    Crea una hoja de sprites 2D pintada para el juego PixelPals: la HOJA DE CUIDADOS de Tela BEBÉ. Adjunto tres imágenes de referencia:
      1) identidad obligatoria de Tela bebé: tools/tela_baby/raw/identity-tela-baby.png
      2) atlas de cuidados adulto de Tela: app/src/carePreview/assets/pets/tela/care_v1.png. Úsalo SOLO para el orden de acciones y la intención de cada pose; NO copies su diseño adulto.
      3) tablero de cuidados aprobado de Corgi bebé: tools/corgi_baby/raw/care-board.png. Úsalo SOLO como referencia de estilo de ilustración 2D pintada y proporciones infantiles; no copies su especie.
    
    Salida: PNG vertical 1024x1536, exactamente 4 columnas x 6 filas (24 figuras completas, una por celda implícita), sin líneas de rejilla, texto, números ni marcas de agua. Fondo blanco puro uniforme o transparente, sin sombra de suelo ni escenario. Centra cada figura con margen, mantén la misma escala y encuadre en las 24 celdas y muestra el personaje completo.
    
    Orden de filas, de izquierda a derecha, 4 poses por fila:
      1. FEED: se acerca con curiosidad; come o lame; saborea con expresión complacida; sonríe satisfecho.
      2. PLAY: se inclina juguetón; se impulsa; se estira o juega con alegría; salta contento.
      3. PET: se sonroja tímido; cierra los ojos disfrutando; se acurruca con cariño; sonríe feliz.
      4. CLEAN: se deja asear; cierra los ojos relajado; se sacude suavemente; queda reluciente y sonriente.
      5. REST: se adormila; se tumba; duerme; sigue durmiendo (opcional una burbuja de sueño pequeña).
      6. MEDICINE: duda o se contraria; abre la boca; traga con esfuerzo; se recupera con una sonrisa.
    
    Tu personaje es Tela bebé. Tela es una araña lila/morada con ojos grandes azul-violeta, varios ojos pequeños adicionales en la frente, marcas de corazón moradas en cabeza y cuerpo, patas rayadas con corazones y pinzas frontales. Conserva exactamente su anatomía de araña, sus múltiples ojos y sus marcas en las 24 poses. No añadas accesorios nuevos ni cambies la especie, proporciones, paleta o marcas. Sin herramientas, comida, cuencos, cucharas, juguetes, ropa ajena ni otros props; solo se permite la burbuja de sueño opcional de REST. Estilo ilustración 2D pintada coherente con el adulto y con las referencias bebé aprobadas; sin render 3D, sin plástico, sin pelo realista y sin vectores planos.

## Prompts de movimiento / overlay

### Patito — movimiento (salida: tools/patito_baby/raw/patito_motion_v2.png)

    Crea una hoja de sprites 2D pintada para el juego PixelPals: la HOJA DE MOVIMIENTO de Patito BEBÉ. Adjunto tres imágenes de referencia:
      1) identidad obligatoria de Patito bebé: tools/patito_baby/raw/identity-patito-baby.png
      2) hoja adulta de movimiento de Patito: app/src/carePreview/assets/pets/patito/patito_motion_v2.png. Úsala SOLO para copiar la cuadrícula, el número y orden de las celdas y la intención de cada pose; NO copies el cuerpo adulto.
      3) identidad bebé aprobada de Corgi: tools/corgi_baby/raw/identity-corgi-baby.png. Úsala SOLO como referencia de estilo de ilustración 2D pintada y proporciones infantiles; no copies su especie.
    
    Salida: PNG con la MISMA cuadrícula y el MISMO orden de celdas que la hoja adulta: 4 columnas × 4 filas (16 celdas). Cada celda contiene una figura completa de Patito bebé en la misma pose e intención que la celda correspondiente de la hoja adulta. Mantén el mismo número de columnas y filas, el mismo encuadre y la misma escala relativa. Sin líneas de rejilla, sin texto, sin números y sin marcas de agua. Fondo transparente o blanco puro uniforme, sin sombras de suelo ni escenario.
    
    Tu personaje es Patito bebé. Patito es un patito amarillo con tres mechones en la cabeza, ojos grandes marrones, pico y patas naranjas y un pañuelo azul con pequeñas marcas blancas. El pañuelo es parte de su identidad.  Conserva exactamente su especie, anatomía, paleta, marcas y accesorios de identidad en todas las poses. Estilo ilustración 2D pintada coherente con el adulto y las referencias bebé; sin render 3D, sin plástico, sin pelo realista y sin vectores planos.

### Angel — movimiento (salida: tools/angel_baby/raw/angel_sheet_v4.png)

    Crea una hoja de sprites 2D pintada para el juego PixelPals: la HOJA DE MOVIMIENTO de Angel BEBÉ. Adjunto tres imágenes de referencia:
      1) identidad obligatoria de Angel bebé: tools/angel_baby/raw/identity-angel-baby.png
      2) hoja adulta de movimiento de Angel: app/src/main/assets/pets/angel/angel_sheet_v4.png. Úsala SOLO para copiar la cuadrícula, el número y orden de las celdas y la intención de cada pose; NO copies el cuerpo adulto.
      3) identidad bebé aprobada de Corgi: tools/corgi_baby/raw/identity-corgi-baby.png. Úsala SOLO como referencia de estilo de ilustración 2D pintada y proporciones infantiles; no copies su especie.
    
    Salida: PNG con la MISMA cuadrícula y el MISMO orden de celdas que la hoja adulta: 4 columnas × 4 filas (16 celdas). Cada celda contiene una figura completa de Angel bebé en la misma pose e intención que la celda correspondiente de la hoja adulta. Mantén el mismo número de columnas y filas, el mismo encuadre y la misma escala relativa. Sin líneas de rejilla, sin texto, sin números y sin marcas de agua. Fondo transparente o blanco puro uniforme, sin sombras de suelo ni escenario.
    
    Tu personaje es Angel bebé. Angel es un ángel bebé de rizos dorados, piel clara, ojos ámbar, alas blancas de plumas, túnica marfil, cinturón dorado y aureola dorada flotante. Conserva alas, aureola y vestuario en todas las poses.  Conserva exactamente su especie, anatomía, paleta, marcas y accesorios de identidad en todas las poses. Estilo ilustración 2D pintada coherente con el adulto y las referencias bebé; sin render 3D, sin plástico, sin pelo realista y sin vectores planos.

### Diablillo — movimiento (salida: tools/diablillo_baby/raw/diablillo_frames.png)

    Crea una hoja de sprites 2D pintada para el juego PixelPals: la HOJA DE MOVIMIENTO de Diablillo BEBÉ. Adjunto tres imágenes de referencia:
      1) identidad obligatoria de Diablillo bebé: tools/diablillo_baby/raw/identity-diablillo-baby.png
      2) hoja adulta de movimiento de Diablillo: tools/diablillo_baby/raw/reference-diablillo-frames.png. Úsala SOLO para copiar la cuadrícula, el número y orden de las celdas y la intención de cada pose; NO copies el cuerpo adulto.
      3) identidad bebé aprobada de Corgi: tools/corgi_baby/raw/identity-corgi-baby.png. Úsala SOLO como referencia de estilo de ilustración 2D pintada y proporciones infantiles; no copies su especie.
    
    Salida: PNG con la MISMA cuadrícula y el MISMO orden de celdas que la hoja adulta: 5 columnas × 2 filas (10 celdas). Cada celda contiene una figura completa de Diablillo bebé en la misma pose e intención que la celda correspondiente de la hoja adulta. Mantén el mismo número de columnas y filas, el mismo encuadre y la misma escala relativa. Sin líneas de rejilla, sin texto, sin números y sin marcas de agua. Fondo transparente o blanco puro uniforme, sin sombras de suelo ni escenario.
    
    Tu personaje es Diablillo bebé. Diablillo es un pequeño diablillo naranja-rojo con cuernos marrones, orejas puntiagudas, ojos marrones, dos colmillitos, alas de murciélago, cola con punta de flecha, chaleco marrón y collar de cuentas oscuras con dije dorado. Conserva exactamente su diseño en estas 10 poses, en el mismo orden de lectura que la hoja de referencia. La hoja adulta de referencia es la hoja de 5×2 con los 10 frames legacy (tools/diablillo_baby/raw/reference-diablillo-frames.png). No tiene rejilla ni etiquetas; el orden es izquierda a derecha y de arriba abajo. Conserva exactamente su especie, anatomía, paleta, marcas y accesorios de identidad en todas las poses. Estilo ilustración 2D pintada coherente con el adulto y las referencias bebé; sin render 3D, sin plástico, sin pelo realista y sin vectores planos.

### Ginger — movimiento (salida: tools/ginger_baby/raw/ginger_motion_v2.png)

    Crea una hoja de sprites 2D pintada para el juego PixelPals: la HOJA DE MOVIMIENTO de Ginger BEBÉ. Adjunto tres imágenes de referencia:
      1) identidad obligatoria de Ginger bebé: tools/ginger_baby/raw/identity-ginger-baby.png
      2) hoja adulta de movimiento de Ginger: app/src/carePreview/assets/pets/ginger/ginger_motion_v2.png. Úsala SOLO para copiar la cuadrícula, el número y orden de las celdas y la intención de cada pose; NO copies el cuerpo adulto.
      3) identidad bebé aprobada de Corgi: tools/corgi_baby/raw/identity-corgi-baby.png. Úsala SOLO como referencia de estilo de ilustración 2D pintada y proporciones infantiles; no copies su especie.
    
    Salida: PNG con la MISMA cuadrícula y el MISMO orden de celdas que la hoja adulta: 4 columnas × 5 filas (19 figuras; la última celda queda vacía). Cada celda contiene una figura completa de Ginger bebé en la misma pose e intención que la celda correspondiente de la hoja adulta. Mantén el mismo número de columnas y filas, el mismo encuadre y la misma escala relativa. Sin líneas de rejilla, sin texto, sin números y sin marcas de agua. Fondo transparente o blanco puro uniforme, sin sombras de suelo ni escenario.
    
    Tu personaje es Ginger bebé. Ginger es una gatita naranja atigrada con marca de corazón crema en la frente, ojos turquesa, hocico y patas crema, oreja derecha doblada y cola rayada curvada con punta crema. Conserva exactamente sus marcas y anatomía felina.  Conserva exactamente su especie, anatomía, paleta, marcas y accesorios de identidad en todas las poses. Estilo ilustración 2D pintada coherente con el adulto y las referencias bebé; sin render 3D, sin plástico, sin pelo realista y sin vectores planos.

### Lumi — movimiento (salida: tools/lumi_baby/raw/lumi_motion_v2.png)

    Crea una hoja de sprites 2D pintada para el juego PixelPals: la HOJA DE MOVIMIENTO de Lumi BEBÉ. Adjunto tres imágenes de referencia:
      1) identidad obligatoria de Lumi bebé: tools/lumi_baby/raw/identity-lumi-baby.png
      2) hoja adulta de movimiento de Lumi: app/src/main/assets/pets/lumi/lumi_motion_v2.png. Úsala SOLO para copiar la cuadrícula, el número y orden de las celdas y la intención de cada pose; NO copies el cuerpo adulto.
      3) identidad bebé aprobada de Corgi: tools/corgi_baby/raw/identity-corgi-baby.png. Úsala SOLO como referencia de estilo de ilustración 2D pintada y proporciones infantiles; no copies su especie.
    
    Salida: PNG con la MISMA cuadrícula y el MISMO orden de celdas que la hoja adulta: 8 columnas × 5 filas (40 celdas). Cada celda contiene una figura completa de Lumi bebé en la misma pose e intención que la celda correspondiente de la hoja adulta. Mantén el mismo número de columnas y filas, el mismo encuadre y la misma escala relativa. Sin líneas de rejilla, sin texto, sin números y sin marcas de agua. Fondo transparente o blanco puro uniforme, sin sombras de suelo ni escenario.
    
    Tu personaje es Lumi bebé. Lumi es una zorrita dorada con ojos turquesa, copete crema, pecho con estrella turquesa, patas crema y cola esponjosa que envuelve una esfera mágica turquesa. Conserva la esfera y su anatomía de zorro bebé en todas las poses.  Conserva exactamente su especie, anatomía, paleta, marcas y accesorios de identidad en todas las poses. Estilo ilustración 2D pintada coherente con el adulto y las referencias bebé; sin render 3D, sin plástico, sin pelo realista y sin vectores planos.

### Menta — movimiento (salida: tools/menta_baby/raw/menta_sheet_v1.png)

    Crea una hoja de sprites 2D pintada para el juego PixelPals: la HOJA DE MOVIMIENTO de Menta BEBÉ. Adjunto tres imágenes de referencia:
      1) identidad obligatoria de Menta bebé: tools/menta_baby/raw/identity-menta-baby.png
      2) hoja adulta de movimiento de Menta: app/src/main/assets/pets/menta/menta_sheet_v1.png. Úsala SOLO para copiar la cuadrícula, el número y orden de las celdas y la intención de cada pose; NO copies el cuerpo adulto.
      3) identidad bebé aprobada de Corgi: tools/corgi_baby/raw/identity-corgi-baby.png. Úsala SOLO como referencia de estilo de ilustración 2D pintada y proporciones infantiles; no copies su especie.
    
    Salida: PNG con la MISMA cuadrícula y el MISMO orden de celdas que la hoja adulta: 4 columnas × 4 filas (16 celdas). Cada celda contiene una figura completa de Menta bebé en la misma pose e intención que la celda correspondiente de la hoja adulta. Mantén el mismo número de columnas y filas, el mismo encuadre y la misma escala relativa. Sin líneas de rejilla, sin texto, sin números y sin marcas de agua. Fondo transparente o blanco puro uniforme, sin sombras de suelo ni escenario.
    
    Tu personaje es Menta bebé. Menta es una serpiente menta/turquesa con escamas verde-amarillas, vientre crema segmentado, corazón crema en la frente, corazones rosas en las mejillas, ojos esmeralda y cola enroscada. Conserva su anatomía de serpiente y sus marcas.  Conserva exactamente su especie, anatomía, paleta, marcas y accesorios de identidad en todas las poses. Estilo ilustración 2D pintada coherente con el adulto y las referencias bebé; sin render 3D, sin plástico, sin pelo realista y sin vectores planos.

### Moki — movimiento (salida: tools/moki_baby/raw/moki_sheet_v1.png)

    Crea una hoja de sprites 2D pintada para el juego PixelPals: la HOJA DE MOVIMIENTO de Moki BEBÉ. Adjunto tres imágenes de referencia:
      1) identidad obligatoria de Moki bebé: tools/moki_baby/raw/identity-moki-baby.png
      2) hoja adulta de movimiento de Moki: app/src/main/assets/pets/moki/moki_sheet_v1.png. Úsala SOLO para copiar la cuadrícula, el número y orden de las celdas y la intención de cada pose; NO copies el cuerpo adulto.
      3) identidad bebé aprobada de Corgi: tools/corgi_baby/raw/identity-corgi-baby.png. Úsala SOLO como referencia de estilo de ilustración 2D pintada y proporciones infantiles; no copies su especie.
    
    Salida: PNG con la MISMA cuadrícula y el MISMO orden de celdas que la hoja adulta: 5 columnas × 4 filas (20 celdas). Cada celda contiene una figura completa de Moki bebé en la misma pose e intención que la celda correspondiente de la hoja adulta. Mantén el mismo número de columnas y filas, el mismo encuadre y la misma escala relativa. Sin líneas de rejilla, sin texto, sin números y sin marcas de agua. Fondo transparente o blanco puro uniforme, sin sombras de suelo ni escenario.
    
    Tu personaje es Moki bebé. Moki es un camaleón menta/turquesa con ojos de iris ámbar, cresta redondeada, manchas coral en el hombro, pecas/escamas claras y cola en espiral. Conserva su anatomía de camaleón y todas las marcas.  Conserva exactamente su especie, anatomía, paleta, marcas y accesorios de identidad en todas las poses. Estilo ilustración 2D pintada coherente con el adulto y las referencias bebé; sin render 3D, sin plástico, sin pelo realista y sin vectores planos.

### Taro — movimiento (salida: tools/taro_baby/raw/taro_motion_v2.png)

    Crea una hoja de sprites 2D pintada para el juego PixelPals: la HOJA DE MOVIMIENTO de Taro BEBÉ. Adjunto tres imágenes de referencia:
      1) identidad obligatoria de Taro bebé: tools/taro_baby/raw/identity-taro-baby.png
      2) hoja adulta de movimiento de Taro: app/src/main/assets/pets/taro/taro_motion_v2.png. Úsala SOLO para copiar la cuadrícula, el número y orden de las celdas y la intención de cada pose; NO copies el cuerpo adulto.
      3) identidad bebé aprobada de Corgi: tools/corgi_baby/raw/identity-corgi-baby.png. Úsala SOLO como referencia de estilo de ilustración 2D pintada y proporciones infantiles; no copies su especie.
    
    Salida: PNG con la MISMA cuadrícula y el MISMO orden de celdas que la hoja adulta: 8 columnas × 5 filas (40 celdas). Cada celda contiene una figura completa de Taro bebé en la misma pose e intención que la celda correspondiente de la hoja adulta. Mantén el mismo número de columnas y filas, el mismo encuadre y la misma escala relativa. Sin líneas de rejilla, sin texto, sin números y sin marcas de agua. Fondo transparente o blanco puro uniforme, sin sombras de suelo ni escenario.
    
    Tu personaje es Taro bebé. Taro es una tortuga terrestre verde-amarilla con manchas poligonales verde oscuro en la cabeza y patas, ojos turquesa, caparazón verde con bordes y segmentos dorados y plastrón crema. Conserva caparazón, marcas y anatomía de tortuga bebé.  Conserva exactamente su especie, anatomía, paleta, marcas y accesorios de identidad en todas las poses. Estilo ilustración 2D pintada coherente con el adulto y las referencias bebé; sin render 3D, sin plástico, sin pelo realista y sin vectores planos.

### Tela — movimiento (salida: tools/tela_baby/raw/tela_motion_v2.png)

    Crea una hoja de sprites 2D pintada para el juego PixelPals: la HOJA DE MOVIMIENTO de Tela BEBÉ. Adjunto tres imágenes de referencia:
      1) identidad obligatoria de Tela bebé: tools/tela_baby/raw/identity-tela-baby.png
      2) hoja adulta de movimiento de Tela: app/src/main/assets/pets/tela/tela_motion_v2.png. Úsala SOLO para copiar la cuadrícula, el número y orden de las celdas y la intención de cada pose; NO copies el cuerpo adulto.
      3) identidad bebé aprobada de Corgi: tools/corgi_baby/raw/identity-corgi-baby.png. Úsala SOLO como referencia de estilo de ilustración 2D pintada y proporciones infantiles; no copies su especie.
    
    Salida: PNG con la MISMA cuadrícula y el MISMO orden de celdas que la hoja adulta: 8 columnas × 5 filas (40 celdas). Cada celda contiene una figura completa de Tela bebé en la misma pose e intención que la celda correspondiente de la hoja adulta. Mantén el mismo número de columnas y filas, el mismo encuadre y la misma escala relativa. Sin líneas de rejilla, sin texto, sin números y sin marcas de agua. Fondo transparente o blanco puro uniforme, sin sombras de suelo ni escenario.
    
    Tu personaje es Tela bebé. Tela es una araña lila/morada con ojos grandes azul-violeta, varios ojos pequeños adicionales en la frente, marcas de corazón moradas en cabeza y cuerpo, patas rayadas con corazones y pinzas frontales. Conserva su anatomía de araña y todos sus ojos en todas las poses.  Conserva exactamente su especie, anatomía, paleta, marcas y accesorios de identidad en todas las poses. Estilo ilustración 2D pintada coherente con el adulto y las referencias bebé; sin render 3D, sin plástico, sin pelo realista y sin vectores planos.

### Yuki — movimiento (salida: tools/yuki_baby/raw/yuki_sheet_v1.png)

    Crea una hoja de sprites 2D pintada para el juego PixelPals: la HOJA DE MOVIMIENTO de Yuki BEBÉ. Adjunto tres imágenes de referencia:
      1) identidad obligatoria de Yuki bebé: tools/yuki_baby/raw/identity-yuki-baby.png
      2) hoja adulta de movimiento de Yuki: app/src/main/assets/pets/yuki/yuki_sheet_v1.png. Úsala SOLO para copiar la cuadrícula, el número y orden de las celdas y la intención de cada pose; NO copies el cuerpo adulto.
      3) identidad bebé aprobada de Corgi: tools/corgi_baby/raw/identity-corgi-baby.png. Úsala SOLO como referencia de estilo de ilustración 2D pintada y proporciones infantiles; no copies su especie.
    
    Salida: PNG con la MISMA cuadrícula y el MISMO orden de celdas que la hoja adulta: 4 columnas × 4 filas (16 celdas). Cada celda contiene una figura completa de Yuki bebé en la misma pose e intención que la celda correspondiente de la hoja adulta. Mantén el mismo número de columnas y filas, el mismo encuadre y la misma escala relativa. Sin líneas de rejilla, sin texto, sin números y sin marcas de agua. Fondo transparente o blanco puro uniforme, sin sombras de suelo ni escenario.
    
    Tu personaje es Yuki bebé. Yuki es un muñeco de nieve con gorro rojo de invierno con motivos nórdicos y pompón, bufanda roja y blanca a rayas con copos de nieve, nariz de zanahoria, ojos azules, mejillas rosadas, tres botones de carbón y brazos de ramita. Conserva gorro, bufanda y anatomía en todas las poses.  Conserva exactamente su especie, anatomía, paleta, marcas y accesorios de identidad en todas las poses. Estilo ilustración 2D pintada coherente con el adulto y las referencias bebé; sin render 3D, sin plástico, sin pelo realista y sin vectores planos.
