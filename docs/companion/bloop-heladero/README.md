# Bloop Heladero · Cuando crezca

[Prueba conjunta posterior de los 24 looks](../../monetizacion/personalizacion/coleccion-02/oneplus-24/README.md) · [Comparador del OnePlus](../../monetizacion/personalizacion/coleccion-02/oneplus-24/index.html)

[Probar las doce secuencias](index.html) · [Diseño de referencia](../../monetizacion/personalizacion/coleccion-02/laminas/07-bloop-heladero.png) · [Mediciones](oneplus/resumen.csv)

**270 monedas por las dos edades.** En Tienda → Extras → Looks se pueden comparar Original y Heladero, cambiar de edad y probar flotación, cariño, magia y descanso. Ilusionista conserva su precio y su compra independiente.

![Flotación de Bloop bebé y adulto](pareja.png)

## Arte y animación · Fases 1 a 3

- El bebé lleva gorro de rayas con pompón de frambuesa y chaquetilla de dos botones. Al crecer aparecen la pajarita de menta, el cuello de barquillo y los cuatro botones. La chaqueta deja ver las tres puntas del adulto. La insignia de helado queda en el lado derecho de la imagen frontal.
- Las [cinco láminas](fuentes/origen.json) cubren 12 poses de movimiento y 24 de cuidados en cada etapa. Se quitó el velo semitransparente de la segunda lámina ajustando el umbral del canal alfa al 70 % para esa fuente. El [empaquetador](../../../tools/coleccion_02/bloop.mjs) comprueba los bordes tras comprimir, mantiene la altura de flotación y genera dos retratos de 384 px a partir de M0. Se revisó el resultado sobre fondo oscuro.
- El [registro por pose](atlas.csv) incluye la posición de los ojos en M0–M6 para entrar en el farol sin cambiar de centro al girar y los puntos de contacto de los cuidados. El visor usa los WebP de la app, muestra los gestos en el sitio y permite avanzar por fotogramas. En Chrome sin conexión se verificaron los 116 pasos entre las dos edades y el cambio visual al avanzar en cada clip. La página cabe en 360 px de ancho.

## Peso e integración · Fases 4 y 5

El [conjunto](../../../app/src/main/assets/looks/bloop_heladero/) aporta **389.165 bytes** frente a los 653.486 de Ilusionista, un 40,4 % menos. Los diez archivos se reprodujeron y se contrastaron byte a byte con los del APK. Se incluyen sus [huellas SHA-256](huellas.json).

Inicio y escritorio comparten la imagen de movimiento cuando está disponible. Si el escritorio arranca en frío puede pedir una versión reducida. La clave de máscara táctil incluye la ruta del producto y el tamaño. En [24 fotogramas comprobados](oneplus/switch.csv) los 41.395 puntos opacos muestreados dieron positivo y las esquinas transparentes se rechazaron. En el acto de desaparición, ambas edades llegaron a un fotograma completamente transparente. El tercer espacio de cada fila en la siguiente imagen corresponde a ese instante.

![Asomarse, desaparecer y volver](oneplus/travesura.png)
![Evolución con el uniforme](oneplus/evolucion.png)

La [prueba del panel](oneplus/panel.csv) comprobó que, al permanecer oculto, no iniciaba la carga. Al abrirlo para las seis acciones, la hoja completa de Inicio ocupó 2.457.600 bytes en bebé y 4.153.344 en adulto. Al cerrarlo se soltó la referencia. En el escritorio se verificó la carga de franjas de cuidados por acción. La primera pasada visual llevó a reducir la cuchara y acercar la burbuja a la mano en el dibujo de reserva. Se revisaron también los utensilios 3D de la app con el mismo conjunto.

![Utensilios de Inicio](oneplus/cuidados-home.png)
![Cuidados con el encuadre del escritorio](oneplus/cuidados-overlay.png)
![Alternativa cuando los objetos 3D aún no están disponibles](oneplus/cuidados.png)

## Tienda y validación · Fases 6 y 7

Se usó el OnePlus NE2213 con una copia aislada de 2.7.32-debug (67) terminada en `backupqacollection2`. La [compilación local](../../../tools/coleccion_02/stage.sh) usa Gradle 8.13 sin conexión y fija ViewPager2 1.1.0-beta02 solo en la copia. Pasaron [206 pruebas JVM seleccionadas de 38 clases](oneplus/jvm.csv). Queda fuera de esta medición la batería instrumentada completa.

- Las [cuatro pruebas específicas](oneplus/mobiliario.txt) cubrieron farol, panel oculto, [evolución](oneplus/growth.csv) y alternancia con el original. El farol se ejercitó con cero, uno, dos y seis muebles, con y sin uniforme y en las dos edades. Se obtuvieron 128 capturas del uniforme. Se revisaron muestras de inmersión, respuesta a la invitación, accesibilidad y retirada sin respuesta.
- La [primera compra](oneplus/primera-compra.txt) consumió 270 de las 307 monedas de prueba. Tras actualizar el APK se repitió [la tienda](oneplus/tienda.txt) con la compra ya guardada. Se comprobó el resultado `AlreadyOwned`, la continuidad de la prenda al crecer, los retratos y el cambio en vivo Heladero → Ilusionista → Heladero sin gasto adicional en ambas edades.
- Las capturas de la tienda abierta y de la ventana real del escritorio se limitan a la app. Las escenas del farol, las travesuras, los cuidados y la evolución se dibujaron en vistas de prueba en el teléfono.

![Compra inicial](oneplus/compra.png)
![Magia y sueño](oneplus/sleep.png)
![Cambio entre los dos looks](oneplus/cambio.png)
![Bloop en el farol](oneplus/farol.png)
![Respuesta de Bloop](oneplus/juego.png)
![Retirada al no responder](oneplus/espera.png)

## Memoria y estabilidad

Al repetir la tienda con los ajustes de cuidados, un intento intermedio terminó con [DeadObjectException al desconectar UiAutomation](oneplus/interrupciones.txt) en el proceso instrumentado. Se desconoce la causa de esa desconexión. Se descartó el intento incompleto y se repitió la prueba entera. Se conserva la [primera muestra del contacto de la cuchara y la burbuja](oneplus/contactos.png) para comparar con las capturas posteriores.

La [prueba de continuidad](oneplus/continuidad.txt) duró 117,228 s en un único proceso, PID 30006. En cinco vueltas hubo 20 visitas, 80 muestras activas y cinco cierres. En cada cierre, las referencias observadas a las vistas anteriores y los KiB de movimiento anterior se redujeron a cero. El PSS tras cierre osciló entre 141,42 y 142,84 MiB. El último quedó 0,72 MiB por debajo del primero.

| Superficie | Imágenes de movimiento, bebé / adulto | Pico PSS del proceso, bebé / adulto |
|---|---:|---:|
| Probador | 1,42 / 1,69 MiB | 146,02 / 146,44 MiB |
| Inicio | 1,42 / 1,69 MiB | 153,99 / 152,32 MiB |
| Escritorio | 1,42 / 1,69 MiB | 150,16 / 148,29 MiB |

La memoria gráfica del proceso subió hasta 8,23 MiB en el probador y bajó a 1,97 MiB en la primera medición posterior de escritorio. Las cifras cubren este dispositivo y una sesión corta. La estabilidad durante varias horas queda fuera de esta prueba.

[Probador](oneplus/memory.csv) · [Memoria](oneplus/looks-soak.csv) · [CPU y tiempos de dibujo](oneplus/looks-timing.csv) · [Inicio](oneplus/home.png) · [Escritorio](oneplus/desktop.png)

## Repetición

La huella SHA-256 del APK temporal final fue `7abe2c6618cabb59cc48fcd3b4864ed31607342d46c3a1d68e610ebd7eb51ef5`. Se retiraron los dos paquetes temporales después de la prueba. Para repetirla desde la raíz con el OnePlus libre, usar el permiso de superposición únicamente en la copia de prueba.

```bash
node tools/coleccion_02/bloop.mjs
cmp build/coleccion-02/bloop_heladero/huellas.json docs/companion/bloop-heladero/huellas.json
bash tools/coleccion_02/stage.sh
export ADB_SERVER_PORT=5217
bash tools/coleccion_02/oneplus.sh install
bash tools/coleccion_02/oneplus.sh bloop
# Tras habilitar el permiso de superposición de la copia
bash tools/coleccion_02/oneplus.sh shop BLOOP look_bloop_heladero
bash tools/coleccion_02/oneplus.sh soak BLOOP look_bloop_heladero 5 1000
bash tools/coleccion_02/oneplus.sh remove
```

Pasar las carpetas de los dos recorridos a `node tools/coleccion_02/summary.mjs "$SHOP" "$SOAK" BLOOP ICE_CREAM`. Para actualizar los WebP en los recursos de la app, usar `node tools/coleccion_02/bloop.mjs --app` y contrastar las coordenadas del farol con las de HomeLocomotion.
