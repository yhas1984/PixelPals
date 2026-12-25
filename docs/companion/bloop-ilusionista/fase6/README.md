# Bloop Ilusionista · Fase 6

## Tienda y armario

Con Bloop seleccionado, **Tienda → Extras → Conjuntos → Probar gratis** abre el [probador](oneplus/probador.jpg). El catálogo muestra el retrato de la edad actual. Se puede comparar el aspecto original con el traje en ambas edades, sin escribir en la partida. El precio propuesto de **250 monedas** sigue el de Patito Marinero. El producto `look_bloop_ilusionista` cubre las dos edades.

- [Catálogo](oneplus/tienda.jpg). Los filtros de artículos asequibles y adquiridos se aplican al producto de la especie seleccionada.
- [Compra](oneplus/compra.jpg). El diálogo indica el saldo que quedará y permite cancelar. Tras la compra, el usuario decide cuándo equipar o quitar el conjunto. Cambiar de etapa o de aspecto durante la confirmación la cancela.
- [Poses](oneplus/poses.jpg). Las filas muestran bebé original, bebé con traje, adulto original y adulto con traje. Las columnas corresponden a Flotar, Cariño, Magia y Dormir. Con movimiento reducido se conserva una pose representativa por opción.
- [Descanso](oneplus/descanso.jpg). La antigua imagen suelta de descanso del adulto original tenía un corte vertical en el costado y la nube. El probador lee la pose completa 18 de cuidados, también utilizada por Inicio. En Magia, el adulto original muestra las burbujas del juego y el traje lleva un destello junto a la chistera.

La selección de cada conjunto queda guardada por separado. El probador prescinde del antiguo interruptor de desarrollo y usa un reloj propio. La validación de recursos comprueba movimiento, cuidados y retrato de ambas edades antes de realizar el cargo. Se comparte el retrato equipado entre tarjetas. El diálogo solo conserva las dos hojas de la etapa que se está comparando.

## Validación en el OnePlus NE2213

Se utilizó una copia debug aislada con el sufijo `backupqailusion6`. Las capturas son dibujos de las vistas Android del teléfono. Las imágenes de las poses se obtuvieron fijando el reloj de la vista del probador. El catálogo y los diálogos se capturaron durante el recorrido de compra.

- La prueba partió de 249 monedas, comprobó que faltaba una, añadió 38 y canceló una compra. El saldo se mantuvo en 287. Tras confirmar quedó en 37. Se equipó el conjunto, se completó la evolución y se abrió el armario en otro proceso. Al quitar y volver a equipar se mantuvieron la propiedad y las 37 monedas.
- Una base Room en memoria simuló el error de inserción y verificó la reversión del cargo. Al hacer tres solicitudes simultáneas con saldo para una compra, solo una descontó monedas. Las otras dos devolvieron que el producto ya estaba adquirido.
- En la vista de 820 × 492 se comprobaron [88 muestras](oneplus/margenes.csv) de Bloop. Ninguna tocó el borde superior, inferior o lateral con alfa ≥ 32. Los márgenes mínimos fueron 54 px arriba y 37 px abajo. La inspección visual permitió detectar el corte interno que no revelaba la prueba de bordes.

Se completaron [24 pruebas JVM y 8 instrumentadas](oneplus/pruebas.txt) de la selección de esta fase. Se incluyeron las cuatro poses estáticas en las dos edades y con ambos aspectos, los cambios rápidos de etapa y una regresión de encuadre de Patito. La prueba de [Inicio](oneplus/inicio.jpg) utilizó la compra ya guardada. Se alternó la selección por el repositorio y se comprobaron dos cargas por edad con una vista de escritorio alojada en la actividad de prueba.

## Memoria

| Hojas del probador | Bebé | Adulto |
| --- | ---: | ---: |
| Ilusionista | 1452 KiB | 1728 KiB |
| Ilusionista y original | 2604 KiB | 2880 KiB |
| Caché del diálogo tras cerrar | 0 KiB | 0 KiB |

El [registro del probador](oneplus/shop.csv) cubre seis rondas de dos aperturas. Cada medición incluye una espera y una solicitud de recolección de basura. Se sumó la memoria asignada a los mapas de bits de la comparación. Tras los 12 cierres, la vista quedó desmontada y la caché vacía. [Inicio y la vista de escritorio](oneplus/hosts.csv) compartieron la misma instancia de la hoja de movimiento.

La memoria gráfica del **proceso** al volver al catálogo pasó de 1996 KiB en el primer cierre a 6780 KiB en el último. Los seis cierres finales quedaron entre 6404 y 6980 KiB. La prueba breve no permite atribuir esa subida a una causa concreta ni descartar una fuga a largo plazo. Quedan para la fase 7 el lanzador real, la alternancia prolongada y la comparación de memoria en sesiones más largas.

## Reproducción

Desde la raíz, con el directorio de compilación de la fase 6 aún sin crear y el OnePlus conectado por USB, ejecutar en orden los siguientes comandos.

```sh
t=tools/bloop_ilusionista/fase6
bash "$t/prepare.sh"
bash "$t/build.sh"
bash "$t/jvm.sh"
bash "$t/oneplus.sh"
bash "$t/proof.sh"
```

La copia de compilación usa Gradle 8.13 sin conexión y ViewPager2 1.1.0-beta02 de la caché local. Excluye dependencias de pruebas que no estaban disponibles. No se ejecutó la batería completa ni se compiló una versión de publicación. La copia temporal y su paquete de instrumentación se retiraron del OnePlus.
