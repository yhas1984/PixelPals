# Fase 1 · Recursos de Moki, Taro y Patito

## Fase 1.1 · Correcciones visuales

Se trabajó sobre `7744b48` (2.7.18, código 53). La sección de auditoría que sigue conserva las medidas originales para comparar. Esta fase cubre los defectos visuales y mantiene las capacidades de juego compartido sin cambios.

| Mascota | Cambio | Cómo comprobarlo |
| --- | --- | --- |
| Moki | El empaquetador recupera la curva de la cola bebé en 14, 17 y 19. La pose 13 mira hacia el mismo lado que la lengua en ambas edades. El fondo atrapado en la espiral se elimina al cargar movimiento y cuidados. | Comparar 13–16 en las dos vistas y girar las poses bebé en el escritorio. Al recuperar la cola se conserva la cámara de Inicio antes de aplicar la escala de crecimiento. |
| Taro | El atlas bebé deja espacio bajo las patas. La versión debug del adulto incorpora la limpieza de la versión principal. | Revisar los ocho pasos y cuatro giros por edad. Comparar PNG y JSON entre variantes y con la transformación del candidato original. |
| Patito | El atlas bebé reserva cuatro píxeles arriba y compensa el pivote de toda la hoja. Conserva el filtro y la escala de especie. | Revisar los seis pasos con anchos de 144, 208 y 232 px en Inicio y las poses de escritorio. Los pasos 10 y 11 ya no dejan puntos en la fila 216 del ensayo de 208 px. |

El [empaquetador bebé](../../tools/evolution_baby/build_motion.py) encuadra antes de limpiar. En Moki se recuperaron 462, 251 y 247 píxeles con alfa >16 en las tres colas. En las tres mascotas se pasó de 12 celdas bebé con contacto a cero. La comparación de los 12 atlas de cada variante da cero diferencias RGBA. Taro conserva la hoja de referencia original y el último fotograma de sueño en la app. Las seis referencias de paseo de Patito vuelven a estar disponibles.

Para repetir el control estático, ejecutar `python3 -B tools/companion/audit_second_group.py --out artifacts/segunda-tanda/fase-1.1`. Los validadores de referencia son `python3 -B tools/moki/validate_assets.py`, `python3 -B tools/taro/pipeline/validate_atlas_v2.py` y `python3 -B -m unittest tools.test_pet_pipeline tools.patito.test_walk`.

### Diferencias entre bebé y adulto

Se conservan los dibujos de cada edad. El Moki bebé es más redondo y tiene ojos proporcionalmente mayores. Taro bebé tiene la cabeza más grande respecto al caparazón. En Patito se distinguen el plumón, el pico y las proporciones. La carga de Patito en Inicio aprovecha las celdas completas de 256 px para conservar los detalles del plumaje. Esto añade aproximadamente 3 MiB por atlas de movimiento de Patito activo en Inicio frente a la carga anterior a media resolución.

La [escala de crecimiento](../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt) se aplica una vez en cada vista y en los cuidados. Moki bebé usa 0,72, Taro bebé 0,74 y Patito bebé 0,78. Los adultos mantienen su escala y las demás especies quedan fuera de este cambio. Las proporciones son factores de dibujo. La altura concreta depende de la postura y de la anatomía. El factor 0,822 de Patito corrige la ocupación de la celda y se mantiene aparte de la diferencia de edad.

La [limpieza de Moki](../../app/src/main/java/com/pixelpals/app/core/visuals/MokiMatte.kt) se realiza durante la decodificación, antes de calcular la silueta y la máscara táctil. Los PNG de origen pueden mostrar todavía el fondo atrapado. Los límites de las zonas revisadas corresponden a las hojas actuales. Si se cambia el arte, hay que comprobar de nuevo sus coordenadas en movimiento, cuidados y descanso.

### Comprobación en Android

En el OnePlus NE2213 pasaron 21 pruebas dirigidas y se midieron 466 dibujos. Ninguno tocó el borde del lienzo con alfa >16. La tabla muestra **alto visible en píxeles**, bebé y adulto en ese orden, en la postura inicial. Para repetir la medición se usó una referencia de 208 px en Inicio antes de aplicar el tamaño de especie y el de etapa. En escritorio se usó un sprite lógico de 192 px en una ventana de 240 px.

| Mascota | Inicio | Escritorio |
| --- | --- | --- |
| Moki | 111 / 165 | 116 / 152 |
| Taro | 99 / 128 | 86 / 110 |
| Patito | 75 / 96 | 98 / 125 |

Pasaron 626 pruebas JVM debug y 615 release. Coinciden los 24 archivos de arte y metadatos de la APK de prueba y de los recursos combinados para release con los archivos del repositorio. Este lote no incluyó la batería instrumentada completa ni la publicación de una versión.

La prueba [SecondGroupGrowthTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/SecondGroupGrowthTest.kt) compara la misma vista de Inicio con las seis combinaciones de especie y etapa. [MokiMatteTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/MokiMatteTest.kt) contrasta la transparencia interior con el PNG de origen y comprueba la conservación de la cara. [SecondGroupArtworkTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/SecondGroupArtworkTest.kt) compara por pose la mayor dimensión visible del bebé y el adulto para no confundir una cabeza más redonda con un cuerpo más grande.

Las evidencias de la corrección se guardan en `artifacts/segunda-tanda/fase-1.1/`. Ver `growth.png` para Inicio, `stages.png` para el movimiento y el escritorio, `matte.png` para la cola y `strike.png` para la lengua. La copia aislada de pruebas es 2.7.18-debug (53) con los cambios locales. El escritorio se comprueba mediante su comportamiento y dibujado Android sobre lienzo, sin superponer ventanas sobre las aplicaciones personales.

## Auditoría inicial de la fase 1

**Decisión.** Las tres especies tienen recursos suficientes para diseñar su primer gesto distintivo en bebé y adulto. Antes de activar el juego compartido conviene recuperar las colas de Moki y alinear su mirada, elegir una única referencia de Taro adulto y aislar las celdas del paseo de Patito bebé. Esta auditoría mantiene intactos el arte, el comportamiento y las partidas.

| Especie | Recursos de movimiento por etapa | Inicio | Escritorio |
| --- | --- | --- | --- |
| Moki | 20 poses, 7 clips, celdas de 384 px | Observa, repta y usa la lengua para jugar. El giro usa reposo. Duerme con las poses de cuidados. | Recorre paredes y esquinas, saca la lengua, se resiste al arrastre y se agarra al aterrizar. |
| Taro | 40 poses, 13 clips, celdas de 384 px | Camina, gira, muestra alegría y duerme con su propio atlas. Puede girar el molinillo durante el juego. | El comportamiento de Taro usa el atlas v2. Tiene poses para esconderse, asomarse, saludar, recibir contacto y explorar. |
| Patito | 16 poses, 10 clips, celdas de 256 px | Paseo de seis pasos, giro con pose de reposo y juego breve. Descanso con cuidados. Falta integrar el vuelo. | Despega, aletea, aterriza y camina. La hoja incluye natación, sin dar por hecho que se active en casa. |

Los índices empiezan en **0**. Los nombres de archivos Kotlin se refieren a `app/src/main/java/com/pixelpals/app/`. La matriz describe recursos y rutas de código. Cada muestra de Android prueba un dibujo concreto, sin simular una jornada de uso.

## Moki · Observar y atrapar

- **Qué conservar.** `moki_sheet_v1` contiene reposo 0–3, marcha 4–7, esquina 8–11, camuflaje 12, lengua 13–16, arrastre 17 y lanzamiento/agarre 18–19. Inicio selecciona `perch_loop`, `crawl_loop` y `tongue_strike`. El giro de esquina ya incluye la rotación del cuerpo. El controlador reconoce el camuflaje, pero no encontré una transición que lo inicie. Véanse `feature/home/HomeLocomotion.kt:406–420` y `core/motion/MokiMotionController.kt:198–224`.
- **Corte confirmado en bebé.** Las poses 14, 17 y 19 tienen el extremo de la cola plano en el borde izquierdo. De los 119 píxeles de borde con alfa >16, 118 tienen alfa ≥128 y 102 son opacos. La [hoja original](../../tools/moki_baby/raw/moki_sheet_v1.png) conserva las curvas completas. La herramienta `tools/evolution_baby/build_motion.py:51–73` redimensiona la hoja entera y comprueba contenido mínimo por celda. Conviene extraer esas siluetas completas antes de empaquetar y conservar el apoyo de las patas. Añadir margen al PNG recortado dejaría la cola plana.
- **Dirección en ambas etapas.** En [apuntar](../../tools/moki/clean/moki_13_tongue_aim.png) mira a la izquierda. En [extender](../../tools/moki/clean/moki_14_tongue_extend.png) y [contacto](../../tools/moki/clean/moki_15_tongue_contact.png) mira a la derecha y en 16 vuelve de frente. Las cuatro imágenes adultas coinciden píxel a píxel con las celdas empaquetadas. El bebé repite el cambio de lado. El escritorio pasa de 13 a 14 a los 160 ms y en Inicio se reproduce el mismo orden. Para perseguir un objeto hay que mantener la dirección de la mirada y fijar el punto de contacto por etapa.
- **Límite de la ventana.** A +90° las poses bebé 13, 14, 17 y 19 tocan la primera fila. El segundo dibujo con 32 px de margen conserva exactamente los píxeles interiores y deja **0 píxeles con alfa >16** por encima de la ventana. No se justifica agrandarla con esta evidencia. El ángulo corresponde a la pared izquierda. La prueba fuerza las cuatro poses para medir el margen, aunque el arrastre real fija 17 a 0° y la 19 interpola el ángulo de aterrizaje. Véanse `feature/overlay/behavior/MokiBehavior.kt:80–100` y `core/motion/MokiMotionController.kt:238–250`.

**Criterio para avanzar.** Recuperar las tres colas, revisar 13→16 hacia ambos lados y comprobar el contacto con un objetivo pequeño en el suelo y en las paredes. Mantener el arrastre interrumpible.

## Taro · Acercarse al molinillo

- **Qué conservar.** `taro_motion_v2` ofrece reposo 0–3, marcha 4–11, giro 12–15, esconderse 16–19, asomarse 20–23, gestos sociales 24–27, contacto 28–31, sueño 32–35 y curiosidad 36–39. Inicio usa `playful_delight` (24, 26, 26, 24) y puede invertir la secuencia de sueño al despertar. En escritorio se selecciona `TaroRuntimeBehavior` en `feature/overlay/behavior/PetBehaviorFactory.kt:23`.
- **Bebé.** Las celdas 9, 12, 13, 14, 15 y 22 tocan abajo. De 202 píxeles con alfa >16, solo cuatro llegan a 128 y ninguno a 255. No se confirmó pérdida visible de patas. Revisar la pisada sobre fondos claros y oscuros antes de retocar.
- **Adulto.** Los PNG de `app/src/debug/assets/pets/taro/taro_motion_v2.png` y `app/src/main/assets/pets/taro/taro_motion_v2.png` difieren en 57 759 píxeles RGBA, de los que 1 211 cambian de alfa. El JSON coincide. Los otros once atlas coinciden entre variantes. El [historial de limpieza](../ASSET-AUDIT.md#L37) incluye Taro adulto. El [validador](../../tools/taro/pipeline/validate_atlas_v2.py#L49) exige igualdad exacta con el candidato y falla en `main`. Revisar la limpieza antes de sincronizar el candidato y debug con la referencia elegida.
- **Integración.** `feature/home/HomeSceneView.kt:545–554,581–585,801,1239` distingue el juguete genérico que puede girar de la invitación interactiva, todavía restringida al trío inicial. En `core/runtime/pets/TaroRuntimeDefinition.kt:56–59`, `trusted_hold` y `soulmate_greeting` son identificadores de acción sin clip homónimo. Definir su secuencia antes de usarlos.

**Criterio para avanzar.** Revisar el mismo arte en ambas variantes y medir el tiempo de llegada antes de fijar la duración de la invitación. Probar acercamiento, pausa, giro del molinillo y regreso al rincón, incluso si se ignora la propuesta.

## Patito · Invitar a seguirlo

- **Qué conservar.** `patito_motion_v2` contiene natación 0–3, aleteo 4 y 9, ala antigua 5, aterrizaje 6–8, reposo 8 y paseo 10–15. Inicio usa 8, 8, 7, 8 para jugar. El escritorio ya dispone del vuelo corto en `feature/overlay/behavior/DuckBehavior.kt:135–247`. Respetar el factor de especie 0,72 y el corrector bebé 0,822 de `core/motion/PetArtworkScale.kt:36–67`. Inicio y descanso comparten escala de celda por etapa.
- **Cresta bebé.** En 13, 14 y 15 hay 17 píxeles con alfa >16 en el borde superior. El máximo es 76. No se confirmó un recorte opaco.
- **Puntos bajo las patas en Inicio.** Con el filtrado de `feature/home/HomeSceneView.kt:42,1376` y el dibujo de `feature/home/HomeSpriteFrames.kt:53–59`, las poses bebé 10 y 11 dejan marcas en la fila 216, con alfa máximo 39 y 49. Las siluetas con alfa ≥128 terminan en 194 y 196. Sin filtrado, la última fila con alfa >16 baja a 194 y 197. Es compatible con el muestreo de las celdas 14 y 15 situadas debajo. La prueba aisló la influencia del filtro a este tamaño. Falta verificar otros tamaños y el dibujo acelerado de la escena completa.
- **Validación de origen.** En [test_walk.py](../../tools/patito/test_walk.py#L40) pasan cuatro métodos de cinco. El restante falla en sus seis subcasos porque faltan las capturas `tools/patito/review/walk-0.png` a `walk-5.png`. Las seis poses del atlas sí están empaquetadas.

**Criterio para avanzar.** Aislar el muestreo de cada paso conservando el suavizado, recuperar la referencia de revisión y comparar ambos tamaños durante paseo, vuelo, aterrizaje y sueño. Evitar cambiar la escala de todo Patito para ocultar unos píxeles.

## Recursos compartidos y límites

- Cada especie tiene dos atlas de cuidados de 24 poses, con comida, juego, caricia, limpieza, descanso y medicina. Están presentes los anclajes normalizados de boca, cabeza, cuerpo y suelo. En Moki las poses 5–7 quedan fuera de los clips de cuidados de ambas edades. Su juego usa 4, 8, 9 y 11. No se deben activar las descartadas sin revisión.
- `core/care/scene/PetCareProfile.kt:30–34` ya distingue mosca, hoja danzante y rama para Moki, lechuga, molinillo y musgo para Taro, semillas, hoja y nido para Patito. Se comprobaron diez imágenes auxiliares por especie, entre ellas comedero, juguete, cama, fondo y avatares.
- `feature/home/HomeRestArtwork.kt:32–41` emplea 16–18 de cuidados para Moki y Patito e invierte el orden al despertar. El descanso programado de escritorio carga la locomoción de Inicio en `ScheduledPetSleep.kt:89`.
- `feature/home/CompanionBond.kt:30` limita el vínculo avanzado a Corgi, Ginger y Lumi. Ampliar ese filtro por sí solo llevaría especies sin perfil a `HomeExpressions.kt:100–104`, que lanza un error para una especie desconocida. Preparar primero las expresiones, las interrupciones por cuidados, la alternativa de movimiento reducido y los juguetes compatibles.

## Evidencia y reproducción

Base local `feat/bebes-evolucion`, HEAD `43dcf9e`, con cambios de versión locales a 2.7.18 (53). Se verificaron **24 de 24 archivos** PNG y JSON en cada APK debug local, APK debug de prueba, APK release local y AAB release local contra su variante. La APK release indica 53. La copia aislada del OnePlus NE2213, Android API 36, indica **2.7.17-debug (52)** y usa los mismos conjuntos de fuentes de la revisión. El ensayo no certifica la ejecución de la release 53. Se retiraron los dos paquetes temporales y permanecen las instalaciones originales.

1. Ejecutar `python3 -B tools/companion/audit_second_group.py` desde la raíz con Pillow y NumPy. Se puede añadir `--debug ruta.apk` y `--release ruta.aab` para cotejar archivos. El [inventario](../../tools/companion/audit_second_group.py) resuelve también `carePreview`, incorporado en `app/build.gradle.kts:260`. Incluye los cuidados adultos y el movimiento adulto de Patito.
2. En cada variante se revisaron 12 atlas con 152 celdas de movimiento y 144 de cuidados. Las 296 tienen contenido. Solo 12 celdas de movimiento bebé tocan un borde con alfa >16. El umbral detecta también transparencia parcial, por lo que matiza la referencia a contenido opaco de [ASSET-AUDIT.md](../ASSET-AUDIT.md#L64). El recuento de blancos es orientativo y no distingue por sí solo reflejos legítimos de residuos.
3. Ejecutar [SecondGroupArtworkTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/SecondGroupArtworkTest.kt) con AndroidJUnitRunner en una copia de pruebas. Guarda `group-poses.csv`, `group-stages.png`, `group-details.png` y `group-clipping.png` en la caché del paquete. Se usaron los cargadores reales y un lienzo de 240 × 240, sprite de escritorio de 192 y destino de Inicio de 208 × 208. Las 362 muestras incluyen 152 celdas de escritorio, 120 giros forzados de Moki, 30 escenas de Inicio, 24 comparaciones de paseo de Patito y 36 muestras de cuidados a mitad de acción. Ninguna quedó vacía. La prueba registra contactos de borde sin hacerlos fallar.
4. El lote Android dirigido pasó **13 de 13 pruebas en ocho clases**, incluidas escala, vuelo, continuidad de Taro, descanso y cuidados. El validador adulto debug de Moki pasó. Los de Taro y Patito tienen las incidencias descritas arriba. Quedan fuera la batería instrumentada completa, el lanzador real, las transiciones en vivo entre superficies y la convivencia prolongada.

Las evidencias locales se generan en `artifacts/segunda-tanda/recursos/` y quedan fuera de Git. Incluyen `atlas.csv`, `frames.csv`, `extras.csv`, `poses.csv`, `inventario.log`, `android.txt`, los tres registros de validación y las láminas `stages.png`, `details.png` y `clipping.png`.
