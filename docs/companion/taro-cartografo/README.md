# Taro Cartógrafo · Cuando crezca

[Prueba conjunta posterior de los 24 looks](../../monetizacion/personalizacion/coleccion-02/oneplus-24/README.md) · [Comparador del OnePlus](../../monetizacion/personalizacion/coleccion-02/oneplus-24/index.html)

[Probar las 15 secuencias](index.html) · [Diseño de referencia](../../monetizacion/personalizacion/coleccion-02/laminas/05-taro-cartografo.png) · [Mediciones](oneplus/resumen.csv)

**300 monedas por ambas edades.** En Tienda → Extras → Looks se pueden comparar Original y Cartógrafo, elegir la edad y probar marcha, giro, caparazón y molinillo. Quien tenga Jardinero conserva el conjunto en el armario.

![Taro bebé y adulto](pareja.png)

## Arte y animación · Fases 1 a 3

- El bebé lleva una funda de lona con una ruta bordada que acaba en una equis roja. En el adulto aparecen costas, montañas y una rosa de los vientos. Las correas siguen el borde del caparazón y dejan espacio para que Taro se esconda. La [quinta de las ocho láminas](fuentes/origen.json) reemplaza el fotograma M18 en el que las escamas de la cabeza atravesaban la funda del bebé.
- En cada edad hay 36 poses propias de movimiento, 2 intermedias de giro, 24 de cuidados y un retrato. Las cuatro referencias compartidas o reflejadas completan las 40 posiciones del atlas de movimiento. Los [126 WebP](../../../app/src/main/assets/looks/taro_cartografo/) llevan la funda dibujada en cada pose. Se verificaron los bordes transparentes y el canal alfa.
- El [empaquetador](../../../tools/coleccion_02/taro.mjs) corrige el espacio vacío que deja la ausencia de sombrero. En la primera pasada, M18 del bebé quedaba unos 7 px por encima del suelo. Se ajustó el margen de las poses y se alineó la última fila opaca con la línea de apoyo. El manifiesto incluye [puntos de contacto](atlas.csv) para boca, patas, caparazón y soplido.
- Se revisaron las láminas en fondo oscuro. El visor usa el factor 0,74 de la cría y reproduce las poses en el sitio. Chrome sin conexión comprobó la carga de 174 pasos entre las dos edades y el cambio visual de los dos primeros fotogramas de las 15 secuencias. A 360 px de ancho no hubo desbordamiento horizontal.

## Peso e integración · Fases 4 y 5

El paquete ocupa **1.508.421 bytes** con manifiesto, un 34,1 % menos que los 2.288.684 bytes de Jardinero. La huella del manifiesto dentro del APK coincide con la de los recursos. Se reprodujeron los tres paquetes de Taro Cartógrafo, Moki Guardabosques y Lumi del Alba con el empaquetador común y se compararon byte por byte con los archivos de la app.

El armario de Taro guarda el producto, con lectores, cachés y claves de máscara táctil separados por conjunto. Inicio y escritorio comparten los fotogramas de 192 px de lado. El molinillo usa la boca de cada edad medida en M16. Los cuidados se cargan por acción y los retratos y la evolución siguen la selección.

## Tienda y validación · Fases 6 y 7

Se usó el OnePlus NE2213 por ADB con una copia aislada de 2.7.32-debug (67), terminada en `backupqacollection2`. La [compilación local](../../../tools/coleccion_02/stage.sh) usa la caché de Gradle 8.13 y fija ViewPager2 1.1.0-beta02 solo en la copia. Pasaron [202 pruebas JVM seleccionadas](oneplus/jvm.csv) de 36 clases. Queda fuera de esta medición la batería instrumentada completa.

- [Tienda](oneplus/tienda.txt). Saldo simulado de 337 a 37. Se comprobó el rechazo de la compra duplicada, la disponibilidad de ambas edades, la carga de la evolución y la máscara táctil de cada fotograma. En una ventana real sobre el lanzador se volvió a Jardinero y luego a Cartógrafo. No se volvió a descontar saldo.
- [Molinillo](oneplus/mobiliario.txt). La prueba de Inicio validó el color del punto de soplido en la boca de cada edad. Se recogieron 84 capturas de la vista instrumentada con el juguete a la izquierda, en el centro y a la derecha. Se cubrieron toque, arrastre, pulsación larga, respuesta por accesibilidad, visita espontánea, espera sin respuesta, movimiento reducido y retirada del objeto. La prueba también ejercitó a Taro sin traje.
- [Seis cuidados en ambas edades](oneplus/cuidados.png). Se revisaron la posición del molinillo frente a la pata, la caricia y el cepillo sobre el caparazón, la posición de la medicina y el apoyo al dormir. Las imágenes de escritorio muestran solo la ventana para excluir iconos y fondo personales.

![Compra en el probador](oneplus/compra.png)
![Jardinero y Cartógrafo en ambas edades](oneplus/cambio.png)
![Molinillo y caparazón](oneplus/shell.png)
![Soplido desde la boca y gesto de invitación](oneplus/soplo.png)
![El bebé se esconde y el adulto estira el cuello](oneplus/molino.png)
![Retirada sin respuesta](oneplus/espera.png)

## Memoria y estabilidad

La [primera ejecución](oneplus/interrupcion.txt) perdió la información de la actividad en primer plano en la segunda vuelta y el ejecutor lanzó DeadObjectException al desconectar UiAutomation. Android registró una excepción en el proceso instrumentado. Se excluyó esa serie parcial.

La [repetición desde cero](oneplus/continuidad.txt) duró 117,65 s en el proceso 16269. En cinco vueltas hubo 20 visitas, 80 muestras activas y cinco cierres. En cada cierre, las referencias observadas a las vistas antiguas de Inicio y escritorio y los KiB de movimiento anterior se redujeron a cero. El PSS tras cierre osciló entre 142,38 y 143,53 MiB. El último quedó 1,15 MiB por encima del primero. Esta muestra corta no permite extrapolar a varias horas de uso.

| Superficie | Imágenes de movimiento, bebé / adulto | Pico PSS del proceso, bebé / adulto |
|---|---:|---:|
| Probador | 3,66 / 3,66 MiB | 151,42 / 151,51 MiB |
| Inicio | 5,63 / 5,63 MiB | 158,64 / 162,12 MiB |
| Escritorio | 5,34 / 5,34 MiB | 151,95 / 156,08 MiB |

[Probador](oneplus/memory.csv) · [Memoria](oneplus/looks-soak.csv) · [CPU y tiempos de dibujo](oneplus/looks-timing.csv) · [Inicio](oneplus/home.png) · [Escritorio](oneplus/desktop.png)

## Repetición

La huella SHA-256 del APK temporal fue `5452da1a330a1f53125acbfc66b2b1e33b3d27edc18119876a90ffbbcf092118`. Se retiraron los dos paquetes temporales después de la prueba. Para repetirla desde la raíz con el OnePlus libre, usar la superposición únicamente en la copia temporal y retirarla también ante una interrupción.

```bash
node tools/coleccion_02/taro.mjs
cmp build/coleccion-02/taro_cartografo/manifest.json app/src/main/assets/looks/taro_cartografo/manifest.json
bash tools/coleccion_02/stage.sh
export ADB_SERVER_PORT=5217
bash tools/coleccion_02/oneplus.sh install
bash tools/coleccion_02/oneplus.sh taro
# Una vez activada la superposición en la copia temporal
bash tools/coleccion_02/oneplus.sh shop TARO look_taro_cartografo
bash tools/coleccion_02/oneplus.sh soak TARO look_taro_cartografo 5 1000
bash tools/coleccion_02/oneplus.sh remove
```

Pasar las carpetas de los dos recorridos a `node tools/coleccion_02/summary.mjs "$SHOP" "$SOAK" TARO CARTOGRAPHER`. Para actualizar los WebP en los recursos de la app, usar `node tools/coleccion_02/taro.mjs --app` y contrastar la huella del manifiesto con TaroCartographer.
