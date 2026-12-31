# Menta Bailarina de Seda · Cuando crezca

[Prueba conjunta posterior de los 24 looks](../../monetizacion/personalizacion/coleccion-02/oneplus-24/README.md) · [Comparador del OnePlus](../../monetizacion/personalizacion/coleccion-02/oneplus-24/index.html)

[Visor de doce secuencias](index.html) · [Concepto](../../monetizacion/personalizacion/coleccion-02/laminas/11-menta-bailarina-de-seda.png) · [Resultados en el OnePlus](oneplus/resumen.csv)

**320 monedas por ambas edades.** En Tienda → Extras → Looks se puede comparar Original con Seda. El conjunto Princesa sigue disponible por separado a 250 monedas.

![Las dos edades de Menta Bailarina de Seda](pareja.png)

## Arte, movimiento y cuidados · Fases 1 a 3

La bebé lleva una cinta coral alrededor del cuerpo. La adulta luce dos bandas que siguen las curvas de las escamas, con hojas bordadas en oro. El cuello de volantes se cierra con una gema verde. El vestuario está dibujado en cada pose para que ninguna punta de tela sobresalga como una pata.

Se usaron siete de las [diez láminas](fuentes/origen.json). Se corrigieron la transparencia entre la cara y el extremo de la cola, las inclinaciones del balanceo, el número de cintas y la posición del cuello al descender. Cada edad tiene 16 poses de movimiento y 24 de cuidados. El [empaquetador](../../../tools/coleccion_02/menta.mjs) mantiene el suelo de cada ciclo y comprueba los márgenes de los WebP y la opacidad bajo los [puntos de contacto](atlas.csv). Las pruebas del visor recorrieron 86 pasos entre las dos edades en Chrome sin conexión y comprobaron el ancho de 360 px.

### La piedra y la mariposa

Se calibraron los puntos de la nariz y de la cola en la pose enrollada. La malla de movimiento conserva la rigidez de la cara hasta la mandíbula y separa el extremo de la cola de la mejilla de la bebé. La [prueba de la piedra](oneplus/mobiliario.txt) recorrió cuatro distribuciones de muebles con ambas edades y con y sin traje. Verificó la espera sin respuesta, la activación por accesibilidad y por toque, la cancelación y el rechazo de los toques repetidos. Se extrajeron 128 muestras del conjunto en la vista real dibujada fuera de pantalla en el OnePlus.

![Menta espera la respuesta en la piedra](oneplus/piedra.png)
![La bebé recibe la mariposa en la cola y ambas edades en la nariz](oneplus/contactos.png)

## Peso, Inicio, escritorio y evolución · Fases 4 y 5

El [conjunto](../../../app/src/main/assets/looks/menta_bailarina/) ocupa **546.381 bytes** en diez archivos, un 14,1 % menos que los 635.756 de Princesa. Al repetir el empaquetado coincidieron las [huellas](huellas.json). Los veinte archivos de ambos conjuntos coinciden byte a byte con los del APK.

El escritorio usa la pose de ojos cerrados para el sueño. Al terminar el descanso en los cuidados se conserva el tamaño de la cabeza mientras Menta se acurruca. Se comprobaron los retratos píxel a píxel, la continuidad al crecer y la máscara táctil de los fotogramas del escritorio tras cambiar de vestuario.

![Cambio de Princesa a Seda en la ventana activa](oneplus/cambio.png)

### Contacto durante los cuidados

Se adaptó la escala de la mano, la esponja y la cuchara al área visible de cada objeto. El borde del cuenco queda bajo la lengua y la cuchara gira alrededor de la boca. Se recorrieron 21 instantes por cuidado y edad con movimiento normal y reducido. Las capturas muestran el motor con cada encuadre. También se revisaron [comida y medicina en tres instantes](oneplus/detalle.png) y la [alternativa de escritorio](oneplus/cuidados.png).

![Objetos en Inicio](oneplus/cuidados-home.png)
![Objetos en el encuadre de escritorio](oneplus/cuidados-overlay.png)

## Probador, compra y armario · Fases 6 y 7

La [compilación local](../../../tools/coleccion_02/stage.sh) usa Gradle 8.13 sin conexión y ViewPager2 1.1.0-beta02 solo en la copia. Pasaron [245 pruebas JVM de 48 clases](oneplus/jvm.csv). En el OnePlus NE2213 se usó la copia temporal de 2.7.32-debug (67) terminada en `backupqacollection2`.

El [recorrido de tienda](oneplus/tienda.txt) comparó Calma, Derecha, Izquierda y Deslizar en las dos edades. La compra redujo el saldo de prueba de 357 a 37 monedas. Se rechazó el segundo cobro y los cambios de conjunto conservaron las dos compras y esas 37 monedas.

![Catálogo, probador y confirmación](oneplus/compra.png)
![Desplazamientos en el probador](oneplus/fourth.png)
![Armario y superposición](oneplus/armario.png)

## Memoria y estabilidad

La [sesión de continuidad](oneplus/continuidad.txt) duró 117,327 s en un único proceso, PID 25398. Completó cinco vueltas, 20 visitas y 80 muestras activas. En los cinco cierres quedaron cero vistas anteriores de Inicio o escritorio y cero KiB de movimiento anterior. El PSS tras cierre pasó de 141,05 a 140,61 MiB, una variación de −0,44 MiB.

| Superficie | Imágenes de movimiento, bebé / adulta | Pico PSS del proceso, bebé / adulta |
|---|---:|---:|
| Probador | 1,89 / 2,25 MiB | 157,16 / 157,55 MiB |
| Inicio | 1,89 / 2,25 MiB | 154,62 / 158,27 MiB |
| Escritorio | 1,89 / 2,25 MiB | 147,62 / 150,34 MiB |

La memoria gráfica del proceso llegó a 14,86 MiB en el probador y cayó a 2,29 MiB en la primera lectura posterior del escritorio. Estos datos se limitan al OnePlus y a recorridos breves. Quedan fuera la batería instrumentada completa y el uso durante varias horas.

[Probador](oneplus/memory.csv) · [Memoria](oneplus/looks-soak.csv) · [CPU y tiempos](oneplus/looks-timing.csv) · [Inicio](oneplus/home.png) · [Ventana del escritorio real](oneplus/desktop.png)

## Repetición

La huella SHA-256 del APK temporal final fue `63f77fd1dd807e172ea53b35c885c134b78e61c7452e5228dd92ff4f480a8543`. Se retiraron los dos paquetes temporales al finalizar. Para repetir desde la raíz con el OnePlus libre, usar el permiso de superposición únicamente en la copia de prueba.

```bash
node tools/coleccion_02/menta.mjs
cmp build/coleccion-02/menta_bailarina/huellas.json docs/companion/menta-bailarina-de-seda/huellas.json
bash tools/coleccion_02/stage.sh
export ADB_SERVER_PORT=5217
bash tools/coleccion_02/oneplus.sh install
bash tools/coleccion_02/oneplus.sh menta
# Activar Mostrar encima de otras aplicaciones para PixelPals Pruebas · Colección 2.
bash tools/coleccion_02/oneplus.sh shop MENTA look_menta_bailarina
bash tools/coleccion_02/oneplus.sh soak MENTA look_menta_bailarina 5 1000
bash tools/coleccion_02/oneplus.sh remove
```
