# PixelPals · Fluidez y memoria gráfica de Hogar en la tienda

**Fase 5.3 · 2.7.30 (65) · OnePlus NE2213 con Android 16**

La [fase 5.4](ENTRADA-TIENDA.md) mide la primera entrada en Hogar y los cambios rápidos de pestaña.

## Qué ocurría

Hogar contiene 24 objetos. Cada miniatura se decodifica a 192 × 192 píxeles y ocupa 144 KiB. En la [fase 5.2](MEMORIA-TIENDA.md), el límite de 1 MiB permitía guardar siete. En cada ida y vuelta por la lista Android tenía que cargar de nuevo muchos de los objetos. Descartar el mapa de bits en la aplicación tampoco implica que el controlador gráfico libere esa textura de inmediato.

Se reprodujo el comportamiento en tres procesos independientes con Corgi bebé. La primera ida y vuelta registró 41 inserciones de imágenes y las siguientes sumaron 34 cada una. Se contabilizaron 143 inserciones y 136 expulsiones en cuatro vueltas. La cuenta de inserciones mide las imágenes añadidas a la caché. Android gestiona sus propias texturas y se midió por separado la memoria gráfica del proceso.

## Qué cambió

- `StoreRoomResources` limita las imágenes a 3,375 MiB, el tamaño del catálogo actual. Se piden las miniaturas que se van a mostrar y se anticipa la siguiente. La clave incluye la mascota porque el aspecto de algunos objetos cambia según la especie.
- La tarjeta y su vista previa en `DecorationDialogs` comparten la misma petición. Reciclar la tarjeta cancela su espera y permite que el diálogo reciba la imagen. La carga y la preparación para el dibujado se ejecutan fuera del hilo de la interfaz. La tienda libera los recursos al destruir su vista.
- `StoreDecorationAdapter` configura los elementos fijos al crear cada tarjeta y reutiliza los precios con el formato de la sesión. Los cambios de propiedad y colocación siguen actualizando las etiquetas.
- `DecorationsTabFragment` conserva hasta 24 filas ya visitadas mientras la pestaña está abierta. Al destruir su vista se desconecta el adaptador y solo se reutilizan hasta ocho tarjetas pequeñas y una destacada, sin el dibujo ni el evento de pulsación de la fila anterior. La tienda permite reutilizar las miniaturas mientras se cambia de pestaña.
- Al entrar una fila en pantalla, si no quedan tarjetas pequeñas en la reserva, el adaptador prepara una en el siguiente fotograma. Así crea la vista antes de asignarle el contenido. Se probaron también el reciclaje inmediato y la preparación inicial de ocho tarjetas. Preparar ocho tarjetas mejoraba las vueltas repetidas, pero concentraba retrasos al agotarse esa reserva en la primera vuelta.
- Al regresar desde otra pestaña, la lista aprovecha las tarjetas que quedaron libres para preparar hasta una pantalla adicional por debajo del área visible. El margen depende de las tarjetas disponibles. No se amplía durante el desplazamiento ni en la primera apertura sin tarjetas de reserva.

## Método

Se comparó la misma copia aislada de la app debug en el OnePlus antes y después, con tres tandas completas por versión y recorrido. Se utilizó `StoreJourneyBenchmarkTest` en la copia temporal con sufijo `.debug.backupqarewards`.

1. `decorationTours` abre Hogar directamente y desplaza la lista hasta el final y de vuelta al principio en 3,6 segundos. Comprueba los dos extremos en cada una de las cuatro vueltas. Las capturas se hacen tras la medición.
2. `fiveStoreTours`, con `storeRetention=true`, visita Extras, el probador, Ganar, Comprar y Hogar cinco veces. El tramo de Hogar recorre 560 dp de ida y vuelta en un segundo, como en la fase anterior. Incluye la salida a Inicio y la reapertura de la tienda.

Las cifras de memoria son medianas de tres tandas, en MiB. Se registraron el PSS de todo el proceso y la partida `summary.graphics` de Android. El máximo muestreado es la mediana de la mayor lectura al final de las vueltas de cada tanda. Puede omitir picos más breves. La instrumentación solicita dos recolecciones después del recorrido para estudiar la retención. La app no las solicita.

Los fotogramas tardíos se cuentan comparando `TOTAL_DURATION` con `DEADLINE` para cada fotograma de Hogar. El percentil 95 y el porcentaje de retrasos agrupan las muestras de las tres tandas. Se informan por separado porque el plazo que asigna Android puede variar de un fotograma a otro. Las cifras de rendimiento solo describen este dispositivo y estos recorridos automatizados.

## Cuatro vueltas por los 24 artículos

| Indicador | Fase 5.2 | Fase 5.3 |
|---|---:|---:|
| Inserciones en la caché de miniaturas por tanda | 143 | 24 |
| Expulsiones por tanda | 136 | 0 |
| Memoria gráfica inicial, MiB | 3,36 | 3,75 |
| Memoria gráfica al terminar, MiB | 13,50 | 6,74 |
| PSS inicial, MiB | 140,62 | 143,96 |
| Máximo PSS muestreado, MiB | 165,90 | 154,55 |
| PSS al terminar, MiB | 157,51 | 142,43 |
| PSS después de las recolecciones de prueba, MiB | 144,04 | 141,73 |
| Mediana de duración por fotograma, ms | 8,43 | 9,07 |
| Percentil 95, ms | 19,36 | 16,72 |
| Percentil 99, ms | 25,39 | 20,55 |
| Fotogramas fuera de plazo | 29 de 2.602 (1,11 %) | 25 de 2.602 (0,96 %) |

**Qué mejora y qué cuesta.** Tras la cuarta vuelta el proceso usaba un 50 % menos de memoria gráfica. El ahorro apareció al recorrer el catálogo. En la primera pantalla se usaron 0,39 MiB gráficos más y 3,34 MiB más de PSS. Con las tarjetas y sus imágenes en memoria, después de las recolecciones la memoria nativa subió de 18,36 a 23,84 MiB y la de Java de 13,54 a 16,88 MiB. El PSS se mide sobre el proceso completo y recoge además otros componentes de Android.

El beneficio de fluidez se concentró en las vueltas repetidas. El percentil 95 pasó de 20,07 a 15,04 ms y los retrasos de 1,13 % a 0,77 %. En las primeras vueltas hubo 10 fotogramas tardíos de 649 frente a 7 de 650, con un percentil 95 de 17,68 frente a 17,81 ms. La mediana del conjunto subió 0,64 ms. La muestra es pequeña y los recuentos de retrasos varían entre tandas.

## Cinco vueltas alternando entre pestañas

| Indicador | Fase 5.2 | Fase 5.3 |
|---|---:|---:|
| Memoria gráfica inicial en Extras, MiB | 2,46 | 2,16 |
| Memoria gráfica en Hogar al terminar, MiB | 5,61 | 4,91 |
| PSS al terminar, MiB | 157,72 | 157,18 |
| PSS después de las recolecciones de prueba, MiB | 142,72 | 143,10 |
| PSS al volver a Inicio tras las recolecciones, MiB | 160,11 | 161,72 |
| PSS en la tienda tras volver de Inicio y las recolecciones, MiB | 150,06 | 152,31 |
| Mediana de duración por fotograma de Hogar, ms | 9,06 | 9,17 |
| Percentil 95 en Hogar, ms | 16,48 | 17,89 |
| Percentil 99 en Hogar, ms | 24,13 | 22,73 |
| Fotogramas fuera de plazo en Hogar | 26 de 910 (2,86 %) | 22 de 915 (2,40 %) |

La mejora de memoria gráfica es menor al consultar solo las primeras filas. Hubo cuatro retrasos menos en las primeras visitas a Hogar y el mismo número en las visitas posteriores. El percentil 95 empeoró en este recorrido corto, aunque el 99 mejoró. El PSS tras volver desde Inicio aumentó 2,25 MiB. En las tres tandas se liberaron las vistas de las pestañas al salir, los recursos de Hogar y los 15 probadores cerrados. Estas comprobaciones usan referencias débiles y no descartan otras posibles retenciones.

## Comprobaciones funcionales

- Pasaron 45 pruebas instrumentadas específicas de caché, decoración, compras, recuperación, recompensas, accesibilidad y catálogo. El caso nuevo comprueba que al cancelar la espera de una tarjeta el diálogo sigue recibiendo la imagen, que volver sobre el catálogo reutiliza los 24 objetos y que la cama de Ginger y la de Corgi usan imágenes distintas.
- Se recorrieron las cinco vistas de la tienda con 48 combinaciones de las 12 mascotas, en bebé y adulto, con y sin look. Se comprobó que Hogar reutiliza el retrato de Extras y que se mantienen el saldo, la etapa y el equipamiento. La medición de rendimiento corresponde solo a Corgi bebé.
- Pasaron 801 pruebas JVM debug y 790 release. La selección de pruebas en el teléfono se centró en la tienda. Queda fuera el resto de la batería instrumentada.
- Se retiraron los dos paquetes temporales. La debug habitual y la app de Play permanecieron instaladas sin cambios. No hubo pagos reales.

## Repetición y evidencia

Los registros locales se guardaron en `artifacts/store-home-qa/`. Se utilizaron instalaciones temporales con el mismo estado inicial, sin equipar un look. Para el recorrido que alterna entre pestañas se asignaron 194 monedas de prueba. Se descartó una comparación con recompensas simuladas ya cobradas y se repitió después de reinstalar la copia temporal. Las variantes intermedias no entran en los cálculos finales.

```sh
cd artifacts/store-home-qa
python3 aggregate.py base final
python3 aggregate.py tabsBase tabsFinal
python3 phases.py base final tabsBase tabsFinal
python3 compare.py base final
python3 compare.py tabsBase tabsFinal
```

Las cinco capturas de Hogar y las cinco del recorrido por la tienda coincidieron píxel a píxel en el área comparada de 1.080 × 2.260 píxeles desde (0, 100). La primera serie se puede revisar en `hogar-oneplus.jpg`. Los registros `resumen-hogar.txt`, `resumen-tienda.txt` y `resumen-vueltas.txt` contienen los resultados y las referencias de cada tanda.
