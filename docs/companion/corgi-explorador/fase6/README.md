# Corgi Explorador · Probador, compra y armario

[Plan](../../PLAN-LOOKS-CORGI.md) · [Evidencia de Android](oneplus.txt) · [Pruebas de compra y armario](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/ExplorerWardrobeTest.kt)

Con Corgi seleccionado, abre **Tienda → Extras → Conjuntos → Probar gratis**. Compara original y Explorador en la misma pose. Los controles de edad, marcha y giro son locales al probador. La mascota sigue en su etapa actual. Con movimiento reducido se muestran poses fijas.

![Corgi bebé y adulto con su aspecto original y con el conjunto](comparativa.jpg)

## Compra y uso

**200 monedas** desbloquean las dos edades y las dos superficies. La confirmación indica el saldo restante. El conjunto aparece en **Mis extras → Abrir armario** y se puede equipar o quitar sin pagar otra vez. Los tintes y flotantes seleccionados se conservan en pausa y las auras siguen visibles. El interruptor de prueba de Inicio de la fase 5 se retiró.

![Compra, confirmación, conjunto adquirido y equipamiento](compra.jpg)

La [tienda](../../../../app/src/main/java/com/pixelpals/app/feature/store/StoreUiState.kt) distingue compra y equipamiento. El [repositorio](../../../../app/src/main/java/com/pixelpals/app/data/repository/PixelPalsRepository.kt) comprueba especie y propiedad, valida los recursos antes de cobrar y registra el producto y el débito en una única transacción de Room. El identificador es `look_corgi_explorer`. La preferencia del armario es independiente del extra tradicional y del registro de crecimiento. Como el resto de compras con monedas, la propiedad es local y no forma parte del archivo de progreso ni de Restaurar compras de Play.

## Validación en OnePlus NE2213

Se usó una instalación debug aislada con monedas de prueba. Los componentes Android se dibujaron en lienzos fuera de pantalla. Se probaron los botones del probador con el modelo de la tienda, el repositorio y la base de datos. Se retiraron las instalaciones de prueba, sin cambiar permisos ni la partida habitual.

| Prueba | Resultado |
|---|---|
| Probar, cambiar etapa y comparar | Sin cobro ni cambio de etapa en la partida. [Tarjetas](tienda.png) y [giro de ambas edades](giro.png). |
| Saldo de 199 monedas | Venta rechazada. La interfaz indica que falta una moneda. |
| Cancelar, confirmar y equipar | Cancelar conserva 237 monedas. Confirmar deja 37. Equipar y quitar no cambian ese saldo. |
| Tres compras concurrentes | Una compra y dos respuestas de producto ya adquirido. |
| Fallo al escribir el producto | Una base de prueba en memoria rechazó la inserción tras el débito. Se revirtió la operación y quedaron las 237 monedas. No se llenó el almacenamiento físico. |
| Evolución | Un registro de prueba de ocho días con vínculo 35 y cinco cuidados pasó la comprobación de crecimiento del repositorio. El adulto conservó el conjunto. La escena se revisó aparte en dos fotogramas. |
| Reinicio del proceso | Se detuvo la copia temporal y se inició una instrumentación nueva. Se recuperaron la propiedad, el conjunto equipado, la etapa adulta y el saldo. Quitar el conjunto recuperó el extra anterior. |
| Paquete incompleto | Una compilación de prueba sin la primera tira de cuidados de adulto rechazó la compra en bebé. Al instalarla sobre una compra existente se conservó la propiedad, sin segundo débito, y se pudo dibujar la mascota original. |

[Inicio](inicio.jpg) · [Escritorio y sueño](escritorio.png) · [Seis cuidados en ambas superficies](cuidados.png) · [Evolución](evolucion.png)

**Compilación y cobertura.** Gradle 8.13 sin conexión, debug y AndroidTest, 730 pruebas JVM debug en verde. Compilación Kotlin y combinación de recursos de release correctas. El registro del móvil recoge 23 ejecuciones dirigidas correctas en cinco tandas, incluida la misma prueba de paquete incompleto con y sin propiedad. No se ejecutó toda la batería instrumentada.

**Arte y tamaño.** Se mantienen las 94 poses de la fase 4. La evolución utiliza las celdas M0 de 512 px de las dos láminas de la fase 1, empaquetadas en WebP a calidad 96 por el [compilador de recursos](../../../../tools/corgi_explorer/pack/encode.cpp). Los dos originales de evolución codificados ocupan 116 884 bytes. Los 29 archivos del conjunto suman 2 982 276 bytes (2,84 MiB) y se incorporan a ambas variantes. Esta cifra excluye el código y no mide la descarga de Play.

**Pendiente de validación.** Comprobar el recorrido con el diálogo dentro de la tienda visible y el servicio de superposición sobre el lanzador real. Medir tiempos de fotograma y memoria en uso prolongado según la fase 7. Esta fase no publicó la app ni sustituyó la instalación habitual.
