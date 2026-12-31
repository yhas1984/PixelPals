# Corgi Bombero · Fase 7

**Una compra de 250 monedas sirve para bebé y adulto.** El uniforme se mantiene al evolucionar y al pasar de Inicio al escritorio. Validación con el OnePlus NE2213 (Android API 36), en una copia de pruebas de la versión 2.7.32-debug (67).

## Corrección en Inicio

Al cruzarse con la pelota quieta, el cachorro quedaba casi oculto. [HomeDepth](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeDepth.kt) y [HomeSceneView](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) ahora dibujan la pelota detrás de Corgi si sus apoyos están en la misma franja de suelo, con un margen de media fila. Se aplica a las dos edades y a todos los atuendos de Corgi. La pelota en movimiento y los objetos de filas más cercanas mantienen su orden.

![Cruce de Corgi bebé antes y después](oneplus/pelota.png)

La [prueba en el mismo punto](oneplus/cruce.png) compara la habitación vacía, la pelota, el perro y ambos juntos. De los píxeles de solapamiento con contraste suficiente, se parecían más al perro 1.375 de 1.381 en bebé y 2.902 de 2.908 en adulto. La [medición](oneplus/depth.csv) excluye las pequeñas variaciones de luz y sombra del suelo.

## Tienda y evolución

La instrumentación abrió la ficha en la tienda de la aplicación y pulsó los controles del diálogo. La primera compra dejó 37 de las 287 monedas de prueba. Se verificaron la propiedad, el equipamiento, el rechazo de una segunda compra y el saldo al volver a equipar. La prueba hizo cinco pasadas por edad comparando Original y Bombero, con poses de pie, marcha, giro y salto. La evolución pasó por el método de crecimiento de la app.

![Primera compra con saldo de la copia temporal](oneplus/compra.png)

![Probador y vista de escritorio para cada edad](oneplus/prendas.png)

La ventana de la mascota estaba visible sobre el lanzador real, con tipo Android `TYPE_APPLICATION_OVERLAY`. Las imágenes muestran la vista de esa ventana sobre fondo neutro para excluir los iconos y el fondo personal. La compra se documentó en la primera ejecución y el probador en una repetición completa con el uniforme ya adquirido. Las cifras de tienda pertenecen a la [última ejecución completa](oneplus/tienda.txt), de 36,071 s.

## Cuidados

Se probaron seis acciones en cada edad. Se comparó cada región de cuatro celdas con la fila correspondiente del atlas completo. El [error máximo](oneplus/care.csv) fue de un nivel sobre 255 por canal de color tras ponderarlo por la opacidad. Se comprobó el canal alfa por separado. La lámina muestra muestras dibujadas por los dos renderizadores en el teléfono, en orden de panel y escritorio para cada edad. En el escritorio, la pelota móvil de jugar se pinta en una ventana aparte y queda fuera de esta lámina. No se recorrió a mano cada cuidado.

![Cuidados de bebé y adulto en panel y escritorio](oneplus/cuidados.png)

## Memoria y rendimiento

La [sesión completa](oneplus/continuidad.txt) duró **197,951 s** en un único proceso (PID 12939). Cinco vueltas por las dos edades en Inicio y escritorio produjeron 20 visitas, con cuatro muestras separadas unos dos segundos cada una y un control tras cerrar cada vuelta.

| Superficie | Mapas de bits bebé / adulto | Pico PSS bebé / adulto |
|---|---:|---:|
| Probador | 2,13 / 2,97 MiB | 146,11 / 147,79 MiB |
| Inicio | 3,90 / 5,45 MiB | 163,20 / 165,15 MiB |
| Escritorio | 3,90 / 5,45 MiB | 151,34 / 158,37 MiB |

La PSS corresponde a todo el proceso. Los mapas de bits contabilizan el uniforme en el probador y los atlas de movimiento en ambos sentidos durante la escena. Las cifras de las distintas superficies se tomaron por separado y no deben sumarse.

Después de cerrar y solicitar la recolección de memoria, la PSS se mantuvo entre **138,26 y 138,96 MiB**. Del primer al último cierre pasó de 141.607 a 142.296 KiB (+0,67 MiB). En los cinco controles quedaron cero vistas antiguas de Inicio y escritorio detectadas y 0 KiB del atlas anterior bajo seguimiento. Esta ventana de observación no descarta retención durante sesiones de horas.

| Vista | Dibujos observados | Intervalo p95 entre dibujos | Tiempo de CPU del proceso / tiempo observado |
|---|---:|---:|---:|
| Inicio bebé | 1.665 | 34,60 ms | 55,4 % |
| Inicio adulto | 1.543 | 34,86 ms | 54,3 % |
| Escritorio bebé | 1.244 | 83,87 ms | 37,2 % |
| Escritorio adulto | 1.390 | 83,38 ms | 41,2 % |

El percentil 95 se calcula ordenando los intervalos de las cinco visitas de cada grupo y tomando la posición superior del 95 %. Los intervalos entre llamadas a `OnDrawListener` incluyen cambios de ritmo y reposo. No se midieron fotogramas presentados por la GPU ni consumo de batería. La CPU incluye la instrumentación, con el 100 % equivalente a un núcleo ocupado. Android comunicó estado térmico 0 al cerrar las 20 visitas.

[Resumen de memoria](oneplus/resumen.csv) · [Probador y comprobación puntual de escritorio](oneplus/memory.csv) · [Muestras y cierres](oneplus/looks-soak.csv) · [Tiempos de dibujo y CPU](oneplus/looks-timing.csv)

![Inicio en las cinco vueltas](oneplus/home.png)

![Escritorio en las cinco vueltas](oneplus/desktop.png)

## Incidencias y alcance

- [129 pruebas JVM en 23 clases](oneplus/jvm.csv) sin omisiones ni fallos en la selección de Corgi, tienda, armario y profundidad. La batería instrumentada completa queda fuera de esta comprobación.
- Las primeras ejecuciones de tienda detectaron supuestos incorrectos de la prueba sobre atlas completos, igualdad exacta del color WebP y sombras del suelo. Se corrigió la comprobación y se volvió a ejecutar.
- Dos intentos de continuidad se interrumpieron. Se registraron una salida 143 y una excepción `DeadObjectException` al desconectar `UiAutomation`. Android registró un cierre en la instrumentación. No se ha aislado su causa. Se excluyeron ambos intentos de las cifras y se conservaron sus imágenes del antes y el después.
- Se retiraron la copia temporal y su instrumentación. Se verificó la ausencia de ambos paquetes y de sus ventanas. La aplicación habitual y la partida del usuario permanecieron intactas.

## Repetir en el dispositivo de pruebas

Desde la raíz del proyecto, con Android SDK, Gradle 8.13 y las dependencias disponibles en local, ejecutar cada paso por separado. El puerto ADB usado aquí fue 5217. Para el servidor normal puede omitirse la variable. Conceder superposición únicamente a la copia temporal y volver al lanzador antes de ejecutar las pruebas.

```bash
bash tools/corgi_bombero/fase7/stage.sh
bash tools/corgi_bombero/fase7/unit.sh
export ADB_SERVER_PORT=5217
bash tools/corgi_bombero/fase7/oneplus.sh install
# Tras activar el permiso de la copia temporal y volver al lanzador
bash tools/corgi_bombero/fase7/oneplus.sh shop
bash tools/corgi_bombero/fase7/oneplus.sh soak 5 2000
bash tools/corgi_bombero/fase7/oneplus.sh remove
```

Cada prueba imprime su carpeta de salida. Usar esas rutas como `SHOP` y `SOAK` para ejecutar `node tools/corgi_bombero/fase7/summary.mjs "$SHOP" "$SOAK"`. Conservar la primera confirmación de compra por separado si se repite el probador con el producto en propiedad. Retirar la copia también si hay una interrupción.

El APK de aplicación validado en las ejecuciones finales tiene la huella SHA-256 `658eb450c2cb233d19918d71feb2c303c49b4bf869a368045b019f57bd3e4471`.
