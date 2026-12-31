# Patito de Lluvia · Cuando crezca

[Prueba conjunta posterior de los 24 looks](../../monetizacion/personalizacion/coleccion-02/oneplus-24/README.md) · [Comparador del OnePlus](../../monetizacion/personalizacion/coleccion-02/oneplus-24/index.html)

[Probar las diez secuencias](index.html) · [Diseño de referencia](../../monetizacion/personalizacion/coleccion-02/laminas/06-patito-de-lluvia.png) · [Mediciones](oneplus/resumen.csv)

**Una compra de 260 monedas cubre las dos edades.** En Tienda → Extras → Looks se pueden comparar Original y De Lluvia, elegir la edad y probar las poses de pie, marcha, vuelo y nado. Marinero sigue disponible en el armario de quien ya lo compró.

![Las dos edades en la primera zancada](pareja.png)

## Arte y animación · Fases 1 a 3

- El impermeable lima del bebé lleva un botón redondo. El del adulto tiene dos trabillas doradas, bolsillo y abertura lateral. La capucha con forro de cuadros se pliega sobre el cuello. Las alas salen por encima de la prenda. El conjunto va dibujado en cada pose.
- Cada edad tiene 16 celdas de movimiento, 24 de cuidados y un retrato para la evolución. Se conservaron las dimensiones y los tiempos de Marinero. En las seis zancadas, la silueta del bebé mide 164 px dentro de la celda de 192 px. La del adulto mide 163 px en 224 px. En pantalla, al bebé se le aplican los factores de crecimiento y ajuste del dibujo. El [visor local](index.html) aplica la misma relación. Chrome sin conexión comprobó 104 pasos entre las dos edades, cambios visibles de fotograma en las diez secuencias y un ancho de 360 px sin desbordamiento.
- El [empaquetador](../../../tools/coleccion_02/patito.mjs) mide las ocho líneas de agua en los WebP y verifica los bordes de las celdas. El probador y el estanque emplean las mismas alturas. El [registro por pose](atlas.csv) incluye la procedencia y los puntos de contacto del pico, la cabeza y el cuerpo.
- La primera prueba mostró al adulto levantando la cabeza antes del picoteo. La [sexta lámina](fuentes/origen.json) reemplaza C1 de adulto. Los granos se consumen al terminar ese gesto. Se movió la cuchara hacia la punta del pico y su tamaño pasó del 30 al 20 % del ancho de referencia para este conjunto.

![Picoteo y medicina de las dos edades en Inicio](oneplus/contactos-inicio.png)
![Picoteo y medicina en el encuadre del escritorio](oneplus/contactos.png)

## Peso e integración · Fases 4 y 5

El [conjunto](../../../app/src/main/assets/looks/patito_de_lluvia/) aporta **588.506 bytes** frente a los 1.013.961 de Marinero, un 42 % menos. El [empaquetador compartido](../../../tools/coleccion_02/banks.mjs) reprodujo los diez archivos, incluidos los cuatro JSON. Se contrastaron byte a byte con los del APK y se guardaron sus [huellas](huellas.json).

Inicio y escritorio seleccionan el atlas por producto y edad. Cada prenda tiene su propia caché de movimiento. El descanso y los seis cuidados leen las filas necesarias. La prueba comprueba que la franja cargada sea más pequeña que el atlas completo. Se verificaron los retratos de ambas edades durante la evolución, el retrato de valoración y las máscaras de toque de las 16 celdas al alternar las prendas.

## Tienda y validación · Fases 6 y 7

Se usó el OnePlus NE2213 con una copia aislada de 2.7.32-debug (67) terminada en `backupqacollection2`. La [compilación local](../../../tools/coleccion_02/stage.sh) usa Gradle 8.13 sin conexión y fija ViewPager2 1.1.0-beta02 solo en la copia. Pasaron [204 pruebas JVM seleccionadas de 37 clases](oneplus/jvm.csv). La batería instrumentada completa queda fuera de esta comprobación.

- La [primera compra](oneplus/primera-compra.txt) dejó 37 de las 297 monedas de prueba. Tras actualizar los APK con los cambios de cuidados se repitió [el recorrido](oneplus/tienda.txt) con la compra ya guardada. Se alternaron las edades y la apariencia original. Se comprobó que la compra repetida devolviera `AlreadyOwned`, que la evolución mantuviera la prenda y que alternar Marinero → De Lluvia en las ventanas reales del lanzador no cobrase monedas.
- La [prueba del estanque](oneplus/mobiliario.txt) generó 128 capturas con el impermeable en las dos edades, con cero, uno, dos y seis muebles. Comprobó también la apariencia original. Incluyó inmersión, burbuja, salto, espera sin respuesta y vuelta a tierra.
- Se revisaron muestras de la tienda abierta, de la superposición real y de las escenas de estanque y cuidados dibujadas fuera de pantalla en el teléfono. Las imágenes de escritorio muestran solo la ventana de la mascota para preservar la privacidad. El render de cuidados se ejercitó con movimiento normal y reducido.

![Compra inicial](oneplus/compra.png)
![Vuelo y nado](oneplus/swim.png)
![Cambio de prenda en el escritorio](oneplus/cambio.png)
![Entrada al agua](oneplus/estanque.png)
![Inmersión y salto de noche](oneplus/noche.png)
![Vuelta a tierra con seis muebles](oneplus/salto.png)
![Burbuja sin respuesta](oneplus/sin-respuesta.png)
![Los seis cuidados en cada etapa](oneplus/cuidados.png)

## Memoria y estabilidad

En dos intentos parciales Android registró una [excepción del proceso instrumentado](oneplus/interrupciones.txt) al desconectar UiAutomation. En ambos aparece `DeadObjectException`. Las series se interrumpieron durante las vueltas cuarta y tercera respectivamente. Se desconoce la causa inicial de la desconexión. Se excluyeron ambos intentos del resumen.

La [repetición completa](oneplus/continuidad.txt) duró 117,827 s en un único proceso, PID 23379. Se registraron 20 visitas, 80 muestras activas y cinco cierres. En cada cierre, las referencias observadas a las vistas anteriores y los KiB de movimiento anterior se redujeron a cero. El PSS tras cierre osciló entre 136,51 y 137,61 MiB. El último quedó 0,37 MiB por encima del primero.

| Superficie | Imágenes de movimiento, bebé / adulto | Pico PSS del proceso, bebé / adulto |
|---|---:|---:|
| Probador | 2,25 / 3,06 MiB | 157,81 / 157,85 MiB |
| Inicio | 2,25 / 3,06 MiB | 150,85 / 152,17 MiB |
| Escritorio | 2,25 / 3,06 MiB | 144,80 / 151,21 MiB |

En el recorrido de tienda, la memoria gráfica del proceso subió hasta 15,88 MiB después de alternar edades y estilos. En la primera medición posterior de escritorio bajó a 2,26 MiB. El pico es transitorio en el recorrido medido. Las sesiones de varias horas en el probador quedan fuera de esta prueba.

[Probador](oneplus/memory.csv) · [Memoria](oneplus/looks-soak.csv) · [CPU y tiempos de dibujo](oneplus/looks-timing.csv) · [Inicio](oneplus/home.png) · [Escritorio](oneplus/desktop.png)

## Repetición

La huella SHA-256 del APK temporal fue `f233118fcc0a6796824e1f292a9aa9b3f6386ff8f67ddbcf67338b2fb3ae901f`. Se retiraron los dos paquetes temporales tras la prueba. Para repetirla desde la raíz con el OnePlus libre, usar el permiso de superposición únicamente en la copia de prueba.

```bash
node tools/coleccion_02/patito.mjs
cmp build/coleccion-02/patito_de_lluvia/huellas.json docs/companion/patito-de-lluvia/huellas.json
bash tools/coleccion_02/stage.sh
export ADB_SERVER_PORT=5217
bash tools/coleccion_02/oneplus.sh install
bash tools/coleccion_02/oneplus.sh patito
# Tras habilitar la superposición en la copia temporal
bash tools/coleccion_02/oneplus.sh shop PATITO look_patito_de_lluvia
bash tools/coleccion_02/oneplus.sh soak PATITO look_patito_de_lluvia 5 1000
bash tools/coleccion_02/oneplus.sh remove
```

Pasar las carpetas de los dos recorridos a `node tools/coleccion_02/summary.mjs "$SHOP" "$SOAK" PATITO RAINCOAT`. Para actualizar los WebP en los recursos de la app, usar `node tools/coleccion_02/patito.mjs --app` y contrastar las líneas de agua del informe con las de PatitoRain.
