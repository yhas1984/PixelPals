# PixelPals · Los doce conjuntos

Se recuperaron los recursos y las animaciones de `feat/extras-corgi` hasta `6917744`, manteniendo el probador y las comprobaciones de compra de la rama actual. Los identificadores y precios se conservaron. Los 480 archivos de los cinco conjuntos originales coinciden byte a byte con los de esa revisión. Los 550 archivos de vestuario de la versión unificada coinciden entre los dos APK y los recursos de la app.

| Conjunto recuperado | Monedas | Probador | Imágenes de movimiento en escritorio, bebé / adulto |
| --- | ---: | --- | ---: |
| Corgi Explorador | 200 | Marcha y giro | 5.888 / 5.888 KiB |
| Ginger Coquette | 200 | Marcha y giro | 4.725 / 5.400 KiB |
| Lumi Guardián Astral | 250 | Marcha, giro y magia | 7.290 / 7.290 KiB |
| Moki Ninja de Bambú | 250 | Marcha, giro, caza y camuflaje | 2.880 / 2.880 KiB |
| Taro Jardinero | 250 | Marcha, giro, caparazón y molinillo | 5.472 / 5.472 KiB |

Los otros siete conjuntos siguen a 250 monedas. Cada compra cubre las dos etapas. Se mantuvieron los formatos de imágenes propios de cada mascota para conservar los puntos de apoyo, el contacto con los objetos y las poses de sus animaciones.

## Revisión visual en el OnePlus NE2213

| Filas de arriba abajo | Probador | Lanzador real |
| --- | --- | --- |
| Corgi, Ginger, Lumi, Moki, Taro, Patito | [Tienda 1](store-0.jpg) | [Escritorio 1](launcher-0.jpg) |
| Bloop, Ángel, Diablillo, Yuki, Menta, Tela | [Tienda 2](store-1.jpg) | [Escritorio 2](launcher-1.jpg) |

En cada fila las dos primeras columnas corresponden al bebé y las siguientes al adulto. En tienda se muestran una pose inicial y una acción elegida. En el escritorio son dos instantes separados por 440 ms. Se comprobó que la ventana de PixelPals era una superposición visible y animada, con aceleración por hardware y el lanzador en primer plano antes y después de la toma. Se guardó únicamente el dibujo de la vista propia sobre un fondo de contraste, sin copiar el fondo de pantalla ni los iconos personales.

## Pruebas y alcance

- [59 pruebas JVM seleccionadas](jvm.csv) de catálogo, movimiento, descansos, interacción, posturas y escala.
- `AllLooksTest` usa una instalación aislada con saldo y mascotas de prueba. Abre la tienda, compara el conjunto con el original, comprueba el importe, compra, equipa, rechaza un segundo cobro, activa la superposición, cambia el vestuario con recarga y comprueba la evolución. Para los cinco recuperados se comprobó también que Inicio y cuidados cargan sus recursos y que se decodifican ambos retratos de evolución.
- [Mediciones individuales](memory.csv). Cada ejecución toma una muestra por superficie y etapa después de esperar 700 ms, solicitar recolección de memoria y esperar otros 400 ms. La columna `bitmap_kib` suma las imágenes de movimiento únicas visibles en el probador o en el actor del escritorio. Excluye imágenes auxiliares, por ejemplo el retrato. `pss_kib` es la memoria proporcional del proceso completo. `native_kib` mide las asignaciones nativas y `graphics_kib` es la categoría gráfica que informa Android. Las columnas no se suman.
- Estas son lecturas puntuales en debug. No establecen el máximo absoluto de memoria, el consumo energético ni la ausencia de fugas tras horas de uso. No se ejecutó toda la batería instrumentada.
- La compilación de pruebas usa la copia local de ViewPager2 1.1.0-beta02 para resolver dependencias instrumentadas sin conexión. La debug habitual conserva la configuración de dependencias del proyecto.

## Repetición local

Los scripts de `tools/looks12` se ejecutan desde la raíz con Bash. `build.sh qa` prepara el APK aislado y sus pruebas. `jvm.sh` ejecuta la selección JVM. `validate.sh` presupone ambos APK de prueba instalados, el permiso de superposición concedido y el OnePlus seleccionado con `ANDROID_SERIAL`. `proof.sh` genera las láminas y los CSV. `build.sh debug` compila el paquete habitual por separado.

## Resultado en el dispositivo

Pasaron las 59 pruebas JVM seleccionadas y los 17 recorridos instrumentados. La primera pasada cubrió las 12 mascotas en ambas etapas y superficies. En la segunda se repitieron los cinco conjuntos recuperados con la compra ya guardada. No se observaron recortes de los trajes en las poses revisadas. [Comparativa de bebé y adulto de los cinco conjuntos recuperados](recovered.jpg).

| Superficie | Muestras | Mayor PSS observado | Mayor tamaño de imágenes de movimiento | Mayor valor de la categoría gráfica de Android |
| --- | ---: | ---: | ---: | ---: |
| Probador | 34 | 131,42 MiB (Corgi bebé) | 5,75 MiB | 3,90 MiB |
| Escritorio | 34 | 161,46 MiB (Lumi bebé) | 7,12 MiB | 3,63 MiB |

Los máximos de cada columna pueden proceder de muestras diferentes. En las 20 comparaciones de la segunda pasada el tamaño de las imágenes de movimiento coincidió con la primera para la misma mascota, etapa y superficie.

Se actualizó la instalación habitual de `com.pixelpals.app.debug` a `2.7.26-debug` (61) conservando la fecha de primera instalación y el permiso de superposición. Se comprobó que ya no quedaban los paquetes temporales. El APK instalado y el local tienen el mismo SHA-256 `c89e21fab183f1aa71dfcf0ca7848f6f34c4f9858eb3c996ef3cec65523b6e37`.

## Seguimiento de memoria en Inicio y escritorio

La [validación prolongada en el OnePlus](soak/README.md) cubrió las 48 combinaciones en siete vueltas completas repartidas entre tres procesos. El máximo consecutivo fue de tres vueltas. Los resultados incluyen las interrupciones del lanzador y los controles tras retirar las vistas.

## Optimización de Ginger y Lumi

La [comparativa de memoria y dibujo de la versión 2.7.27](peak/README.md) distingue entre los recursos de la escena, los máximos gráficos de Android y la memoria proporcional de todo el proceso. Se observaron máximos gráficos inferiores en las ocho combinaciones. En aquella medición subió el máximo de PSS de Lumi al empezar por Ginger.

El [seguimiento empezando por Lumi](handoff/README.md) mide las herramientas de cuidados y las señales compartidas entre Inicio y la mascota de escritorio. Incluye ambos órdenes en el OnePlus, con y sin superposición. La corrección redujo los picos de PSS frente a la versión anterior en las dos etapas de ambas mascotas, tanto en Inicio como sobre el lanzador real. El contador gráfico mostró resultados mixtos.

## Validación prolongada tras optimizar la memoria

El [nuevo recorrido en el OnePlus](soak-optimized/README.md) completó las cuatro vueltas en un mismo proceso y reunió 768 muestras activas en las 48 combinaciones. El informe compara las tres primeras vueltas con la sesión histórica de igual duración y detalla la cuarta vuelta por separado.

## CPU y cadencia de las animaciones

La [validación en el OnePlus](pacing/README.md) compara los 12 looks en las dos etapas y superficies. Incluye dos recorridos de referencia y dos pruebas prolongadas, antes y después de ajustar las pausas de Tela.

## Ajuste de los siete casos de escritorio

La [comparación de movimiento controlado](desktop-seven/README.md) incluye las cuatro semillas por combinación, las pruebas de encuadre y arrastre y una vuelta final con los doce looks sin semillas.
