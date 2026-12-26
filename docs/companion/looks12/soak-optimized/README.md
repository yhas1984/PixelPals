# Validación prolongada de los 12 looks optimizados

**El OnePlus NE2213 completó cuatro vueltas consecutivas en 22 min 13 s en un solo proceso** (PID 18998). La [prueba instrumentada](test.log) pasó las 96 visitas a Inicio y 96 al lanzador real. Se cubrieron los 12 looks en bebé y adulto. El cambio de cliente ADB durante la recogida de medidas no interrumpió el proceso del teléfono. No se detectaron bloqueos ANR ni cierres inesperados del proceso probado.

## Comparación con la sesión anterior

Se comparan las tres primeras vueltas con las tres vueltas completas de la [sesión anterior más larga en un proceso](../soak/fourth.csv). En ambos casos se tomaron 288 muestras por superficie, en el mismo orden y a intervalos de 1,5 s. Se excluyeron las muestras de la vuelta interrumpida de la referencia. La cuarta vuelta nueva se usa para evaluar continuidad sin mezclar duraciones. La PSS es la memoria proporcional del proceso completo, incluida la instrumentación. Los valores están en MiB.

| Medida | Inicio anterior | Inicio actual | Escritorio anterior | Escritorio actual |
| --- | ---: | ---: | ---: | ---: |
| Mediana de PSS | 183,79 | 168,06 | 174,49 | 159,70 |
| Máximo de PSS | 217,21 | 185,34 | 199,53 | 169,99 |
| Máximo gráfico de Android | 7,89 | 7,37 | 6,41 | 6,23 |

Las medianas y los máximos de PSS bajaron en las 48 combinaciones comparadas. La mayor reducción del pico ocurrió con Ginger adulta, de 217,21 a 174,87 MiB en Inicio y de 199,53 a 166,11 MiB en escritorio. El máximo de la categoría gráfica de Android bajó en 29 combinaciones y subió en 19. La mayor subida gráfica fue de 1,23 MiB con Lumi adulto en Inicio. Estas métricas se solapan y no se suman. El orden, las poses, las cachés, la recolección y el resto de procesos del teléfono pueden afectar a la comparación. Una sesión por versión no permite atribuir toda la diferencia a un look.

## Estabilidad durante las cuatro vueltas

| Vuelta | Mediana Inicio | Mediana escritorio | PSS tras liberar | Vistas anteriores y fotogramas seguidos tras liberar |
| --- | ---: | ---: | ---: | ---: |
| 1 | 161,10 | 156,38 | 145,89 | 0 |
| 2 | 172,53 | 160,50 | 145,81 | 0 |
| 3 | 173,07 | 161,47 | 147,56 | 0 |
| 4 | 172,02 | 160,83 | 146,66 | 0 |

La mediana global de las cuatro vueltas fue de 169,73 MiB en Inicio y 160,04 MiB en escritorio. Tras el aumento inicial, las medianas de las vueltas 2 a 4 variaron en torno a 1 MiB. La PSS tras liberar acabó 0,77 MiB por encima del primer control. No hubo crecimiento sostenido entre controles.

La mayor variación local entre las vueltas 2 y 4 fue la de Bloop bebé en Inicio, cuya mediana subió 16,14 MiB. En las dos últimas visitas la prueba todavía veía una vista anterior de cada superficie durante Inicio. El banco principal se mantuvo en 1 452 KiB y las referencias se liberaron en los controles finales. Conviene repetir la transición de Patito adulto a Bloop bebé si se investiga ese salto. Por sí solo no demuestra una fuga.

### Picos de PSS por mascota en las cuatro vueltas

| Mascota | Bebé Inicio | Bebé escritorio | Adulto Inicio | Adulto escritorio |
| --- | ---: | ---: | ---: | ---: |
| Corgi | 185,34 | 165,51 | 174,43 | 165,32 |
| Ginger | 166,88 | 162,29 | 174,87 | 166,11 |
| Lumi | 183,96 | 169,99 | 183,25 | 167,35 |
| Moki | 178,03 | 162,87 | 176,45 | 164,51 |
| Taro | 176,97 | 163,86 | 179,27 | 165,15 |
| Patito | 175,27 | 160,97 | 176,80 | 165,61 |
| Bloop | 172,39 | 161,04 | 159,58 | 157,67 |
| Ángel | 162,34 | 160,47 | 171,44 | 164,13 |
| Diablillo | 175,01 | 168,17 | 163,74 | 162,84 |
| Yuki | 161,91 | 159,04 | 170,45 | 163,46 |
| Menta | 172,96 | 160,86 | 174,61 | 164,01 |
| Tela | 178,07 | 165,26 | 183,73 | 169,90 |

## Alcance y evidencias

La prueba usó una copia aislada de 2.7.27-debug (62) con el mismo código Kotlin de la aplicación instalada y las dependencias de instrumentación de `tools/looks12/build.sh qa`. Se verificaron la etapa, el look equipado, la aceleración gráfica, el redibujado, una sola ventana de superposición, la pausa durante Inicio y el lanzador en primer plano antes y después de cada tramo de escritorio. Los tamaños de los bancos de movimiento se mantuvieron constantes para cada combinación. El panel de cuidados cerrado no cargó iconos en las observaciones.

Solo se solicitó recolección y finalización tras cerrar las 24 visitas de cada vuelta. Las referencias débiles cubren las vistas y las celdas individuales de movimiento disponibles en el escritorio. El control de fotogramas no cubre los atlas monolíticos. La sesión mide ciclos de apertura y cierre. No demuestra estabilidad durante horas con una ventana permanente ni mide autonomía, ya que el teléfono estuvo conectado por USB.

Se retiraron la copia, su permiso de superposición, la instrumentación y el registro temporal del móvil. El SHA-256 de la debug habitual coincidió con el instalado antes de la prueba y su permiso siguió activo.

[Datos crudos](measurements.csv) · [Medidas por vuelta](summary.csv) · [48 combinaciones](paired.csv) · [Comparativa de tres vueltas](comparison.csv)

Para verificar el resultado y regenerar los CSV desde la raíz del proyecto se pueden ejecutar ambos comandos.

```bash
python3 -B tools/looks12/soak_report.py docs/companion/looks12/soak-optimized
python3 -B tools/looks12/soak_compare.py docs/companion/looks12/soak docs/companion/looks12/soak-optimized
```
