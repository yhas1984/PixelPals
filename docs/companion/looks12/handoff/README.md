# Lumi Guardián Astral y Ginger Coquette en el OnePlus

## Control en orden inverso

Cada vuelta empieza por Lumi bebé, sigue con Lumi adulto y termina con Ginger bebé y adulta. Se distinguen tres compilaciones del mismo paquete de prueba. Los prefijos identifican el SHA-256 de cada APK.

| Compilación | Cambios incluidos | APK |
| --- | --- | --- |
| base | Referencia anterior a la reducción de los atlas | `f88acce3a56e` |
| prior | Atlas a 192 px, decoración bajo demanda y cachés limitadas | `60100abb65f7` |
| fixed | Añade la carga de herramientas al abrir cuidados y las señales compartidas | `5c12ea1ae51e` |

Las señales de la mano y la esponja solo utilizan el centro de celdas de 512 px. Se conserva el recorte original de 172 px por lado. Cada señal se comparte mientras se usa. Las referencias débiles permiten liberar las imágenes cuando se cierran las vistas. El panel de cuidados conserva el dibujo completo de las herramientas mientras está abierto. Al cerrarlo se cancelan sus cargas y se sueltan sus referencias.

## Escena controlada de día y noche

`LookPeakTest` con `-e focus lumi-ginger` construye las vistas de Inicio y de la mascota de escritorio con semilla fija. La prueba comprueba que las dos vistas usan el mismo banco de movimiento. El escritorio de esta prueba se dibuja fuera de pantalla. Se cuentan las imágenes distintas mediante `allocationByteCount`. La cifra de gráficos de Android de esta prueba sin ventana no sirve para estimar la memoria gráfica del lanzador.

| Imágenes de las cinco señales entre ambas vistas | Original | Anterior | Corregida |
| --- | ---: | ---: | ---: |
| Bytes por pareja de vistas en las ocho escenas | [5 079 040](base-art/signals.csv) | [5 079 040](prior-art/signals.csv) | [679 040](fixed-art/signals.csv) |

Se ahorraron 4 400 000 bytes por pareja de vistas. La [lámina de control](signals-review.jpg) incluye las dos etapas y las dos iluminaciones. Cada uno de los ocho PNG de la versión corregida coincidió byte por byte con su equivalente de la versión anterior. Por separado se compararon los píxeles de cinco iconos por mascota con los recortes originales para las doce especies.

El ahorro de imágenes es una medida directa. La memoria proporcional del proceso (PSS) incluye también código, recursos compartidos, gráficos y páginas que Android puede seguir conservando tras descartar los objetos. No se deben sumar los bytes de las imágenes a la PSS.

## Inicio real sin servicio de escritorio

Se usó la actividad de Inicio con aceleración gráfica en el OnePlus. Cada compilación empezó en un proceso nuevo. El test verificó la mascota, el look, la etapa, el foco, el dibujo y la ausencia de ventanas de mascota en el proceso. Se tomaron cuatro muestras por visita con intervalos de 750 ms y tres vueltas por versión. En total, 144 muestras activas en las tres ejecuciones. La recolección explícita se limitó a los controles después de cada vuelta, fuera de las muestras activas. Ninguna de las nueve comprobaciones encontró vistas de Inicio anteriores vivas después de la recolección.

| Máximo de PSS observado en MiB | Original | Anterior | Corregida | Reducción frente a la anterior |
| --- | ---: | ---: | ---: | ---: |
| Lumi bebé | 164,07 | 150,06 | 141,70 | 8,36 |
| Lumi adulto | 168,34 | 164,31 | 145,82 | 18,50 |
| Ginger bebé | 186,00 | 171,63 | 148,80 | 22,83 |
| Ginger adulta | 187,44 | 171,17 | 147,30 | 23,88 |

Las diferencias se calculan antes de redondear. El panel de cuidados cerrado pasó de 3 504 KiB a cero y las señales de Inicio pasaron de 2 480 a 663 KiB. La reducción directa en esos dos grupos es de 5,20 MiB para una sola vista de Inicio. La diferencia restante en PSS depende también de la asignación y recolección durante cada visita. Los máximos son los de las muestras, no límites garantizados.

[Comparativa de las tres versiones](home.csv) · [Original](base-home/memory.csv) · [Anterior](prior-home/memory.csv) · [Corregida](fixed-home/memory.csv)

Para reproducir el control se usa `LooksSoakTest` con `-e homeOnly yes -e focus lumi-ginger -e rounds 3 -e intervalMs 750`. El comando `python3 tools/looks12/handoff_report.py docs/companion/looks12/handoff` comprueba el orden, la cobertura, los dibujos, los controles de liberación y el proceso de cada ejecución.

Pasaron la compilación debug, las 59 pruebas JVM seleccionadas y [21 pruebas instrumentadas](regression.log) en el teléfono. Se probó que el panel pudiera abrirse, cancelarse durante la carga y volver a abrirse con seis herramientas y las poses de la etapa correspondiente en ambos looks.

## Efecto del orden en Inicio

Se repitieron otras tres vueltas por compilación empezando por Ginger con `-e focus ginger-lumi` y el mismo control sin servicio. Las 96 muestras activas adicionales y los seis controles finales pasaron la misma verificación. El [segundo resumen](forward.csv) se regenera pasando los argumentos `prior-forward-home fixed-forward-home` después del directorio.

| Máximo observado en MiB | PSS anterior | PSS corregida | Gráficos anteriores | Gráficos corregidos |
| --- | ---: | ---: | ---: | ---: |
| Ginger bebé | 149,18 | 144,69 | 3,41 | 3,42 |
| Ginger adulta | 162,61 | 146,30 | 3,62 | 3,69 |
| Lumi bebé | 169,60 | 151,34 | 3,52 | 3,64 |
| Lumi adulto | 167,97 | 150,96 | 3,74 | 3,83 |

En ambos órdenes bajaron las medianas y los picos de PSS de los cuatro casos en Inicio. Empezar por Ginger elevó los picos de Lumi incluso con la corrección. La posición en la vuelta influye en la medición. La PSS de la primera mascota se toma tras el arranque o tras un control de liberación, mientras que la segunda se carga después de dos visitas sin ese control. Los contadores gráficos subieron hasta 0,12 MiB en el recorrido iniciado por Ginger. Una sola ejecución por versión y orden no permite determinar si esa variación pequeña es sistemática.

## Validación visual y alcance

En una [vuelta independiente](live-home.log) se capturaron las cuatro [escenas de Inicio del OnePlus](live-home.jpg). En la fila superior está Lumi y en la inferior Ginger, con bebé a la izquierda y adulto a la derecha. Se aprecian las dos tallas, las prendas y los accesorios completos. Las capturas se excluyeron del cálculo de memoria.

## Con el escritorio real activo

El OnePlus estaba alimentado por USB. En cada visita se verificaron la etapa, el look y una única ventana de tipo `TYPE_APPLICATION_OVERLAY`. En Inicio, la superposición permaneció oculta y sin animación. Al cerrar la actividad se comprobó que la mascota estuviera visible y animada sobre el lanzador del OnePlus. Se comprobó el primer plano del lanzador antes y después de cada tramo de escritorio.

Cada ejecución usó un único proceso nuevo durante tres vueltas completas. Una vuelta contiene cuatro visitas y ocho tramos. Se midió cada tramo cuatro veces a intervalos de 750 ms más el tiempo de consulta. No se forzó la recolección de memoria durante los tramos. Tras cada vuelta se cerraron las vistas, se solicitó la recolección dos veces y se comprobaron las referencias débiles de las vistas y fotogramas retirados. Esos puntos de control no entran en las medianas ni en los máximos.

Los dos órdenes usan los mismos tiempos. En ambos se visita primero al bebé y después al adulto de cada especie. Se invierte únicamente el orden de las especies. La primera visita de cada vuelta parte de un proceso recién iniciado o de un control de liberación. Una diferencia entre edades también puede depender de esa posición.

### Ginger primero, con la superposición activa

| Máximo de PSS en MiB | Inicio anterior | Inicio corregido | Escritorio anterior | Escritorio corregido |
| --- | ---: | ---: | ---: | ---: |
| Ginger bebé | 158,45 | 148,53 | 154,79 | 144,80 |
| Ginger adulta | 177,52 | 158,73 | 164,03 | 148,31 |
| Lumi bebé | 189,05 | 165,28 | 165,21 | 150,42 |
| Lumi adulto | 188,35 | 164,85 | 165,07 | 149,93 |

[Comparación en KiB](launcher-forward.csv) · [Mediciones anteriores](prior-forward/memory.csv) · [Mediciones corregidas](fixed-forward/memory.csv)

Los máximos de Lumi bajaron 23,77 y 23,50 MiB en Inicio, y 14,79 y 15,14 MiB en el escritorio, en bebé y adulto respectivamente. Las medianas de PSS también bajaron en los ocho casos. Se comparan ejecuciones de la misma sesión, sin mezclar los máximos de sesiones anteriores ni las tomas de imágenes.

### Qué se conserva entre visitas

Con el panel cerrado, la referencia mantenía 3 504 KiB de herramientas. Con Inicio abierto y la mascota del servicio oculta, los dos juegos de señales sumaban 4 960 KiB de imágenes distintas. La corrección redujo esos grupos a cero y 663 KiB, respectivamente. Son 7,62 MiB menos en las imágenes observadas. En el escritorio visible se midieron solo las señales de la vista de escritorio, que pasaron de 2 480 a 663 KiB. No se suma esa diferencia al ahorro de Inicio.

Al cambiar de etapa o especie, en 64 de las 96 muestras de Inicio de la versión corregida aún se podía acceder a fotogramas de una visita anterior mediante referencias débiles. En las 96 muestras de escritorio ya no quedaban fotogramas anteriores. Las seis comprobaciones al finalizar cada vuelta dieron cero vistas y cero fotogramas anteriores. Esto es compatible con una liberación diferida. No garantiza la ausencia de otras fugas ni permite atribuir toda la diferencia de PSS a un recurso específico.

Un [intento de referencia](attempt.log) se detuvo en la comprobación de mascota, etapa, visibilidad y foco de Inicio. Al consultar el estado del teléfono había otra actividad en primer plano. Sus tres muestras se excluyeron del análisis.

### Lumi primero, con la superposición activa

| Máximo de PSS en MiB | Inicio anterior | Inicio corregido | Ahorro en Inicio | Escritorio anterior | Escritorio corregido | Ahorro en escritorio |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Lumi bebé | 158,45 | 153,11 | 5,34 | 154,59 | 149,46 | 5,13 |
| Lumi adulto | 178,33 | 163,70 | 14,63 | 163,00 | 151,75 | 11,25 |
| Ginger bebé | 187,13 | 167,56 | 19,57 | 162,82 | 151,98 | 10,84 |
| Ginger adulta | 186,08 | 165,90 | 20,18 | 164,78 | 152,32 | 12,46 |

[Comparación en KiB](launcher-reverse.csv) · [Referencia original](base-reverse/memory.csv) · [Mediciones anteriores](prior-reverse/memory.csv) · [Mediciones corregidas](fixed-reverse/memory.csv)

Los máximos y las medianas de PSS bajaron al comparar la corrección con la versión anterior en las dos edades de ambas mascotas y en ambas superficies. La posición dentro de la vuelta sigue influyendo. Con la corrección, el máximo de Lumi bebé en Inicio fue de 153,11 MiB al empezar por Lumi y de 165,28 MiB al empezar por Ginger. En escritorio fueron 149,46 y 150,42 MiB. En el recorrido inverso fue Ginger quien alcanzó el máximo de Inicio.

La columna `summary.graphics` de Android no equivale a la memoria de las imágenes decodificadas ni a la PSS. Sus máximos bajaron en los ocho casos empezando por Ginger. Empezando por Lumi bajaron en los dos casos de Lumi bebé y subieron en los otros seis. Las mayores subidas fueron de 0,80 MiB para Ginger bebé en Inicio y 0,61 MiB para Lumi adulto en escritorio. No hay evidencia de un ahorro uniforme en ese contador. Los bancos de movimiento no cambian de tamaño entre las versiones anterior y corregida. Los máximos de cada métrica pueden corresponder a instantes distintos.

### Reproducción de la prueba con el lanzador

Se usaron los mismos argumentos de `LooksSoakTest` salvo el orden, con `-e rounds 3 -e intervalMs 750 -e capture no` y sin `homeOnly`. La secuencia de ejecuciones completas fue corregida con Lumi primero, corregida con Ginger primero, anterior con Ginger primero, anterior con Lumi primero y original con Lumi primero. Cada ejecución aporta 96 muestras activas y tres controles. Las 480 muestras de las cinco ejecuciones se conservan por separado. Los quince controles terminaron sin vistas ni fotogramas anteriores accesibles a través de las referencias observadas.

| Orden | Argumento | Directorios para el informe |
| --- | --- | --- |
| Lumi y Ginger | `-e focus lumi-ginger` | `base-reverse prior-reverse fixed-reverse` |
| Ginger y Lumi | `-e focus ginger-lumi` | `prior-forward fixed-forward` |

Para regenerar cada CSV se añaden los directorios de la fila al comando `python3 tools/looks12/handoff_report.py docs/companion/looks12/handoff`. Los valores de las tablas están en MiB, calculados dividiendo los KiB entre 1 024. La corrección también quedó por debajo de la referencia original en todas las medianas y máximos de PSS empezando por Lumi. Los datos se limitan a un teléfono, una ejecución completa por versión y orden, y transiciones breves.

### Revisión visual en el lanzador

La [lámina del OnePlus](launcher.jpg) muestra Inicio a la izquierda y la vista de escritorio a la derecha, en orden Lumi bebé, Lumi adulto, Ginger bebé y Ginger adulta. Las imágenes de escritorio son dibujos de la propia vista mientras estaba asociada al lanzador real. Se presentan sobre un fondo de contraste para excluir los iconos y el fondo privados. En estas poses se ven completos el orbe y la capa de Lumi y el lazo y el vestido de Ginger. Las capturas son de momentos diferentes, sin sincronizar la animación entre superficies. La [vuelta de capturas](launcher.log) usó un proceso aparte y quedó fuera de las estadísticas.

Se retiraron la copia temporal, su instrumentación y los archivos de registro de esta sesión en el OnePlus. Se comprobó que la instalación habitual seguía en `2.7.26-debug`, con su permiso de superposición y la misma fecha de actualización.
