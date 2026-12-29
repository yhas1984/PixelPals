# PixelPals · Memoria al recorrer y cerrar la tienda

**Fase 5.2 · 2.7.30 (65) · OnePlus NE2213, Android 16**

La [fase 5.3](HOGAR-TIENDA.md) revisa el límite de miniaturas de esta fase y amplía la medición hasta el último artículo de Hogar.

## Qué se quedaba en memoria

Al terminar en Hogar, la tienda conservaba también las páginas de Extras y Monedas. La primera tanda registró 35 vistas dentro de Extras, 110 en Monedas y 47 en Hogar. Al volver a Inicio se mantenían las tres páginas ocultas. En el recorrido inverso, la escena de Inicio seguía cargada en la tienda. Las referencias débiles del probador ya quedaban libres antes de los cambios.

## Cambios

- `StoreFragment` deja que el paginador recicle las páginas inactivas. Cuando el usuario regresa desde Monedas, el resultado se entrega al crear la vista de destino. El artículo elegido y la etapa del probador ya no dependen de que la pestaña anterior esté abierta.
- `RootNavigation` conserva la instancia de la tienda y su modelo. Permite destruir la vista al salir. El usuario puede volver a la sección que había dejado.
- La tienda comparte las dos miniaturas de la mascota y etapa actuales. `StoreRoomResources` limita las miniaturas de objetos a 1 MiB y guarda un fondo. Reutiliza hasta ocho tarjetas pequeñas y una destacada mientras la tienda está abierta. Al reciclarlas se cancelan las cargas y se eliminan el dibujo y la acción anterior.
- `LivingHomeFragment` descarga las imágenes de la habitación oculta tras un segundo continuo en la tienda. Cambiar rápidamente de pestaña cancela la espera. Se conserva la habitación al editar muebles o si hay un cuidado abierto. El regreso a Inicio utiliza la recarga de la escena que ya existía para volver del segundo plano.
- `CorgiExplorer` prepara los ocho fotogramas que utiliza el probador. El banco completo sigue disponible para Inicio y escritorio. En bebé y adulto, las imágenes de la vista previa pasaron de 6 a 2 MiB sin look, y de 5,75 a 2 MiB con Explorador. Comparar ambos estilos en una etapa requiere 4 MiB de imágenes en vez de 11,75 MiB. Estas cifras miden los mapas de bits, no la memoria total del proceso.

## Cómo se midió

Se utilizó una copia aislada de la compilación debug con Corgi bebé sin look y 194 monedas de prueba. Se hicieron tres tandas completas por versión. En cada tanda se abrió la actividad tres veces. En la tercera apertura se realizaron cinco vueltas por Extras, el probador, Ganar, Comprar y Hogar. Hubo capturas en la primera tanda. Se descartaron los registros incompletos por desconexiones de ADB.

Se midió el PSS del proceso al terminar cada vuelta. También se midió al permanecer en Hogar, al salir a Inicio y al volver a Extras. La prueba pidió dos recolecciones de basura en estos tres últimos puntos para diferenciar memoria recuperable de memoria que permanece ocupada. La app no fuerza estas recolecciones. Las muestras entre vueltas pueden omitir picos más breves.

## Resultados

Las cifras son medianas de tres tandas, en MiB de PSS del proceso completo. La referencia es la [fase 5.1](OPTIMIZACION-TIENDA.md) medida de nuevo en el mismo teléfono. El ahorro se calculó antes del redondeo.

| Punto del recorrido | Antes | Después | Ahorro |
|---|---:|---:|---:|
| Extras antes de recorrer las pestañas | 141,5 | 138,2 | 3,3 |
| Al completar la quinta vuelta, sin pedir recolección | 163,5 | 150,3 | 13,2 |
| Mayor muestra de las cinco vueltas | 163,5 | 157,9 | 5,6 |
| Al permanecer en Hogar, tras la recolección | 147,1 | 141,5 | 5,7 |
| Al volver a Inicio, tras la recolección | 167,7 | 157,9 | 9,7 |
| Al entrar de nuevo en la tienda desde Inicio, tras la recolección | 166,7 | 148,4 | 18,3 |

La memoria al terminar la quinta vuelta osciló entre 150,1 y 156,2 MiB. El valor después de la recolección varió entre 141,1 y 141,9 MiB. Al salir a Inicio se liberaron las vistas de las pestañas y el conjunto de imágenes y tarjetas de Hogar en las tres tandas. Ninguna de las 15 vistas de probador cerradas quedó retenida.

**Costes que conviene vigilar.** En Hogar, tras la recolección, la memoria nativa bajó de 26,8 a 21,9 MiB y la de Java de 13,7 a 11,5 MiB. La partida de gráficos de Android pasó de 4,6 a 5,9 MiB. En el desplazamiento de Hogar, los fotogramas que excedieron su plazo subieron del 1,59 % al 2,74 %, aunque la duración del percentil 95 bajó de 18,49 a 17,28 ms. En Extras quedaron en el 2,56 % frente al 2,66 % anterior. La primera imagen de la mascota al regresar a Inicio después de descargar la escena tardó entre 267 y 280 ms en estar lista. En los regresos rápidos también se verificó que la mascota siguiera cargada.

La prueba de apertura arrojó 756 ms de mediana frente a 765 ms para disponer del botón del look. La resolución de 32 ms del sondeo impide atribuir una mejora perceptible a esos 9 ms. No se midió una versión publicada ni se hicieron pagos reales.

## Cobertura

En el OnePlus se recorrieron las cinco vistas de la tienda con las 12 mascotas, en bebé y adulto, con y sin look. Las 48 combinaciones conservaron su saldo, etapa y equipamiento. La comprobación de cada retrato se realiza cuando su pestaña está presente. Al recorrer Hogar se contrasta el retrato con la referencia tomada en Extras. Los cuatro lotes están en `matriz1.log` a `matriz4.log`. Estas pruebas son funcionales. Las mediciones de memoria corresponden solo a Corgi bebé.

Las seis pruebas de navegación y retratos de `navigation.log` pasaron. Las suites JVM registraron 801 pruebas en debug y 790 en release, sin fallos ni omisiones. Se comprobó la compilación de la aplicación debug y de su paquete de instrumentación.

También pasaron 44 pruebas adicionales en el OnePlus. Se ejecutaron 12 de compra y restauración en `oneplus-pagos.log`, 12 de decoración y extras en `oneplus-decor.log` y 20 de cabecera, accesibilidad, recompensas y catálogo en `oneplus-accesibilidad.log`. La selección cubre la tienda. Queda fuera el resto de la batería instrumentada.

La primera ejecución sin capturas registró un fallo al confirmar el look después de recuperar un pago simulado (`sin-espera-pagos.log`). La captura anterior introducía 500 ms de espera y ocultaba que la prueba confirmaba dentro del intervalo de protección frente al doble toque. Ahora `StoreCheckoutTest` espera el intervalo del sistema antes de confirmar. Se mantuvieron el doble toque de comprobación, la protección de la app y las aserciones de un único cobro y saldo final de 94 monedas. Se repitió el lote completo de compras sin capturas.

## Evidencias y repetición

La instrumentación se ejecutó en el paquete temporal `.debug.backupqarewards`. Se retiraron tanto la copia como el paquete de pruebas al terminar. Para reproducir la medición se utiliza `StoreJourneyBenchmarkTest.fiveStoreTours` con `storeRetention=true` y una instalación de pruebas con ese identificador. El argumento `storeScreenshots=true` se activó en la primera tanda. Se requiere una instalación desechable porque las pruebas cambian el saldo y el inventario de esa copia.

Los registros locales están en `artifacts/store-memory-qa/`. Los archivos `antes1.log` a `antes3.log` y `tienda1.log` a `tienda3.log` alimentan `python3 aggregate.py`. Los nombres `tabs`, `final` y `medida` identifican ensayos intermedios que se excluyen del cálculo. La referencia y el resultado final se comparan con `python3 compare.py antes tienda`.

Las imágenes del OnePlus de Extras, probador, Ganar, Comprar y Hogar para Corgi bebé coincidieron píxel a píxel en el área comparada, de 1.080 × 2.260 píxeles desde (0, 100). La prueba de fotogramas verificó los ocho índices de la marcha, giro y pose de pie, en las dos etapas y con las dos apariencias, mediante 32 comparaciones de píxeles con el recurso completo.
