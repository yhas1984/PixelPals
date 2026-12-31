# Lumi del Alba · Cuando crezca

[Prueba conjunta posterior de los 24 looks](../../monetizacion/personalizacion/coleccion-02/oneplus-24/README.md) · [Comparador del OnePlus](../../monetizacion/personalizacion/coleccion-02/oneplus-24/index.html)

[Probar los 14 gestos](index.html) · [Diseño de referencia](../../monetizacion/personalizacion/coleccion-02/laminas/03-lumi-del-alba.png) · [Mediciones](oneplus/resumen.csv)

**320 monedas por ambas edades.** En Tienda → Extras → Looks se puede probar el original o Del Alba, cambiar de edad y ver marcha, giro y magia antes de comprar. Una sola compra desbloquea las dos edades y permite volver a Guardián Astral si ya se posee.

![Lumi bebé y adulto](pareja.png)

## Arte y animación · Fases 1 a 3

- El bebé usa una capa corta de marfil sujeta por un sol. El adulto tiene las patas más largas, rayos bordados y faldones en dos tonos. La estrella de pecho queda por encima del broche en ambas edades. El visor usa el factor 0,76 de la cría.
- Las [ocho láminas](fuentes/origen.json) se construyeron a partir de las poses del primer conjunto. Los [WebP](../../../app/src/main/assets/looks/lumi_del_alba/) llevan la ropa integrada. Cada edad tiene 40 celdas de movimiento, 24 de cuidados y un retrato. El giro reutiliza las dos vistas opuestas y la parte frontal oculta el orbe. La cola se recoge en cinco pasos durante el descanso.
- Se sustituyó la lámina del salto tras observar transparencia residual sobre fondo oscuro. Las 130 imágenes pasaron el control de transparencia y la comprobación de bordes vacíos. El [empaquetador](../../../tools/coleccion_02/lumi.mjs) localiza el orbe de cada pose visible mediante el centro del color turquesa cerca de la cola. El [ajuste máximo](atlas.csv) frente a la guía de Guardián Astral fue 6,23 px en la celda de 288 px de marcha adulta.
- El visor local comprueba las poses en el sitio. En Chrome sin conexión cambiaron los primeros dos fotogramas de las 14 secuencias en ambas edades y la vista de 360 px de ancho no tuvo desbordamiento horizontal.

## Peso e integración · Fases 4 y 5

El paquete ocupa **1.764.043 bytes** incluido el manifiesto, un 15,2 % menos que los 2.079.747 bytes de Guardián Astral. Las láminas y el visor quedan fuera del APK. Se conserva la geometría del atlas y se comparte la imagen de 192 px de lado entre Inicio y escritorio. Las lecturas de cuidados bajo demanda conservan las anclas de boca y cabeza de la guía.

Los dos conjuntos tienen lectores, huellas de integridad, referencias débiles y claves de máscara táctil independientes. La selección de Lumi guarda el producto exacto. Los pases de prueba son temporales. Las dos edades se verifican antes de admitir el paquete. El renderizador de escritorio, el de Inicio, la evolución y los retratos usan el conjunto seleccionado.

## Tienda y validación · Fases 6 y 7

Se usó el OnePlus NE2213 por ADB con una copia aislada de 2.7.32-debug (67), terminada en `backupqacollection2`. La [compilación local](../../../tools/coleccion_02/stage.sh) usa la caché de Gradle 8.13 y fija ViewPager2 1.1.0-beta02 solo en la copia. Pasaron [165 pruebas JVM seleccionadas](oneplus/jvm.csv) de 31 clases. Estas pruebas no cubren la batería instrumentada completa.

- [Primera compra](oneplus/compra.txt) y [confirmación](oneplus/compra.png) con saldo simulado de 357 a 37. Tras corregir el salto y actualizar la copia, [se repitió el recorrido](oneplus/tienda.txt) conservando la compra. Se comprobó el rechazo de la compra duplicada, el cambio de edad, el retrato, la evolución y la alternancia entre los dos trajes en una ventana real sobre el lanzador. La prueba compara el mapa táctil con el alfa de cada fotograma y comprueba que al volver a equipar el saldo no cambia.
- [Árbol y estrella](oneplus/mobiliario.txt). El renderizador de Inicio recorrió la interacción con uno, dos y seis muebles. Se comprobó el contacto del orbe, la oferta de la estrella, la respuesta táctil, la vía de accesibilidad y la retirada sin respuesta. La prueba de escritorio usa una vista instrumentada para comprobar la captura repetida, el arrastre y el movimiento reducido en ambas edades.
- [Seis cuidados](oneplus/cuidados.png) por edad con dibujo normal y reducido. Las capturas son de las vistas de Android con movimiento. Las pruebas de superposición usan ventanas reales. Las láminas de diagnóstico muestran solo la ventana para excluir el fondo y los iconos personales.

![Probador con Lumi del Alba](oneplus/probador.png)
![Guardián Astral y Del Alba en ambas edades](oneplus/cambio.png)
![Contacto con el árbol luminoso](oneplus/arbol.png)
![Seis muebles en los extremos del hogar](oneplus/arbol-lleno.png)
![Estrella en la vista de escritorio](oneplus/estrella.png)

## Memoria y estabilidad

La [sesión final](oneplus/continuidad.txt) duró 118,354 s en un único proceso, PID 432. En cinco vueltas hubo 20 visitas, 80 muestras activas y cinco cierres. Cada cierre registró cero vistas antiguas detectadas y 0 KiB de movimiento anterior bajo seguimiento. El PSS tras cierre osciló entre 143,97 y 145,95 MiB. El último cierre quedó 1,10 MiB por encima del primero. Esta muestra corta no permite extrapolar a varias horas de uso.

| Superficie | Imágenes de movimiento, bebé / adulto | Pico PSS del proceso, bebé / adulto |
|---|---:|---:|
| Probador | 2,25 / 2,25 MiB | 146,49 / 146,63 MiB |
| Inicio | 5,63 / 5,63 MiB | 168,11 / 168,52 MiB |
| Escritorio | 5,63 / 5,63 MiB | 157,17 / 157,61 MiB |

[Probador](oneplus/memory.csv) · [Memoria](oneplus/looks-soak.csv) · [CPU y tiempos de dibujo](oneplus/looks-timing.csv) · [Inicio](oneplus/home.png) · [Escritorio](oneplus/desktop.png)

## Repetición

La huella SHA-256 del APK temporal final fue `d5e4a19056124b5695aacfd838cc2f8496e276625d416d6b7367fb1cde9338c1`. Se retiraron los dos paquetes temporales después de la prueba. Para repetirla desde la raíz con el OnePlus libre, usar la superposición únicamente en la copia temporal y retirarla también ante una interrupción.

```bash
node tools/coleccion_02/lumi.mjs
cmp build/coleccion-02/lumi_del_alba/manifest.json app/src/main/assets/looks/lumi_del_alba/manifest.json
bash tools/coleccion_02/stage.sh
export ADB_SERVER_PORT=5217
bash tools/coleccion_02/oneplus.sh install
# Una vez activada la superposición en la copia temporal
bash tools/coleccion_02/oneplus.sh shop LUMI look_lumi_del_alba
bash tools/coleccion_02/oneplus.sh lumi
bash tools/coleccion_02/oneplus.sh soak LUMI look_lumi_del_alba 5 1000
bash tools/coleccion_02/oneplus.sh remove
```

Pasar las carpetas de los dos recorridos a `node tools/coleccion_02/summary.mjs "$SHOP" "$SOAK" LUMI DAWN`. Para actualizar los WebP en los recursos de la app, usar `node tools/coleccion_02/lumi.mjs --app` y contrastar la huella del manifiesto con LumiDawn.
