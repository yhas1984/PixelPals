# Ginger Pintora · Cuando crezca

[Prueba conjunta posterior de los 24 looks](../../monetizacion/personalizacion/coleccion-02/oneplus-24/README.md) · [Comparador del OnePlus](../../monetizacion/personalizacion/coleccion-02/oneplus-24/index.html)

[Probar los 13 gestos](index.html) · [Diseño de referencia](../../monetizacion/personalizacion/coleccion-02/README.md) · [Informe de memoria](oneplus/resumen.csv)

**280 monedas por ambas edades.** En Tienda → Extras → Looks, Ginger puede alternar entre Coquette, Pintora y su aspecto original. El cambio conserva la compra del otro conjunto. El precio procede de la propuesta L02.

![Bebé y adulta en el visor](pareja.png)

## Arte y movimiento · Fases 1 a 4

- Se usaron las poses de Coquette como guía de anatomía y la [lámina L02](../../monetizacion/personalizacion/coleccion-02/laminas/02-ginger-pintora.png) para el vestuario. La bebé lleva bolsillo y la adulta un faldón con pinceladas. Se revisó el número de patas durante el aseo. La novena lámina corrige el bolsillo en el aterrizaje y restos de tela rosa en marcha y juego.
- El [paquete de la aplicación](../../../app/src/main/assets/looks/ginger_pintora/) ocupa **2.016.260 bytes**, incluido el manifiesto. Contiene 45 imágenes de movimiento, 48 de cuidados y dos retratos. Las 95 imágenes WebP tienen transparencia y bordes exteriores libres. Cada pose incluye su vestuario. El visor usa el factor 0,70 de la bebé y tiempos ilustrativos para recorrer poses.
- El [empaquetador](../../../tools/coleccion_02/ginger.mjs) busca huecos entre celdas, comprueba los márgenes, respeta las cajas de la cámara existente y limita la deformación. Se corrigió el ancho de C14 de bebé, donde la guía tenía líneas de movimiento. [Fuentes e instrucciones](fuentes/origen.json) · [Mapa de recortes](atlas.csv).
- Con Node e ImageMagick 7, `node tools/coleccion_02/ginger.mjs` genera una copia en build. La opción `--app` escribe el paquete final y el manifiesto del visor. Tras cambiar las fuentes se debe comprobar la huella del manifiesto en `GingerPainter`.

## Integración y tienda · Fases 5 y 6

Cada conjunto tiene su propio lector de imágenes, caché débil y máscara táctil. Inicio observa cambios de producto, incluso de un traje equipado a otro. El retrato de valoración usa el conjunto alternativo cuando está activo. El probador mantiene la elección temporal separada del armario.

![Ficha, compra con 317 monedas de prueba, armario y equipamiento](oneplus/compra.png)

El primer recorrido adquirió el producto con saldo de prueba y después la automatización intentó pulsar «Adulto» en lugar de «Adulta». Se corrigió la prueba. Las repeticiones posteriores verificaron que el producto seguía en propiedad, que una segunda compra devolvía «ya adquirido» y que no hubo un nuevo cargo al equipar.

![Comparación de las dos edades en el probador y la ventana del lanzador](oneplus/probador.png)

## Validación final · Fase 7

OnePlus NE2213, API 36. La copia temporal de la versión 2.7.32-debug (67) se instaló aparte y se retiró al terminar junto a la instrumentación. La aplicación habitual mantuvo su versión. Las capturas del escritorio muestran la vista de la mascota sobre un fondo neutro para excluir datos del lanzador.

- [150 pruebas JVM en 29 clases](oneplus/jvm.csv). Selección de tienda, armario, profundidad, Ginger y Corgi.
- [Tienda y escritorio](oneplus/tienda.txt). Cinco pasadas por edad. Se verificaron la evolución y el cambio en vivo Pintora → Coquette → Pintora. La prueba compara el canal alfa de las 24 celdas del movimiento con la zona de toque de cada traje en ambas edades. Se comprobó el mapa de bits del retrato de valoración, sin solicitar una reseña.
- [Trepador y ovillo](oneplus/mobiliario.txt). Dos pruebas de dibujo de la aplicación en el OnePlus con Ginger Pintora equipada. Se comprobó el recorrido completo por los apoyos y la vuelta del ovillo. Las [seis acciones de cuidado](oneplus/cuidados.png) se dibujaron en las vistas de prueba con y sin movimiento reducido. Las capturas de cuidado se tomaron con movimiento. Las pruebas usaron el renderizador en el dispositivo y no cubren la navegación manual por cada menú.
- [Continuidad](oneplus/continuidad.txt). Sesión final de **117,529 s**, PID 27018, 20 visitas y 80 muestras activas. Se comprobó que las imágenes de movimiento se comparten entre superficies. En los cinco cierres quedaron cero vistas antiguas detectadas y 0 KiB del atlas anterior bajo seguimiento. PSS tras cierre de 140,34 a 142,15 MiB. La diferencia entre primer y último cierre fue +1,81 MiB. Esta prueba corta no permite extrapolar a varias horas.
- La primera sesión de 158,245 s se usó como control antes del cambio de la máscara y el retrato. Al añadir la tarea de mobiliario al script en ejecución se produjo un error de shell después de la extracción. Se verificaron los archivos y se repitió la sesión con la versión final. Los números de la tabla corresponden solo a esa última sesión.

| Superficie | Mapas de bits de movimiento, bebé / adulta | Pico de PSS del proceso, bebé / adulta |
|---|---:|---:|
| Probador | 1,13 / 1,13 MiB | 141,47 / 141,60 MiB |
| Inicio | 2,95 / 3,38 MiB | 162,91 / 170,03 MiB |
| Escritorio | 2,95 / 3,38 MiB | 152,33 / 154,48 MiB |

[Datos del probador](oneplus/memory.csv) · [Memoria](oneplus/looks-soak.csv) · [CPU y tiempos de dibujo](oneplus/looks-timing.csv) · [Inicio](oneplus/home.png) · [Escritorio](oneplus/desktop.png) · [Ovillo](oneplus/ovillo.png)

![Cambio de Coquette a Pintora en la superposición](oneplus/cambio.png)
![Trepador en las dos edades](oneplus/trepador.png)
![Detalles de cuidado ampliados independientemente para revisar el contacto](oneplus/cuidados-detalle.png)

## Repetición

Usar la [compilación aislada](../../../tools/coleccion_02/stage.sh) y el [control del dispositivo](../../../tools/coleccion_02/oneplus.sh) desde la raíz. El APK de aplicación final tuvo huella SHA-256 `6910472f4ca6deeeb78b636896ce2e9fa38950ba66b5714e4930298b85f2bcce`.

```bash
bash tools/coleccion_02/stage.sh
export ADB_SERVER_PORT=5217
bash tools/coleccion_02/oneplus.sh install
# Con superposición en la copia de Colección 2 y el lanzador libre
bash tools/coleccion_02/oneplus.sh shop GINGER look_ginger_pintora
bash tools/coleccion_02/oneplus.sh ginger
bash tools/coleccion_02/oneplus.sh soak GINGER look_ginger_pintora 5 1000
bash tools/coleccion_02/oneplus.sh remove
```

Usar las carpetas de los dos recorridos como argumentos en `node tools/coleccion_02/summary.mjs "$SHOP" "$SOAK" GINGER PAINTER`. Retirar la copia también si se interrumpe una prueba.
