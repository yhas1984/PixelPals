# Corgi Explorador · fase 7

La compra de **200 monedas** incluye bebé y adulto. El probador se abre desde **Tienda → Extras → Conjuntos** con Corgi seleccionado. Probar otra edad no cambia la etapa de la partida. Después de comprar, **Abrir armario** permite equipar o quitar el conjunto sin volver a pagar.

## Recorrido visual

- [Compra en el OnePlus](compra.jpg). El catálogo muestra 237 monedas de prueba. Cancelar conservó el saldo y la confirmación dejó 37. Se comprobó la propiedad en la base de la copia de prueba antes y después de cambiar de edad.
- [Comparación en el probador](probador.jpg). Arriba se muestra el bebé y abajo el adulto. De izquierda a derecha se ven el original, la marcha y un instante del giro. Los controles de edad y movimiento son locales al diálogo.
- [Escritorio real del OnePlus](escritorio.png). Bebé arriba, adulto abajo, original a la izquierda y Explorador a la derecha. Son instantes de actividad autónoma, por lo que las posturas pueden diferir. El servicio se ocultó dentro de la app y reapareció sobre el lanzador. Se comprobó el tipo de ventana, la identidad de la hoja de movimiento, el arrastre con la nube abierta, su cierre y la retirada del servicio.
- [Android 8 en inglés](android8.jpg). El emulador x86_64 de API 26 conservó la compra al reiniciar y actualizar. Se revisaron las dos tallas, el botón de quitar, la transparencia, el contacto de las patas, la cama y el retorno al aspecto original. El escritorio del emulador se comprobó con los renderizadores en pruebas instrumentadas. El recorrido con permiso de superposición se hizo en el OnePlus.

Las imágenes del teléfono son dibujos de las vistas de la app mientras estaban montadas y visibles. El fondo uniforme permite revisar las siluetas sin guardar el fondo personal, los iconos u otras aplicaciones. No son capturas del compositor completo de Android.

## Ajustes

El probador utiliza la cámara, la calibración y las celdas de movimiento de Inicio. Omite las hojas de cuidados, descanso y expresiones que el diálogo no reproduce. Conserva como máximo una hoja original y otra vestida de la edad seleccionada. Cambiar de edad o cerrar el diálogo libera esas referencias. La hoja vestida se puede reutilizar al equipar sin mantenerla viva desde la caché global. La compra sigue verificando la integridad del paquete y la carga completa de la edad activa antes del cobro.

En Android 8 se observó que la selección se guardaba antes de que terminara de actualizarse el catálogo. Durante la operación el botón queda bloqueado y el diálogo indica que se está actualizando el armario. La prueba espera el estado final visible tanto al equipar como al quitar.

## Peso y compatibilidad

El validador de la [fase 4](../fase4/README.md) verificó las 94 celdas del paquete de 27 archivos. Las dos imágenes de evolución añaden 116 884 bytes. Los 29 archivos ocupan 2 982 276 bytes antes de empaquetar y 2 980 092 bytes dentro del ZIP.

Dos compilaciones limpias de la misma variante debug de prueba ocuparon 178 487 532 bytes sin los recursos del conjunto y 181 472 764 con ellos. El incremento fue de **2 985 232 bytes (2,85 MiB)**. Se compararon los CRC de las demás entradas, excluidos los metadatos de firma. La prueba mantiene el mismo código en ambos APK y mide el coste de los recursos, sin estimar la descarga de Google Play ni el espacio que ocuparía una actualización diferencial.

## Cómo repetir

Se usaron Gradle 8.13 sin conexión, una compilación debug instrumentada con el formulario publicitario y el anuncio de apertura desactivados para las pruebas, el OnePlus NE2213 conectado por cable y un emulador temporal sin aceleración de CPU. No se utilizaron compras de Play ni monedas de la partida habitual.

1. Preparar una variante desechable con sufijo de aplicación `.backupqaexplorer7`. Las pruebas de escritura requieren el argumento `disposablePackage` igual al nombre completo de esa copia. Construir debug y AndroidTest juntos.
2. Ejecutar `ExplorerLiveTest#shop` sin permiso especial para recorrer catálogo, comparación, cancelación, compra, armario e Inicio. La primera ejecución necesita una copia sin propiedad previa para recorrer el pago. Volver a ejecutar en otro proceso para comprobar la compra guardada.
3. En Android 10 o superior, conceder superposición solo a la copia, dejar el lanzador visible y ejecutar `LauncherContinuityTest#explorerOnLauncher`. Con `seconds=2` comprueba la nube y registra las cuatro variantes. Con `seconds=60` mide tras tres segundos de calentamiento. El parámetro opcional `pair` selecciona una pareja de Inicio y escritorio, por ejemplo `2-ADULT-true`. Las vueltas primera y tercera empiezan por el original. La segunda invierte el orden.
4. Ejecutar `ExplorerLiveTest#shop` con `launcher=true` para comprobar los cambios con el servicio activo. Los datos se escriben en `files/phase7` dentro de la copia de pruebas. Retirar la copia y el paquete de instrumentación tras recuperar la evidencia.

El recorrido de rendimiento usa la vista Android de Inicio montada con hora y semilla de revisión fijas, y el servicio real del escritorio con decisiones autónomas. Las decisiones del escritorio y la cadencia de dibujo pueden variar entre recorridos. El recorrido visual de tienda e Inicio usa la actividad principal. Las pruebas de rendimiento se separan de las capturas para evitar que la codificación de imágenes distorsione el resultado.

## Fluidez en el OnePlus

[Resultados de las 24 ventanas](rendimiento.csv) de 60 s, tres por combinación. Se toma la mediana de los tres p95 del tiempo entre `IntendedVsync` y `FrameCompleted` en los registros HWUI de la copia. Las muestras se deduplican por instante de sincronización, con indicadores a cero y duración positiva. El p95 se calcula por rango superior. Los contadores de fotogramas lentos usan 16,67 ms como referencia fija. Los plazos reales de Android dependen de la cadencia y se registran aparte en `missed_deadlines`.

| Etapa y superficie | Original | Explorador | Variación | Más de 16,67 ms original | Más de 16,67 ms Explorador |
|---|---:|---:|---:|---:|---:|
| Bebé en Inicio | 12,050 ms | 11,858 ms | −1,59 % | 83 / 7 801 | 67 / 7 542 |
| Bebé en escritorio | 16,548 ms | 16,715 ms | +1,01 % | 228 / 4 785 | 221 / 4 522 |
| Adulto en Inicio | 12,322 ms | 12,556 ms | +1,90 % | 95 / 7 534 | 96 / 7 368 |
| Adulto en escritorio | 16,811 ms | 16,784 ms | −0,16 % | 252 / 4 698 | 277 / 5 021 |

Las cuatro comparaciones están por debajo del aumento máximo del 5 %. Al agrupar los fotogramas válidos de las tres vueltas, las variaciones son −2,64 %, +0,36 %, +2,38 % y +0,11 % respectivamente. Las diferencias pequeñas no prueban una mejora de velocidad. Se recogieron 49 271 registros válidos de HWUI frente a 55 907 avisos de dibujo. Un aviso de dibujo no garantiza un fotograma presentado. Es una medición de la app en debug en este dispositivo, sin atribuir tiempos al fondo del lanzador ni extrapolar consumo de batería.

El proceso de ADB que mantenía la primera instrumentación larga se interrumpió. Se conservaron las cuatro ventanas completas de bebé con registros válidos. Se descartó la siguiente ventana sin datos de HWUI y se repitió desde el inicio. Las diez parejas restantes terminaron en procesos de instrumentación separados. Los cambios posteriores a estas medidas afectan a los mensajes de guardado de la tienda y a las pruebas.

### Memoria en uso

Medianas del proceso en MiB, en el orden original / Explorador. El PSS incluye memoria compartida prorrateada, bibliotecas y otros componentes. La medida gráfica de Android es global para el proceso y no identifica cada textura.

| Etapa y superficie | PSS | Heap nativo asignado | Gráficos |
|---|---:|---:|---:|
| Bebé en Inicio | 159,3 / 156,4 | 53,7 / 48,2 | 3,0 / 3,2 |
| Bebé en escritorio | 143,2 / 153,9 | 36,7 / 41,2 | 2,8 / 2,7 |
| Adulto en Inicio | 158,9 / 155,2 | 53,3 / 46,9 | 3,2 / 3,0 |
| Adulto en escritorio | 145,4 / 151,3 | 38,3 / 43,9 | 2,7 / 3,0 |

Con Explorador, el escritorio conserva disponible también la hoja de cuidados y descanso. La diferencia de PSS llega a 10,7 MiB en bebé. El presupuesto de una hoja de 6 MiB se refiere a imágenes adicionales al cambiar de conjunto. Estas muestras de proceso no certifican un límite de 6 MiB para el pico total ni descartan por sí solas fugas prolongadas.

## Probador y armario con el servicio activo

[Estado visible en el armario e Inicio](inicio.jpg) · [Cama y estantería](muebles.jpg) · [Mediciones individuales](armario.csv).

Cada edad se probó con 20 alternancias entre Original y Explorador y otras 20 acciones reales de quitar y volver a equipar. Al concluir cada operación se esperó la selección persistida, el botón de la acción siguiente y la sustitución de la ventana oculta del servicio. El saldo se comprobó antes y después de cada visita a la tienda, por separado de las recompensas por cuidados. El primer recorrido de compra anterior a la optimización final registró 182 ms al abrir el probador y 258 ms al comprar. La ficha de la tienda puede haber validado el paquete antes de abrir el diálogo.

| Edad | Abrir de nuevo | Mediana de comparación | Mediana de quitar o equipar | Máximo de quitar o equipar |
|---|---:|---:|---:|---:|
| Bebé | 114 ms | 6 ms | 221 ms | 294 ms |
| Adulto | 128 ms | 6 ms | 197,5 ms | 250 ms |

Los tiempos corresponden al estado listo de las vistas, sin medir la presentación física del siguiente fotograma. En los puntos `settled` se solicitó recolección de memoria y se esperaron 450 ms con Explorador equipado. Su columna de latencia no representa una operación. La medición de fluidez no incluye esta intervención.

| Edad | PSS antes, tras 10 y tras 20 cambios | Heap nativo antes, tras 10 y tras 20 | Gráficos antes, tras 10 y tras 20 |
|---|---:|---:|---:|
| Bebé | 155,60 → 157,47 → 158,34 MiB | 49,54 → 50,47 → 50,60 MiB | 2,18 → 3,74 → 4,50 MiB |
| Adulto | 166,82 → 167,73 → 167,75 MiB | 56,10 → 56,63 → 55,97 MiB | 2,52 → 2,93 → 2,91 MiB |

Se comprobó por identidad que el atlas vestido de la vista previa se reutiliza al cargar el conjunto completo. Cada hoja de movimiento o cuidados mide 6 MiB. No se observó una nueva hoja retenida por cambio. En bebé la memoria gráfica seguía aumentando al cambio 20. Conviene prolongar la prueba con un perfilador de texturas antes de extender el sistema a más mascotas.

## Cobertura

- 730 pruebas JVM debug sin fallos ni omisiones. Compilación de debug y AndroidTest, compilación Kotlin y combinación de assets de release correctas.
- OnePlus con Android 16. Recorrido de compra, recorrido de armario con superposición, pruebas cortas de arrastre y nube, 24 muestras de rendimiento y ocho pruebas adicionales de integración, reproducción de cuidados y mobiliario. El cambio de edad del recorrido se preparó en la copia debug. La evolución con requisitos reales se comprobó en la [fase 6](../fase6/README.md).
- API 26. Recorrido de tienda antes y después del reinicio y siete pruebas dirigidas de integración y cuidados en la versión revisada. No se ejecutó toda la batería instrumentada.

## Vídeos del lanzador

[Explorador bebé, 41,6 s](bebe.mp4) · [Explorador adulto, 41,8 s](adulto.mp4) · [Registro de las pruebas](verificacion.txt).

Se usó el servicio real sobre el lanzador, con movimiento, giro, olfateo, mirada, caricias, pelota, comida, limpieza, descanso, despertar y medicina. La prueba solicita los comportamientos al controlador, deja avanzar el reloj real y prepara la condición de enfermedad únicamente en la copia de prueba. No se asignan fotogramas manualmente. El vídeo toma una muestra aproximadamente cada 80 ms y conserva el desplazamiento horizontal de la mascota y de la pelota. La etiqueta describe la acción solicitada. Las transiciones pueden prolongarse hasta el tramo siguiente. Estos clips permiten revisar el dibujo y no sirven para calcular el rendimiento.

Se descartó una primera grabación que dibujaba los cuidados con el ancho del teléfono en lugar del ancho de su ventana. Para repetir solo las secuencias se usó `ExplorerLiveTest#launcherClips` con la compra ya equipada. El grabador corregido dibuja cada ventana a su tamaño y comprueba la presencia de la mascota antes de componer la imagen. Se guardaron 509 muestras del bebé y 513 del adulto. En las capturas revisadas se mantiene la diferencia de talla y las gafas y el chaleco siguen la postura. La copia de prueba y su paquete de instrumentación se desinstalaron tras recuperar el material.
