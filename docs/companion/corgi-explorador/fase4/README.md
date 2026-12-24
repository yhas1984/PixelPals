# Corgi Explorador · Fase 4

[Comparativa de 24,16 s](comparativa.mp4) · [Aseo ampliado](aseo.png) · [Detalle de las patas](patas.png) · [Paquete elegido](pack/manifest.json) · [Plan del piloto](../../PLAN-LOOKS-CORGI.md)

**Decisión para la integración** — Distribuir el conjunto por regiones de sustitución sin pérdida. El paquete de bebé y adulto ocupa **2,73 MiB**, un 31,54 % menos que las cuatro hojas WebP completas. Ambas alternativas reconstruyen los mismos píxeles en el OnePlus. La variante compacta necesita más tiempo de preparación, por lo que se debe cargar en segundo plano y conservar únicamente el resultado para dibujar.

![Comparación de la marcha en dos etapas](marcha.png)

## Peso y alcance

| Contenido | A · WebP completo | B · Regiones |
|---|---:|---:|
| Movimiento bebé | 925.144 B | 604.916 B |
| Cuidados bebé | 1.293.872 B | 900.202 B |
| Movimiento adulto | 950.362 B | 597.382 B |
| Cuidados adulto | 991.336 B | 735.734 B |
| Dos miniaturas de 128 px | 23.274 B | 23.274 B |
| Manifiesto | 1.239 B | 3.884 B |
| **Total** | **4.185.227 B · 3,99 MiB** | **2.865.392 B · 2,73 MiB** |

[Medidas por archivo](sizes.csv). Se cumple el límite provisional de 4 MiB y el umbral del 30 % de ahorro. Faltan 768.240 B para llegar a la meta de 2 MiB. Se conservó la resolución de todas las animaciones. Se descartó la compresión con pérdida porque los dos candidatos entran en el presupuesto. Estas cifras corresponden a archivos locales antes de empaquetar el APK. El incremento de descarga en Google Play sigue pendiente de medición.

Solo [pack](pack/) contiene datos para distribuir. Reutiliza el arte base y las especificaciones de la app. Las hojas maestras, las guías, el vídeo y el programa de prueba quedan fuera. Este prototipo conserva la propuesta de 200 monedas para las dos edades. La integración con el armario, Inicio y escritorio corresponde a fases posteriores.

## Correcciones de arte

- Los ciclos de marcha, caricias, aseo y medicina de cada edad reutilizan una referencia de bolsillo por familia. El botón de latón marca la posición. Se conserva la oclusión de las patas y se suaviza la unión con la tela. El ribete sigue la forma del torso en cada pose.
- En C13 del adulto se eliminaron 267 píxeles separados de la silueta y otros nueve de una marca blanca conectada al lomo. Se protegió el ribete izquierdo junto al bolsillo.
- En C2, C3, C12 y C14 del adulto se recuperó la transparencia entre las patas. La revisión ampliada de C2 permitió proteger una zona clara de la pata delantera. Solo se modificó el alfa de esas cinco celdas del conjunto. Los originales de la app y de la fase 3 se mantienen intactos.
- [Guías de limpieza e instrucciones de imagen](prompts.md). El compilador trabaja a resolución nativa y conserva los píxeles de los bordes de la base fuera de las correcciones.

![Patas de C2, C3, C12 y C14 antes, arriba, y después, abajo](patas.png)

Maestros PNG corregidos de [movimiento bebé](masters/bebe-corgi_motion_v2.png), [cuidados bebé](masters/bebe-care_v1.png), [movimiento adulto](masters/adulto-corgi_motion_v2.png) y [cuidados adulto](masters/adulto-care_v1.png).

## Validación

El OnePlus NE2213 ejecutó una prueba de Android sin ventanas y con datos aislados. El segundo lado del vídeo procede de los bitmaps reconstruidos por el dispositivo. Se revisó la marcha a 130 ms por paso y los ciclos de caricias, aseo y medicina a 500 ms por paso, primero sobre fondo oscuro y después claro. Se inspeccionaron los fotogramas de las correcciones a tamaño ampliado. El vídeo es una composición para revisión, sin medición de fluidez. Se retiró la copia temporal.

- [Control por píxel](pixels.csv) y [resultado de la instrumentación](instrument.log). Cero diferencias en los 6.291.456 píxeles de los cuatro atlas frente a los PNG corregidos, incluido el alfa. El primer lector daba errores de redondeo de color en Android. El lector final decodifica WebP sin premultiplicar y aplica la conversión de Android al escribir los píxeles definitivos.
- Las miniaturas coinciden en ambas alternativas. La prueba rechazó la base bebé al intentar reconstruir el adulto. Una comprobación independiente reproduce los 27 archivos del paquete, valida las huellas SHA-256 y verifica los 94 índices, las dos reservas, los bordes y la altura de apoyo.
- [Tiempos de carga en el dispositivo](load.csv). Se descartó la primera vuelta y se alternó el orden de A y B en seis vueltas, con 24 mediciones por formato. La mediana por hoja fue de 25,96 ms para A y 53,44 ms para B, con rangos de 24,26–30,06 y 51,27–62,70 ms. Se incluye lectura, verificación y decodificación con el proceso ya iniciado. Son tiempos de preparación, sin incluir la subida a GPU ni la carga en frío de toda la app.
- Una hoja ocupa 6 MiB en ARGB_8888 en ambos casos. El lector de B prepara una hoja privada y procesa una franja WebP de 1 MiB cada vez con dos bloques de 64 KiB. Esas cifras excluyen datos comprimidos, memoria interna del decodificador y texturas. Quedan por medir el pico del proceso y los cambios de aspecto dentro de la app.

## Contrato del prototipo

El [lector de prueba](../../../../tools/corgi_explorer/pack/PackReader.kt) comprueba la huella de los JSON, la hoja original y cada franja antes de utilizarlos. Cada fila del atlas aporta una franja WebP de 1024 × 256 px. El alfa 0 conserva el píxel de la base, 1 borra el píxel y 2–255 lo sustituyen sin mezclar. El compilador falla si encuentra una sustitución que necesita alfa 1 real. La operación termina antes de exponer la textura. Se debe conservar el aspecto previo hasta que estén listas las hojas de la etapa correspondiente.

## Reproducción desde la raíz del proyecto

Con Node e ImageMagick se puede comprobar el paquete entregado sin teléfono.

```sh
node tools/corgi_explorer/pack/check.mjs
```

Para regenerar los candidatos se necesitan C++20, libpng y libwebp. La copia de prueba requiere además el SDK de Android y las librerías de Gradle 8.13. El comando de compilación solo crea el APK de ensayo.

```sh
out=$(mktemp -d)
bash tools/corgi_explorer/pack/encode.sh "$out"
node tools/corgi_explorer/pack/manifest.mjs "$out"
diff -qr "$out/B" docs/companion/corgi-explorador/fase4/pack
bash tools/corgi_explorer/pack/build.sh "$out"
```

La instrumentación [PackReview](../../../../tools/corgi_explorer/pack/PackReview.kt) se identifica como `com.pixelpals.qa.explorerphase4/.PackReview`. Tras recuperar su carpeta privada de resultados, [visual.sh](../../../../tools/corgi_explorer/pack/visual.sh) recibe la ruta de esa carpeta y un directorio temporal para volver a montar el vídeo con ImageMagick y FFmpeg.
