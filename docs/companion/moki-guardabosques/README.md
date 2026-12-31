# Moki Guardabosques · Cuando crezca

[Prueba conjunta posterior de los 24 looks](../../monetizacion/personalizacion/coleccion-02/oneplus-24/README.md) · [Comparador del OnePlus](../../monetizacion/personalizacion/coleccion-02/oneplus-24/index.html)

[Probar las 13 secuencias](index.html) · [Diseño de referencia](../../monetizacion/personalizacion/coleccion-02/laminas/04-moki-guardabosques.png) · [Mediciones](oneplus/resumen.csv)

**300 monedas por ambas edades.** En Tienda → Extras → Looks se pueden comparar el aspecto original y Guardabosques, elegir la edad y probar marcha, giro, caza y camuflaje. Si ya se posee Ninja de Bambú, se conserva en el armario.

![Moki bebé y adulto](pareja.png)

## Arte y animación · Fases 1 a 3

- El bebé lleva chaleco corto y pañuelo triangular. El adulto tiene las patas más largas y bolsillos en el chaleco. En las [siete láminas](fuentes/origen.json) se mantuvieron libres los dedos y el interior de las espirales abiertas. La última lámina reemplaza el nudo doble de las poses frontales y distingue la piel de camuflaje con hojas.
- En cada edad hay 20 poses de movimiento, 3 de giro, 24 de cuidados y un retrato. Los [96 WebP](../../../app/src/main/assets/looks/moki_guardabosques/) llevan el traje dibujado en la pose. Se verificó el canal alfa y se comprobaron los bordes transparentes de cada recorte. La cola se recoge junto al cuerpo durante el descanso.
- El [empaquetador](../../../tools/coleccion_02/moki.mjs) guarda [coordenadas por edad](atlas.csv) para los cuatro apoyos de trepada y para la lengua extendida y recogida. También ajusta la alineación del hocico entre preparación y captura. El renderizador de Inicio utiliza la pose de camuflaje de Guardabosques en la hoja superior.
- Se revisaron las láminas sobre fondo oscuro y las secuencias del visor en Chrome sin conexión. Se comprobó el cambio entre los dos primeros fotogramas de las 13 secuencias para ambas edades y el ancho de 360 px.

## Peso e integración · Fases 4 y 5

El paquete ocupa **997.727 bytes** con manifiesto, un 24,6 % menos que los 1.324.060 bytes de Ninja de Bambú. La huella del manifiesto dentro del APK coincide con la del directorio de recursos. Las fuentes y el visor se conservan fuera del APK. Con el empaquetador compartido, el manifiesto de Lumi del Alba se reprodujo byte por byte.

La selección permanente de Moki conserva el identificador de producto. Los dos conjuntos tienen lectores, referencias débiles y claves de máscara táctil independientes. El dibujado de Inicio, escritorio, cuidados, retratos y evolución consulta el traje activo. Los pases de prueba siguen siendo temporales.

## Tienda y validación · Fases 6 y 7

Se usó el OnePlus NE2213 por ADB con una copia aislada de 2.7.32-debug (67), terminada en `backupqacollection2`. La [compilación local](../../../tools/coleccion_02/stage.sh) usa la caché de Gradle 8.13 y fija ViewPager2 1.1.0-beta02 solo en la copia. Pasaron [171 pruebas JVM seleccionadas](oneplus/jvm.csv) de 33 clases. Queda fuera de esta medición la batería instrumentada completa.

- [Tienda](oneplus/tienda.txt). Saldo simulado de 337 a 37. Se comprobó que la compra duplicada se rechaza, que una sola compra sirve para las dos edades y que el cambio entre los dos trajes comprados en la superposición conserva los productos y el saldo. Se verificó la carga de la evolución y de las máscaras táctiles.
- [Terrario](oneplus/mobiliario.txt). La primera ejecución usó un pase temporal y al volver desde el aspecto original se detectó Ninja en la vista. Se aisló la selección en las preferencias privadas de cada caso y se mantuvo la comprobación de identidad del traje. La repetición validó los seis puntos de contacto por edad sobre los píxeles decodificados y recogió 84 capturas de la vista de Inicio. Con un mueble se respondió por toque, con dos se dejó escapar al insecto y con seis se respondió mediante accesibilidad. La escena también se ejercitó sin traje.
- [Seis cuidados en ambas edades](oneplus/cuidados.png). El terrario y los cuidados se dibujaron en vistas instrumentadas. Para las pruebas de superposición se usaron ventanas reales sobre el lanzador. Solo se conserva la ventana de la mascota para excluir el fondo y los iconos personales.

![Compra en el probador](oneplus/compra.png)
![Ninja y Guardabosques en ambas edades](oneplus/cambio.png)
![Cuatro apoyos en el terrario](oneplus/apoyos.png)
![Camuflaje y contacto de la lengua](oneplus/lengua.png)
![Retirada sin respuesta](oneplus/captura.png)
![Regreso con seis muebles](oneplus/esquina.png)

## Memoria y estabilidad

La [sesión](oneplus/continuidad.txt) duró 117,268 s en el proceso 10306. En cinco vueltas hubo 20 visitas, 80 muestras activas y cinco cierres. En cada cierre, las referencias observadas a las vistas antiguas de Inicio y escritorio y los KiB de movimiento anterior se redujeron a cero. El PSS tras cierre osciló entre 143,22 y 145,04 MiB. El último quedó 1,83 MiB por encima del primero. Esta muestra corta no permite extrapolar a varias horas de uso.

| Superficie | Imágenes de movimiento, bebé / adulto | Pico PSS del proceso, bebé / adulto |
|---|---:|---:|
| Probador | 1,97 / 1,97 MiB | 147,58 / 147,62 MiB |
| Inicio | 3,23 / 3,23 MiB | 158,11 / 161,82 MiB |
| Escritorio | 2,81 / 2,81 MiB | 151,94 / 154,86 MiB |

[Probador](oneplus/memory.csv) · [Memoria](oneplus/looks-soak.csv) · [CPU y tiempos de dibujo](oneplus/looks-timing.csv) · [Inicio](oneplus/home.png) · [Escritorio](oneplus/desktop.png) · [Camuflaje en el probador](oneplus/camuflaje.png)

## Repetición

La huella SHA-256 del APK temporal fue `6297caa8ee749367dbdb936f0691957e1703c06e8d9ec7d01b80da8b5421556f`. Se retiraron los dos paquetes temporales después de la prueba. Para repetirla desde la raíz con el OnePlus libre, usar la superposición únicamente en la copia temporal y retirarla también ante una interrupción.

```bash
node tools/coleccion_02/moki.mjs
cmp build/coleccion-02/moki_guardabosques/manifest.json app/src/main/assets/looks/moki_guardabosques/manifest.json
bash tools/coleccion_02/stage.sh
export ADB_SERVER_PORT=5217
bash tools/coleccion_02/oneplus.sh install
bash tools/coleccion_02/oneplus.sh moki
# Una vez activada la superposición en la copia temporal
bash tools/coleccion_02/oneplus.sh shop MOKI look_moki_guardabosques
bash tools/coleccion_02/oneplus.sh soak MOKI look_moki_guardabosques 5 1000
bash tools/coleccion_02/oneplus.sh remove
```

Pasar las carpetas de los dos recorridos a `node tools/coleccion_02/summary.mjs "$SHOP" "$SOAK" MOKI RANGER`. Para actualizar los WebP en los recursos de la app, usar `node tools/coleccion_02/moki.mjs --app` y contrastar la huella del manifiesto con MokiRanger.
