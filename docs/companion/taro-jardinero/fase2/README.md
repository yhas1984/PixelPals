# Taro Jardinero · Fase 2

[Vídeo de 18 segundos](taro-jardinero.mp4) · [Atlas de bebé](atlas-bebe.png) · [Atlas de adulto](atlas-adulto.png) · [Mediciones](medidas.csv) · [Instrucciones de arte](prompts.md) · [Fase 1](../README.md)

![Giro frontal en Inicio y vista de tres cuartos en escritorio](previa.png)

La columna izquierda muestra al bebé y la derecha al adulto. La fila clara simula Inicio y la oscura simula el escritorio. El vídeo se generó en la JVM sobre fondos de contraste. Los atlas de esta carpeta son de trabajo y quedan fuera de la aplicación.

## Recorrido y revisión

| Tiempo | Acción | Qué se comprobó |
| --- | --- | --- |
| 0–2,58 s | Marcha hacia la derecha | El paso se calcula por distancia. Se redibujaron M7 y M8 del adulto para alternar la pata adelantada y se retiró una quinta pata de una versión intermedia. |
| 2,58–6,36 s | Giro, vuelta y segundo giro | El lazo del bebé y el girasol del adulto se centran en G4. Se pasa por dos vistas oblicuas de cada lado. El giro dura 0,36 s arriba y 0,60 s abajo. |
| 6,60–10 s | Entrada y salida | El sombrero se apoya en el caparazón al desaparecer la cabeza. Reaparece primero el ojo bajo el borde y el sombrero vuelve a la cabeza. Se corrigieron M16 y M23 del bebé para que se detenga con las cuatro patas abajo. |
| 10–16,40 s | Descanso | El bebé mantenía una pata levantada en M32. Ahora conserva el apoyo al entornar el ojo. La cabeza baja hasta las patas delanteras en las dos edades y permanece fuera del caparazón. |
| 16,40–18 s | Despertar de prueba | Se recorre el descenso en sentido inverso hasta volver a la postura de perfil. |

Se inspeccionaron las dos hojas y fotogramas extraídos del vídeo, incluidos el cierre del paso, los giros en ambos sentidos, la retirada de las patas y la unión de M23 con M32. En la segunda revisión se repitió la salida y el inicio del descanso con los apoyos corregidos. No se aprecian recortes ni restos blancos alrededor del ala en las vistas de contraste.

## Resultados

- 48 celdas de 384 × 384 px, con un mínimo de 16 px libres en el bebé y 10 px en el adulto. No hay píxeles con alfa en el perímetro. Cada celda tiene una sola región conectada por ocho vecinos con alfa superior a 12/255.
- El extremo inferior coincide con la línea de apoyo de 368 px en las 48 poses. El extremo derecho durante la marcha se mantiene en 340 px para el bebé y 367 px para el adulto. La parte superior del sombrero varía 5 px en cada ciclo.
- Al aplicar el factor de crecimiento 0,74, el bebé tiene menor altura y anchura visibles en las 24 parejas.
- El ensayo valida los límites del dibujo y la línea de suelo en 900 fotogramas de cuatro paneles. Hay 35 combinaciones de celda y orientación por edad y superficie.

## Correspondencia de los atlas

Cada hoja contiene cuatro columnas por seis filas. Los índices empiezan en cero. Las referencias M proceden del atlas de [bebé](../../../../app/src/main/assets/pets/taro/baby/taro_motion_v2.json) o de [adulto](../../../../app/src/main/assets/pets/taro/taro_motion_v2.json).

| Celdas | Uso |
| --- | --- |
| 0–7 | Marcha M4–M11. Se refleja el ciclo para caminar hacia la izquierda. |
| 8–11 | Giro G1–G4. Secuencia 8, 9, 10, 11, 10 reflejada, 9 reflejada, 8 reflejada. |
| 12–15 | Entrada M16–M19. Incluye la retracción completa. |
| 16–19 | Salida M20–M23. |
| 20–23 | Descanso M32–M35. |

## Alcance y reproducción

El [visor de ensayo](../../../../tools/taro_jardinero/Review.kt) compila [HomeGait](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeGait.kt), [GroundGait](../../../../app/src/main/java/com/pixelpals/app/core/motion/GroundGait.kt) y [PetArtworkScale](../../../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt). Lee la duración de los clips de las dos edades y toma la velocidad y el multiplicador de [TaroRuntimeDefinition](../../../../app/src/main/java/com/pixelpals/app/core/runtime/pets/TaroRuntimeDefinition.kt). El recorrido, la cámara, la pausa dentro del caparazón y el despertar son de prueba. En el escritorio se aplica el multiplicador de 2 y se mantiene la última pose hasta el cambio de acción. El giro utiliza siete exposiciones en el tiempo de las cuatro celdas originales.

La línea de apoyo comprueba la silueta completa. Queda por medir el deslizamiento individual de los dedos durante el desplazamiento real. Al integrar, comprobar el cambio de orientación una sola vez al final del giro, el espacio del sombrero en el overlay y el enlace con la postura de descanso del hogar. Android y el OnePlus quedan fuera de este ensayo.

Desde la raíz, con JDK 17, Gradle 8.13 disponible en la caché local y FFmpeg con libx264, ejecutar

```bash
bash tools/taro_jardinero/revisar.sh
diff docs/companion/taro-jardinero/fase2/medidas.csv build/taro-jardinero/fase2/revision/medidas.csv
```

El ensayo escribe las medidas, la portada y el vídeo de 1280 × 824 px a 50 fotogramas por segundo en la carpeta de revisión bajo build.
