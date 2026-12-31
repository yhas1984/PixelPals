# Ángel Director de Orquesta · Cuando crezca

[Prueba conjunta posterior de los 24 looks](../../monetizacion/personalizacion/coleccion-02/oneplus-24/README.md) · [Comparador del OnePlus](../../monetizacion/personalizacion/coleccion-02/oneplus-24/index.html)

[Probar las doce secuencias](index.html) · [Diseño de referencia](../../monetizacion/personalizacion/coleccion-02/laminas/08-angel-director-de-orquesta.png) · [Mediciones](oneplus/resumen.csv)

**Una compra de 320 monedas cubre las dos edades.** En Tienda → Extras → Looks se pueden comparar Original y Director y probar los gestos Flotar, Volar, Dirigir y Rezar. Mensajero Celestial conserva su precio de 250 monedas y su compra independiente.

![Ángel Director de Orquesta de bebé y de adulto](pareja.png)

## Arte, movimiento y cuidados · Fases 1 a 3

El bebé lleva pantalón corto, chaquetilla redondeada y pajarita azul. El adulto viste frac con faldones, chaleco marfil y pantalón largo. La clave de sol aparece en la solapa. Ambos mantienen las manos libres para tocar las cuerdas.

Las [cinco láminas](fuentes/origen.json) cubren 16 poses de movimiento y 24 de cuidados por edad. Se revisó la separación entre las plumas, los faldones y el halo sobre fondo oscuro. El [empaquetador](../../../tools/coleccion_02/angel.mjs) atenúa el resto claro dentro del halo en las poses de movimiento y el retrato antes de comprimir. Verifica los bordes de cada celda WebP y la opacidad bajo los puntos de contacto. Los [anclajes](atlas.csv) ajustan la boca, el cuerpo y la cabeza a cada edad. El visor usa los archivos de la app. En Chrome sin conexión se comprobaron 92 pasos, el cambio de imagen en cada secuencia y el ancho de 360 px.

Para el arpa, Inicio usa los centros de los ojos de las poses M0–M12 y los dedos de M7 en coordenadas de 192 unidades. El punto de contacto está en (180, 77) para bebé y (182, 69) para adulto. Se mantuvo la articulación del antebrazo. La [prueba del arpa](oneplus/mobiliario.txt) recorrió cuatro disposiciones por edad con el original y con Director. Se guardaron 128 muestras del traje. Las imágenes proceden de la vista real dibujada fuera de pantalla en el teléfono.

![Aproximación y toque de cuerdas](oneplus/arpa.png)
![Detalle del contacto en las dos edades](oneplus/cuerdas.png)

## Peso, Inicio, escritorio y evolución · Fases 4 y 5

El [conjunto](../../../app/src/main/assets/looks/angel_director/) añade **660.958 bytes** en diez archivos, un 25,1 % menos que los 882.388 de Mensajero. Las [huellas](huellas.json) coincidieron tras repetir el empaquetado. Se contrastaron los veinte archivos de ambos trajes byte a byte con el APK.

Cada producto tiene un atlas y una caché propios. Los índices, la cámara y los tiempos se comparten por especie. Se comprobó que la imagen de evolución coincidía píxel a píxel con el retrato de cada edad y que al crecer se conservó el traje. En el escritorio se alternó Mensajero → Director con la ventana activa, verificando la ruta del atlas, el retrato para valoración y la máscara táctil de cada fotograma en ambos sentidos.

![Cambio de vestuario de Ángel](oneplus/cambio.png)

La prueba de cuidados cargó franjas por acción y comprobó los seis gestos en 21 instantes por edad con movimiento normal y reducido. Los siguientes montajes muestran el dibujado del motor con el encuadre de cada superficie. También se revisaron las [imágenes de reserva de la habitación](oneplus/cuidados-room.png) y [del escritorio](oneplus/cuidados.png).

![Objetos en Inicio](oneplus/cuidados-home.png)
![Objetos en el encuadre de escritorio](oneplus/cuidados-overlay.png)

## Probador, compra y armario · Fases 6 y 7

En el OnePlus NE2213 se usó la copia temporal de 2.7.32-debug (67) terminada en `backupqacollection2`. La [compilación local](../../../tools/coleccion_02/stage.sh) usa Gradle 8.13 sin conexión con ViewPager2 1.1.0-beta02 solo en la copia. Pasaron [208 pruebas JVM seleccionadas de 39 clases](oneplus/jvm.csv).

La [primera ejecución](oneplus/primera-compra.txt) comprobó la [confirmación de compra](oneplus/primera-confirmacion.png), el cargo de 320 monedas sobre 357 y el rechazo de la compra duplicada. Detectamos que el gesto aún se llamaba «Carta». Se cambió a «Dirigir» en la variante Director y se ajustó el interior del halo. La [segunda ejecución](oneplus/tienda.txt) conservó el traje y las 37 monedas después de actualizar la copia. El cambio entre conjuntos ya comprados dejó intacto el saldo.

Las dos primeras imágenes muestran la compra inicial y las dos siguientes el resultado de la actualización.

![Compra inicial y recuperación](oneplus/compra.png)
![Dirigir y rezar en el probador](oneplus/fourth.png)
![Armario y superposición de ambas edades](oneplus/armario.png)

## Memoria y estabilidad

La [primera sesión](oneplus/primera-continuidad.txt) y la [sesión final](oneplus/continuidad.txt) completaron cinco vueltas cada una. La última duró 116,752 s en un único proceso, PID 7495, con 20 visitas, 80 muestras activas y cinco cierres. En los cinco cierres se contaron cero vistas anteriores de Inicio y escritorio y cero KiB de movimiento anterior. El PSS tras cierre pasó de 138,12 a 139,43 MiB, una variación de +1,31 MiB en esa sesión.

| Superficie | Imágenes de movimiento, bebé / adulto | Pico PSS del proceso, bebé / adulto |
|---|---:|---:|
| Probador | 1,89 / 2,25 MiB | 151,93 / 152,40 MiB |
| Inicio | 1,89 / 2,25 MiB | 151,50 / 156,53 MiB |
| Escritorio | 1,89 / 2,25 MiB | 145,33 / 148,84 MiB |

La memoria gráfica del probador alcanzó 11,08 MiB durante las comparaciones de edad y bajó a 2,20 MiB en la primera muestra posterior del escritorio. Las pruebas corresponden al dispositivo indicado y sesiones breves. Quedan fuera la batería instrumentada completa y el uso durante varias horas.

[Primera serie](oneplus/primera.csv) · [Probador](oneplus/memory.csv) · [Memoria](oneplus/looks-soak.csv) · [CPU y tiempos](oneplus/looks-timing.csv) · [Inicio](oneplus/home.png) · [Ventana del escritorio real](oneplus/desktop.png)

## Repetición

La huella SHA-256 del APK temporal final fue `b593de031dcd16cad9e2346e93f8d4018a1cf4525ffea8d3fc83e7a75bb4ce10`. Se retiraron los dos paquetes temporales después de comprobar el resultado. Para repetir desde la raíz con el OnePlus libre, usar el permiso de superposición únicamente en la copia de prueba.

```bash
node tools/coleccion_02/angel.mjs
cmp build/coleccion-02/angel_director/huellas.json docs/companion/angel-director-de-orquesta/huellas.json
bash tools/coleccion_02/stage.sh
export ADB_SERVER_PORT=5217
bash tools/coleccion_02/oneplus.sh install
bash tools/coleccion_02/oneplus.sh angel
# Activar Mostrar encima de otras aplicaciones para PixelPals Pruebas · Colección 2.
bash tools/coleccion_02/oneplus.sh shop ANGEL look_angel_director
bash tools/coleccion_02/oneplus.sh soak ANGEL look_angel_director 5 1000
bash tools/coleccion_02/oneplus.sh remove
```

