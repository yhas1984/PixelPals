# PixelPals · Rendimiento de la tienda

**Fase 5.1 · 2.7.30 (65) · OnePlus NE2213 con Android 16**

La [fase 5.2](MEMORIA-TIENDA.md) mide también qué se libera al terminar las cinco vueltas, volver a Inicio y abrir otra vez la tienda.

La tienda ocupa menos memoria al entrar en Extras. El ahorro se reduce al visitar todas las pestañas. El cambio de tiempo hasta poder probar el look es pequeño respecto a la variación entre aperturas.

## Qué cambió

- **Inventario.** `PixelPalsRepository.getStoreCatalog` entrega las mascotas y los identificadores de compras válidas en la misma lectura de propiedad. `StoreUiState` usa ese conjunto para los extras y el look de la mascota elegida. Conserva el filtro de compras válidas y las comprobaciones al gastar monedas.
- **Retratos.** `HomeLocomotion.load` permite pedir la pose base sin cargar el vestuario, el descanso ni los gestos que esa imagen estática omite. `ExtraPortrait` guarda una sola miniatura sin look por proceso. Al cambiar de mascota o etapa se reemplaza. La mayor de las 24 medidas ocupó 158.840 bytes. Se sigue decodificando el atlas de movimiento al preparar una pose por primera vez.
- **Extras y probador.** Se solicita el retrato base mientras se carga el look. Si está equipado, las tarjetas comparten su imagen. El probador solo crea el panel de recompensa si falta una cantidad que puede cubrir la recompensa y el look sigue a la venta.
- **Monedas y Hogar.** La preparación de recompensas y la observación de la habitación se inician al visitar la pestaña correspondiente. Solo la tarjeta destacada crea la escena de habitación. Las demás usan una miniatura. Al reciclar una tarjeta se cancela la carga y se liberan sus referencias a imágenes.

## Comparación con la tienda al terminar la fase 5

Se usó la copia de prueba aislada en debug, con Corgi bebé sin look y 194 monedas. Cada versión se midió en tres procesos de instrumentación. Cada proceso abrió tres veces la actividad y en la tercera apertura realizó cinco vueltas por las tres pestañas, entrando y saliendo del probador. Hubo capturas en la primera tanda de cada versión.

| Medida | Antes | Final |
|---|---:|---:|
| Primera apertura de la actividad por proceso, look disponible | 896 ms | 873 ms |
| Primera apertura, también disponible la primera miniatura de aura | 1.339 ms | 1.294 ms |
| Seis reaperturas, look disponible | 753,5 ms | 743,5 ms |
| Nueve aperturas, look disponible | 759 ms | 752 ms |
| Nueve aperturas, también disponible la primera miniatura de aura | 763 ms | 753 ms |
| PSS antes de recorrer las pestañas | 155,3 MiB | 140,9 MiB |
| Mayor PSS entre los cinco cierres de vuelta | 164,5 MiB | 161,7 MiB |
| PSS tras pedir dos recolecciones de basura | 147,9 MiB | 146,0 MiB |
| Vistas del probador aún alcanzables al final | 0 de 15 | 0 de 15 |
| Extras, duración del fotograma en el percentil 95 | 21,22 ms | 19,98 ms |
| Extras, fotogramas fuera de plazo | 34 de 935 | 26 de 941 |
| Hogar, duración del fotograma en el percentil 95 | 17,98 ms | 17,40 ms |
| Hogar, fotogramas fuera de plazo | 17 de 942 | 16 de 946 |

Los tiempos de apertura y los valores de memoria son medianas. El PSS mide la memoria proporcional del proceso. El primer valor se toma en la tercera apertura, antes de mover la lista. El máximo de los cierres puede omitir picos intermedios. El proceso de pruebas ya estaba activo al abrir la actividad. La prueba comprueba la interfaz a intervalos de 32 ms, por lo que 7 ms de diferencia en la mediana de apertura no bastan para afirmar que se perciba una mejora.

El percentil y los recuentos agrupan las tres tandas de desplazamientos de cada versión. Se compara cada fotograma con el plazo de Android. Comprar cabía en pantalla y se excluye del análisis de desplazamiento. La versión intermedia, antes de separar las tarjetas de Hogar, registró 19,17 ms de percentil 95 en esa pestaña.

## Coste del retrato y equivalencia

`StoreJourneyBenchmarkTest.portraitCosts` mide por separado las doce especies en las dos etapas. La mediana de generar el primer retrato base bajó de 131,2 a 73,8 ms. Volver a pedir el mismo retrato tardó 0,15 ms de mediana. Se trata de una muestra por combinación. Taro bebé, Tela bebé y Diablillo adulto tardaron algo más en la primera generación. Diablillo adulto llegó a 195 ms. El coste del retrato con look quedó en 11,5 ms frente a 11,3 ms.

`basePortraitMatchesFullIdlePose` compara con `Bitmap.sameAs` la pose optimizada y la pose normal de Inicio con movimiento reducido. Las 24 coincidieron. Las capturas de referencia de Corgi bebé también coincidieron en Extras, Ganar, Comprar, Hogar y el probador en la región de 1.080 × 2.260 píxeles desde (0, 100), excluidas las franjas del sistema.

## Comprobaciones finales

- Se completaron 48 recorridos en el OnePlus, con las 12 mascotas en las dos etapas, con y sin look. Se comprobó que Extras y Hogar usan el mismo retrato, que solo la primera tarjeta crea una habitación y que se mantienen las 194 monedas. También se repitieron las cuatro variantes de Corgi con una comprobación de los tipos de tarjeta que admite pantallas donde solo cabe la primera.
- Se compararon 240 capturas con las de la fase 5 usando el mismo recorte de pantalla. Coincidieron 171 píxel a píxel. Las demás diferencias se localizaron en los iconos de moneda de 64 × 64 píxeles y en cuatro imágenes de Bloop en el probador. En la figura de Bloop la diferencia máxima por canal fue de 3 sobre 255. No se detectaron desplazamientos del texto, cambios de precio ni recortes nuevos.
- Pasaron 44 pruebas instrumentadas dirigidas, agrupadas en tres bloques de 12, 12 y 20. Incluyen saldo, cancelación, pagos simulados interrumpidos, regreso al artículo, caducidad de pases, recompensas, mobiliario y accesibilidad. La batería instrumentada completa queda fuera de esta medición.
- Gradle completó el ensamblado debug y las pruebas JVM, con 801 en debug y 790 en release, sin fallos ni omisiones. Se retiraron los dos paquetes temporales. Las instalaciones habituales del OnePlus se conservaron. No hubo pagos reales.

## Alcance

El punto de partida es la tienda ya rediseñada. La [referencia anterior al rediseño](VALIDACION-TIENDA.md) registró 138,8 MiB tras la recolección en una sola tanda. Esta medición aún queda por encima. Se necesita una comparación en una compilación optimizada para extrapolar a producción y conviene medir el primer retrato en dispositivos con menos memoria.

Los registros locales de `artifacts/store-performance-qa/` conservan las tandas `antes`, `despues` (intermedia) y `final`. Desde esa carpeta, `python3 aggregate.py` resume tiempos y memoria, y `python3 compare.py antes final` verifica las cinco pantallas de referencia. La galería local `index.html` utiliza las capturas guardadas en `roster/` y las de la fase anterior en `../store-final-qa/phone-finished/`. Los archivos `roster-diff.txt` y `regions.txt` detallan las diferencias.
