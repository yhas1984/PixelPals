# Memoria y estabilidad de los 12 looks en el OnePlus NE2213

**Se validaron las 48 combinaciones de mascota, etapa y superficie en siete vueltas completas. Quedó pendiente terminar las cuatro vueltas en un mismo proceso.** El máximo consecutivo fue de tres. Los recorridos usaron una copia debug aislada con el móvil conectado por USB.

## Resultados

Las vueltas completas sumaron 54 min 57 s en tres procesos independientes. Incluyen 168 visitas a Inicio con la superposición en pausa y 168 al escritorio con una única superposición activa sobre el lanzador real. Se comprobaron los recursos del look, la etapa, el dibujo y la retirada del servicio. Se tomaron 1.344 muestras en pantalla y siete controles de liberación. La memoria proporcional del proceso (PSS) incluye la app y la instrumentación.

| Medida en MiB | Inicio | Escritorio |
| --- | ---: | ---: |
| Mediana de PSS | 181,78 | 172,29 |
| PSS máximo observado | 217,21 | 199,53 |
| Máximo de la categoría gráfica de Android | 8,65 | 7,16 |
| Mayor tamaño de imágenes de movimiento | 7,12 | 7,12 |

Los máximos de PSS se midieron con Ginger Coquette adulta y los gráficos con Lumi Guardián Astral bebé en Inicio y adulto en escritorio. Los valores corresponden al proceso en ese momento. Por sí solos no permiten atribuir el consumo al traje. Las columnas de memoria se solapan y no se suman.

El tamaño de las imágenes principales de movimiento fue constante para cada combinación. En los siete controles tras detener el servicio y solicitar recolección quedaron **cero vistas anteriores de Inicio y cero ventanas de mascota** en las referencias débiles. La PSS tras la liberación osciló entre 149,84 y 153,55 MiB. En el último proceso, la mediana durante el uso de Inicio subió de 176,18 a 189,43 MiB entre la primera y la tercera vuelta. Tras liberar las vistas pasó de 152,56 a 150,69 MiB. No se observó acumulación progresiva tras el cierre en esas tres vueltas. Conviene vigilar el consumo durante el uso prolongado de Inicio, sobre todo con Ginger.

## Interrupciones y alcance

| Proceso | Tiempo hasta el último control completo | Vueltas completas | PSS tras cada vuelta, en MiB |
| --- | ---: | ---: | --- |
| 27957 | 27 min 09 s | 2 | 152,80 → 152,87 |
| 10418 | 11 min 08 s | 2 | 149,84 → 152,84 |
| 20421 | 16 min 40 s | 3 | 152,56 → 153,55 → 150,69 |

El intento inicial se excluyó por una desconexión de UiAutomation tras finalizar el cliente ADB. Las tres sesiones siguientes corrieron directamente en el móvil. La comprobación del lanzador detuvo las tres y la prueba instrumentada figura como fallida. En la primera no se pudo precisar la causa del cambio. En las dos últimas se detectó otra actividad en primer plano. El último registro de Android confirmó la pausa del lanzador al abrirse una actividad ajena a la copia. No se identificaron cierres por falta de memoria ni bloqueos ANR en los recorridos analizados.

Se excluyó la vuelta incompleta de cada proceso. Las cifras no demuestran la ausencia de fugas durante horas con una misma ventana ni equivalen a una medición de autonomía. No se capturó la pantalla personal. Se desinstalaron los paquetes de prueba y se retiraron sus registros del móvil. Se confirmó que el APK debug habitual seguía coincidiendo con el local y mantenía la autorización de superposición.

## Evidencias

- [Medidas por look, etapa y superficie](by-look.csv)
- [Controles por proceso y vuelta](checkpoints.csv)
- [Método, datos crudos e interrupciones](method.md)

Desde la raíz, `python3 tools/looks12/soak_report.py docs/companion/looks12/soak --interrupted` reconstruye los dos CSV de resultados. La opción exige que los registros indiquen una interrupción durante la comprobación del lanzador. Solo incluye las vueltas con control de liberación y valida el orden y las muestras. El modo normal exige las cuatro vueltas y la confirmación de éxito del corredor.
