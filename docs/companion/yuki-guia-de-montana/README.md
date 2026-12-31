# Yuki Guía de Montaña · Cuando crezca

[Prueba conjunta posterior de los 24 looks](../../monetizacion/personalizacion/coleccion-02/oneplus-24/README.md) · [Comparador del OnePlus](../../monetizacion/personalizacion/coleccion-02/oneplus-24/index.html)

[Visor de doce secuencias](index.html) · [Concepto](../../monetizacion/personalizacion/coleccion-02/laminas/10-yuki-guia-de-montana.png) · [Resultados en el OnePlus](oneplus/resumen.csv)

**300 monedas por las dos edades.** En Tienda → Extras → Looks se pueden alternar Original y Guía. Aviador mantiene su compra independiente a 250 monedas.

![Las dos edades de Yuki Guía de Montaña](pareja.png)

## Arte, movimiento y cuidados · Fases 1 a 3

Yuki bebé lleva un chaleco corto con un copo bordado. En el adulto se distinguen el acolchado en rombos, la banda marfil y la insignia de montaña. Las gafas de nieve se apoyan sobre el gorro, dejando libres los ojos. La base blanca se conserva en las dos edades, también al saltar.

De las [cinco láminas](fuentes/origen.json) se prepararon 16 poses de movimiento y 24 de cuidados por edad. Dos poses de reposo se inclinaban hacia el mismo lado. Para la primera inclinación se aprovechó la postura de caricia con los ojos abiertos de la cuarta lámina. El [empaquetador](../../../tools/coleccion_02/yuki.mjs) comprueba el apoyo de las poses y los márgenes de cada celda WebP. También verifica la opacidad bajo los [puntos de contacto](atlas.csv) de boca, gorro y cuerpo. En el visor local se recorrieron 104 pasos en Chrome sin conexión y se revisó el ancho de 360 px.

### El trineo

La [prueba del trineo](oneplus/mobiliario.txt) recorrió cuatro distribuciones de muebles en ambas edades, con el conjunto y con el original. Hubo descensos con y sin impulso, pruebas de toque repetido, cancelación y activación accesible del copo. En el salto central, Yuki bebé se sorprende y el adulto levanta los brazos. Las 128 muestras del conjunto proceden de la vista real dibujada fuera de pantalla en el teléfono.

![Toma de impulso, bajada, salto y aterrizaje](oneplus/trineo.png)
![Detalle del apoyo en la manta](oneplus/asiento.png)

### Deshielo

Se inyectaron lecturas de 25, 38 y 25 °C en la vista de prueba. El aumento interrumpió el descenso y bloqueó el siguiente uso del trineo. Al enfriarse, Yuki recuperó el chaleco y pudo iniciar otro recorrido. Se simuló la lectura sin calentar el dispositivo.

![Yuki derretido y recuperado en cada edad](oneplus/temperatura.png)

## Peso, Inicio, escritorio y evolución · Fases 4 y 5

El [conjunto](../../../app/src/main/assets/looks/yuki_guia/) ocupa **557.076 bytes** en diez archivos, un 30,0 % menos que los 795.642 de Aviador. Coincidieron las [huellas](huellas.json) al repetir el empaquetado. Se compararon byte a byte los veinte archivos de ambos trajes con los del APK.

El deshielo en cuidados reutiliza la misma imagen de movimiento que Inicio. Se comprobó su identidad en memoria y la secuencia 14 → 13 → 12 hasta los 960 ms. También se verificó la continuidad del vestuario durante la evolución, la igualdad de los retratos píxel a píxel y la máscara táctil de cada fotograma en el escritorio real al cambiar de conjunto.

![Cambio de Aviador a Guía en la ventana activa](oneplus/cambio.png)

### Contacto durante los cuidados

La [primera revisión](oneplus/revision-inicial.png) mostró la cuchara junto a la mejilla y una mano pequeña por encima del pompón. Solo un 27–31 % del ancho de las celdas de esos objetos contiene dibujo. Se ajustaron la escala y el punto de contacto para Guía, con el giro de la cuchara alrededor de la boca. También se adelantó la pelota hasta las manos en la postura C5 y se aplicó la trayectoria del lanzamiento durante el juego. La posición de salida cambia con la edad. Con movimiento reducido la pelota queda en las manos.

La prueba recorrió los seis cuidados en 21 instantes por edad con movimiento normal y reducido. Estos montajes muestran el motor con el encuadre de cada superficie. Hay [detalle de la revisión final](oneplus/revision-final.png), [secuencia del lanzamiento](oneplus/vuelo.png) y [alternativa de escritorio](oneplus/cuidados.png).

![Objetos en Inicio](oneplus/cuidados-home.png)
![Objetos en el encuadre de escritorio](oneplus/cuidados-overlay.png)

## Probador, compra y armario · Fases 6 y 7

La [compilación local](../../../tools/coleccion_02/stage.sh) usa Gradle 8.13 sin conexión con ViewPager2 1.1.0-beta02 solo en la copia. Pasaron [243 pruebas JVM de 47 clases](oneplus/jvm.csv). En el OnePlus NE2213 se usó la copia de 2.7.32-debug (67) terminada en `backupqacollection2`.

En el [primer recorrido](oneplus/primera-compra.txt) se compararon las dos edades en Calma, Saltar, Alegría y Derretir. La compra por 300 monedas dejó 37 de las 337 iniciales y se rechazó un segundo cobro. Tras actualizar la copia con los ajustes de cuidados, el [segundo recorrido](oneplus/tienda.txt) conservó la compra y el saldo. Cambiar de traje con ambos conjuntos en el armario mantuvo esas 37 monedas.

![Compra inicial en el probador](oneplus/compra.png)
![Alegría y deshielo en ambas edades](oneplus/fourth.png)
![Armario y superposición al actualizar](oneplus/armario.png)

## Memoria y estabilidad

La [sesión de continuidad](oneplus/continuidad.txt) duró 117,767 s en un único proceso, PID 19441. Completó cinco vueltas, 20 visitas y 80 muestras activas. En los cinco cierres quedaron cero vistas anteriores de Inicio o escritorio y cero KiB de movimiento anterior. El PSS tras cierre pasó de 140,82 a 141,58 MiB, una variación de +0,76 MiB.

| Superficie | Imágenes de movimiento, bebé / adulto | Pico PSS del proceso, bebé / adulto |
|---|---:|---:|
| Probador | 1,89 / 2,25 MiB | 157,11 / 157,18 MiB |
| Inicio | 1,89 / 2,25 MiB | 154,09 / 158,41 MiB |
| Escritorio | 1,89 / 2,25 MiB | 147,50 / 150,78 MiB |

La memoria gráfica del proceso llegó a 14,78 MiB en el probador y cayó a 2,47 MiB en la primera lectura posterior del escritorio. Estos datos se limitan al OnePlus y a recorridos breves. Quedan fuera la batería instrumentada completa y el uso durante varias horas.

[Primera serie](oneplus/primera.csv) · [Probador](oneplus/memory.csv) · [Memoria](oneplus/looks-soak.csv) · [CPU y tiempos](oneplus/looks-timing.csv) · [Inicio](oneplus/home.png) · [Ventana del escritorio real](oneplus/desktop.png)

## Repetición

La huella SHA-256 del APK temporal final fue `7023a8e81c18283d27a97d0570d428d607de597edcf52e429d0ea6e38772b0e2`. Se retiraron los dos paquetes temporales al finalizar. Para repetir desde la raíz con el OnePlus libre, usar el permiso de superposición únicamente en la copia de prueba.

```bash
node tools/coleccion_02/yuki.mjs
cmp build/coleccion-02/yuki_guia/huellas.json docs/companion/yuki-guia-de-montana/huellas.json
bash tools/coleccion_02/stage.sh
export ADB_SERVER_PORT=5217
bash tools/coleccion_02/oneplus.sh install
bash tools/coleccion_02/oneplus.sh yuki
# Activar Mostrar encima de otras aplicaciones para PixelPals Pruebas · Colección 2.
bash tools/coleccion_02/oneplus.sh shop YUKI look_yuki_guia
bash tools/coleccion_02/oneplus.sh soak YUKI look_yuki_guia 5 1000
bash tools/coleccion_02/oneplus.sh remove
```
