# Memoria emocional, aprendizaje y continuidad del vínculo

Las doce mascotas pueden aprender del diario de cuidados en Inicio y escritorio. Por ejemplo, Patito puede recordar que jugaba de bebé y desarrollar después un carácter tranquilo. En la tarjeta de personalidad se puede leer por separado qué recuerda de su infancia y por qué tiene ahora una determinada tendencia.

## Qué se conserva

| Información | Cómo influye en la mascota |
|---|---|
| Carácter actual | Se forma a partir de tres días de cuidados. Se consideran hasta 14 días activos y los cinco más recientes pesan el doble. Cada día reparte un voto entre las acciones distintas de juego, comida y caricias. |
| Recuerdo de infancia | Al evolucionar se elige la actividad compartida en más días de la etapa bebé. En caso de empate prevalece la primera. El recuerdo queda guardado aunque cambie el carácter o la actividad salga del diario reciente. |
| Emoción reciente | Conserva la prioridad sobre el nuevo gesto del diario. Un gesto de recuerdo no añade cuidados, recompensas ni otra emoción al historial. |
| Cambio de vista | El gesto ya mostrado queda registrado por mascota. La otra vista utiliza el mismo diario y continúa con sus decisiones. Cada superficie mantiene su propio encuadre y posición. |

Antes, el diario de largo plazo y la selección del recuerdo de infancia se limitaban a Corgi, Ginger y Lumi. Las otras nueve especies ya tenían emociones breves, historias y rituales. Ahora también reciben el diario mediante `CompanionRepository.sharedMoments`. `LearnedPersonality` calcula la tendencia y `PixelPalsRepository.evolvePet` consulta el diario de la etapa bebé. Se reutilizan las tablas existentes.

## Cómo se ve

- Corgi, Ginger y Lumi mantienen sus saludos propios. Cuando un recuerdo de juego requiere más energía, el saludo puede esperar a que la mascota se recupere dentro de esa visita.
- Moki, Taro, Patito, Bloop, Ángel y Diablillo usan sus expresiones de cercanía, entusiasmo y calma. Yuki, Menta y Tela aprovechan sus paradas. Cada especie conserva la postura de su edad.
- Para estas nueve especies, el recuerdo del diario puede aparecer una vez por día local, con carácter establecido, actividad de los últimos siete días y al menos 60 de energía. Se presenta cuando el gesto puede empezar. Durante las primeras 24 horas tras la evolución se prioriza el recuerdo de infancia, una vez por evolución. Puede coincidir el mismo día con un recuerdo previo de bebé.
- El carácter cambia las probabilidades de elegir actividades libres. Se conservan las reglas de variedad y la actividad característica. Las rutinas de rincón favorito siguen correspondiendo a Corgi, Ginger y Lumi.
- Un adulto anterior a este cambio puede aprender de su diario disponible. Si su evolución no guardó un recuerdo de infancia, la tarjeta omite ese apartado. No se reconstruye el pasado con cuidados posteriores.

## Validación visual y de continuidad

`RosterBondTest` cargó cuatro días de cuidados en una base Room en memoria. Cada grupo cubrió caricias, juego y comida, una actividad por especie. Se probaron dos hogares de prueba independientes para poder abrir primero cada superficie. En cada uno se comprobó la respuesta de bebé y la de adulto, seguida de la apertura de la otra vista con las mismas preferencias.

Las cuatro columnas muestran Inicio bebé, Inicio adulto, escritorio bebé y escritorio adulto. Se revisó un fotograma de cada respuesta. Los rótulos superiores pertenecen a la prueba. Las nubes del escritorio se dibujan en el idioma inglés del emulador.

| Capturas locales | Observación |
|---|---|
| [Corgi, Ginger y Lumi](../../artifacts/consolidacion-vinculo/bond-0.png) | El saludo adulto del escritorio incluye el retrato de bebé. |
| [Moki, Taro y Patito](../../artifacts/consolidacion-vinculo/bond-1.png) | Moki mantiene la orientación de trepa. Taro junta las patas y Patito se acomoda. |
| [Bloop, Ángel y Diablillo](../../artifacts/consolidacion-vinculo/bond-2.png) | Bloop muestra corazones. Ángel y Diablillo mantienen sus propias poses. |
| [Yuki, Menta y Tela](../../artifacts/consolidacion-vinculo/bond-3.png) | Yuki acerca el corazón, Menta permanece enroscada y Tela conserva el apoyo en la red. |

En los [48 recorridos](../../artifacts/consolidacion-vinculo/vinculo.csv) se verificó la misma tendencia en las dos vistas. Para el primer grupo se comprobaron seis segundos simulados sin repetir el saludo al cambiar de vista. Para las otras nueve especies se avanzó hasta el comienzo del capítulo habitual sin repetir el gesto. La espera del CSV corresponde a la primera respuesta en tiempo simulado, no al rendimiento del dispositivo.

`PersonalityRenderingTest` comprobó las doce tarjetas a 324 dp en español e inglés, con una preferencia adulta distinta del recuerdo de infancia. Se guardaron ejemplos en [español](../../artifacts/consolidacion-vinculo/panels-es.png) e [inglés](../../artifacts/consolidacion-vinculo/panels-en.png). La prueba de evolución en `CorgiGrowthTest` cubre ahora las doce especies, incluso tras superar las 96 entradas de la consulta reciente y restaurar el estado de crecimiento.

## Alcance de las pruebas

- Pasaron [696 pruebas JVM debug](../../artifacts/consolidacion-vinculo/jvm-debug.csv) y [685 release](../../artifacts/consolidacion-vinculo/jvm-release.csv), sin omisiones.
- Pasaron [129 pruebas instrumentadas de 20 clases](../../artifacts/consolidacion-vinculo/instrumentacion.csv) ejecutadas por separado. Se incluyeron autonomía, transición, interacción, emociones, historias, rutinas y sueño.
- Se usó un emulador Android 13 temporal, con el código de `app/src` y la configuración aislada de QA. Las capturas son dibujos de las vistas Android. La prueba cubre cambios de vista simulados, sin superponer la app sobre un lanzador físico. Quedan fuera la batería instrumentada completa y la observación durante días reales.
- Los archivos de evidencia están en `artifacts/consolidacion-vinculo/`, excluido de Git. Esta validación no certifica el paquete de distribución.
