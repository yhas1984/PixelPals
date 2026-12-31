# Tela Relojera · Cuando crezca

[Prueba conjunta posterior de los 24 looks](../../monetizacion/personalizacion/coleccion-02/oneplus-24/README.md) · [Comparador del OnePlus](../../monetizacion/personalizacion/coleccion-02/oneplus-24/index.html)

[Visor de dieciséis secuencias](index.html) · [Concepto](../../monetizacion/personalizacion/coleccion-02/laminas/12-tela-relojera.png) · [Resultados en el OnePlus](oneplus/resumen.csv)

**330 monedas por ambas edades.** En Tienda → Extras → Looks se puede comparar Original con Relojera. El conjunto Costurera se mantiene a 250 monedas.

![Las dos edades de Tela Relojera](pareja.png)

## Arte, movimiento y cuidados · Fases 1 a 3

La bebé lleva un peto cobrizo con un único engranaje. La adulta añade una esfera marfil con agujas y dos engranajes más pequeños. En la telaraña, Relojera teje el corazón en hilo de oro con una piedra ámbar. Costurera conserva el hilo turquesa y Tela original, el rosa.

Los [dibujos de origen](fuentes/origen.json) contienen doce expresiones por edad y los dos petos. El [modelo de animación](../../../tools/coleccion_02/tela-rig.mjs) calcula la curva, el apoyo, el volumen y la profundidad de cada una de las ocho patas. Combina las piezas a triple resolución antes de codificar la pose completa. El teléfono solo carga los fotogramas terminados.

En la primera marcha dos puntas se superponían al levantar una pata. Se revisó la separación lateral en vuelo y al acurrucarse. El [empaquetador](../../../tools/coleccion_02/tela.mjs) controla que las ocho puntas sigan dentro de la silueta y que la distancia entre centros sea superior al 80 % de la suma de sus radios. También comprueba el apoyo de las poses verticales, la transparencia de los bordes y los [puntos de contacto](atlas.csv). Se recorrieron 144 pasos del visor en Chrome sin conexión y se revisó el ancho de 360 px.

### Telaraña y descanso

Las [seis pruebas](oneplus/mobiliario.txt) recorrieron el telar con ambas edades y cuatro distribuciones de muebles, con el conjunto y con el original. Cubrieron respuesta al toque, accesibilidad, espera, caza durante el tejido, sueño, interrupción y despertar. En el teléfono se tomaron 128 muestras del conjunto usando la vista de Inicio fuera de pantalla. La bebé rebota dos veces y la adulta gira en el aire. En el sueño de la adulta, Inicio y escritorio mantienen la misma pose al interrumpir el horario.

![Tejido, corazón, rebote y giro](oneplus/telar.png)
![Línea de apoyo en la transición al sueño de la adulta](oneplus/sueno.png)

## Peso, Inicio, escritorio y evolución · Fases 4 y 5

El [conjunto](../../../app/src/main/assets/looks/tela_relojera/) ocupa **938.665 bytes** en diez archivos, un 22,4 % menos que los 1.208.977 de Costurera. Hay 40 poses de movimiento de bebé y 43 de adulta, además de 24 poses de cuidados para cada edad. Se repitió la generación y coincidieron las [huellas](huellas.json). Se verificaron los veinte archivos de ambos conjuntos en el APK.

Los ocho pasos de Relojera se dibujan en una única dirección con la misma escala. Inicio y escritorio omiten las correcciones de escala y giro que requieren los dibujos anteriores. La orientación del desplazamiento la decide la app. Se comprobaron los retratos píxel a píxel, la continuidad al crecer y la máscara táctil de los fotogramas de escritorio tras cambiar de traje.

![Cambio de Costurera a Relojera](oneplus/cambio.png)

### Contacto durante los cuidados

Al principio [la hamaca quedaba por debajo de las patas](oneplus/hamaca-inicial.png). Se midió la posición del cojín y se ajustó la altura de la hamaca original solo para Relojera. Se comprobó el apoyo en [Inicio](oneplus/hamaca.png) y con el [encuadre del escritorio](oneplus/hamaca-escritorio.png). La esponja, la mano y la cuchara tienen en cuenta el área visible de sus imágenes. Se recorrieron 21 instantes por cuidado y edad con movimiento normal y reducido. Se revisaron [comida y medicina](oneplus/detalle.png), [carrete, caricia y baño](oneplus/interacciones.png) y la [alternativa de escritorio](oneplus/cuidados.png).

![Objetos en Inicio](oneplus/cuidados-home.png)
![Objetos en el encuadre de escritorio](oneplus/cuidados-overlay.png)

## Probador, compra y armario · Fases 6 y 7

La [compilación local](../../../tools/coleccion_02/stage.sh) usa Gradle 8.13 sin conexión y ViewPager2 1.1.0-beta02 solo en la copia. Pasaron [257 pruebas JVM de 52 clases](oneplus/jvm.csv). En el OnePlus NE2213 se usó la copia temporal de 2.7.32-debug (67) terminada en `backupqacollection2`.

El [primer recorrido](oneplus/primera-compra.txt) comparó Calma, Marcha, Colgar y Dormir. La compra redujo el saldo de prueba de 367 a 37 monedas, con rechazo del segundo cobro. Al actualizar la copia se conservaron ambos conjuntos y el saldo. El script local cambió durante la extracción de la segunda serie y terminó con un error tras pasar la prueba del teléfono. Se repitió [todo el recorrido](oneplus/tienda.txt) antes de registrar las medidas finales.

![Catálogo, probador y confirmación](oneplus/compra.png)
![Suspensión y sueño en el probador](oneplus/fourth.png)
![Armario y superposición](oneplus/armario.png)

## Memoria y estabilidad

La [sesión de continuidad](oneplus/continuidad.txt) duró 117,811 s en un único proceso, PID 31363. Completó cinco vueltas, 20 visitas y 80 muestras activas. En los cinco cierres quedaron cero vistas anteriores de Inicio o escritorio y cero KiB de movimiento anterior. El PSS tras cierre pasó de 138,46 a 139,40 MiB, una variación de +0,95 MiB.

| Superficie | Imágenes de movimiento, bebé / adulta | Pico PSS del proceso, bebé / adulta |
|---|---:|---:|
| Probador | 3,91 / 4,69 MiB | 167,84 / 168,81 MiB |
| Inicio | 3,91 / 4,69 MiB | 157,55 / 165,99 MiB |
| Escritorio | 3,91 / 4,69 MiB | 150,63 / 156,97 MiB |

La memoria gráfica del proceso llegó a 23,39 MiB en el probador y cayó a 1,98 MiB en la primera lectura posterior del escritorio. Estos datos se limitan al OnePlus y a recorridos breves. Quedan fuera la batería instrumentada completa y las sesiones de varias horas.

[Primera serie](oneplus/primera.csv) · [Probador](oneplus/memory.csv) · [Memoria](oneplus/looks-soak.csv) · [CPU y tiempos](oneplus/looks-timing.csv) · [Inicio](oneplus/home.png) · [Ventana del escritorio real](oneplus/desktop.png)

## Repetición

La huella SHA-256 del APK temporal final fue `085905127dcf180b96e9f9a441bc39b870f0e1440a551af9545bb3b609a64280`. Se retiraron los dos paquetes temporales al finalizar. Para repetir desde la raíz con el OnePlus libre, usar el permiso de superposición únicamente en la copia de prueba.

```bash
node tools/coleccion_02/tela.mjs
cmp build/coleccion-02/tela_relojera/huellas.json docs/companion/tela-relojera/huellas.json
bash tools/coleccion_02/stage.sh
export ADB_SERVER_PORT=5217
bash tools/coleccion_02/oneplus.sh install
bash tools/coleccion_02/oneplus.sh tela
# Activar Mostrar encima de otras aplicaciones para PixelPals Pruebas · Colección 2.
bash tools/coleccion_02/oneplus.sh shop TELA look_tela_relojera
bash tools/coleccion_02/oneplus.sh soak TELA look_tela_relojera 5 1000
bash tools/coleccion_02/oneplus.sh remove
```
