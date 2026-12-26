# Patito Marinero · Fase 6

## Tienda y armario

Con Patito seleccionado, abrir **Tienda → Extras → Conjuntos → Probar gratis**. Se puede comparar el aspecto original y el marinero de pie, caminando, volando o nadando. El probador solo conserva las dos hojas de la edad que se está viendo. El selector bebé/adulto cambia la vista previa y deja intacta la partida. Se retiró el interruptor de la fase 5. La vista previa de instrumentación es temporal y no lee la antigua preferencia de depuración.

[Catálogo y probador](probador.jpg) · [Comparativa de edades y estilos](comparacion.jpg) · [Compra y armario](compra.jpg)

La compra de `look_patito_marinero` cuesta **1.500 monedas** y cubre las dos edades. Se ha conservado la propuesta de [fase 1](../fase1/README.md). Conviene revisar el precio antes de publicar, dado que en la otra rama los cinco conjuntos anteriores rondan las 200–250 monedas.

- La confirmación indica cuánto quedará. Con saldo insuficiente, informa de la diferencia y ofrece ir a Monedas.
- La transacción de Room guarda la propiedad y descuenta el importe una sola vez. Un fallo de inserción revierte la operación. Comprar y equipar son acciones distintas.
- **Abrir armario** permite equipar o quitar el traje sin volver a pagar. Los tintes y flotantes se conservan en pausa y las auras siguen disponibles. Al cambiar la selección se solicita la recarga del escritorio.
- La rama activa es `feat/mejoras-onboarding-review`. Se adaptaron la interfaz y la transacción de `feat/extras-corgi` sin fusionar ramas. El catálogo de conjuntos de esta rama contiene solo Patito.

## Incidencias y comprobaciones

El gorro del adulto se recortaba en el punto más alto del vuelo. Se reservó espacio por encima de la cabeza manteniendo una escala constante por etapa entre poses. La prueba de márgenes dibuja el mismo componente del probador sobre un fondo transparente de 820 × 492 px. Registra 24 muestras por combinación de etapa y estilo con umbral alfa 32. Los CSV de [bebé original](oneplus/baby-original.csv), [bebé marinero](oneplus/baby-sailor.csv), [adulto original](oneplus/adult-original.csv) y [adulto marinero](oneplus/adult-sailor.csv) permiten revisar los márgenes superior e inferior. Se separó esta prueba del diálogo visible porque la primera medición sobre la vista en uso se quedó esperando.

La primera prueba al reiniciar falló en una aserción conjunta de etapa y traje. El guardado de etapa usaba una escritura asíncrona. Se endureció el guardado compartido por todas las mascotas para esperar la escritura en un hilo de E/S antes de anunciar la evolución. La prueba final termina la primera sesión justo al evolucionar y comprueba por separado edad, selección, propiedad y saldo en un proceso nuevo.

## Validación reproducible

Se utilizó un OnePlus NE2213 y una compilación debug aislada con sufijo `.backupqamarino6`. Las capturas son de las vistas de la tienda y del diálogo en el dispositivo. Los botones se accionan mediante instrumentación. Se usaron monedas locales de la copia temporal. La validación no incluye pagos de Google Play, la ventana sobre el lanzador real ni toda la batería instrumentada.

1. Preparar una copia de compilación en `build/patito-marinero/fase6/android` con los mismos fuentes y el sufijo indicado. Ejecutar `:app:assembleDebug`, `:app:assembleDebugAndroidTest` y `:app:testDebugUnitTest`. [Resultado JVM](jvm.csv).
2. Desde la raíz, ejecutar `bash tools/patito_marinero/fase6/oneplus.sh`. Verifica que el paquete temporal no exista, instala las APK, ejecuta las pruebas en procesos separados y desinstala las dos APK al terminar.
3. Ejecutar `bash tools/patito_marinero/fase6/proof.sh` para reunir las capturas, los CSV y los resultados. [Encuadre](oneplus/previewBounds.log) · [Transacciones](oneplus/rollbackAndConcurrentAdultPurchase.log) · [Compra y evolución](oneplus/buyAndGrow.log) · [Reapertura](oneplus/reopenAdultWardrobe.log) · [Regresión de crecimiento](oneplus/growth.log).
