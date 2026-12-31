# Seguimiento voluntario de los seis artículos

El objetivo es saber si los usuarios entienden el precio, encuentran el vídeo y conservan el efecto tras probarlo. Los cinco CSV son plantillas vacías. No contienen datos de usuarios ni resultados simulados. El analizador trabaja localmente y no instala ningún sistema de seguimiento.

## Qué anotar

Copiar la carpeta a un directorio de trabajo fuera de Git. Separar las versiones, los países o los segmentos en carpetas distintas si se cuenta con datos agregados suficientes. No incluir identificadores de usuarios, cuentas, recibos, posiciones del escritorio, nombres personalizados ni registros de prueba de la tienda.

En [dias.csv](dias.csv) escribir una fila por **día natural completo** en la misma zona horaria. Usar fechas ISO AAAA-MM-DD, primero al menos siete días consecutivos de `base` y después al menos catorce de `piloto`. Registrar los días sin actividad con ceros si están confirmados. Un dato desconocido no equivale a cero.

- `activos` cuenta usuarios únicos del día. Cada persona puede contribuir una vez cada día.
- `impresiones` cuenta vídeos recompensados mostrados. `premios` cuenta concesiones confirmadas una vez por recompensa. Mantener el mismo alcance de ads durante ambas ventanas.
- `video_centimos` y `packs_netos_centimos` contienen los ingresos del día en céntimos de euro con criterios contables constantes. Separar los reembolsos en el cálculo neto y excluir ingresos de otros formatos publicitarios. No convertir una señal de premio en ingreso estimado.
- El resultado divide cada importe agregado por la suma de activos diarios y lo expresa en euros por 1.000 días de actividad individual. Las diferencias entre semanas no demuestran causalidad.

### Días con ventas en pausa

[disponibilidad.csv](disponibilidad.csv) es opcional. Si se usa, anotar una fila por fecha del tramo `piloto` y ninguna de referencia. Para cada familia registrar `abierta` si se pudieron comprar ambos artículos todo el día, `pausa` si ninguno estuvo a la venta y `mixta` si solo se pudo comprar uno, cambió la oferta durante el día o convivieron varias configuraciones. Si no se conoce la cobertura, dejar el archivo sin filas. No estimarla a partir del número de ventas.

El informe separa los días completos de oferta de los parciales y de las pausas. Los días de actividad individual en cada tramo dan contexto a la comparación y no representan impresiones. Las pausas impiden comparar directamente volúmenes de ventas entre familias. La selección al volver D1 o D7 sigue contando aunque se suspendan nuevas ventas. Las cifras de ingresos se mantienen sobre el período completo y no se atribuyen a una familia particular.

### Prueba y conservación

En [articulos.csv](articulos.csv) registrar **una fila agregada por producto** del piloto. Usar el ID de catálogo, por ejemplo `touch_bloom`. Cada participante cuenta una vez por artículo. No sumar recuentos diarios para sustituir usuarios únicos. En una sesión voluntaria hacer la deduplicación y el seguimiento antes de trasladar los totales.

| Campos | Qué cuentan |
|---|---|
| vistos, probados | Personas que vieron una tarjeta y, de ellas, quienes iniciaron el probador |
| con_saldo, compran_con_saldo | Entre quienes probaron, cuántos ya podían pagar al probarlo y cuántos de esos compraron después |
| compradores | Compradores entre quienes vieron la tarjeta, incluidos quienes ahorraron o no abrieron el probador |
| ventana_d1, ventana_d7 | Compradores para los que ha transcurrido el día siguiente completo o el séptimo día completo desde la compra |
| regresan_d1, regresan_d7 | Entre quienes tienen la ventana completa, cuántos volvieron exactamente ese día |
| equipados_d1, equipados_d7 | Entre quienes volvieron, cuántos tenían el artículo elegido al abrir, en al menos una mascota. Una pieza compatible en pausa sigue elegida |

```bash
python3 tools/store/observe_pilot.py ruta/a/observacion
python3 -B -m unittest discover -s tools/store
```

El informe separa a quienes no han vuelto de quienes volvieron y quitaron la pieza. Avisa si falta seguimiento. No clasifica ganadores, autoriza ventas ni sustituye las pruebas de estabilidad.

## Desglose del recorrido de compra

[recorridos.csv](recorridos.csv) es opcional. Se prepara a partir de sesiones observadas con autorización. No se conectan eventos a un servidor. Separa versiones, origen de la muestra y ámbito de observación por carpetas. Usa la zona horaria del equipo del análisis y cierra el período hasta ayer. El analizador rechaza fechas actuales, futuras, interrumpidas o repetidas en `dias.csv`.

Cada persona cuenta una sola vez por producto en todo el período. Agrupar localmente antes de importar y conservar solo los totales. No mezclar personas que ya tenían el artículo con quienes podían adquirirlo. Al registrar una compra, clasificar solo las pruebas anteriores a la primera compra. Un ensayo posterior a la compra no la convierte en compra tras prueba. La suma de los grupos de un producto debe coincidir con las personas únicas de `articulos.csv`. Si falta una parte del desglose, omitir ese producto del archivo opcional.

- `etapa` es la edad de la mascota en la primera exposición (`bebe` o `adulto`). `posicion` indica si la ficha estaba visible de entrada (`inicial`) o requirió desplazamiento (`desplazamiento`).
- `superficie` es la primera probada (`inicio` o `escritorio`). Clasificar el saldo al empezar a probar en `suficiente`, `1-6` o `7+`, según las monedas que falten. Si nunca se abrió el probador antes de comprar o terminar la observación, usar `sin_prueba` en ambos campos. No introducir el saldo exacto.
- `vistos` es el tamaño del grupo. `probados` cuenta quienes abrieron el probador. `completan` cuenta quienes pudieron reproducir la muestra y terminar la prueba. `ven_confirmacion` cuenta quienes llegaron a revisar el gasto. `cancelan` incluye a quien canceló y después compró. Los compradores recuperados tras una interrupción cuentan una sola vez en `compradores` y también en `recuperan`. `equipan` y `retiran` son compradores que realizaron esas acciones en ese orden.
- Para el primer recorrido de **Ganar** iniciado desde la ficha medir sucesivamente apertura, solicitud voluntaria, carga correcta, impresión, premio confirmado, regreso con premio al artículo y compra del artículo al regresar. Escribir un recuento por paso. Una persona que vuelve sin premio no entra en `regresan`. No sumar reintentos, impresiones de otras sesiones ni premios de compartir. Las impresiones totales e ingresos del período se mantienen en `dias.csv`.
- El tramo de 1–6 monedas identifica quién podría cubrir la diferencia con un solo vídeo. La oferta puede estar indisponible. No se atribuye al anuncio una compra por simple coincidencia temporal.

## Sesión de comprensión

Con voluntarios, enseñar el escaparate sin adelantar la respuesta. Darles 58 monedas de prueba y pedirles probar Pétalos al roce con una mascota y volver sin gastar. Antes de enseñarles Ganar, anotar si indican sin ayuda las tres respuestas siguientes.

1. Cuesta 60 monedas.
2. Una sola compra sirve para las doce mascotas, de bebé y de adulto.
3. Un vídeo voluntario disponible concede seis monedas. Si ya no se ofrece, hay otras formas de ahorrar.

En [comprension.csv](comprension.csv) agrupar las sesiones por las tres respuestas sin ayuda. Para cada respuesta, escribir 1 si acertó y 0 si no. En la última columna poner el número de personas que dieron esa misma combinación de respuestas. Una fila por combinación y una única participación por persona. Por ejemplo, la fila ficticia `1,1,0,2` representaría dos personas que entendieron el precio y el alcance, pero no el vídeo. No rellenar sesiones interrumpidas como si fueran errores. Mantener aparte los casos en que el anuncio no pudo ofrecerse por falta de red o cuota.

El informe exige que las mismas personas acierten las tres preguntas y avisa si todavía no hay diez sesiones completas. Las tasas de cada pregunta por separado ayudan a localizar el problema. No mezclar resultados de diseños distintos en una misma evaluación.

Pedir después que compren para guardar, pasen a otra mascota y equipen gratis. Contar por separado a quienes necesitan ayuda en cada paso. El objetivo inicial son ocho aciertos completos de diez. Usar solo pruebas autorizadas y anuncios de muestra en QA. Excluir estas sesiones de ingresos reales.

Para decidir, revisar los denominadores y los incidentes junto con la [sección 11 del plan](../PLAN-NUEVOS-PRODUCTOS.md#11-qué-medir-antes-de-fabricar-más-productos). Investigar si la tasa de prueba baja del 15 %, la compra tras prueba con saldo del 10 % o el uso entre quienes vuelven en D7 del 40 %. Una muestra insuficiente requiere observación adicional.
