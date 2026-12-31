# Seis extras de PixelPals en el OnePlus

**Versión 2.7.32 (67), debug.** OnePlus NE2213, Android 16, 1.080 × 2.412 px, 480 dpi. Copia de pruebas independiente. Al terminar se retiraron la instalación temporal y su instrumentación. Se verificó que la app habitual 2.7.32-debug (67) seguía instalada. No se hicieron compras ni cambios en la partida habitual.

> Esta es la referencia anterior al cambio. Consulta la [corrección y la repetición de las pruebas](ESTELAS-ONEPLUS-67.md) para ver los resultados actuales.

## Qué se comprobó

| Prueba | Alcance y evidencia |
|---|---|
| Inicio visible | [288 tomas en 48 variantes](../../../../artifacts/new-products-pilot/oneplus-67/vistas-activas.html) con la actividad en primer plano, 12 especies × 2 edades × 2 apariencias × 6 productos. [Los seis productos](../../../../artifacts/new-products-pilot/oneplus-67/rooms-art.tsv) superaron el control visual de presencia al primer intento. |
| Escritorio real | **Pendiente en esta ejecución.** Android denegó el cambio por ADB y el permiso de superposición seguía sin concederse para la copia temporal. Los ensayos de PetView de esta versión permiten evaluar dibujo, márgenes y coste de CPU. No acreditan la fluidez ni la memoria de una ventana sobre el lanzador. Las capturas anteriores de una combinación de extras corresponden a otra ejecución. |
| Dibujos de referencia | [Comparador de las dos vistas](../../../../artifacts/new-products-pilot/oneplus-67/physical/revision-oneplus.html). Para cada una de las 72 parejas de producto y mascota se puede elegir la pose fija u otros cinco instantes. Se compararon 576 poses con su referencia y 2.880 imágenes de secuencia. Se usaron las vistas de Android fuera de pantalla. |
| Pruebas independientes | [Nueve casos](../../../../artifacts/new-products-pilot/oneplus-67/matrix.log) en el dispositivo y [secuencia del probador](../../../../artifacts/new-products-pilot/oneplus-67/probador.mp4) de 408 imágenes de Corgi, Ginger y Lumi con una edad por producto. El vídeo se montó a 25 fps y no mide la cadencia del teléfono. |

Las tomas de Inicio proceden de la vista de la mascota y su hogar. La prueba espera a que Android confirme un fotograma con la ventana activa, activa el efecto de manera controlada y espera otra confirmación. A continuación dibuja la vista con y sin el producto antes de que avance la animación. Así se evita capturar contenido privado y atribuir al artículo los cambios de pose. Una diferencia de diez píxeles sirve para detectar ausencias. Para juzgar la legibilidad se revisaron las láminas.

**Hallazgos visuales.** Los toques y las auras se separan de los ojos en las muestras revisadas. Las estelas son más difíciles de distinguir a tamaño normal en [Tela bebé](../../../../artifacts/new-products-pilot/oneplus-67/device/rooms/art/44-TELA-baby-base-home.png). Pasos de miel se confunde con los tonos cálidos de la telaraña y Cola de cometa ocupa una zona pequeña. Mantendría la silueta de la araña y probaría un borde de contraste en las marcas antes de aumentar su tamaño.

## Recorte de estelas

[Abrir el comparador de bordes](../../../../artifacts/new-products-pilot/oneplus-67/physical/estelas-oneplus.html) · [Mediciones individuales](../../../../artifacts/new-products-pilot/oneplus-67/physical/trails/trails.tsv) · [Resumen por tamaño de paso](../../../../artifacts/new-products-pilot/oneplus-67/physical/edges.tsv).

El ensayo mantiene el tamaño de la vista y dibuja en un lienzo ampliado. El borde rojo indica el límite. La otra imagen simula el recorte. Cada combinación usa ambos sentidos, tres posiciones de historial y una separación de 36 ms. Se cuentan exclusivamente los píxeles que cambian frente a la misma pose sin estela. Cada celda reúne 48 variantes de una edad, una estela y una distancia. La distancia es una fracción del tamaño del cuerpo. El muestreador puede descartar posiciones cercanas. Estos son escenarios de prueba, sin estimación de la frecuencia del fallo en uso cotidiano.

En el OnePlus se usaron [240 px de sprite a 480 dpi](../../../../artifacts/new-products-pilot/oneplus-67/physical/trails/scale.tsv). No se observó pérdida en las 288 combinaciones de bebé ni en las 96 de adulto con pasos del 6 %.

| Paso en adulto | Pasos de miel | Cola de cometa |
|---|---:|---:|
| 10 % | 36/48 con recorte, hasta 13 px | 36/48, hasta 2 px |
| 12 % | 40/48 con recorte, hasta 27 px | 36/48, hasta 17 px |

Al 10 % afecta a **Corgi, Ginger, Lumi, Moki, Taro, Ángel, Diablillo, Yuki y Menta** con ambas apariencias y en los dos sentidos. Al 12 %, Bloop también pierde parte de Pasos de miel. Patito y Tela conservaron la estela completa en estos ensayos. Los toques y las auras no alcanzaron los bordes de la vista en la [matriz de poses](../../../../artifacts/new-products-pilot/oneplus-67/physical/trails/margins.tsv).

El [pintor de las estelas](../../../../app/src/main/java/com/pixelpals/app/feature/home/ExtraMotionPainter.kt#L80) desplaza cada posición anterior un 32 % adicional del tamaño del cuerpo. Al sumarse a la distancia recorrida, la marca más antigua puede exceder el margen disponible. La corrección que probaría es limitar el desplazamiento al espacio libre para la figura completa y atenuar la muestra más antigua cuando no quepa. Mantendría el tamaño de la ventana táctil. Conviene verificar también los ejes de pared y techo de Moki y los cambios de sentido.

Se conservan los [resultados con la referencia histórica de 288 px](../../../../artifacts/new-products-pilot/oneplus-67/edges.tsv) separados de la repetición a escala del dispositivo. [PetService](../../../../app/src/main/java/com/pixelpals/app/PetService.kt#L712) emplea 80 dp y [PetArtworkScale](../../../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt) calcula la ventana por especie y edad. Los valores en píxeles dependen de esa escala.

## Rendimiento en primer plano

Se completaron [dos vueltas](../../../../artifacts/new-products-pilot/oneplus-67/rooms-first-two.tsv), [directa](../../../../artifacts/new-products-pilot/oneplus-67/rooms-forward.tsv) e [inversa](../../../../artifacts/new-products-pilot/oneplus-67/rooms-reverse.tsv), de las 48 variantes de Inicio. La primera se reanudó tras 23 casos completos por un corte de la sesión ADB. Una muestra de Pasos de miel de [Tela bebé con look](../../../../artifacts/new-products-pilot/oneplus-67/device/rooms/forward/45-TELA-baby-look-home.csv) estaba inactiva al inicio de su intervalo y se excluyó. La [repetición inversa](../../../../artifacts/new-products-pilot/oneplus-67/device/rooms/reverse/45-TELA-baby-look-home.csv) sí registró el efecto. Se midieron 11.805 fotogramas en 767 intervalos válidos de 768. La tercera vuelta se paró al salir del lanzador antes de completar la primera variante. Durante los siguientes intervalos de observación el dispositivo estuvo ocupado.

| Inicio | p95 | Fuera de plazo | CPU proceso | PSS mediana | Gráfica mediana |
|---|---:|---:|---:|---:|---:|
| Sin extras | 15,72 ms | 19,59 % | 45,69 % | 160,00 MiB | 3,61 MiB |
| Pétalos al roce | 16,72 ms | 13,02 % | 48,49 % | 160,06 MiB | 3,58 MiB |
| Aro de lluvia | 16,12 ms | 15,88 % | 46,00 % | 160,32 MiB | 3,60 MiB |
| Pasos de miel | 16,20 ms | 17,91 % | 46,91 % | 160,26 MiB | 3,60 MiB |
| Cola de cometa | 16,25 ms | 15,68 % | 46,55 % | 160,10 MiB | 3,60 MiB |
| Farolitos de papel | 16,30 ms | 16,44 % | 45,89 % | 160,23 MiB | 3,65 MiB |
| Prisma de luz | 15,97 ms | 17,33 % | 46,55 % | 159,81 MiB | 3,64 MiB |
| Aro, cometa y prisma | 16,92 ms | 12,35 % | 48,20 % | 159,62 MiB | 3,65 MiB |

La [comparación por variante y vuelta](../../../../artifacts/new-products-pilot/oneplus-67/rooms-first-two-diff.tsv) muestra un aumento máximo del p95 del 7,61 % con los tres extras juntos. El mayor incremento mediano de PSS fue de 0,32 MiB y el de memoria gráfica de 0,039 MiB. No se superan los objetivos de incremento del [plan](PLAN-NUEVOS-PRODUCTOS.md) en estas dos vueltas. El porcentaje fuera de plazo de la base ya es elevado y varía según el orden del recorrido. La reducción con algunos productos no prueba que mejoren el rendimiento. Falta la tercera vuelta para cerrar la comparación.

Los tiempos miden desde el VSync previsto hasta la terminación de cada fotograma en HWUI. Los plazos se leen de Android y pueden variar. El p95 es el tiempo que no supera el 95 % de los fotogramas observados. Se excluyeron los cambios de casilla, los fotogramas repetidos de los volcados y las muestras en las que el efecto ya estaba inactivo al comenzar. La CPU corresponde al proceso, en porcentaje de un núcleo. PSS, memoria nativa y gráfica son lecturas puntuales que se solapan. Estas ventanas breves de unos 480 ms aíslan la respuesta inmediata. La animación autónoma y las distintas tasas de dibujo dificultan atribuir causalidad. No permiten certificar el reposo, el consumo de batería ni la estabilidad durante horas.

## Coste del dibujo por efecto

[Tres procesos completos](../../../../artifacts/new-products-pilot/oneplus-67/physical/costs.tsv) con una pose fija en cada variante. Se registraron 331.776 dibujos en RenderNode, con calentamiento y orden rotado. Cada cifra es la mediana de la diferencia por dibujo frente a la misma especie, edad, ropa, vista, vuelta y proceso sin extra. Se expresa en microsegundos de CPU del hilo de interfaz. No incluye la ejecución de GPU ni la presentación del fotograma en pantalla.

| Producto | Inicio | Vista del escritorio |
|---|---:|---:|
| Pétalos al roce | +29,10 µs | +31,80 µs |
| Aro de lluvia | +7,43 µs | +8,35 µs |
| Pasos de miel | +25,39 µs | +33,51 µs |
| Cola de cometa | +22,89 µs | +31,21 µs |
| Farolitos de papel | +21,58 µs | +22,96 µs |
| Prisma de luz | +17,23 µs | +23,19 µs |
| Aro, cometa y prisma equipados juntos | +50,27 µs | +59,61 µs |

La referencia sin extras tuvo medianas de 97,81 µs en Inicio y 8,39 µs en la vista del escritorio. Aro de lluvia añadió el menor coste en ambas. En el escritorio, la prioridad de revisión son las estelas por el recorte observado. La [referencia anterior](../../../../artifacts/new-products-pilot/oneplus-67/costs.tsv) usa el sprite de 288 px y se conserva fuera del cálculo.

## Cómo repetir la comprobación

- La [configuración de pruebas](../../../../tools/store/products-qa.gradle) reserva el paquete temporal terminado en `backupqaproducts`. Usar exclusivamente esa instalación con el argumento `disposablePackage` correspondiente. El ensayo prepara su propia partida.
- En [ProductsPilotDeviceTest](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/ProductsPilotDeviceTest.kt), ejecutar `clothingStageAndSurfaceMatrix` con `deviceScale=true`. Activar por separado `moments=true`, `trailBounds=true` y tres ejecuciones de `profileRoster=true`. Omitir `deviceScale` conserva la referencia histórica del escritorio.
- Para ventanas activas, [CosmeticEquipmentDeviceTest](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/CosmeticEquipmentDeviceTest.kt) ejecuta `bothSurfaces` con `pilot=true`, `visual=true` y `sweep` en los modos `art`, `forward`, `reverse` y `rotate`. La opción `roomOnly=true` limita el ensayo a Inicio. [LiveProductSweep](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/LiveProductSweep.kt) conserva solo variantes terminadas. Si se pierde el foco se interrumpe el recorrido.
- El [verificador](../../../../tools/store/verify_pilot_sweep.py) distingue las matrices de CPU y márgenes de los recorridos con ventana. Los archivos de resultados son locales y no forman parte del APK. Se pueden consultar los [registros de cada intento](../../../../artifacts/new-products-pilot/oneplus-67/device/logs/), incluidas las interrupciones.

