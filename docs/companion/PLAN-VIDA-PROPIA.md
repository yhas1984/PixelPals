# PixelPals · Plan de identidad y vida propia

**Objetivo** — Que el usuario pueda reconocer a cada una de las doce mascotas por sus decisiones y percibir que recuerda cómo han pasado el tiempo juntos. La experiencia debe mantener esa continuidad al pasar de Inicio al escritorio y al crecer de bebé a adulto.

**En curso** — [Consolidación global](CONSOLIDACION-GLOBAL.md). La primera revisión conjunta cubre el regreso a Inicio, las pausas del escritorio y el sueño de las doce mascotas en ambas edades. La [revisión visual y proporcional](CONSOLIDACION-VISUAL.md) compara ambas etapas en Inicio y escritorio. La [revisión de movimiento](CONSOLIDACION-MOVIMIENTO.md) compara marcha, giro, vuelo, trepa y frenada con vídeos por grupo. La [revisión de transiciones](CONSOLIDACION-TRANSICIONES.md) cubre el sueño interrumpido, los gestos al ocultar una vista y el regreso de los cuidados. La [revisión de interacciones y respuestas emocionales](CONSOLIDACION-RESPUESTAS.md) comprueba las caricias y cómo reacciona cada mascota al terminar los cuidados. La [revisión de autonomía e iniciativa](CONSOLIDACION-AUTONOMIA.md) compara seis decisiones espontáneas por especie, edad y vista tras cerrar la historia del día. La [revisión de memoria y vínculo](CONSOLIDACION-VINCULO.md) cubre el aprendizaje del diario, el recuerdo al crecer y el paso entre las dos vistas. La [revisión de historias, rituales y momentos especiales](CONSOLIDACION-HISTORIAS.md) comprueba los juegos recuperados, la práctica compartida y las celebraciones en las dos etapas. La [revisión de convivencia, rendimiento y estabilidad](CONSOLIDACION-CONVIVENCIA.md) cubre los 24 recorridos del lanzador y el descanso prolongado. El [pulido estético](PULIDO-ESTETICO.md) revisa sombras, reacciones, camas, nubes y objetos en las dos etapas. El [pulido artístico individual](PULIDO-INDIVIDUAL.md) recoge las paletas, la iluminación y los 24 recorridos en el OnePlus. El [pulido de hogares e interfaz](PULIDO-HOGARES.md) compara las habitaciones de día y de noche, el editor y las tarjetas de las doce mascotas en ambas edades. El [pulido de microanimaciones y transiciones](PULIDO-MOVIMIENTO-UI.md) revisa la respuesta de los botones, el bienestar, los paneles y la navegación con movimiento normal y reducido. El [pulido ambiental](PULIDO-AMBIENTAL.md) compara los hogares de las doce mascotas en ambas edades a cuatro horas del día, con movimiento reducido y con los temas Jardín y Noche. La [interacción con el ambiente](INTERACCION-AMBIENTAL.md) coordina los gestos de las doce mascotas con los elementos del hogar, Jardín y Noche en ambas edades. El [juego con objetos de Inicio](INTERACCION-OBJETOS.md) incorpora el contacto con los juguetes, las visitas a plantas y lámparas y la elección del juguete aprendido en ambas edades. La [interacción con el mobiliario](INTERACCION-MOBILIARIO.md) cubre el descanso en camas, los escondites y el trepador exclusivo de Ginger. Los [muebles exclusivos](MUEBLES-EXCLUSIVOS.md) dan a las otras once mascotas una acción propia en ambas etapas. El [uso autónomo del mobiliario](AUTONOMIA-MOBILIARIO.md) permite que las doce elijan cuándo usar su pieza y aprendan de las visitas que inicia el jugador. La [memoria del mobiliario](MEMORIA-MOBILIARIO.md) conserva emociones de infancia y distingue las piezas favoritas de la última elegida. Quedan abiertas la [medición de autonomía sin cable y la convivencia prolongada](FASE-5-VALIDACION.md).

| Orden | Fase propuesta | Resultado que debería percibirse |
| --- | --- | --- |
| 1 | Diferenciación profunda | Ante la misma situación, cada mascota decide y se expresa de una forma reconocible. |
| 2 | Estados emocionales persistentes | Una experiencia reciente influye en el siguiente encuentro, incluso al cambiar de vista. |
| 3 | Historias emergentes | Las acciones forman pequeñas escenas que pueden resolverse solas o con el usuario. |
| 4 | Rituales exclusivos | Un hábito compartido acaba teniendo una expresión propia de esa mascota. |
| 5 | Validación prolongada | La compañía resulta natural durante días y su coste se mide en condiciones reales. |
| Ampliación | Tres tandas adicionales | Las nueve mascotas incorporadas conservan sus propios gestos, historias y rituales. |
| Consolidación global | Las doce mascotas | Cada edad conserva su identidad al cambiar de vista. El descanso y los cuidados mantienen la prioridad. |

Las cinco fases son propuestas de trabajo. Las casillas pendientes sirven para seguir su implementación. Los ejemplos y umbrales nuevos son decisiones de diseño que se deben contrastar en el móvil.

## Punto de partida

La referencia es la rama `feat/bebes-evolucion`, con el commit `e373db8` de la prueba interna 2.7.17 (52) y los cambios locales posteriores. La instalación debug y la versión interna pueden mostrar el mismo número aunque contengan cambios diferentes. Cada informe de pruebas debe identificar la compilación utilizada.

### Fases anteriores que se aprovecharán

La tabla recoge capacidades presentes en el código local. Cada fila indica qué conservar y cómo volver a comprobarlo. Hay diferencias de cobertura entre especies, etapas y vistas.

| Fase anterior | Base disponible | Comprobación al ampliar |
| --- | --- | --- |
| 1. Identidad visual, crecimiento y juego | Arte bebé y adulto, pelota de Corgi, ovillo de Ginger y estrella de Lumi. | Mantener el tamaño, el contacto con el suelo y los objetos propios al cambiar de pose. |
| 2. Vínculo emocional | `CompanionBond` y `CompanionGreetings` usan vínculo y cuidados previos. | Una mascota nueva y una conocida reaccionan de forma distinta al reencuentro. |
| 3. Iniciativa emocional | `CompanionInitiative` e `InvitationMemory` coordinan propuestas de juego y cariño. | Ignorar una propuesta permite que termine sin insistencia al cambiar de vista. |
| 4. Memoria emocional a largo plazo | `CompanionMemory` y `EmotionalHistory` recuperan experiencias reales del diario. | Una invitación ignorada o una animación autónoma nunca se registra como cuidado. |
| 5. Personalidad evolutiva | `LearnedPersonality` aprende tendencias de juego, afecto y calma. | El carácter cambia gradualmente y cada mascota mantiene su propio historial. |
| 6. Vida cotidiana autónoma | `DailyRoutine` combina paseo, inspección, juego, contacto y reposo. | Con poca energía se elige una secuencia tranquila. |
| 7. Expresividad corporal avanzada | `BodyMotion`, `BodyRig` y `BodyLanguage` coordinan respiración, postura y gestos. | Mantener las patas de Corgi apoyadas, aislar la cola de Ginger y conservar el orbe de Lumi. |
| 8. Interacción emocional contextual | `ContextReactions` responde a caricias, regreso, arrastre y fin del juego. | Distinguir un toque de una caricia y de un arrastre sin abrir cuidados por error. |
| 9. Comunicación no verbal avanzada | `CompanionSignals` presenta necesidades y sugerencias mediante gestos. | Una necesidad vigente tiene prioridad y la señal desaparece al resolverse. |
| 10. Reciprocidad y continuidad del vínculo | `CompanionResponses` comparte una reacción reciente entre vistas. | Un agradecimiento puede continuar en la otra vista sin duplicar la recompensa. |
| 11. Interacción avanzada con el entorno | `RoomDiscovery`, `DesktopDiscovery` y las preferencias de ubicación permiten explorar objetos. | Si desaparece el objeto, abandonar la visita sin quedarse mirando al vacío. |
| 12. Aprendizaje de hábitos y rutinas compartidas | `SharedHabits` y `HabitSchedule` reconocen patrones por días y franjas horarias. | Repetir un cuidado muchas veces en un día no equivale a varios días de hábito. |
| 13. Iniciativa espontánea y momentos especiales | `SpecialMoments` contempla aniversarios, muestras de afecto y juegos redescubiertos. | Un mismo acontecimiento solo se presenta una vez aunque se abran ambas vistas. |
| 14. Evolución emocional de bebé a adulto | `EmotionalGrowth`, el diario y `PetGrowthStore` permiten conservar un recuerdo de infancia. | El adulto conserva el progreso. Los perfiles antiguos sin datos de infancia siguen siendo válidos. |
| 15. Consolidación y naturalidad | Las rutinas evitan repeticiones, protegen el último gesto y ceden ante la interacción directa. | Revisar el cierre de las secuencias, las transparencias de Lumi y la desaparición de la nube del escritorio. |

**Evidencia local disponible.** En la última corrección de Ginger y Corgi pasaron 587 pruebas JVM de debug, 576 de release y 63 instrumentadas seleccionadas. La prueba previa de naturalidad simuló 20 minutos por mascota y dibujó un minuto real por mascota con ambas vistas en un proceso instrumentado. Quedan por medir el consumo cotidiano sin USB y el comportamiento durante varios días. Estas cifras corresponden a ejecuciones anteriores y no certifican toda la batería instrumentada.

## Reglas comunes a las próximas fases

- **Una decisión compartida.** La lógica elige la intención de la mascota. [Inicio][room] y [escritorio][desktop] la representan con los recursos que tienen disponibles. Una invitación ya presentada conserva su plazo al cambiar de vista.
- **Prioridades claras.** Respetar primero las interrupciones del usuario, los cuidados en curso, la salud y el descanso. A continuación atender las respuestas pendientes y los acontecimientos especiales. Dejar las invitaciones, historias y gestos de ambiente para cuando haya espacio.
- **Relación sin presión.** La ausencia y el rechazo de una invitación nunca descuentan vínculo, recursos ni progreso. Las animaciones espontáneas no conceden premios ni simulan cuidados.
- **Crecimiento compatible.** Preservar el diario, los nombres, los objetos, las compras y los requisitos de evolución. El usuario decide cuándo crecer. Ambas etapas mantienen acceso a las actividades.
- **Accesibilidad.** Con movimiento reducido, comunicar la intención con una pose estable y una descripción accesible. Evitar destellos repetidos. Conservar los controles y textos en español e inglés.
- **Privacidad y rendimiento.** Usar únicamente eventos locales de PixelPals. Evitar tareas en segundo plano para simular vida, escrituras por fotograma y ventanas táctiles mayores. Reutilizar el arte actual y crear recursos solo para gestos que falten.

## Fase 1 · Diferenciación profunda

**Pregunta de aceptación.** Con la misma energía, el mismo vínculo y la misma hora, ¿se puede deducir quién está actuando por lo que hace?

| Situación | Corgi · leal y entusiasta | Ginger · independiente y selectiva | Lumi · sensible y exploradora |
| --- | --- | --- | --- |
| Regreso tras una ausencia | Se acerca, mueve la cola y espera una respuesta. | Observa, parpadea y decide si acercarse. | Orienta el orbe hacia el usuario y saluda con una pata. |
| Tiene ganas de jugar | Busca la pelota y alterna la mirada entre ella y el usuario. | Acecha el ovillo y espera a que se mueva. | Descubre un destello y propone seguirlo. |
| El usuario acaricia dos veces | Se queda cerca y responde con la cola. | Entrecierra los ojos y se acomoda si tiene confianza. | El orbe emite un pulso suave y recupera su brillo habitual. |
| No recibe respuesta | Guarda la pelota o se tumba cerca. | Retoma su aseo o visita un rincón. | Deja que la estrella se apague y sigue explorando. |
| Tiene poca energía | Prefiere descansar cerca del usuario. | Busca un sitio tranquilo y se recoge. | Atenúa la luz y se acomoda. |

### Implementación

- [x] Registrar las cinco situaciones de partida en las dos vistas mediante secuencias de seis capturas. Documentar las diferencias por especie.
- [x] Separar la identidad de especie, las tendencias aprendidas y la etapa. Conservar las preferencias de [CompanionBond][bond], [LearnedPersonality][personality] y [DailyRoutine][routine].
- [x] Diferenciar el juego con respuesta y sin respuesta. Aprovechar `CorgiBallPlay`, `GingerYarnPlay`, `RoutineToy` y `LumiDesktopStar`. Si falta el objeto, usar una mirada o una pose breve.
- [x] Extender el patrón al reencuentro, la caricia y el cansancio. Variar pausas y decisiones de forma acotada.
- [x] Aprovechar los objetos colocados en Inicio y respetar los límites de la ventana táctil y el teclado en escritorio.
- [x] Comprobar los límites de recorrido de los bebés y la conservación de preferencias al crecer.
- [x] Registrar las cinco escenas en vídeo y revisar fotogramas intermedios en ambas vistas.
- [ ] Completar la prueba humana de reconocimiento y valorar el ritmo a tamaño real.

**Entrega y cierre.** Una ficha por especie, una grabación por situación y pruebas deterministas. Revisar las 60 combinaciones de cinco situaciones, tres mascotas, dos etapas y dos vistas. Para las situaciones de juego comprobar también las dos respuestas posibles. Pedir a quien evalúe que identifique la mascota a partir de una descripción de sus acciones sin nombre ni imagen. Si solo la reconoce por el juguete, revisar el ritmo y la decisión.

## Fase 2 · Estados emocionales persistentes

**Objetivo.** Que la visita siguiente conserve algo de lo que acaba de ocurrir y que ese efecto se disipe de forma natural.

El código guarda una interacción reciente durante tres minutos y contempla un agradecimiento durante los primeros 45 segundos en [CompanionResponses][responses]. La [implementación de la fase 2](FASE-2-ESTADOS-EMOCIONALES.md) conserva estos plazos y añade una decisión compartida por ambas vistas.

- [x] Definir serenidad, entusiasmo, curiosidad y cercanía. Usar un estado neutro cuando falte información.
- [x] Derivar el estado de acontecimientos confirmados sin inferir el ánimo del usuario.
- [x] Guardar por mascota el estado, su intensidad, el instante de origen, la vista y la referencia al último evento procesado.
- [x] Calcular la intensidad al decidir, con una vigencia de 15 a 60 minutos. Comprobar fechas futuras, ausencias largas y cambios de reloj.
- [x] Aplicar el efecto a una única decisión de rutina. Mantener intactos hambre, higiene, energía, enfermedad y vínculo.
- [x] Restaurar en neutro las copias antiguas. Omitir estados caducados y separar los perfiles de mascotas distintas.

**Entrega y cierre.** Probar juego en Inicio seguido de escritorio, caricia en escritorio seguida de Inicio, cierre del proceso, cambio de mascota, evolución y restauración. El estado vigente debe influir una vez en la decisión correspondiente, perder intensidad con el tiempo y dejar de influir al caducar. Un saludo o premio ya consumido no se reproduce.

## Fase 3 · Historias emergentes

**Objetivo.** Que una secuencia tenga un motivo, una oportunidad de interacción y un final comprensible aunque el usuario no intervenga.

| Primera historia propuesta | Inicio | Escritorio | Cierre si el usuario interviene o sigue a lo suyo |
| --- | --- | --- | --- |
| Corgi encuentra su pelota | La olfatea, retrocede y se inclina para jugar. | Acerca la pelota a sus patas y mira al usuario. | Persigue la pelota al tocarla. Si nadie responde, la deja y descansa. |
| Ginger escucha el ovillo | Agacha el cuerpo, mueve la cola y acecha. | Sigue el ovillo con la mirada y prepara un salto corto. | Juega al tocarlo. Si pierde interés, se acicala y vuelve a su sitio. |
| Lumi descubre una estrella | El orbe responde a un destello y Lumi lo sigue. | Una estrella aparece junto al orbe dentro de la ventana actual. | Celebra la captura con un gesto breve. Si pasa el momento, la luz se desvanece. |

- [x] Coordinar la preparación, acción, espera y cierre en [PlayStory](../../app/src/main/java/com/pixelpals/app/feature/home/PlayStory.kt), con la respuesta en [CompanionInitiative][initiative] y los recorridos de juego del escritorio en [DailyRoutine][routine].
- [x] Permitir una sola historia activa por mascota. Usar un identificador de ejecución y un plazo para impedir que dos vistas presenten la misma invitación.
- [x] Al cambiar de vista, conservar únicamente la intención y el paso que aún tenga sentido. Si falta espacio u objeto, cerrar con un gesto tranquilo. No trasladar coordenadas de pantalla.
- [x] Interrumpir de forma segura ante cuidados, sueño, arrastre, edición del hogar, retirada del objeto o cierre del escritorio. Liberar efectos, temporizadores y zonas táctiles.
- [x] Probar cada historia aceptada, ignorada e interrumpida en cada paso. Conservar los tiempos de cierre y la variedad de recorridos ya implementados.

**Entrega y cierre.** Tres historias jugables en ambas vistas. Cada una debe terminar por sí sola, dejar la mascota disponible para otro toque y evitar premios, nubes, luces o juguetes duplicados. Un usuario que abra el menú de cuidados a mitad de una historia debe poder cerrarlo y seguir jugando.

## Fase 4 · Rituales exclusivos

**Objetivo.** Que una rutina aprendida se convierta en una costumbre reconocible de esa pareja de usuario y mascota.

La base actual de [HabitSchedule][schedule] analiza una ventana de 14 días, con franjas de 30 minutos y un mínimo de tres días distintos. [SharedHabits][habits] comparte el aprendizaje entre vistas. [SpecialMoments][special] ya gestiona fechas señaladas, afecto espontáneo y juegos redescubiertos.

| Mascota | Evidencia que se buscará | Ritual propuesto | Cuando cambia la rutina |
| --- | --- | --- | --- |
| Corgi | Sesiones habituales de pelota por la tarde. | Esperar cerca de la pelota y ofrecer una única reverencia. | Si baja la frecuencia, vuelve a pasear sin pedir el juego. |
| Ginger | Caricias frecuentes en el mismo tramo del día. | Elegir un rincón conocido, parpadear y dejar que el usuario se acerque. | Si cambia el rincón, observar el nuevo antes de adoptarlo. |
| Lumi | Momentos tranquilos compartidos antes del descanso. | Atenuar el orbe y despedirse con un destello breve. | Si ya empezó el descanso, omitir el efecto. |

- [x] Vincular el hábito a una variante propia de la especie y a una alternativa sin juguete. Usar el rincón favorito de cada vista cuando exista.
- [x] Contar solo acciones confirmadas. Registrar por separado la presentación del ritual y la respuesta para que la mascota no aprenda de sus propias animaciones.
- [x] Resolver coincidencias entre necesidad, reencuentro, aniversario y hábito. Probar como límite inicial una presentación por ritual y día local, respetando las pausas de invitación existentes.
- [x] Reducir gradualmente el peso de una costumbre que se abandona. Probar cambios de hora, zona horaria, varios días de ausencia y preferencias nuevas.
- [x] Mostrar una explicación breve en la ficha de Carácter solo cuando haya evidencia suficiente. Conservar el recuerdo de infancia tras evolucionar y preparar textos en español e inglés.

**Entrega y cierre.** Una simulación con calendario controlado demuestra aparición, adaptación y desaparición del ritual en cada especie. Un solo día intensivo no basta para crearlo. Pasar de Inicio al escritorio en la misma franja no genera una segunda invitación.

## Fase 5 · Validación prolongada

**Objetivo.** Decidir con pruebas de uso real si el conjunto se siente coherente, variado y respetuoso con la batería.

### Protocolo propuesto

| Ensayo | Ejecución | Evidencia para aceptar |
| --- | --- | --- |
| Decisiones reproducibles | Fijar hora, historial, energía y semilla. Recorrer 100 salidas por especie y etapa. | Sin bucles inmediatos ni juegos autónomos consecutivos en la selección ordinaria. Documentar las excepciones de salud y hábitos. |
| Continuidad | Alternar Inicio y escritorio 20 veces con invitación, historia, cuidado y descanso activos. Repetir tras recrear la vista y reiniciar el proceso. | Cero premios duplicados, ventanas huérfanas, toques bloqueados o pérdidas de progreso. |
| Animación | Revisar a velocidad normal y por fotogramas, con fondos claros y oscuros, ambos sentidos, dos escalas y movimiento reducido. | Patas apoyadas, cola aislada, orbe íntegro, siluetas sin restos blancos y transiciones sin saltos visibles. |
| Rendimiento acelerado | Repetir [CompanionEnduranceTest][endurance] con la misma configuración antes y después. | Registrar CPU, memoria proporcional del proceso, memoria nativa y recorridos completados. Investigar aumentos repetidos y picos. |
| Uso real sin cable | Comparar en el mismo móvil tres sesiones de 60 minutos por escenario. Probar Inicio, escritorio y una referencia con el escritorio de la mascota desactivado. Mantener similares brillo, temperatura y actividad. | Comparar medianas de consumo, CPU, memoria y fluidez. Registrar la variación entre sesiones y repetir si la diferencia queda dentro del ruido. |
| Convivencia | Usar cada mascota durante siete días con horarios normales, ausencias, cambios de vista y momentos sin respuesta. | Registrar qué acciones se reconocen, cuáles cansan y qué recuerdos parecen fuera de contexto. Ajustar y repetir los recorridos afectados. |

### Criterios de cierre

- [x] Ejecutar pruebas JVM en debug y release. Separar las pruebas instrumentadas dirigidas del resultado de la batería completa y documentar los fallos pendientes.
- [ ] Probar modo de movimiento reducido, accesibilidad, teclado abierto, giro del dispositivo, pantalla apagada, permiso de superposición retirado y regreso tras una pausa.
- [ ] Comprobar el cierre de la nube de cuidados al tocar fuera, cambiar de mascota, volver a Inicio y detener el servicio.
- [x] Revisar el pico de memoria observado con Corgi. Comparar varias cargas y descargas de las vistas para distinguir cachés reutilizables de memoria retenida.
- [ ] Documentar versión, cambios locales, dispositivo, duración, escenarios, muestras y desviaciones. Investigar cualquier degradación reproducible antes de ampliar el catálogo.
- [ ] Revisar los resultados de reconocimiento de la fase 1 junto con las notas de convivencia. Una secuencia técnicamente válida también puede resultar repetitiva.

**Entrega y cierre.** Un informe por compilación con resultados, capturas, incidencias abiertas y decisión de continuar o repetir una fase. Las mediciones por USB sirven para diagnosticar. La evaluación de autonomía requiere las sesiones sin cable.

## Ampliación a las 12 mascotas

Comenzar cuando el trío inicial cumpla los criterios de la fase 5. El [catálogo actual][roster] contiene 12 mascotas. La lógica de [CompanionBond.supports][bond] está acotada a Corgi, Ginger y Lumi. Antes de habilitar otra especie hay que comprobar que dispone de gestos, recursos y alternativas para cada capacidad.

### Segunda tanda recomendada

La [auditoría de recursos de la fase 1](FASE-1-RECURSOS-MOKI-TARO-PATITO.md) identifica las poses disponibles en ambas etapas, los problemas de encuadre y los requisitos para probar cada gesto en Inicio y escritorio.

| Orden | Mascota | Primer comportamiento a prototipar | Riesgo que comprobar |
| --- | --- | --- | --- |
| 1 | Moki | Detectar un objeto pequeño, observarlo y reaccionar con un movimiento rápido. | Que la interacción respete su postura y no recorte la silueta bebé. |
| 2 | Taro | Hacer una visita pausada al molinillo y volver a un rincón conocido. | Que los recorridos lentos no caduquen antes de llegar al destino. |
| 3 | Patito | Alternar paseo y vuelo corto para invitar a seguirlo. | Mantener la escala al despegar, aterrizar, recibir cuidados y dormir. |

### Segunda tanda · Fase 2 de diferenciación

Los tres gestos funcionan de forma autónoma en Inicio y escritorio. [El reloj de cada vista](../../app/src/main/java/com/pixelpals/app/core/motion/SpeciesInstinct.kt) cuenta tiempo disponible. Tras 8–14 segundos busca una pausa natural. El siguiente intento espera 32–56 segundos en Moki y Patito, o 50–74 en Taro. Los tiempos son de animación y pueden alargarse hasta que termine el paseo. Con energía inferior a 45, enfermedad, sueño programado o movimiento reducido se suspende la iniciativa.

- **Moki** observa un insecto durante 1,15 s de bebé y 0,78 s de adulto antes de lanzar la lengua. La posición del insecto sigue la orientación del atlas y la pared del escritorio.
- **Taro** camina hasta el molinillo colocado en [Inicio](../../app/src/main/java/com/pixelpals/app/feature/home/HomeInstinct.kt), espera a llegar para girar las aspas y vuelve al punto de partida. También reconoce su juguete inicial. En una habitación sin ambos objetos y en el escritorio aparece un molinillo temporal. El [controlador de escritorio](../../app/src/main/java/com/pixelpals/app/core/runtime/pets/TaroRuntimeBrain.kt) conserva la posición de salida hasta el regreso.
- **Patito** despega desde el suelo, alterna las alas y aterriza antes del siguiente paseo. La cría recorre menos distancia y alcanza menos altura. El tamaño del cuerpo se mantiene fijo durante el vuelo.

Los gestos autónomos no conceden cuidados ni premios. Para comprobarlos, ejecutar [SpeciesInstinctTest](../../app/src/test/java/com/pixelpals/app/feature/home/SpeciesInstinctTest.kt) y [SpeciesInstinctRenderingTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/SpeciesInstinctRenderingTest.kt). La segunda clase genera `instincts.png` en la caché de la copia de prueba. Usa lienzos de Android sin abrir una ventana sobre el lanzador.

### Segunda tanda · Fase 3 de estados emocionales persistentes

Moki, Taro y Patito comparten el [registro de emociones del primer grupo](FASE-2-ESTADOS-EMOCIONALES.md#segunda-tanda--moki-taro-y-patito). Cada especie puede expresar su experiencia reciente una vez en la primera pausa adecuada. Al alternar entre Inicio y escritorio se conserva la emoción pendiente. Los desplazamientos y las animaciones en curso pertenecen a cada vista.

### Segunda tanda · Fase 4 de historias emergentes

Las [historias de Moki, Taro y Patito](FASE-3-HISTORIAS.md#segunda-tanda--moki-taro-y-patito) avanzan en tres encuentros. Cada mascota recuerda el último capítulo terminado, incluso si cambia de vista o crece. El juego reciente puede cambiar el segundo encuentro y añadir una despedida afectuosa.

### Segunda tanda · Fase 5 de rituales exclusivos

Moki, Taro y Patito aprenden la hora de jugar en Inicio y escritorio. [Los rituales](FASE-4-RITUALES.md#segunda-tanda--moki-taro-y-patito) se comparten entre etapas y se muestran como máximo una vez al día por mascota. En Inicio, **Nuestras rutinas** explica qué ha aprendido cada una. La validación prolongada en convivencia cotidiana sigue pendiente.

### Segunda tanda · Fase 6 de consolidación y convivencia

Moki, Taro y Patito en ambas etapas completaron el [recorrido sobre el lanzador del OnePlus](FASE-6-CONVIVENCIA-MOKI-TARO-PATITO.md). Se comprobó el paso de emociones entre vistas, el cierre de la nube y la recuperación de historias interrumpidas. Quedan pendientes el [diario de siete días](CONVIVENCIA-FASE-6.csv) y la autonomía sin cable.

### Tercera tanda · Fases 1 y 1.1 de auditoría y corrección visual

La [auditoría de Bloop, Angel y Diablillo](FASE-1-RECURSOS-BLOOP-ANGEL-DIABLILLO.md) cubre bebé y adulto en Inicio y escritorio. La fase 1.1 recupera las alas y la llama de Diablillo bebé, ocho objetos y el apoyo en las camas. Las crías ya se ven más pequeñas en las dos vistas. Las pruebas de dibujo del OnePlus sirven de referencia para diseñar los gestos de cada especie.

### Tercera tanda · Fase 2 de diferenciación

[Previsualización local de los seis gestos](../../artifacts/tercera-tanda/fase-2/gestos.mp4). Usa el arte original y [muestras a 60 Hz](../../artifacts/tercera-tanda/fase-2/samples.csv) de la secuencia de Kotlin. La primera mitad muestra la versión enérgica y la segunda la tranquila. La simulación omite el fondo de Inicio, la trayectoria previa del vuelo y las preferencias del teléfono.

| Mascota | Bebé | Adulto | Variante tranquila |
| --- | --- | --- | --- |
| Bloop | Se asoma, se retrae con timidez, se hace translúcido y vuelve con una risa y una mirada tierna. | Se difumina más, reaparece con un susto y acaba riéndose. | Se asoma y se acerca con ternura. Mantiene la opacidad. |
| Angel | Hace un segundo aleteo, recoge las manos y busca una luz. | Se recoge más tiempo y abre las alas para repartir tres luces. | Ofrece una sola luz durante menos tiempo. |
| Diablillo | Prueba el soplido, duda y retrocede al lanzar una llama de 0,27 s. | Mantiene el soplido 0,56 s, con menos retroceso, y sonríe. | Infla las mejillas y deja escapar una chispa sin llamarada. |

[FlightGesture](../../app/src/main/java/com/pixelpals/app/core/motion/FlightGesture.kt) define los tiempos base y las poses para ambas vistas. [FlightFrames](../../app/src/main/java/com/pixelpals/app/core/visuals/FlightFrames.kt) mantiene el mismo orden de imágenes de Bloop y Diablillo adulto. La cría de Diablillo usa su atlas corregido. [FlightGesturePainter](../../app/src/main/java/com/pixelpals/app/core/visuals/FlightGesturePainter.kt) añade burbujas, luces y brasas en el lienzo de la mascota.

- [Inicio](../../app/src/main/java/com/pixelpals/app/feature/home/HomeInstinct.kt) espera a que la mascota se detenga a observar. Al señalar una planta o lámpara válida en la habitación, la mascota se acerca antes de ejecutar la variante tranquila. Si el objeto desaparece durante el recorrido, se cancela la visita.
- [Escritorio](../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/FlyingBehavior.kt) espera a que Bloop flote fuera de su travesura, Angel se mantenga en el aire o Diablillo esté en vuelo normal. Al terminar libera el control y restaura la pose previa y su orientación. Durante el gesto la ventana permanece quieta.
- El primer intento llega tras 8–14 s disponibles, los siguientes tras 32–56 s. Se alternan las versiones al terminar. Entre 45 y 59 de energía solo aparece la tranquila. El sueño, las necesidades prioritarias, el movimiento reducido y la energía inferior a 45 bloquean estos gestos. Los tiempos dependen del ritmo de animación y de encontrar una pausa adecuada. Los controles de cuidados conservan prioridad.
- La alternancia es local a la vista. La fase 3 añade el recuerdo compartido. La fase 4 añade historias. Los rituales de estas tres especies quedan para la fase 5. No se asignan premios ni se modifica la partida por ejecutar una animación.

**Verificación de la fase 2.** Se compilaron las fuentes Kotlin de debug y release con Kotlin 2.3.21 y las dependencias y clases generadas disponibles localmente. JUnitCore ejecutó [652 pruebas debug](../../artifacts/tercera-tanda/fase-2/jvm-debug.txt) y [641 release](../../artifacts/tercera-tanda/fase-2/jvm-release.txt). [FlightGestureTest](../../app/src/test/java/com/pixelpals/app/feature/home/FlightGestureTest.kt) cubre el orden, la diferencia de edad, la alternancia, la energía, la cancelación y las visitas. La [comprobación geométrica](../../artifacts/tercera-tanda/fase-2/geometry.txt) proyectó 1.855 muestras de los cuerpos sobre sus ventanas de escritorio con sprite de 192 px. El margen mínimo estimado fue de 19,65 px. Se usaron los recuadros de las siluetas de la fase 1.1. La medición excluye las partículas y los cosméticos.

**Validación posterior en el OnePlus.** En la fase 4 se ejecutó [SpeciesInstinctRenderingTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/SpeciesInstinctRenderingTest.kt) para la nube de cuidados y las seis combinaciones de etapa y especie. [Lámina de gestos](../../artifacts/tercera-tanda/fase-4/flight-gestures.png).

### Tercera tanda · Fase 3 de estados emocionales persistentes

Bloop, Angel y Diablillo ya conservan una experiencia reciente entre Inicio y escritorio y al pasar de bebé a adulto. La [tabla de gestos por especie y etapa](FASE-2-ESTADOS-EMOCIONALES.md#tercera-tanda--bloop-angel-y-diablillo) cubre serenidad, cercanía, curiosidad y entusiasmo. Una sola vista puede utilizar cada experiencia. La copia de progreso v3 admite los estados de las nueve mascotas sin cambiar de formato.

**Verificación local.** Se compilaron las fuentes Kotlin de debug y release con Kotlin 2.3.21, dependencias locales y clases generadas disponibles. JUnitCore ejecutó [656 pruebas debug](../../artifacts/tercera-tanda/fase-3/jvm-debug.txt) y [645 release](../../artifacts/tercera-tanda/fase-3/jvm-release.txt). [FlightEmotionTest](../../app/src/test/java/com/pixelpals/app/feature/home/FlightEmotionTest.kt) cubre las diferencias entre etapas, los cuidados, la llegada a la decoración, el cambio de vista y el consumo único con preferencias en memoria.

**Validación posterior en el OnePlus.** Durante la fase 4 se ejecutaron [InstinctEmotionRenderingTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/InstinctEmotionRenderingTest.kt) y [CompanionEmotionsTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/CompanionEmotionsTest.kt). Las [poses emocionales](../../artifacts/tercera-tanda/fase-4/flight-emotions.png) y la [prueba en sentido inverso](../../artifacts/tercera-tanda/fase-4/flight-reverse.png) cubren ambas vistas. Se probó el reinicio en tres procesos distintos.

### Tercera tanda · Fase 4 de historias emergentes

Bloop ensaya cómo desaparecer y volver. Angel aprende a compartir su luz. Diablillo aprende a sostener una llama. La [guía de historias](FASE-3-HISTORIAS.md#tercera-tanda--bloop-angel-y-diablillo) describe las diferencias de edad, las dos variantes de práctica y cómo continuar en otra vista. Las historias se guardan por mascota, solo al concluir cada capítulo.

- [Historia iniciada en la habitación](../../artifacts/tercera-tanda/fase-4/flight-room-story.png) y [en el escritorio](../../artifacts/tercera-tanda/fase-4/flight-desktop-story.png). Las dos columnas centrales muestran alternativas a partir del mismo descubrimiento.
- [Compilación en la copia aislada](../../artifacts/tercera-tanda/fase-4/build.txt), [JVM debug](../../artifacts/tercera-tanda/fase-4/jvm-debug.csv), [JVM release](../../artifacts/tercera-tanda/fase-4/jvm-release.csv) y [pruebas Android](../../artifacts/tercera-tanda/fase-4/device.txt).
- En el OnePlus las pruebas dibujan las vistas Android sobre lienzos con dimensiones controladas. Queda para convivencia diaria observar el movimiento en el lanzador real, los intervalos y la frecuencia de interrupciones.

### Tercera tanda · Fase 5 de rituales exclusivos

Bloop une dos burbujas en un corazón, Angel acerca una estrella a la mano y Diablillo sopla una brasa que estalla en chispas. Cada mascota aprende su hora de juego al completar **Jugar** en días distintos. La [guía de rituales](FASE-4-RITUALES.md#tercera-tanda--bloop-angel-y-diablillo) explica cómo probarlos y qué cambia al crecer.

- [Inicio y escritorio durante y después del ritual](../../artifacts/tercera-tanda/fase-5/flight-rituals.png) y [seis momentos de cada gesto en el escritorio](../../artifacts/tercera-tanda/fase-5/flight-sequence.png).
- [Compilación](../../artifacts/tercera-tanda/fase-5/build.txt), [JVM debug](../../artifacts/tercera-tanda/fase-5/jvm-debug.csv) y [JVM release](../../artifacts/tercera-tanda/fase-5/jvm-release.csv).

### Tercera tanda · Fase 6 de consolidación y convivencia

Bloop, Angel y Diablillo, bebés y adultos, completaron el [recorrido instrumentado sobre el lanzador del OnePlus](FASE-6-CONVIVENCIA-BLOOP-ANGEL-DIABLILLO.md). Tras corregir los gestos que se adelantaban al regresar a una vista, los 114 cambios simulados respetaron al menos cinco segundos de pausa. Queda repetir las esperas de Bloop y Angel adultos al volver a Inicio, completar el [diario de convivencia](CONVIVENCIA-FASE-6-BLOOP-ANGEL-DIABLILLO.csv) y medir la autonomía en un dispositivo con batería fiable.

### Cuarta tanda · Yuki, Menta y Tela

La [fase 1 de auditoría de recursos](FASE-1-RECURSOS-YUKI-MENTA-TELA.md) cubre bebé y adulto en Inicio y escritorio. La [fase 1.1 de correcciones visuales](FASE-1.1-YUKI-MENTA-TELA.md) ajustó el tamaño al crecer, la identidad de Yuki con calor, los dibujos, los objetos y los cuidados. Las 9.072 muestras quedaron dentro de sus ventanas en el OnePlus.

1. La [fase 2 de personalidad](FASE-2-PERSONALIDAD-YUKI-MENTA-TELA.md) incorpora el copo de Yuki, la hoja de Menta y las hebras de Tela en las dos etapas y vistas.
2. La [fase 3 de estados emocionales persistentes](FASE-2-ESTADOS-EMOCIONALES.md#cuarta-tanda--yuki-menta-y-tela) conserva la última experiencia entre ambas vistas y al crecer. Una sola vista puede mostrar la respuesta pendiente.
3. La [fase 4 de historias emergentes](FASE-3-HISTORIAS.md#cuarta-tanda--yuki-menta-y-tela) enlaza descubrimiento, práctica y dominio entre etapas y vistas.
4. La [fase 5 de rituales exclusivos](FASE-4-RITUALES.md#cuarta-tanda--yuki-menta-y-tela) añade un muñeco de nieve para Yuki, una flor para Menta y una estrella de seda para Tela a la hora habitual de jugar.
5. La [fase 6 de convivencia](FASE-6-CONVIVENCIA-YUKI-MENTA-TELA.md) comprueba los cambios de vista, la respuesta emocional, la nube de cuidados y el descanso en ambas etapas.

## Lista de trabajo para empezar

La primera tarea corresponde a la fase 1. Esta lista permite arrancar sin rehacer los sistemas ya presentes.

- [ ] Preparar perfiles de prueba idénticos para las tres mascotas y fijar una hora diurna, energía suficiente y ausencia de necesidades urgentes.
- [ ] Grabar el juego actual con pelota, ovillo y estrella en Inicio y escritorio para ambas etapas. Guardar una toma aceptando y otra ignorando la propuesta.
- [ ] Marcar en cada toma el inicio del gesto, el momento en que espera respuesta, la reacción y la vuelta al reposo.
- [ ] Anotar qué diferencias dependen del comportamiento y cuáles dependen únicamente del dibujo. Elegir la primera diferencia que falte.
- [ ] Implementar esa decisión compartida y sus dos representaciones. Comparar las nuevas grabaciones con las iniciales.
- [ ] Pasar las pruebas de iniciativa, rutinas, señales y continuidad antes de extender los cambios a las otras situaciones.

## Referencias de implementación y verificación

| Área | Archivos de partida | Pruebas que conviene conservar |
| --- | --- | --- |
| Decisiones e identidad | [Vínculo][bond], [personalidad][personality], [iniciativa][initiative], [rutinas][routine] | `LearnedPersonalityTest`, `CompanionInitiativeTest`, `DailyRoutineTest` |
| Memoria y crecimiento | [Memoria][memory], [historial][history], [reciprocidad][responses], [crecimiento][growth] | `CompanionMemoryTest`, `MemoryRenderingTest`, `EmotionalGrowthTest` |
| Entorno e interacción | [Inicio][room], [escritorio][desktop], [gestos][context], [señales][signals] | `DailyRoutineRenderingTest`, `ContextRenderingTest`, `SignalRenderingTest`, `CareCloudWindowTest` |
| Costumbres | [Horarios][schedule], [hábitos][habits], [momentos especiales][special] | `HabitScheduleTest`, `SharedHabitsTest`, `SpecialMomentTest` |
| Animación y rendimiento | [Cuerpo][body], [atlas][atlas], [prueba de duración][endurance] | `BodyRigTest`, `BodyLanguageRenderingTest`, `CompanionDetailTest`, `CompanionEnduranceTest` |

**Trabajo independiente de publicación.** Revisar los pendientes de la [auditoría de recursos](../ASSET-AUDIT.md), incluidos los bordes de algunos atlas bebé, los validadores y las referencias antiguas a 15 mascotas en la tienda. Consultar también las [reglas de evolución](../EVOLUTION-STAGES.md). El plan cubre desarrollo y validación local. Cualquier publicación o promoción se decide por separado.

[room]: ../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt
[desktop]: ../../app/src/main/java/com/pixelpals/app/PetView.kt
[bond]: ../../app/src/main/java/com/pixelpals/app/feature/home/CompanionBond.kt
[personality]: ../../app/src/main/java/com/pixelpals/app/feature/home/LearnedPersonality.kt
[routine]: ../../app/src/main/java/com/pixelpals/app/feature/home/DailyRoutine.kt
[responses]: ../../app/src/main/java/com/pixelpals/app/feature/home/CompanionResponses.kt
[initiative]: ../../app/src/main/java/com/pixelpals/app/feature/home/CompanionInitiative.kt
[schedule]: ../../app/src/main/java/com/pixelpals/app/feature/home/HabitSchedule.kt
[habits]: ../../app/src/main/java/com/pixelpals/app/feature/home/SharedHabits.kt
[special]: ../../app/src/main/java/com/pixelpals/app/feature/home/SpecialMoments.kt
[endurance]: ../../app/src/androidTest/java/com/pixelpals/app/feature/home/CompanionEnduranceTest.kt
[roster]: ../../app/src/main/java/com/pixelpals/app/core/domain/PetType.kt
[memory]: ../../app/src/main/java/com/pixelpals/app/feature/home/CompanionMemory.kt
[history]: ../../app/src/main/java/com/pixelpals/app/feature/home/EmotionalHistory.kt
[growth]: ../../app/src/main/java/com/pixelpals/app/feature/home/EmotionalGrowth.kt
[context]: ../../app/src/main/java/com/pixelpals/app/feature/home/ContextReactions.kt
[signals]: ../../app/src/main/java/com/pixelpals/app/feature/home/CompanionSignals.kt
[body]: ../../app/src/main/java/com/pixelpals/app/core/visuals/BodyLanguage.kt
[atlas]: ../../app/src/main/java/com/pixelpals/app/core/visuals/PetMotionAtlas.kt
