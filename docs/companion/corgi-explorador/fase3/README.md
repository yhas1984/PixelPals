# Corgi Explorador · Fase 3

[Visor interactivo](index.html) · [Comparativa de 71 segundos](comparativa.mp4) · [Inventario por celda](control.csv) · [Plan del piloto](../../PLAN-LOOKS-CORGI.md)

![Juego con las patas levantadas en el bebé y saludo del adulto](juego.png)

**Resultado.** Se completaron las 48 celdas que faltaban. Las cuatro hojas maestras suman 94 celdas declaradas y dos espacios de reserva vacíos. Los archivos permanecen fuera de la app. El precio propuesto de **200 monedas por las dos edades** sigue pendiente de prueba en tienda.

## Archivos maestros

| Etapa | Movimiento · 23 celdas | Cuidados · 24 celdas |
|---|---|---|
| Bebé | [PNG · 1.279.052 B](bebe-corgi_motion_v2.png) | [PNG · 1.739.687 B](bebe-care_v1.png) |
| Adulto | [PNG · 1.287.368 B](adulto-corgi_motion_v2.png) | [PNG · 1.392.048 B](adulto-care_v1.png) |

**Total de PNG maestros** — 5.698.155 B (5,43 MiB). La cifra excluye miniaturas, metadatos y archivos de revisión. Queda medir el peso de distribución comparando WebP sin pérdida con regiones de sustitución. La medición del plan sobre los originales sin vestir corresponde a otro conjunto de imágenes.

Cada PNG de 1024 × 1536 tiene 4 columnas y 6 filas de celdas de 256 px. El orden corresponde a los JSON originales de [bebé](../../../../app/src/main/assets/pets/corgi/baby/) y [adulto](../../../../app/src/carePreview/assets/pets/corgi/). M23 queda vacía en ambas edades. Se preservan las especificaciones de pivote y los tiempos de la app. El prototipo prepara las texturas antes de reproducirlas.

## Revisión visual

La prueba instrumentada usó el OnePlus NE2213 y dibujó los originales y Explorador en un Canvas fuera de pantalla. Se generaron 47 paneles comparativos en orientación original sobre fondo oscuro y 47 en espejo sobre fondo claro. Cada panel muestra ambas edades, con el factor de crecimiento de Corgi bebé de 0,73 y los ajustes de escala por acción. La copia de prueba se retiró al terminar.

| Tiempo del primer pase | Secuencia | Qué revisar |
|---|---|---|
| 0–4 s | Comida | Las lentes acompañan el descenso del hocico y dejan visible la lengua al final. |
| 4–9 s | Juego | El bebé levanta las dos patas. El adulto saluda con una. El chaleco queda detrás. |
| 9–12 s | Caricias | Se leen los párpados y la pata pasa por delante de la sisa. |
| 12–16 s | Aseo | Las gafas se mantienen durante la sacudida de orejas. Ver el detalle de C13 más abajo. |
| 16–21 s | Descanso | El cuerpo se recoge y la montura permanece sobre los párpados cerrados. |
| 21–24 s | Medicina | El hocico se eleva y la boca queda libre. |
| 24–35,5 s | Galería de M0 a M22 | Incluye excavación, hueso, voltereta, poses sin clip asignado y poses de transición. |

Desde 35,5 s se repite el pase en espejo. Los intervalos de cuidados se tomaron de los dos JSON, incluidas las repeticiones. La galería de movimiento avanza cada 500 ms para revisar los índices por separado. La [fase 2](../fase2/index.html) muestra la marcha y el giro a su velocidad de animación. [Secuencia del vídeo](secuencia.csv).

### Ajustes y límites

- Se reutiliza el reposo M0 del bebé en M1 y M9 después de comprobar que las celdas originales son idénticas. El parpadeo conserva el cuerpo de M17. Se amplió la zona de la montura al olfatear en M3 del bebé y la del bolsillo junto al hueso en M5.
- Se corrigió el visor de ensayo para aislar la opacidad de las guías de suelo. El segundo pase usa una pintura independiente para los personajes.
- En [C13 del adulto](aseo.png) se aprecian pequeñas motas claras junto a la oreja y sobre el lomo, visibles también en el original. Se conservaron para mantener el alfa original. Conviene revisar esa celda base antes de aprobar el arte definitivo. El bolsillo y el ribete presentan pequeñas variaciones entre dibujos.
- La revisión incluye inspección de los cuatro atlas y muestras del vídeo. Los objetos externos, ventanas, rendimiento e interacción real en Inicio y escritorio requieren la integración posterior. El vídeo se montó a partir de paneles del dispositivo, sin capturar la pantalla del usuario.

## Comprobaciones reproducibles

[Resultados de Android](instrument.log) · [Huellas de las hojas](atlas.sha256) · [Referencias e instrucciones de arte](prompts.md)

Se verificaron los 94 índices, cero diferencias de alfa, cero píxeles visibles en los bordes de celda y cero desplazamiento del extremo inferior frente al original. Android volvió a abrir los cuatro PNG y comprobó que los bitmaps coincidían. Un segundo control local decodificó los archivos exportados y comparó el alfa píxel a píxel. Estas pruebas geométricas permiten cambios de color en el interior del pelaje.

Desde la raíz del proyecto, con Node, ImageMagick y FFprobe disponibles, se puede verificar la entrega sin usar el teléfono.

```sh
node tools/corgi_explorer/atlas_review.mjs
(cd docs/companion/corgi-explorador/fase3 && sha256sum -c atlas.sha256)
```

[templates.sh](../../../../tools/corgi_explorer/templates.sh) extrae las celdas originales de entrada. Las cuatro referencias de vestuario de la fase 3 y las cuatro de la fase 2 alimentan [Frames.kt](../../../../tools/corgi_explorer/Frames.kt). [AtlasReview.kt](../../../../tools/corgi_explorer/AtlasReview.kt) genera los PNG, el inventario y los paneles. La compilación de ensayo con Android SDK y las librerías de Gradle 8.13 se prepara con `bash tools/corgi_explorer/build.sh "$(mktemp -d)" full`. El paquete aislado es `com.pixelpals.qa.explorerphase3` y la instrumentación es `com.pixelpals.qa.explorerphase2.AtlasReview`. Una vez recuperada la carpeta privada de resultados de la prueba, pasar su ruta `files` como argumento de `atlas_review.mjs` permite reexportar los archivos y el vídeo con FFmpeg. Las huellas se revisan por separado.
