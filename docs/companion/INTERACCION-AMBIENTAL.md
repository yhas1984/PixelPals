# Pequeños encuentros en los hogares

[Galería del OnePlus](../../artifacts/interaccion-ambiental/index.html) · [Recorridos](../../artifacts/interaccion-ambiental/encounters.csv) · [Pruebas Android](../../artifacts/interaccion-ambiental/instrumentacion.csv)

En Inicio, una pausa de observación puede convertirse en una reacción breve a un detalle del ambiente. La mascota sigue en su sitio. Al terminar recupera la actividad que estaba haciendo. Funciona en el hogar ilustrado, Jardín y Noche.

| Mascota | Detalle y respuesta |
| --- | --- |
| Corgi | Una hoja baja hasta el hocico mientras olfatea. |
| Ginger | Sigue con la cabeza un pétalo rosa que se aleja de sus patas. |
| Lumi | Un punto de luz se acerca al orbe y acompaña su destello. |
| Moki | Mira a una mariposa que se eleva y se aparta. |
| Taro | Estira el cuello hacia una abeja. |
| Patito | Da un saltito al ensancharse una onda en el agua. |
| Bloop | Sube junto a una burbuja y vuelve a flotar a su altura habitual. |
| Ángel | Abre las alas y se eleva al paso de una pluma. |
| Diablillo | Gira y salta hacia una chispa. |
| Yuki | Inclina el cuerpo y alza el brazo cuando brilla un copo. |
| Menta | Se balancea siguiendo una semilla que se eleva. |
| Tela | Reacciona desde un nudo cuando un destello recorre la seda. |

## Ritmo y prioridades

`HabitatEncounter` coordina el acercamiento, el gesto y la retirada. Los bebés pueden reaccionar desde los 8 segundos de escena activa y los adultos desde los 11. Después esperan entre 23 y 35 segundos los bebés y entre 31 y 43 los adultos. La espera es un mínimo. Hace falta una pausa compatible, energía suficiente y la habitación visible. Cada gesto adulto dura de 1,95 a 2,65 segundos. En bebé dura un 12 % más y la inclinación es un 15 % mayor.

`HomeSceneView` utiliza el ciclo de dibujo existente. Las invitaciones, los gestos en curso, las necesidades y el descanso tienen prioridad. Tocar, editar, pausar o cambiar de ambiente cancela la reacción. El movimiento reducido la desactiva. El encuentro no otorga recompensas ni abre cuidados ni modifica la partida. El escritorio queda fuera del cambio.

`HabitatDetails` y `HomeAmbience` mueven un elemento que ya existe. Al acercarse, las partículas aéreas pasan por delante del mobiliario del fondo y por detrás de la mascota. El agua y la nieve conservan su plano. El brillo de Tela se detiene antes del centro si ella está allí. `HomeLocomotion` utiliza poses de los atlas existentes.

## Comprobación en el OnePlus NE2213

- `HomeEncounterReviewTest` monta la vista real en una actividad de la copia de pruebas. Se ejecutó en cuatro grupos de tres especies, en ambas edades. Cada recorrido compara cinco momentos del hogar y la respuesta en Jardín y Noche. Son 168 PNG de 800 × 608, con hora de escena fijada a las 14 h y temperatura simulada de 25 °C para Yuki.
- La primera secuencia prepara una pausa reproducible. Después de la interrupción, la escena elige otra oportunidad de forma autónoma con el selector inicializado con semilla fija. `autonomousTicks` indica pasos de 100 ms simulados hasta el siguiente encuentro. Los 24 recorridos lo alcanzaron. Se comprueban también el toque, el editor, la energía baja y el movimiento reducido.
- Durante la revisión se corrigió la ocultación de la mariposa por la estantería y del brillo por Tela. Una primera ejecución se interrumpió por cierre forzado del proceso de pruebas. Durante la comprobación acelerada, las invitaciones de Corgi y Lumi usaban tiempo real mientras avanzaba el reloj simulado. La prueba final sincroniza ambos relojes.
- Las capturas son dibujos de la vista Android en el dispositivo. Sirven para revisar las poses y las capas con una distribución de muebles concreta. La prueba acelerada no mide la frecuencia de los encuentros en una sesión cotidiana ni la fluidez sostenida.

## Resultados

Pasaron [704 pruebas JVM de debug](../../artifacts/interaccion-ambiental/jvm-debug.csv) y [693 de release](../../artifacts/interaccion-ambiental/jvm-release.csv). En el teléfono se completaron 42 ejecuciones instrumentadas con éxito, incluidas las cuatro ejecuciones por grupo de la misma prueba visual. Se omitió un caso de pausa exclusivo de emulador. Es una selección de regresión. La instalación temporal y su paquete de instrumentación se retiraron al finalizar.
