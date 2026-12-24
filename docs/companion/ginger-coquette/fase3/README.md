# Ginger Coquette · Fase 3

[Visor interactivo](index.html) · [Trepador y ovillo](hogar.mp4) · [Aseo, salto y cuidados](detalle.mp4) · [Fase 2](../fase2/README.md)

A la izquierda está Ginger bebé, con el factor de crecimiento 0,70. A la derecha está la adulta. Los dibujos de Coquette llevan el vestido y el lazo integrados. Se conservan como originales de trabajo fuera del APK de PixelPals.

![Ginger durante la pausa en la plataforma intermedia](trepador.jpg)

## Qué mirar en los vídeos

| Vídeo | Tiempo | Acción |
|---|---|---|
| Hogar | 0–12,92 s | Aproximación, subida por los tres niveles, balanceo del pompón, aseo en la plataforma intermedia y arriba, salto de bajada y regreso. La bebé tarda algo más. |
| Hogar | 12,92–19,44 s | Acecho, dos golpes al ovillo, persecución y saltos. El ovillo vuelve a su sitio. |
| Detalle | 0–2,43 s | Aseo, acecho, impulso, vuelo, aterrizaje y pose de arrastre. Referencia arriba y Coquette debajo. |
| Detalle | 2,43–11,43 s | Comida y juego. |
| Detalle | 11,43–18,43 s | Caricias y limpieza. La bebé sacude la cabeza y la adulta se pasa una pata por la cara. |
| Detalle | 18,43–26,43 s | Descanso y medicina. |

La prueba del hogar muestrea ambos controladores cada 40 ms. La comparación de detalle conserva las [duraciones de las hojas originales](clips.csv), con redondeo de hasta 10 ms al convertir a 50 fotogramas por segundo. Los seis cuidados suman 24 s. El visor permite detener el vídeo y avanzar o retroceder un fotograma.

## Ajustes

- [Aseo](aseo.png). M1 reutiliza el dibujo corregido con una sola pata levantada y tres apoyadas. Se igualó la altura de M0 y M1 a 352 px en la bebé y 344 px en la adulta, conservando el centro de la silueta sentada. También se revisaron las patas de C10 y C12–C14 de la adulta.
- [Salto](salto.png). M8–M10 preparan el ataque, M11 recoge las patas, M12 se estira y M13–M14 recuperan el apoyo. El extremo inferior visible de M12 queda en 323 px en bebé y 301 px en adulta, como en la referencia de cada edad. El resto de las poses de movimiento se apoya en 368 px y los cuidados en 238 px. Se mide con alfa superior a 38/255. Se limpió el ruido de baja opacidad en el fondo de las celdas nuevas y se verificó una banda exterior de al menos 4 px totalmente transparente.
- [Ovillo antes](ovillo-antes.jpg) y [después](ovillo-despues.jpg). Con la misma semilla 42, en el fotograma 402 la separación horizontal entre los centros de Ginger y el ovillo pasó de 43,37 a 296,63 unidades en la bebé y de 2,10 a 337,90 en la adulta. El [controlador del ovillo](../../../../app/src/main/java/com/pixelpals/app/feature/home/GingerYarnPlay.kt) solo protegía el último aterrizaje. Ahora comprueba cada aterrizaje posterior a la persecución contra el destino actual del ovillo. El contacto intencionado durante el golpe se mantiene. El cambio afecta a Ginger en Inicio con y sin vestido. La ruta usada fuera del hogar no activa este ajuste.

## Hojas preparadas

| Edad | Movimiento, celdas de 384 px | Cuidados, celdas de 256 px |
|---|---|---|
| Bebé | [19 posiciones originales](bebe-movimiento.png) y [2 giros opcionales](bebe-giro.png) | [24 posiciones](bebe-cuidados.png) |
| Adulta | [24 posiciones](adulta-movimiento.png) | [24 posiciones](adulta-cuidados.png) |

Se conservan 91 posiciones de los atlas de referencia y dos variantes de giro de bebé para el prototipo. M2 y M3 de la adulta completan la hoja por compatibilidad. El descanso activo de la adulta usa M18–M21. [Fuentes e instrucciones artísticas](prompts.md).

## Validación y límites

- [Resultado de Android](instrument.log) y [traza](timeline.csv). El OnePlus NE2213 dibujó en un Canvas fuera de pantalla los 486 fotogramas del hogar con ambas edades y las 34 comparaciones de detalle. Se revisaron las hojas completas, muestras del recorrido y las poses de contacto. Se usaron GingerTreeVisit y GingerYarnPlay del proyecto con memoria neutra, los objetos y fondo del hogar y una cámara de ensayo. Se retiró el paquete temporal com.pixelpals.qa.gingercoquette3. La instalación habitual se mantuvo intacta.
- [Pruebas JVM](tests.log). Se ejecutaron los seis métodos de [GingerYarnPlayTest](../../../../app/src/test/java/com/pixelpals/app/feature/home/GingerYarnPlayTest.kt) con JUnit 4.13.2 y las clases compiladas para el ensayo. La prueba nueva falló antes del cambio y pasó después. Cubre dos edades, seis ubicaciones y 48 semillas, con una separación mínima exigida de 170 unidades tras cada salto de persecución.
- [Mediciones](cells.csv). Desde la raíz se pueden repetir los controles con `node tools/ginger_coquette/full/check.mjs`. El [compilador del ensayo](../../../../tools/ginger_coquette/build.sh) admite `bash tools/ginger_coquette/build.sh build/ginger-coquette-3/build full`. [Preparación de hojas](../../../../tools/ginger_coquette/full/Atlas.kt) · [Instrumentación](../../../../tools/ginger_coquette/full/FullReview.kt) · [Exportación](../../../../tools/ginger_coquette/full/export.sh). El visor se comprobó en Chrome sin conexión a 360 y 1280 px de ancho.
- Queda pendiente integrar el conjunto en la app y comprobarlo en el flujo real de cuidados con utensilios, escritorio, tienda y evolución. La prueba aislada no mide rendimiento, memoria ni batería. El lazo cambia de lado al reflejar la figura y hay variación de volumen en la falda y el pelaje entre dibujos. La prueba física cubre un recorrido reproducible. Las demás trayectorias se validaron por sus coordenadas.
