# Evolución de mascotas — estado final

Fecha: 2026-12-20. Rama: `feat/bebes-evolucion`.

**Estado:** los 12 packs bebé 2D están completos e integrados. El flujo de crecimiento está activado
por defecto en debug y release. El carrusel de primera elección y las tarjetas de Compañeros usan arte
bebé para mascotas nuevas; el retrato adulto aparece solo cuando la mascota ya es Adulta. QA: 28 tests
instrumentados de growth/packs + 8 de carrusel/catálogo, unit tests y `compileReleaseKotlin` en verde;
QA manual del flujo completo con Corgi y Bloop, arranque bebé de Moki y carrusel real Corgi/Bloop bebé.
La release **2.7.20 (55)** incorpora la primera pasada de Bloop, Angel y Diablillo con gestos de
vuelo y magia, emociones, historias y rituales propios, junto con correcciones de arte y cuidado; está
subida a prueba interna de Play (2026-12-23), sin promocionar a producción. La 2.7.19 (54) es la
versión actual en producción y alpha. La auditoría deja pendientes de Play Store (contador 15→12, capturas
antiguas), video/icono y recortes menores en algunos hogares: ver `docs/ASSET-AUDIT.md`.

## Regla de producto

- En la fase 1.1 local de Moki, Taro y Patito se distinguen las etapas mediante arte y tamaño.
  Los bebés usan respectivamente el 72 %, 74 % y 78 % de la escala adulta de su especie.
  El 0,822 de Patito compensa el encuadre del dibujo antes de aplicar el crecimiento.
  El criterio de altura idéntica registrado en la QA histórica de 2.7.14 queda sustituido.
- La etapa (`BABY` / `ADULT`) es solo apariencia y progreso; nunca bloquea actividades.
- Un pet nuevo/fresco empieza en **Bebé** solo si su pack está completo, el flag está activo y no tiene
  progreso previo real. Un adulto existente nunca se convierte en bebé.
- Se considera progreso real: vínculo > 0, racha > 0, minutos activos, recuerdos, diario o tareas diarias
  del pet. Un `firstSeenAt` creado por la vista previa del onboarding/Inicio **no** cuenta.
- La auto-adopción de una mascota base seleccionada desde Pals ocurre al entrar en su Inicio, solo si
  su pack está completo. Renombrar o volver a adoptar no reinicia la etapa.
- La evolución la decide el usuario: semana juntos (7 días completos), vínculo `35` y los 5 cuidados
  básicos (feed, play, pet, clean, rest). Medicina no se exige.
- Flag `GROWTH_EVOLUTION_ENABLED`: true por defecto en debug y release; se puede forzar con
  `-Ppixelpals.growth=false|true`.

## Evolución emocional de Corgi, Ginger y Lumi

Cambios locales posteriores a la prueba interna 2.7.17 (52).

- Inicio y escritorio ajustan la presentación según la edad de la etapa y los días de cuidados
  del carácter aprendido. Al crecer, la mascota explora más por su cuenta, espacia sus invitaciones
  y prolonga su respuesta visual a las caricias. Se mantienen los requisitos de evolución,
  las acciones disponibles, los premios y las prioridades de descanso y cuidados.
- Al confirmar la evolución, el diario determina qué actividad compartisteis en más días locales
  distintos durante la infancia. Se consideran el juego, las caricias y la comida. En caso de empate
  se conserva la primera actividad registrada. La selección se guarda junto a la etapa adulta.
- La ficha de Carácter muestra el recuerdo y el retrato de bebé. Durante las primeras 24 horas
  de la etapa adulta puede aparecer un saludo en la primera vista disponible. Se comparte una
  marca local entre ambas vistas para evitar repeticiones. Un horario aprendido o un reencuentro
  pendiente tienen prioridad. La ficha permanece disponible aunque se omita el saludo.
- El campo opcional `growth[].childhood` de la copia de progreso conserva la actividad elegida.
  Los adultos sin registro de crecimiento y las copias anteriores sin recuerdo no reciben
  una infancia inventada. El interruptor de depuración cambia la etapa sin seleccionar un recuerdo.

## Ritmo de las rutinas de Corgi, Ginger y Lumi

En Inicio y en el escritorio, la selección espontánea recuerda los dos últimos recorridos
de esa vista y evita encadenar dos juegos. Los hábitos al empezar una franja, la primera
exploración de un objeto, el cansancio y las visitas que pide el usuario conservan su prioridad.
La historia de recorridos se reinicia al crear una nueva rutina.

Al comenzar el último gesto, las invitaciones y los gestos ambientales esperan 2,4 segundos
de animación o 3,6 segundos si la mascota se acomoda. Los toques, los cuidados y el descanso
pueden interrumpir la rutina. En Inicio, el juego autónomo con pelota u ovillo utiliza el
cierre de la propia rutina para evitar dos reacciones consecutivas.

Para comprobarlo, `CompanionEnduranceTest` ejercita las dos vistas en el mismo proceso
con 20 minutos simulados por mascota. Avanza en pasos de 50 ms y dibuja cada segundo simulado.
Con `-e paced true` dibuja cada paso durante un minuto por mascota. Guarda las muestras en
`cache/companion-endurance.csv` del paquete de pruebas. Los valores de CPU y memoria incluyen
las dos vistas y la instrumentación. El contador de carga corresponde al dispositivo completo.

## Implementado y verificado

- **UI de crecimiento**: `GrowthCardView`, `GrowthDialogs`, `EvolutionActivity`,
  `EvolutionCutsceneView`, `EvolutionSprites`, `EvolutionViewModel` y recursos ES/EN.
  - Tarjeta en Inicio: días, vínculo, checklist de 5 cuidados, CTA Evolucionar / Seguir en Bebé y
    estado adulto compacto.
  - Confirmación, cutscene con `evolution/<pet>_baby.png` y `evolution/<pet>_adult.png`, resultado
    persistido, recarga de Home y `PetService.requestOverlayReload`.
- **Carga por etapa**:
  - Cuidados: `CarePoseLoader` con sobrecarga de etapa y carga automática por `PetStageRegistry`.
  - Hogar: `HomeLocomotion`, `HomeRestArtwork`, `HomeSceneView`, `HomeLegacyClips`.
  - Overlay: `PetViewBridge.petType/petStage`, `BaseBehavior`, `CorgiBehavior`, `GingerBehavior`,
    `TelaBehavior`, `ImpBehavior`, `PetView` y recreación del overlay en `PetService`.
  - Pals: icono bebé para mascotas nuevas/bloqueadas sin registro y para etapa Bebé; retrato adulto
    solo cuando la mascota ya es Adulta (o es un adulto legado adoptado sin registro). El retrato
    cambia al evolucionar. La regla vive en `PetCatalogPreviewPolicy`.
  - Carrusel de primera elección (`CompanionCarouselDialogFragment`): reproduce la animación de
    reposo Bebé de las 5 mascotas base y usa su icono bebé como fallback.
  - `EvolutionSpritesLoader` carga el arte por mascota, sin Corgi hardcodeado.
- **Auto-adopción** de mascotas base desde Pals y corrección del `firstSeenAt` transitorio.
- **Guards** de las 12 mascotas en `BabyPackGuard.requiredAssets`; todos completos.
- **Packs bebé** (identidad, cuidados 24 poses, movimiento, icono, cutscene):
  - Corgi: `corgi_motion_v2`; Bloop: 8 frames propios y cuidados; Patito: `patito_motion_v2`.
  - Angel: `angel_sheet_v4`; Diablillo: `diablillo_frames` (10 frames, atlas propio).
  - Ginger: `ginger_motion_v2`; Lumi: `lumi_motion_v2`; Menta: `menta_sheet_v1`.
  - Moki: `moki_sheet_v1`; Taro: `taro_motion_v2`; Tela: `tela_motion_v2`; Yuki: `yuki_sheet_v1`.
- **Herramientas**: `tools/evolution_baby/build_motion.py` (monta atlases bebé respetando rejilla y JSON
  adultos; caso especial Diablillo), `tools/corgi_baby/`, `tools/<pet>_baby/raw/`.
- **Prompts de arte usados**: `docs/EVOLUTION-ART-PROMPTS.md` (archivo histórico; todas las hojas se
  generaron e integraron). La hoja de referencia de Diablillo está en
  `tools/diablillo_baby/raw/reference-diablillo-frames.png`.

## QA

- `EvolutionPacksTest`: los 12 guards completos, icono bebé distinto del adulto, cuidados de 24 frames
  con alfa y `HomeLocomotion` bebé cargable para todas.
- `OnboardingRestPreviewTest` (2): render de la animación de reposo Bebé de las 5 mascotas base, con
  movimiento normal y reducido.
- `PetCatalogPreviewPolicyTest` (4) + tests de catálogo/Pals en teléfono:
  `PetCatalogAccessibilityTest`, `SelectedPetStateTest`, `PalsPremiumUnlockTest`,
  `SelectionLargeTextLayoutTest`, `PetCatalogLocalePresentationTest`.
- `CorgiGrowthTest` (11), `GrowthCardViewTest` (3), `CorgiBabyPackTest` (3), tests de Bloop (6),
  `PetCare3dPreviewTest` (2), `Home3dArtworkTest` (2): **28/28 en el teléfono dd68c88b**.
- QA manual en teléfono:
  - Corgi nuevo → Bebé + tarjeta "Crecimiento de Corgi".
  - Bloop nuevo desde Pals → auto-adopción + Bebé; cuidados bebé; tarjeta lista 7/7, 35/35, 5/5 →
    confirmación → cutscene "¡Bloop ha crecido!" → Adulto persistido y Home recargado.
  - Moki nuevo desde Pals → auto-adopción + Bebé con su arte y cuidados nuevos.
- QA manual de carrusel: con datos debug reiniciados, la pantalla real de primera elección mostró
  **Corgi bebé** y **Bloop bebé** con su animación de descanso y burbuja de sueño. En Compañeros,
  las Premium bloqueadas (Querubín, Tela, Yuki) muestran ya su icono bebé y un Bloop adulto mantiene
  el retrato adulto.
- `:app:compileReleaseKotlin` en verde; el flag de release queda activado por defecto.
- **QA 2.7.3 (debug, 2026-12-20):** tests instrumentados nuevos del hueco transparente del trepador y de la acción de escritorio de la guía en verde. En el teléfono se comprobó el hueco sin parche blanco y que, con la guía activa, "Llevar al escritorio" aparece una sola vez; al pulsar "Seguir sin guía" vuelve el botón normal una sola vez. Preferencias debug restauradas tras la prueba.
- **QA 2.7.4 (2026-12-20):** tests unitarios de 16 semillas (golpe inmediato, límites del salón, persecución, brincos aleatorios y retorno de la bola), render del juego en Bebé y Adulta y test de escena del disparo en verde. La tira de render muestra el golpe con la bola saliendo despedida, la persecución y el brinco a un lugar aleatorio.
- **QA 2.7.5 (2026-12-20):** test unitario adicional de que la bola sigue rodando durante la persecución; 487 tests JVM y render Bebé/Adulta revisados en la tira final. La 2.7.4 (39) queda sustituida en internal por la 2.7.5 (40).
- **QA 2.7.20 (debug, 2026-12-23):** tercera tanda (Bloop, Angel y Diablillo) con gestos de vuelo y
  magia, emociones, historias, rituales, correcciones de arte/cuidado y pausa al volver a una vista.
  661 tests JVM debug y 650 release en verde; selección instrumentada dirigida de 22 clases con 83/83
  (`LauncherContinuityTest` se omite al no usar paquete desechable). La 2.7.19 (54) permanece en
  producción y alpha; la 2.7.20 (55) queda en internal. Siguen pendientes la batería instrumentada
  completa, el diario de convivencia de siete días y la autonomía sin cable.
- **QA 2.7.19 (debug, 2026-12-23):** segunda tanda (Moki, Taro y Patito) con instintos, emociones,
  historias, rituales y correcciones de arte/movimiento. 648 tests JVM debug y 637 release en verde;
  selección instrumentada dirigida de 22 clases con 70/70 (incluye 18 pruebas de regresión del primer
  grupo); `LauncherContinuityTest` se omite al no usar un paquete desechable. La fase 6 de convivencia
  está documentada en `docs/companion/`; siguen pendientes la semana real de convivencia y la autonomía
  sin cable. La 2.7.18 (53) permanece en producción y la 2.7.19 (54) queda en internal.
- **QA 2.7.18 (debug, 2026-12-23):** fases 1–4 y validación local de la fase 5 para Corgi, Ginger
  y Lumi. 625 tests JVM debug y 614 release en verde; selección instrumentada dirigida de 21 clases
  con 102/102; `QuietRenderingTest` correcto y `LauncherContinuityTest` omitido al no ejecutarse en
  un paquete desechable. Los cinco fallos de la primera pasada quedaron explicados y corregidos en
  `docs/companion/FASE-5-CONVIVENCIA.md`. No se ejecutó la batería instrumentada completa ni la
  convivencia real de siete días. La 2.7.17 (52) queda sustituida en internal por la 2.7.18 (53).
- **QA 2.7.17 (debug, 2026-12-22):** primera pasada de compañeros con cuerpo/expresiones,
  vínculo y memoria emocional, carácter aprendido, rutinas compartidas y nuevas interacciones en
  Inicio, escritorio y cuidados. 579 tests JVM en verde; debug, androidTest y release compilan; de
  las 19 clases instrumentadas nuevas (63 tests), pasan 58 y quedan 5 fallos nuevos conocidos: dos en
  `CompanionDetailTest`, uno en `CompanionInitiativeRenderingTest`, uno en `ContextRenderingTest` y uno
  en `LumiDesktopStarTest`. El wrapper Gradle 9.7.1 se descartó por incompatibilidad con AGP 8.13.2 y
  se mantiene 8.13. La 2.7.16 (51) queda sustituida en internal por la 2.7.17 (52).
- **QA 2.7.16 (debug, 2026-12-21):** Avatar de Corgi bebé reconstruido desde `identity-corgi-baby.png`
  en cuerpo completo (alto 460 px, centrado en 256,256 y márgenes de 26 px); antes el generador lo
  recortaba a busto y cortaba patas/cola. `tools/corgi_baby/build_pack.py` actualizado y `test_pack.py`
  (4 tests) cubre márgenes/centrado/altura. Build debug y release, JVM en verde; QA visual en `dd68c88b`
  en Compañeros: Corgi dentro del círculo y completo como el resto. Datos del dispositivo restaurados.
  La 2.7.15 (50) queda sustituida en internal por la 2.7.16 (51).
- **QA 2.7.15 (debug, 2026-12-21):** Patito pasa a tamaño de pato pequeño (factor de especie 0,72) en
  Inicio, overlay, cuidados y nubes; alto visible ~156 px en overlay y ~134 px en Inicio, ventana táctil
  300 px en ambas etapas. `HomeRestArtwork` usa la misma escala que el movimiento para no crecer al
  dormirse y `SpeciesCareRenderer` aplica `speciesSize`. 494 tests JVM; Patito/escala/vuelo/overlay y 11
  de cuidados en verde; `ScheduledSleepSpeciesSizeTest` sigue con su fallo preexistente. QA visual en
  dd68c88b: Inicio bebé y adulto claramente pequeños, descanso proporcionado en la hoja de revisión;
  datos de prueba restaurados. La 2.7.14 (49) queda sustituida en internal por la 2.7.15 (50).
- **QA 2.7.14 (debug, 2026-12-21):** Patito bebé calibrado a escala adulto (factor 0,822) en overlay,
  ventana táctil (324 px), fallback de `BaseBehavior` e Inicio; el adulto no cambia. Movimiento revisado:
  caminata de 6 poses, bob/balanceo y vuelo/aterrizaje con `animScaleX/Y` constantes; nuevo
  `PatitoBabyScaleTest` (escala bebé, sin cambio de escala al caminar, altura Inicio bebé = adulto) y test
  JVM de escala/ventana. 494 tests JVM y 15 instrumentados de Patito/overlay/cuidados en verde; QA visual
  en dd68c88b (Inicio y overlay más proporcionados, caminata estable); datos de prueba restaurados. La
  2.7.13 (48) queda sustituida en internal por la 2.7.14 (49).
- **QA 2.7.13 (debug, 2026-12-21):** Primera pasada de Lumi como zorro mágico: aura y chispas en
  Inicio y overlay, resplandor del orbe, clip `magic` en juego/ocio de Inicio y magia autónoma en ambas
  superficies, respetando movimiento reducido; textos ES/EN de zorro mágico. 493 tests JVM en verde
  (incluye `startMagicFlourish`); 9 tests instrumentados de Lumi/copy en verde; `feature.overlay.behavior`
  59 (1 fallo preexistente de Ginger) y `feature.home` 118 (9 preexistentes de Corgi/Ginger/Tela), sin
  fallos nuevos. QA visual en `dd68c88b`: chispas y lanzamiento autónomo en Inicio; overlay con cabeza
  completa y chispas. La 2.7.12 (47) queda sustituida en internal por la 2.7.13 (48).
- **QA 2.7.12 (debug, 2026-12-20):** Overlay de escritorio: `BaseBehavior` ajusta verticalmente los
  frames con pivote (Lumi, Ginger, Moki, Taro bebé) dentro de la ventana táctil de 1,25× para que no se
  corte la cabeza; hit-test y base de cuidados siguen el mismo desplazamiento. 492 tests JVM en verde;
  59 tests instrumentados del paquete `feature.overlay.behavior` (1 fallo preexistente de
  `GingerRestContinuityTest`); QA visual en `dd68c88b`: Lumi bebé enviada al escritorio con cabeza y
  orejas completas. La 2.7.11 (46) queda sustituida en internal por la 2.7.12 (47).
- **QA 2.7.11 (debug, 2026-12-20):** Corregido el atlas adulto de Lumi (umbral de fondo 72→28):
  desaparecen los huecos de orbe/pelaje en walk/turn (máx. residual 63 px, fondo real entre patas).
  `validate_atlas_v2.py` en verde, 492 tests JVM y 7 tests instrumentados de Lumi/cuidados en verde;
  revisado en claro/oscuro y QA en dd68c88b con Lumi en Inicio. Lumi bebé y cuidados se comprobaron
  contra sus hojas crudas: sus huecos son fondo real. La 2.7.10 (45) queda sustituida en internal por la
  2.7.11 (46).
- **QA 2.7.10 (debug, 2026-12-20):** 492 tests JVM y 24 instrumentados de packs/cuidados/arte en verde;
  43 de continuidad/render con 6 fallos preexistentes de Ginger/Tela ajenos a los assets. 8 packs de
  cuidados bebé reconstruidos (0 celdas cortadas y 0 fragmentos), con anclas remapeadas válidas; Tela y
  Yuki bebé en casa reconstruidos (0 píxeles en bordes) y limpieza fina en hogares Ginger/Moki/Taro/Patito/
  Yuki y Tela/Taro adultos y cuidados adultos Corgi/Patito/Taro/Moki/Tela. QA en dd68c88b: Inicio y
  Alimentar de Diablillo bebé limpios, cuenco alineado. La 2.7.9 (44) queda sustituida en internal por la
  2.7.10 (45).
- **QA 2.7.9 (debug, 2026-12-20):** 492 tests JVM y 12 tests instrumentados de arte/baby pack en verde. Atlas `pets/diablillo/baby/diablillo_frames.png` revisado antes/después sobre fondo oscuro (24 156 px blancos de fondo y 2 391 px de borde claro eliminados; ojos, colmillos, brillos y fuego intactos) y comprobado en el teléfono dd68c88b con Diablillo en etapa Bebé: el hogar ya no muestra halos ni huecos blancos. La 2.7.8 (43) queda sustituida en internal por la 2.7.9 (44).
- **QA 2.7.8 (debug, 2026-12-20):** 492 tests JVM y 15 instrumentados de reseña (lanzador, momento pendiente y eventos de expedición) en verde. Diagnóstico: el mínimo de 2 días bloqueaba la solicitud aunque hubiera 6 sesiones en 2 días, vínculo suficiente y ~17 h de uso; además el paquete debug no puede mostrar la tarjeta de Play. Se baja la espera a 12 h y se persisten/reintentan los momentos de cuidados, decoración, expediciones y escritorio. La 2.7.7 (42) queda sustituida en internal por la 2.7.8 (43). La tarjeta solo puede mostrarse en build instalada desde Play y Google decide si aparece.
- **QA 2.7.7 (debug, 2026-12-20):** 491 tests JVM en verde; tests instrumentados de escena y render (3 tests) en verde; QA manual en el teléfono dd68c88b de Inicio, Cuidados y escritorio con la rutina animada: el ovillo sale y se queda al costado de Ginger, no debajo. La preferencia debug `reduced_motion` había quedado activada por pruebas; se volvió a poner en `false` para la QA. La 2.7.6 (41) queda sustituida en internal por la 2.7.7 (42).
- **QA 2.7.6 (debug, 2026-12-20):** 491 tests JVM en verde, incluidos los nuevos del plan del escritorio y de las trayectorias cortas del ovillo. En el teléfono dd68c88b se comprobó la app real: tocar la bola de hilo en Inicio inicia la rutina en el salón; Jugar en Cuidados muestra la misma rutina y completa el cuidado; Jugar desde la nube del escritorio mueve la ventana de Ginger con el ovillo en overlay y termina con la burbuja de resultado; Inicio muestra todos los botones juntos en una tarjeta y la información debajo. La bola queda cerca de Ginger en los tres sitios. Las pruebas instrumentadas nuevas de toque, render y panel agrupado pasan; ver incidencias previas en Notas para release.
- **QA 2.7.2 (debug, 2026-12-20):** 485 tests JVM en verde y 6 tests instrumentados nuevos en el teléfono dd68c88b (4 de edición táctil, render de fases del juego y disparo forzado de la rutina del ovillo). En la app real se comprobó el modo Decorar de principio a fin: seleccionar la bola, moverla, Quitar a la bandeja, recolocarla y Listo; también se vio la bola de hilo 3D y su nombre en el hogar. La rutina de acecho, saltos y persecución se validó con el render y el test de escena; no se esperó a que la intención autónoma la mostrara en vivo.
  El consentimiento de anuncios de prueba se rechazó; no se tocó producción.
- Emuladores cerrados; solo teléfono físico conectado. La app de producción no se ha tocado.

## Notas para release

- **Pase visual Premium (debug, 2026-12-20):** se desbloquearon las 7 Premium con saldo de prueba y se
  revisaron hogar y cuidados bebé de Querubín, Diablillo, Lumi, Menta, Taro, Tela y Yuki; sin defectos
  visuales bloqueantes. La tarjeta de crecimiento se oculta mientras la guía de primer hogar está
  pendiente (por diseño); al saltarla aparece "Bebé / Crecimiento de …" también en Premium.
  - Taro se preparó en debug (7/7 días, 35/35 vínculo, 5/5 cuidados) → confirmación →
    cutscene "¡Taro ha crecido!" → Adulto persistido; Inicio muestra "Taro ya es Adulto" y Compañeros
    pasa al retrato adulto. Assets de cutscene bebé/adulto de las 7 Premium revisados.
  - Overlay de las 7 Premium no se probó individualmente en dispositivo (sí la carga de atlas por tests).
- **2.7.20 (55)** firmada con la upload key y subida a **internal testing** el 2026-12-23. Primera
  pasada de Bloop, Angel y Diablillo con gestos propios de vuelo y magia, emociones, historias, rituales
  y correcciones de arte/cuidado. AAB/APK en `artifacts/release-2.7.20/`; `verify_release.py` superado;
  AAB SHA-256 `d25661f525923d54838f37abbd59ded2f3d21800bc190ff766c4046c50e3e532`. Producción y alpha
  siguen en **54 (2.7.19)**.
- **2.7.19 (54)** firmada con la upload key y subida a **internal testing** el 2026-12-23. Primera
  pasada de instintos, emociones, historias y rituales para Moki, Taro y Patito, con correcciones de arte
  y movimiento. AAB/APK en `artifacts/release-2.7.19/`; `verify_release.py` superado; AAB SHA-256
  `cb0da19db5ebb3df02509e015d4e28d2abeae78aff9f00e41d8ab174483bdedc`. Producción sigue en **53 (2.7.18)**
  y alpha en **34 (2.6.9)**.
- **2.7.18 (53)** firmada con la upload key y subida a **internal testing** el 2026-12-23. Completa
  identidad, emociones persistentes, historias, rituales y recuerdos de infancia para Corgi, Ginger y
  Lumi; incluye optimización del descanso y continuidad con el lanzador. AAB/APK en
  `artifacts/release-2.7.18/`; `verify_release.py` superado; AAB SHA-256
  `c56174804e723602471c0867c0cd58c35e1be430e63700bd5dc2b38f2b2271ea`. Producción y alpha siguen en
  **34 (2.6.9)**.
- **2.7.17 (52)** firmada con la upload key y subida a **internal testing** el 2026-12-22. Primera
  pasada interna de cuerpo y expresiones, vínculo y memoria, carácter, rutinas compartidas y nuevas
  interacciones en Inicio, escritorio y cuidados; incluye refuerzos de backup/billing y anchors de
  Ginger/Lumi. AAB/APK en `artifacts/release-2.7.17/`; `verify_release.py` superado; AAB SHA-256
  `07db9af93f4afced66ed7f70dc007c065564425e833915652dda96897fe79b24`. Producción y alpha siguen en
  **34 (2.6.9)**.
- **2.7.16 (51)** firmada con la upload key y subida a **internal testing** el 2026-12-21. Reconstruye
  el avatar de Corgi bebé completo y centrado en el círculo (Compañeros). AAB/APK en
  `artifacts/release-2.7.16/`; `verify_release.py` superado; AAB SHA-256
  `9ba036076d24bd6af4be2f2eb792c6d92ab3617d285dd2caf09b00019589d199`. Producción y alpha siguen en
  **34 (2.6.9)**.
- **2.7.15 (50)** firmada con la upload key y subida a **internal testing** el 2026-12-21. Reduce a
  Patito a tamaño de pato pequeño en todas las superficies y mantiene el descanso proporcionado; incluye
  el interruptor debug de etapa en Inicio. AAB/APK en `artifacts/release-2.7.15/`; `verify_release.py`
  superado; AAB SHA-256
  `e647cfcdefec918b2ad7af571cabe7f1fb12217b1bcd62ad18e8e0211b62a234`. Producción y alpha siguen en
  **34 (2.6.9)**.
- **2.7.14 (49)** firmada con la upload key y subida a **internal testing** el 2026-12-21. Calibra Patito
  bebé a tamaño adulto y verifica estabilidad y naturalidad de su movimiento. AAB/APK en
  `artifacts/release-2.7.14/`; `verify_release.py` superado; AAB SHA-256
  `f0853728a836633f4108de8440140a172680b33b4486a7af88b6a0b7a6bd7665`. Producción y alpha siguen en
  **34 (2.6.9)**.
- **2.7.13 (48)** firmada con la upload key y subida a **internal testing** el 2026-12-21. Añade la
  primera pasada de Lumi como zorro mágico (aura y chispas, resplandor del orbe, magia autónoma en Inicio y
  escritorio, clip `magic` en su juego y textos ES/EN). AAB/APK en `artifacts/release-2.7.13/`;
  `verify_release.py` superado; AAB SHA-256
  `d1c3b56f6993391d0752575b2fe9b16349296f4dbdecfc4b501bdd1859b0d69a`. Producción y alpha siguen en
  **34 (2.6.9)**.
- **2.7.12 (47)** firmada con la upload key y subida a **internal testing** el 2026-12-20. Corrige el
  recorte superior del overlay de escritorio para Lumi y el resto de atlas con pivote inferior, sin
  agrandar la ventana táctil; incluye el atlas adulto de Lumi reconstruido de la 2.7.11. AAB/APK en
  `artifacts/release-2.7.12/`; `verify_release.py` superado; AAB SHA-256
  `6962b40bec951b496e0728e4cf011c911f117c633d5fecb859d9833b8cb1cfc7`. Producción y alpha siguen en
  **34 (2.6.9)**.
- **2.7.11 (46)** firmada con la upload key y subida a **internal testing** el 2026-12-20. Corrige los
  cortes del atlas adulto de Lumi (hogar adulto y overlay de escritorio) reconstruyéndolo con un umbral
  de fondo conservador; actualiza el pipeline y las copias de main/debug. Bebé y cuidados verificados
  contra sus hojas crudas sin contenido perdido. AAB/APK en `artifacts/release-2.7.11/`;
  `verify_release.py` superado; AAB SHA-256
  `8d3b6ad7dabcf55b049cb16b1c068e5ef05d0bf900a1cae28cdfeedfc3d53aa9`. Producción y alpha siguen en
  **34 (2.6.9)**.
- **2.7.10 (45)** firmada con la upload key y subida a **internal testing** el 2026-12-20. Incluye la
  auditoría de assets: cuidados bebé de Diablillo, Ginger, Menta, Moki, Patito, Taro, Yuki y Bloop
  reconstruidos sin cortes ni fragmentos; Tela y Yuki bebé en casa reconstruidas; limpieza segura de
  halos/fragmentos en hogares y cuidados adultos; herramientas de auditoría y `docs/ASSET-AUDIT.md`.
  Quedan pendientes de Play Store (15→12 y capturas antiguas), video/icono y recortes menores en algunos
  hogares. AAB/APK en `artifacts/release-2.7.10/`; `verify_release.py` superado; AAB SHA-256
  `acddc8bd91ebf27b9c9e3ed1a2f8d28f2dab3ac5a019f59e04ae60620b8023bf`. Producción y alpha siguen en
  **34 (2.6.9)**.
- **2.7.9 (44)** firmada con la upload key y subida a **internal testing** el 2026-12-20. Corrige los
  restos y huecos blancos del atlas del hogar de Diablillo bebé (`pets/diablillo/baby/diablillo_frames.png`,
  usado también en el overlay de escritorio de la etapa bebé); conserva ojos, colmillos, brillos y fuego.
  Añade `tools/clean_diablillo_baby.py` (idempotente), integrado en `tools/evolution_baby/build_motion.py`.
  La 2.7.8 (43) queda sustituida en internal por esta build. AAB/APK en `artifacts/release-2.7.9/`;
  `verify_release.py` superado; AAB SHA-256
  `3f6e2c21bf688cf5a0d3f139fc7f8c3e4799642755f6287dbb7ca843a3255ca1`. Producción y alpha siguen en
  **34 (2.6.9)** a la espera de las pruebas del usuario y de una promoción explícita.
- **2.7.8 (43)** firmada con la upload key y subida a **internal testing** el 2026-12-20. Reduce la
  espera mínima de valoración a 12 h (mantiene 3 sesiones en 2 días distintos, vínculo ≥ 8, cooldown de
  90 días y máximo 2), guarda y reintenta los momentos positivos (cuidados en Inicio, decoración,
  expediciones y cuidados desde el escritorio) y solo los limpia cuando Play completa el flujo. La
  2.7.7 (42) queda sustituida en internal por esta build. AAB/APK en `artifacts/release-2.7.8/`;
  `verify_release.py` superado; AAB SHA-256
  `40387199b7b34d7d9db64f352668609990a75220b990a4192b86de7017fba2e5`. Producción y alpha siguen en
  **34 (2.6.9)** a la espera de las pruebas del usuario y de una promoción explícita.
- **Valoración in-app:** la tarjeta de Google Play solo puede mostrarse en builds instaladas desde
  Play (internal/producción); el paquete debug no puede mostrarla. Google decide si la tarjeta aparece
  aunque la app la solicite; el flujo y los reintentos se validaron con `FakeReviewManager` y los tests
  instrumentados de reseña.
- **2.7.7 (42)** firmada con la upload key y subida a **internal testing** el 2026-12-20. Corrige la
  posición del ovillo: queda al lado de Ginger a la altura de su cuerpo bajo en Inicio, Cuidados y
  escritorio; los huecos de aterrizaje y persecución aumentan para que no se superpongan. La 2.7.6 (41)
  queda sustituida en internal por esta build. AAB/APK en `artifacts/release-2.7.7/`;
  `verify_release.py` superado; AAB SHA-256
  `3f61005ffa7757cd8f4d3112aa13cf6c97c95f093f76f156be2702d9319adccd`. Producción y alpha siguen en
  **34 (2.6.9)** a la espera de las pruebas del usuario y de una promoción explícita.
- **2.7.6 (41)** firmada con la upload key y subida a **internal testing** el 2026-12-20. Incluye el
  juego del ovillo de Ginger en Inicio (tocar la bola), Cuidados (Jugar) y escritorio (nube), con la
  bola más cerca de Ginger; Inicio agrupa todos los botones en un panel y deja la información debajo.
  La 2.7.5 (40) queda sustituida en internal por esta build. AAB/APK en `artifacts/release-2.7.6/`;
  `verify_release.py` superado; AAB SHA-256
  `223d55b977f4053b1afb65ef93695c0ea95dff95672596acaa459b3282483aad`. Producción y alpha siguen en
  **34 (2.6.9)** a la espera de las pruebas del usuario y de una promoción explícita.
- **Incidencia previa de tests (2026-12-20):** `GingerCareContinuityTest` falla en `REST@0.75`
  (contacto 145) en el render de cuidados, código no tocado en esta entrega.
  `HomeContentVisibilityTest#decoratingFromBelowTheRoomRevealsThePlacementScene` agotó la espera de
  carga de `home` en una ejecución del teléfono; el resto de métodos y el test nuevo de panel agrupado
  pasan. Ambas quedan registradas para una revisión aparte.
- **2.7.5 (40)** firmada con la upload key y subida a **internal testing** el 2026-12-20. Incluye el
  juego reactivo de la bola de hilo: la bola sale despedida con el golpe y sigue rodando mientras
  Ginger la persigue; después brinca a un punto aleatorio y repite 2-3 veces. La 2.7.4 (39) queda
  sustituida en internal por esta build. AAB/APK en `artifacts/release-2.7.5/`; `verify_release.py`
  superado; AAB SHA-256
  `8e506aa8376526b068b11b86cc07d0beeae582b2a2423b915c2e0a854afc9cc5`. Producción y alpha siguen en
  **34 (2.6.9)** a la espera de las pruebas del usuario y de una promoción explícita.
- **2.7.3 (38)** firmada con la upload key y subida a **internal testing** el 2026-12-20. Corrige el
  hueco blanco del trepador 3D de Ginger (ahora transparente) y el botón "Llevar al escritorio"
  duplicado durante la guía de primer hogar. AAB/APK en `artifacts/release-2.7.3/`;
  `verify_release.py` superado; AAB SHA-256
  `53ef135acaddf3a83499f9ee32e46d5b19ca4937ab1ddcb057784b1c37b93304`. Producción y alpha siguen en
  **34 (2.6.9)** a la espera de las pruebas del usuario y de una promoción explícita.
- **2.7.2 (37)** firmada con la upload key y subida a **internal testing** el 2026-12-20. Incluye el
  modo Decorar simplificado (bandeja de objetos guardados, tocar objeto/hueco para mover/colocar,
  Quitar y Listo) y la bola de hilo 3D de Ginger con acecho, dos saltos y persecución. AAB/APK en
  `artifacts/release-2.7.2/`; `verify_release.py` superado; AAB SHA-256
  `deecadab41294f0c7a803ae2e137a09bb8db12a73affd026aaef580303492718`. Producción y alpha siguen en
  **34 (2.6.9)** a la espera de las pruebas del usuario y de una promoción explícita.
- **2.7.1 (36)** firmada con la upload key y subida a **internal testing** el 2026-12-20. Incluye el
  trepador 3D de Ginger (tres plataformas, ruta de escalada y botón "Trepar"/"Climb") y el fix de
  backups con `growth` nulo. AAB/APK en `artifacts/release-2.7.1/`; `verify_release.py` superado;
  AAB SHA-256 `e4c8abf4487c8392933317ef0f9c48b099324ac2ec8f8b991c151b9171aa1aa3`. Producción y alpha
  siguen en **34 (2.6.9)** a la espera de las pruebas del usuario y de una promoción explícita.
- **2.7.0 (35)** fue la primera build interna de la evolución; quedó sustituida en internal por 36.
- Los atlas de cuidados usan los anchors del JSON adulto como primera aproximación; los del Bloop se
  validaron visualmente y los de las 12 cargan y renderizan. Recalibrar anchors por pet si una pose
  concreta lo requiere.
- Algunas hojas se generaron con Codex justo antes de agotar cuota (Taro y Moki con avisos de identidad
  del propio generador); están integradas y pasan QA técnica. Un pase final de arte es opcional.
