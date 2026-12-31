# Dos colecciones en el mismo armario

[Abrir el comparador del OnePlus](index.html) · [Diseños y animaciones](../index.html) · [Informes por mascota](../README.md)

[Fluidez de las cuatro variantes adultas](adultos/README.md) · Cinco vueltas antes y después en el OnePlus con Tela Costurera, Ángel Mensajero Celestial y Ginger Pintora en Inicio y Corgi Bombero en el escritorio.

[Últimas cuatro vueltas en el OnePlus](revalidacion/README.md) · [Comparar las 96 variantes](revalidacion/index.html) · [Referencia anterior](fluidez/README.md) · [Primeros ensayos](prolongada/README.md). El 31 de diciembre de 2026 se repitieron las 384 visitas tras el ajuste de Tela Relojera adulta.

PixelPals 2.7.32-debug (67) incluye 24 conjuntos para 12 mascotas. Cada compra cubre las dos edades de una mascota. Se puede volver al original o elegir cualquiera de sus dos trajes comprados. El cambio no consume monedas.

## Qué se comprobó

- **Catálogo.** Se cotejaron los [1.084 archivos de los 24 productos](inventario.csv) con el APK de prueba ([huella de la compilación](apk.sha256)), byte a byte. Se comprobaron los precios de la segunda colección contra la galería. El total de los archivos de los doce conjuntos nuevos es de 12.330.649 bytes. Los doce anteriores ocupan 16.474.654 bytes. Se excluyen los recursos comunes y los ficheros de revisión. Estas cifras miden los archivos de origen empaquetados y no estiman la descarga desde Google Play.
- **Compra en monedas.** En una base nueva se rechazaron la mascota incorrecta, el equipamiento sin propiedad y la compra con una moneda de menos. Para cada producto se preparó un saldo de prueba suficiente para comprarlo dos veces y se lanzaron dos peticiones a la vez. Solo una produjo un cargo. La prueba evolucionó cada bebé y comprobó que la prenda seguía puesta de adulto. Al terminar el [proceso 2223](buy.csv) estaban comprados los 24 productos y seleccionado el segundo conjunto de cada mascota.
- **Recuperación.** En el [proceso 2452](reopen.csv) se comprobaron las compras en orden inverso y se quitó y volvió a poner cada traje. Los doce primeros conjuntos volvieron a quedar activos sin perder los doce nuevos. Se conservaron las 330 monedas finales del ensayo. Los saldos son datos controlados de la copia temporal, sin pagos ni anuncios reales. [Prueba de compra](buy.log) · [Prueba al reabrir](reopen.log).
- **Pruebas locales.** Pasaron las [257 pruebas dirigidas](jvm.csv) y, en una ejecución aparte, las [836 pruebas de la batería JVM debug](all-jvm.csv), sin omisiones. La primera selección está incluida en la segunda. La compilación usa Gradle 8.13 con dependencias locales y ViewPager2 1.1.0-beta02 solo en la copia de prueba.

## Precios

| Mascota | Primera colección | Monedas | Cuando crezca | Monedas |
|---|---|---:|---|---:|
| Corgi | Explorador | 200 | Bombero | 250 |
| Ginger | Coquette | 200 | Pintora | 280 |
| Lumi | Guardián Astral | 250 | Del Alba | 320 |
| Moki | Ninja de Bambú | 250 | Guardabosques | 300 |
| Taro | Jardinero | 250 | Cartógrafo | 300 |
| Patito | Marinero | 250 | De Lluvia | 260 |
| Bloop | Ilusionista | 250 | Heladero | 270 |
| Ángel | Mensajero Celestial | 250 | Director de Orquesta | 320 |
| Diablillo | Pirata de Brasas | 250 | Estrella de Rock | 300 |
| Yuki | Aviador Polar | 250 | Guía de Montaña | 300 |
| Menta | Princesa del Rocío | 250 | Bailarina de Seda | 320 |
| Tela | Costurera | 250 | Relojera | 330 |
| **Total** | | **2.900** | | **3.550** |

## Sesiones por mascota

Los [doce informes individuales](individuales.csv) corresponden a las compilaciones de cada hito. Con cinco vueltas por traje de la colección nueva suman 240 visitas a Inicio y escritorio, 960 lecturas activas y 60 controles de cierre. En todos los cierres quedaron a cero las referencias vigiladas a vistas anteriores y a imágenes previas de movimiento. Las pruebas de tienda, cuidados, mobiliario y acciones particulares están en los [informes de cada mascota](../README.md).

## Recorrido del OnePlus

Se usó un OnePlus NE2213 con la aplicación temporal `com.pixelpals.app.backupqacollection2`. Se comprobó que cada ventana superpuesta correspondía a la mascota, edad y conjunto que se acababa de ver en Inicio. Se midió en la vista activa de la app y en una ventana de tipo `TYPE_APPLICATION_OVERLAY` con el lanzador real en primer plano. Se capturó solo el contenido de cada vista, sin iconos, fondo de pantalla ni datos privados del teléfono.

El [primer intento](interrupciones.txt) se interrumpió durante Bloop. Android registró una excepción en el hilo de instrumentación al desconectar UiAutomation. Se descartó la serie incompleta. Para la repetición, la instrumentación se inició en el teléfono con un límite de 1.100 segundos y un registro local independiente del transporte ADB. Cada paso comprobó que el lanzador estaba libre antes de abrir la aplicación.

La [repetición completa](results.log) duró **611,06 segundos** en el proceso 6161. Las dos vueltas de 96 visitas cubrieron cada combinación de 24 trajes, 2 edades y 2 superficies. Se guardó una captura por visita y se tomaron cuatro muestras de memoria a intervalos de unos 500 ms, 768 en total. En las 192 capturas se distingue el conjunto correspondiente a la etapa y a la mascota. No se observaron sustituciones por el otro traje ni recortes de los cuerpos o accesorios en estas vistas.

[![Comparar las dos colecciones en el OnePlus](comparador.png)](index.html)

### Memoria del proceso

Los valores son máximos en MiB. Se calculó cada columna por separado. Pueden corresponder a instantes o mascotas diferentes y no deben sumarse.

| Vista | Vuelta | PSS | Mascota en el pico de PSS | Memoria nativa asignada | Gráficos | Atlas de movimiento |
|---|---:|---:|---|---:|---:|---:|
| Inicio | 1 | 201,63 | Corgi Bombero bebé | 72,76 | 4,19 | 5,75 |
| Inicio | 2 | 200,96 | Tela Costurera adulta | 70,79 | 4,63 | 5,75 |
| Escritorio | 1 | 183,86 | Tela Costurera adulta | 60,21 | 3,55 | 5,75 |
| Escritorio | 2 | 185,56 | Corgi Explorador adulto | 60,97 | 3,98 | 5,75 |

Tras cerrar las vistas al final de cada vuelta, la prueba solicitó dos ciclos de recolección de basura. Se registraron estos valores en las filas `released` del [registro completo](looks-soak.csv).

| Vuelta | PSS (MiB) | Nativa (MiB) | Gráficos (MiB) | Vistas antiguas de Inicio / escritorio | Movimiento anterior (KiB) |
|---|---:|---:|---:|---:|---:|
| 1 | 165,99 | 44,07 | 1,74 | 0 / 0 | 0 |
| 2 | 166,34 | 43,62 | 2,36 | 0 / 0 | 0 |

El PSS entre cierres aumentó **360 KiB (0,35 MiB)**. En las pruebas de un solo look, el último cierre de cada sesión quedó entre 136,88 y 145,95 MiB. El recorrido conjunto mantuvo una base de memoria más alta. No se encontraron referencias vivas a las vistas ni a las imágenes de movimiento anteriores que vigilaba la prueba. Con dos vueltas y recolección explícita todavía se desconoce cómo evolucionaría esa diferencia durante varias horas de uso normal.

### Leer los datos

Los [tiempos](looks-timing.csv) incluyen el número de dibujos de cada vista, los intervalos entre ellos y el tiempo de CPU. Los dibujos pueden variar con el gesto y el reposo. Esta medición no equivale a una prueba de fotogramas perdidos en composición. El [registro de memoria](looks-soak.csv) usa KiB. El [resumen](resumen.csv) y el [comparador](index.html) expresan los máximos observados en MiB. El PSS incluye la parte proporcional de la memoria compartida. Los atlas de animación están incluidos en el proceso.

Se comprobaron los cambios repetidos en un teléfono. Estos resultados no cubren todos los modelos Android, una sesión de varias horas ni la batería instrumentada completa. La copia temporal y su instrumentación se retiraron. No se actualizó la instalación habitual del usuario ni se publicó ninguna versión.

En las hojas, cada fila representa una mascota. De izquierda a derecha se muestran el bebé y el adulto de la primera vuelta, después los de la segunda vuelta. Se repite ese orden para la segunda colección en la mitad derecha.

- [Inicio, Corgi a Patito](home-1.png) · [Inicio, Bloop a Tela](home-2.png)
- [Escritorio, Corgi a Patito](desktop-1.png) · [Escritorio, Bloop a Tela](desktop-2.png)

## Repetición

Usar un teléfono de pruebas libre con depuración autorizada. El [script](../../../../../tools/coleccion_02/oneplus.sh) comprueba el modelo, la identidad de la copia y el lanzador. Para la prueba de compras hace falta empezar con la base temporal vacía. La segunda ejecución de instrumentación reutiliza esa misma base. La prueba de escritorio requiere activar la superposición únicamente para PixelPals Pruebas · Colección 2.

```bash
bash tools/coleccion_02/stage.sh
export ADB_SERVER_PORT=5217
bash tools/coleccion_02/oneplus.sh install
bash tools/coleccion_02/oneplus.sh wardrobe
# Guardar el directorio wardrobe-… que muestra el script.
# Conceder permiso temporal sobre otras apps a la copia aislada.
bash tools/coleccion_02/oneplus.sh all-start
# Al terminar, sustituir all-XXXXXX por el identificador de esta ejecución.
bash tools/coleccion_02/oneplus.sh all-pull all-XXXXXX
bash tools/coleccion_02/oneplus.sh remove
base=build/coleccion-02/android
node tools/coleccion_02/verify24.mjs "$base/wardrobe-XXXXXX" "$base/all-XXXXXX" "$base/informe"
```

El [verificador](../../../../../tools/coleccion_02/verify24.mjs) coteja ambos inventarios y el APK. Exige todas las combinaciones de traje, edad, vuelta y superficie, cuatro muestras por visita y un único proceso para la sesión. También comprueba las referencias al cerrar y genera cuatro hojas y los datos del comparador.
