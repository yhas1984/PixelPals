# Patito Marinero · Fase 7

**Precio final en esta rama: 250 monedas por ambas edades.** Sustituye la propuesta de 1.500 de las fases anteriores. La selección se mantiene al evolucionar y después de reiniciar el proceso. Se probó en un OnePlus NE2213 con una compilación debug aislada de `feat/mejoras-onboarding-review`. La prueba usó el saldo de esa instalación. No se realizaron pagos de Google Play ni publicaciones.

## Verificación visual

- [Catálogo y probador](probador.jpg) · [Confirmación, saldo y armario](compra.jpg) · [Comparación en el probador](comparacion.jpg).
- [Quitar y equipar desde el armario](armario.png). Arriba se ve al bebé y debajo al adulto. La columna izquierda muestra el original y la derecha el traje. El [registro](oneplus/handoff.csv) confirma que el servicio recargó el atlas de la etapa correcta con las mismas 37 monedas en los cuatro casos.
- [Secuencia de vuelo en el escritorio](escritorio.png) · [Comparación en vuelo](antes-despues.png). Las dos filas corresponden a bebé y adulto. El [registro de ventanas](oneplus/frames.csv) contiene 32 muestras. En las cuatro secuencias de la primera pasada, el vuelo alcanzó altura positiva y acabó en la pose 7 con desplazamiento vertical cero. Se revisaron las alas, las patas, el gorro, el pañuelo y el aterrizaje. No se detectaron bordes cortados en las muestras.
- La ventana real de tipo `TYPE_APPLICATION_OVERLAY` estuvo visible, animada y con aceleración gráfica. La instrumentación verificó que el lanzador `com.android.launcher` estaba en primer plano antes y después de cada medición. Se guardó la vista de Patito en su tamaño de ventana y se montó sobre fondo oscuro para excluir los iconos y el fondo del teléfono. El vuelo se provocó con la función de lanzamiento del actor. Las capturas son de las vistas de la app, no de la pantalla completa.

## Memoria en MiB

Mediana de tres pasadas por etapa y condición. La primera columna de datos incluye las hojas de animación que retiene el probador o la hoja activa de escritorio. PSS mide el conjunto del proceso con el reparto proporcional de la memoria compartida. Android proporciona el dato de gráficos mediante `Debug.MemoryInfo.summary.graphics`. Las columnas se solapan y no se suman.

| Superficie y estado | Hojas bebé / adulto | PSS bebé / adulto | Gráficos bebé / adulto |
| --- | ---: | ---: | ---: |
| Probador con Marinero | 2,25 / 3,06 | 187,39 / 189,34 | 3,18 / 3,22 |
| Probador tras comparar con Original | 6,25 / 7,06 | 195,11 / 195,11 | 3,20 / 7,08 |
| Catálogo tras cerrar el probador | 0 / 0 | 184,79 / 188,02 | 3,20 / 6,33 |
| Escritorio original | 4,00 / 4,00 | 184,49 / 184,11 | 1,84 / 1,95 |
| Escritorio marinero | 2,25 / 3,06 | 182,96 / 184,10 | 1,85 / 1,93 |

La hoja de Marinero ocupa un 43,75 % menos en bebé y un 23,44 % menos en adulto que los 4 MiB del original. Esta reducción corresponde al bitmap activo. Las cifras de gráficos en escritorio son similares. Las seis aperturas del probador dejaron vacía su caché al cerrar, aunque Android siguió contabilizando memoria gráfica. Se midió después de solicitar recolección de memoria y esperar un periodo de estabilización. Estas muestras cortas no determinan picos ni descartan fugas de larga duración.

[Medianas](memory.csv) · [18 mediciones en tienda](oneplus/shop.csv) · [12 mediciones en escritorio](oneplus/desktop.csv).

## Resultados y alcance

- [733 pruebas JVM debug](jvm.csv) y 21 pruebas instrumentadas dirigidas. La batería instrumentada completa queda fuera de esta ejecución.
- [96 comprobaciones de encuadre](oneplus/previewBounds.log) con un mínimo de 53 px superiores y 30 px inferiores en el lienzo de prueba de 820 × 492. Se incluyen ambas edades y estilos.
- [Transacciones y compra concurrente](oneplus/rollbackAndConcurrentAdultPurchase.log) · [Compra y evolución](oneplus/buyAndGrow.log) · [Reapertura](oneplus/reopenAdultWardrobe.log) · [14 pruebas de crecimiento](oneplus/growth.log). Con 249 monedas faltó una. Con 287 se pudo cancelar sin gasto y confirmar una sola compra, quedando 37. También se ensayó la compra de adulto con saldo exacto en una base aislada.
- [Probador](oneplus/shop.log) · [Escritorio](oneplus/desktop.log) · [Botones del armario con el servicio activo](oneplus/handoff.log). Se descartó la ejecución interrumpida por ADB. El informe utiliza la repetición completa sin combinar sus mediciones con las de la sesión parcial.
- Ambas APK temporales se retiraron y se verificó la ausencia del paquete. La instalación habitual se mantuvo intacta.

## Reproducción

Preparar una copia de compilación con los mismos fuentes en `build/patito-marinero/fase7/android`, sufijo debug `.backupqamarino7` y una instalación temporal nueva en el dispositivo configurado. Compilar las tareas `:app:assembleDebug`, `:app:assembleDebugAndroidTest` y `:app:testDebugUnitTest`. Conceder superposición solo a la copia y volver al lanzador. Desde la raíz, ejecutar en orden los scripts de `tools/patito_marinero/fase7` con Bash. Empezar por `oneplus.sh`, seguir con `live.sh shop`, `live.sh desktop`, `live.sh handoff` y terminar con `proof.sh`. Verificar los resultados y desinstalar la instrumentación y la copia temporal. Los scripts mantienen la instalación entre pasos para conservar el saldo, la compra y el permiso.
