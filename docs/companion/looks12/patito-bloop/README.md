# Patito Marinero adulto → Bloop Ilusionista bebé

## Diagnóstico

La [prueba de doce looks](../soak-optimized/README.md) mostró una variación de 16,14 MiB en Inicio entre dos visitas a Bloop. El recorrido específico permite distinguir las imágenes pendientes de la memoria total del proceso.

- En la referencia, 14 de 36 muestras de Bloop en Inicio aún tenían 3 136 KiB de animación y 3 224 KiB de habitación y descanso de Patito. Son 6,21 MiB de imágenes en conjunto. La animación de Bloop permaneció en 1 452 KiB.
- En el escritorio de Bloop, 35 de 36 muestras conservaban 2 636 KiB de su propia habitación ya cerrada. La animación de Patito ya se había liberado en esas mediciones.
- En los controles posteriores a la recolección desaparecían las referencias anteriores. Los datos apuntan a un solapamiento temporal. La variación de 16,14 MiB del recorrido largo no se puede atribuir íntegramente a esas imágenes.

## Cambios

1. Inicio libera los fondos, objetos y láminas privadas de descanso de las habitaciones de Patito y Bloop cuando la escena cambia o se destruye. Se excluyen habitaciones con composición nocturna en segundo plano. Bloop reutiliza su animación al dormir y conserva esa imagen compartida.
2. Inicio y escritorio registran por separado el uso de la lámina de Patito Marinero. Cuando termina el último usuario controlado se recicla. Si el probador, un retrato, el descanso programado u otro consumidor sin cierre explícito pidió esa misma imagen, su vida útil queda a cargo del recolector.
3. La prueba comprueba que las dos superficies comparten la misma imagen, mide también las láminas únicas y excluye de la memoria anterior los mapas reciclados y la imagen actual reutilizada.

## Resultados en el OnePlus NE2213

Cada versión completó nueve transiciones en un proceso, repartidas en tres vueltas. Cada visita incluyó Inicio con la superposición oculta y el escritorio real del lanzador con la superposición activa. Se tomaron cuatro muestras por superficie a intervalos de un segundo. Se detuvo el servicio al terminar cada visita y se solicitó recolección solo tras cada grupo de tres transiciones. Los recorridos no incluyeron capturas durante las mediciones comparadas.

| Bloop bebé, MiB | Referencia | Solo habitaciones | Corrección completa |
| --- | ---: | ---: | ---: |
| Mediana PSS en Inicio | 143,11 | 142,92 | 138,39 |
| Máximo PSS en Inicio | 156,91 | 152,90 | 140,39 |
| Mediana PSS en escritorio | 138,88 | 135,05 | 131,97 |
| Máximo PSS en escritorio | 142,01 | 140,45 | 137,26 |
| Máximo gráfico en Inicio | 3,26 | 3,24 | 3,18 |
| Máximo gráfico en escritorio | 2,66 | 2,76 | 2,71 |

La versión intermedia retiró las imágenes de las habitaciones, pero quedaron láminas de Patito en 24 muestras de Inicio y 8 de escritorio con Bloop. Con el control de uso del atlas, las 72 muestras de Bloop registraron cero KiB de animación anterior y habitación retirada. En el sentido inverso, tres muestras de Inicio con Patito todavía mostraron la lámina anterior de Bloop. En los tres controles tras la recolección quedaron cero vistas e imágenes anteriores y la PSS fue de 122,82, 124,88 y 124,71 MiB.

La PSS mide la memoria proporcional del proceso completo, incluida la instrumentación. Los máximos son valores muestreados, pueden omitir picos más breves y corresponden a una sesión por versión. La categoría gráfica de Android se solapa con la PSS y su máximo en el escritorio de Bloop subió 0,05 MiB. La prueba acotada no reproduce el calentamiento de la sesión de doce looks.

## Evidencia

- [Resumen](resumen.csv), [referencia](duck-before/memory.csv), [ajuste intermedio](duck-after/memory.csv) y [resultado final](duck-final/memory.csv). El verificador revisa secuencia, PID, dibujo, tamaño de animación, referencias tras liberar y ausencia de imágenes de Patito en Bloop con la corrección.
- Desde la raíz del proyecto se puede reproducir la tabla con `python3 tools/looks12/transition_report.py docs/companion/looks12/patito-bloop`. Para la instrumentación se usó `LooksSoakTest` con `-e focus sailor-illusionist -e rounds 3 -e pairs 3 -e intervalMs 1000` en la copia temporal con permiso de superposición.
- [Comprobación visual](duck-live.jpg) y [mediciones independientes](duck-live/memory.csv) con `-e liveSwitch yes -e capture yes -e rounds 1 -e pairs 1`. Se cambió de mascota sin detener el servicio entre Patito y Bloop. A la izquierda está Inicio y a la derecha la vista de superposición dibujada sobre fondo neutro para excluir el fondo personal del teléfono. Las imágenes de ambas mascotas y sus prendas se ven completas.
- [Regresión Android](regression.log) de 22 pruebas, incluidos ambos órdenes de cierre de usuarios del atlas en las dos etapas, cierre duplicado, imágenes prestadas, mobiliario y edición. Pasaron también las 59 pruebas JVM seleccionadas de `tools/looks12/jvm.sh`. Se compilaron las variantes de pruebas y debug.

- [Tres cambios directos adicionales](duck-direct/memory.csv) con el servicio en marcha, sin capturas, con `-e liveSwitch yes -e rounds 1 -e pairs 3 -e intervalMs 750`. Los 24 registros de Bloop y los ocho de la comprobación visual quedaron en cero KiB de animación anterior y habitación retirada.
