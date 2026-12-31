# Diablillo Estrella de Rock · Cuando crezca

[Prueba conjunta posterior de los 24 looks](../../monetizacion/personalizacion/coleccion-02/oneplus-24/README.md) · [Comparador del OnePlus](../../monetizacion/personalizacion/coleccion-02/oneplus-24/index.html)

[Visor de doce secuencias](index.html) · [Concepto](../../monetizacion/personalizacion/coleccion-02/laminas/09-diablillo-estrella-de-rock.png) · [Resultados en el OnePlus](oneplus/resumen.csv)

**300 monedas por las dos edades.** En Tienda → Extras → Looks, el probador permite comparar Original y Rock al flotar, volar, trepar y lanzar fuego. El conjunto Pirata sigue disponible por 250 monedas y conserva su compra por separado.

![Cazadora violeta en las dos edades](pareja.png)

## Arte, movimiento y cuidados · Fases 1 a 3

El bebé viste una cazadora corta con estrella dorada y botones. La del adulto incorpora una cremallera diagonal y dos rayos. Los puños y las solapas fucsias permiten seguir el giro del pecho. El conjunto está dibujado en cada pose.

Las [siete láminas de trabajo](fuentes/origen.json) incluyen las revisiones del aleteo, la cola y la postura de agarre. El [empaquetador](../../../tools/coleccion_02/diablillo.mjs) selecciona diez poses de movimiento y 24 de cuidados por edad. Estabiliza el centro del cuerpo cuando crece la llamarada y comprueba la opacidad bajo los [puntos de contacto](atlas.csv). Se recorrieron 100 pasos del visor en Chrome sin conexión, con comprobación del movimiento y del ancho de 360 px.

### La caja de sorpresas

En una cuadrícula de 192 unidades, el agarre de la manivela está en (165, 117) para el bebé y en (158, 101) para el adulto. El antebrazo gira mientras la base del ala se mantiene en su sitio. El bebé alcanza la estrella con el puño y el adulto con el extremo de la llama. La [prueba de la caja](oneplus/mobiliario.txt) recorrió cuatro disposiciones en las dos edades con el conjunto y con el original, y guardó 128 muestras del traje. Se dibujó la vista de Inicio fuera de pantalla en el teléfono.

![Agarre y contacto con la estrella en las dos edades](oneplus/contactos.png)
[Ver la secuencia completa](oneplus/caja.png)

### Descanso

La cazadora conserva las alas plegadas dibujadas al tumbarse. La secuencia de cuidado dura cinco segundos. Usa las poses 16 a 19 y vuelve a la 15 al despertar. Con movimiento reducido se comprobó la pose 19 a mitad del descanso y la 15 al final. Para el descanso prolongado se carga solo la franja de cuatro poses, de 400 KiB en bebé y 576 KiB en adulto. El siguiente montaje iguala el encuadre para comparar las posturas.

![De pie, bajando y dormido](oneplus/descanso.png)

## Peso, Inicio, escritorio y evolución · Fases 4 y 5

El [conjunto](../../../app/src/main/assets/looks/diablillo_rock/) pesa **494.268 bytes** en diez archivos, un 27,0 % menos que los 677.332 de Pirata. Al repetir el empaquetado coincidieron las [huellas](huellas.json). Los veinte archivos de ambos trajes se compararon con los del APK.

El escritorio selecciona el atlas por conjunto y edad. La prueba alternó Pirata y Estrella de Rock con la ventana activa, verificó la máscara táctil de cada fotograma en ambos sentidos y comprobó el retrato de valoración. La evolución conservó el conjunto equipado y las dos imágenes coincidieron píxel a píxel con sus retratos.

![Cambio de vestuario de Diablillo](oneplus/cambio.png)

La prueba de dibujo revisó los seis cuidados en 21 instantes por edad con movimiento normal y reducido. Se usaron franjas del atlas por acción. Estos montajes muestran el motor de cuidados con los objetos y el encuadre de cada superficie. Hay [detalle de alimentación](oneplus/comida.png) y [alternativa de escritorio](oneplus/cuidados.png).

![Objetos en Inicio](oneplus/cuidados-home.png)
![Objetos en el encuadre del escritorio](oneplus/cuidados-overlay.png)

## Probador, compra y armario · Fases 6 y 7

La [compilación local](../../../tools/coleccion_02/stage.sh) usa Gradle 8.13 sin conexión con ViewPager2 1.1.0-beta02 solo en la copia. Pasaron [220 pruebas JVM de 42 clases](oneplus/jvm.csv). En el OnePlus NE2213 se usó la copia de 2.7.32-debug (67) terminada en `backupqacollection2`.

El primer recorrido guardó la confirmación de 300 monedas, el desbloqueo y el equipamiento. Durante las comprobaciones posteriores se [interrumpió al desconectar UiAutomation](oneplus/interrupciones.txt) con una excepción DeadObjectException en el proceso de instrumentación. Ese intento queda fuera de las mediciones finales. El [segundo recorrido](oneplus/tienda.txt) recuperó la compra con 37 de las 337 monedas de prueba, rechazó una compra duplicada y completó la evolución y los cambios de conjunto en ambas edades.

![Catálogo inicial, confirmación y equipamiento](oneplus/compra.png)
![Trepar y preparar el fuego en el probador](oneplus/fourth.png)
![Armario después de reabrir y superposición de ambas edades](oneplus/armario.png)

## Memoria y estabilidad

La [sesión de continuidad](oneplus/continuidad.txt) duró 117,081 s en un único proceso, PID 13722. Completó cinco vueltas, 20 visitas y 80 muestras activas. En los cinco cierres quedaron cero vistas anteriores de Inicio o escritorio y cero KiB de movimiento anterior. El PSS tras cierre pasó de 141,25 a 142,27 MiB, una variación de +1,02 MiB.

| Superficie | Imágenes de movimiento, bebé / adulto | Pico PSS del proceso, bebé / adulto |
|---|---:|---:|
| Probador | 1,18 / 1,41 MiB | 146,27 / 146,53 MiB |
| Inicio | 1,18 / 1,41 MiB | 156,33 / 153,21 MiB |
| Escritorio | 1,18 / 1,41 MiB | 154,12 / 148,50 MiB |

La memoria gráfica del proceso llegó a 8,29 MiB en el probador y cayó a 2,45 MiB en la primera lectura posterior del escritorio. Estos datos se limitan al OnePlus y a recorridos breves. Quedan fuera la batería instrumentada completa y el uso durante varias horas.

[Probador](oneplus/memory.csv) · [Memoria](oneplus/looks-soak.csv) · [CPU y tiempos](oneplus/looks-timing.csv) · [Inicio](oneplus/home.png) · [Ventana del escritorio real](oneplus/desktop.png)

## Repetición

La huella SHA-256 del APK temporal fue `07497136df22eb6f292223c5aaff6644b5aeaf70d7d41c2abcbe7fb1d71ca33d`. Se retiraron los dos paquetes temporales al finalizar. Para repetir desde la raíz con el OnePlus libre, usar el permiso de superposición únicamente en la copia de prueba.

```bash
node tools/coleccion_02/diablillo.mjs
cmp build/coleccion-02/diablillo_rock/huellas.json docs/companion/diablillo-estrella-de-rock/huellas.json
bash tools/coleccion_02/stage.sh
export ADB_SERVER_PORT=5217
bash tools/coleccion_02/oneplus.sh install
bash tools/coleccion_02/oneplus.sh diablillo
# Activar Mostrar encima de otras aplicaciones para PixelPals Pruebas · Colección 2.
bash tools/coleccion_02/oneplus.sh shop DIABLILLO look_diablillo_rock
bash tools/coleccion_02/oneplus.sh soak DIABLILLO look_diablillo_rock 5 1000
bash tools/coleccion_02/oneplus.sh remove
```
