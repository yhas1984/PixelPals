# Fase 5 · CPU durante el descanso

23 de diciembre de 2026 · OnePlus NE2213, API 36 · 2.7.17-debug (52) · Rama `feat/bebes-evolucion` sobre `a45baa0` con los cambios locales de [convivencia](FASE-5-CONVIVENCIA.md).

## Resultado en una ventana real

En la actividad de previsualización, durante el sueño estable de Corgi, Ginger y Lumi, el proceso consumió **un 65,6 % menos de tiempo de CPU por segundo**. La actividad usa la escena de Inicio con aceleración gráfica. El reloj de la escena avanzó con una diferencia máxima de 2 ms respecto al tiempo de pared en cada intervalo de unos tres segundos.

| Mascota | Dibujos/s antes | Dibujos/s después | CPU antes (ms/s) | CPU después (ms/s) | Reducción |
| --- | ---: | ---: | ---: | ---: | ---: |
| Corgi | 56,0 | 12,2 | 428,6 | 152,9 | 64,3 % |
| Ginger | 57,5 | 12,9 | 351,2 | 128,7 | 63,4 % |
| Lumi | 55,6 | 12,4 | 453,0 | 142,0 | 68,6 % |
| Conjunto | 56,4 | 12,5 | 410,9 | 141,2 | 65,6 % |

[HomeDisplayProfileTest.settledRestInRealWindow](../../app/src/androidTest/java/com/pixelpals/app/feature/home/HomeDisplayProfileTest.kt) fija la iluminación de las 14 h, retira las decoraciones y coloca la mascota con energía 10 en reposo. Se midió con el reloj de Android y el tiempo de CPU acumulado del proceso. Se sumaron los tiempos de ambas pasadas y se dividieron por su duración conjunta. La ventana cuenta intervalos entre dibujos. La GPU puede presentar una cantidad distinta de imágenes.

Orden de las muestras [B1](../../artifacts/validacion-fase5/reposo/screenB1-display-rest.csv), [A1](../../artifacts/validacion-fase5/reposo/screenA1-display-rest.csv), [A2](../../artifacts/validacion-fase5/reposo/screenA2-display-rest.csv), [B2](../../artifacts/validacion-fase5/reposo/screenB2-display-rest.csv). A es la referencia y B incorpora la optimización. Se mantuvo la misma instrumentación para las dos APK dentro de esta comparación.

## Cambios

- En [Inicio](../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt), [la postura](../../app/src/main/java/com/pixelpals/app/feature/home/CompanionMotion.kt) determina la espera antes de la siguiente sincronización de pantalla. Se añaden 25 ms tras 400 ms de observación quieta y 64 ms tras 2,5 s de descanso estable. La cadencia efectiva depende de la pantalla. Se conserva el tiempo real transcurrido, con el límite previo de 100 ms por avance.
- Se conserva la cadencia habitual durante desplazamientos, giros, cambios de postura, expresiones, invitaciones, juegos y señales de necesidad. Los toques, el regreso, los cuidados y el inicio de juegos pueden adelantar una actualización pendiente. La edición, el viaje, la opción de movimiento reducido y las vistas de descanso de bienvenida mantienen sus reglas.
- En el [escritorio](../../app/src/main/java/com/pixelpals/app/PetView.kt) se consulta el horario una vez por dibujo. Durante el [sueño programado estable](../../app/src/main/java/com/pixelpals/app/feature/home/ScheduledPetSleep.kt), el primer paso comprueba interrupciones y transiciones. Los pasos restantes mantienen el reloj de sueño, la visita y la caducidad de burbujas y tesoros. Se evita repetir la cancelación de invitaciones y la consulta de preferencias. La física sigue avanzando en pasos de 1/60 s y el descanso programado conserva su cadencia de dibujo de 10 Hz.
- El alcance se limita a Corgi, Ginger y Lumi, en ambas etapas.

## Prueba acelerada de ambas superficies

[QuietRenderingTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/QuietRenderingTest.kt) usa las vistas reales fuera de pantalla con `-e profileQuiet true` y añade `-e baseline true` para la referencia. Las tres repeticiones por versión comprueban las seis combinaciones de etapa y mascota. Se mide el tiempo de CPU del hilo principal con `Debug.threadCpuTimeNanos()`. Cada cifra es la mediana de la suma por pasada.

| Operación | Antes (ms) | Después (ms) | Reducción |
| --- | ---: | ---: | ---: |
| Inicio, actualización y dibujo en lienzo de software | 3.200,9 | 860,0 | 73,1 % |
| Escritorio, actualización de la simulación | 561,6 | 177,2 | 68,4 % |

En Inicio se simularon seis segundos por combinación, con sincronización ideal de 60 Hz. Se pasó de 360 a 90 dibujos de 1000 × 760. En escritorio se procesaron 1.800 intervalos de seis pasos de física por combinación, equivalentes a tres minutos simulados. El ensayo de escritorio excluye el coste del dibujo, el compositor y el servicio real sobre el lanzador. Se comprueba que los temporizadores expiran, el reloj de descanso avanza y ambas superficies despiertan al desactivar el horario.

Orden de las muestras [B1](../../artifacts/validacion-fase5/reposo/b1-quiet.csv), [A1](../../artifacts/validacion-fase5/reposo/a1-quiet.csv), [A2](../../artifacts/validacion-fase5/reposo/a2-quiet.csv), [A3](../../artifacts/validacion-fase5/reposo/a3-quiet.csv), [B2](../../artifacts/validacion-fase5/reposo/b2-quiet.csv), [B3](../../artifacts/validacion-fase5/reposo/b3-quiet.csv).

## Regresión y versiones

Gradle 8.13 con Java 17, sin conexión. Se compararon las fuentes de la copia de prueba con las de trabajo. Pasaron 620 pruebas JVM en debug y 609 en release, sin omisiones. Los conjuntos se solapan. [QuietFrameTest](../../app/src/test/java/com/pixelpals/app/feature/home/QuietFrameTest.kt) verifica los límites de la pausa, los cambios de postura, el traslado de la cama y el despertar. La [selección de Android](../../artifacts/validacion-fase5/reposo/regression.txt) pasó 100 pruebas de 22 clases en un solo proceso. El conjunto instrumentado completo queda fuera de esta ejecución.

| APK | SHA-256 |
| --- | --- |
| A · Referencia de prueba | `1eb67a337bf5974e98bb5f0e333308387edaca2e69fb2c6861c566a7ae1cfb99` |
| B · Optimizada de prueba | `c7b02f683a8d0b148ea0b76e5500d65361c62e185bb716f97ee0f59a2978c3e5` |
| Debug de usuario | `03bd1e6ba430d8d6b75cd0ebb9e465b1cbde6279da8766ad8e5a3b1ddc101537` |

## Límites

Las muestras cortas describen el sueño estable. Queda por medir el ahorro durante una hora de actividad variada y el escritorio sobre el lanzador. El descenso de CPU no permite estimar horas de batería. El teléfono tiene una batería deteriorada y en la [medición anterior](FASE-5-CONVIVENCIA.md) el contador de carga presentó un salto. Conviene repetir la comparación energética con una batería fiable y brillo constante.
