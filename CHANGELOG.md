# Changelog

Todas las versiones notables se documentan aquí. El formato sigue [Keep a Changelog](https://keepachangelog.com/es/1.1.0/).

## [2.7.38] — 2027-01-01

### Añadido
- Ruso en el selector de idioma, los cuidados, las aventuras, las conversaciones y la tienda. La ficha de teléfono incluye ocho capturas en ruso.
- Diagnóstico local de solicitudes, errores y entregas de recompensas. El registro y la consulta por ADB solo están disponibles en la variante debug.

### Corregido
- Los nombres y las etiquetas de edad respetan el idioma seleccionado. Las cantidades de monedas y los mensajes de la tienda usan la forma gramatical correspondiente.

## [2.7.37] — 2027-01-01

### Changed
- En Tienda → Monedas → Ganar, cada vídeo opcional completado suma 6 monedas. Se pueden cobrar hasta cinco premios al día entre todas las mascotas, con 10 minutos entre premios publicitarios. El contador indica cuántos se han cobrado y cuándo estará disponible el siguiente.
- Un toque en «Ver vídeo» solicita el anuncio y lo reproduce cuando está disponible. Si sales durante la carga, se cancela la solicitud pendiente. Los intentos fallidos no consumen cupo y se conserva el premio ya cobrado antes de actualizar.

### Verificación
- Las pruebas del monedero cubren el quinto premio, el bloqueo del sexto, la recuperación tras reiniciar y el cambio de día. En un emulador Android 13 con una copia aislada se verificaron la cancelación al cambiar de pestaña y el abono de seis monedas con el anuncio de muestra de Google antes de cambiar el número de versión.

## [2.7.36] — 2026-12-31

### Fixed
- Al entrar en Tienda → Monedas → Ganar, un fallo temporal al consultar la privacidad podía dejar bloqueada la recompensa diaria. Ahora se conserva la decisión anterior solo si Google sigue autorizando las solicitudes. Si la consulta falla sin una decisión válida, la tienda permite reintentarla y puede repetirla automáticamente una vez.
- La tienda distingue los problemas de conexión, la falta de vídeos y los errores de verificación del premio. Una consulta fallida no consume el intento diario. El vídeo sigue siendo opcional.

### Verificación
- Añadimos pruebas de los estados de privacidad, los reintentos y el límite diario. En una copia aislada en el OnePlus reprodujimos el bloqueo, verificamos la recuperación y comprobamos que un vídeo de prueba de Google entregaba las seis monedas una sola vez. Las pruebas del dispositivo se hicieron antes de subir el número de versión.

## [2.7.35] — 2026-12-31

### Fixed
- Ángel Mensajero Celestial y Ginger Pintora en etapa adulta usan en Inicio un umbral de dibujo adaptado a la velocidad de cada especie. Así el vuelo normal de Ángel activa la cadencia rápida y la marcha de Ginger se ve más fluida sin acelerar su recorrido.

### Verificación
- Añadimos una prueba de los umbrales de velocidad y un recorrido con destino fijo. El [informe del OnePlus](docs/monetizacion/personalizacion/coleccion-02/oneplus-24/adultos/README.md) compara los ajustes con la 2.7.33 y documenta el coste de CPU durante el movimiento sostenido. Las mediciones se hicieron antes de subir el número de versión.

## [2.7.34] — 2026-12-31

Ajustes de cadencia y alineación en looks adultos; revalidación de los 24 looks.

### Fixed
- **Corgi Bombero adulto:** cadencia de reposo a 66 ms mientras la animación sigue activa y margen de desplazamiento local compartido con Corgi Explorador bebé, con alineación ambiental al moverse.
- **Tela Relojera y Tela Costurera adultas:** pausa animada de la telaraña a 66 ms solo despierta y fuera de reposo; alineación de ventana y cadencia en Inicio ampliadas a ambas variantes.
- **Ángel Mensajero y Ginger Pintora adultas:** cadencia suave de 25 ms en tránsito tranquilo (tres pulsos a 120 Hz y dos a 60/90 Hz) con alineación al refresco de Android cuando corresponde.
- **Instrumental y documentación:** nuevo perfil `adult-four` para medir los cuatro looks adultos, unificación de `corgiStrideLimit`, `FrameCadence.smoothTravel` y pruebas nuevas. Se actualizó la revalidación de los 24 looks en OnePlus (384 visitas, 64 min 54 s, 96 variantes comparadas).

### Verificación
- 851 tests JVM debug y 839 release, sin fallos; `lintDebug`, `lintRelease`, `assembleDebug` y `assembleDebugAndroidTest` correctos. Release 2.7.34/69 verificada.

## [2.7.33] — 2026-12-31

Segunda colección de looks «Cuando crezca»: 24 conjuntos en total.

### Added
- **Doce conjuntos nuevos, uno por mascota:** Corgi Bombero (250 monedas), Ginger Pintora (280), Lumi del Alba (320), Moki Guardabosques (300), Taro Cartógrafo (300), Patito de Lluvia (260), Bloop Heladero (270), Ángel Director de Orquesta (320), Diablillo Estrella de Rock (300), Yuki Guía de Montaña (300), Menta Bailarina de Seda (320) y Tela Relojera (330). Cada compra cubre bebé y adulto y convive con el conjunto anterior de la misma mascota, que conserva su precio y su compra independiente.
- **Armario multiprenda:** cada producto tiene su propio atlas, retrato y caché; se puede elegir entre los 24 conjuntos (12 anteriores + 12 nuevos) en Tienda → Extras, el probador, Inicio, escritorio, cuidados, evolución y retratos de valoración. El probador permite probar cada conjunto en ambas edades y en Inicio/escritorio, con gestos y poses propias.
- **Integración artística:** arte por pose y etapa para los 12 nuevos looks, gestos específicos (por ejemplo, dirigir con el arpa o abrir la caja), con sus documentos de arte, pruebas y validación en OnePlus por mascota.
- **Piloto en debug (no a la venta en release):** seis productos nuevos (Pétalos al roce, Aro de lluvia, Pasos de miel, Cola de cometa, Farolitos de papel y Prisma de luz), ambientes H01 y juguetes de estudio quedan disponibles solo en debug/pruebas; `ExtraSales` los oculta y bloquea su venta en distribución.

### Verificación
- 849 tests JVM debug y 838 release, sin fallos; `lintDebug`, `lintRelease`, `assembleDebug` y `assembleDebugAndroidTest` correctos. La documentación de la colección recoge 208 pruebas JVM seleccionadas en 39 clases en el OnePlus, compras simultáneas, evolución, reinicio, memoria y estabilidad con los 24 looks; el piloto de debug documenta sus propias matrices y pruebas. Release 2.7.33/68 verificada. La validación de descarga artística del piloto de distribución sigue pendiente.

## [2.7.32] — 2026-12-29

Personalización independiente, objetos de escritorio y vídeo de monedas.

### Added
- **Tinte y aura independientes:** en Tienda → Extras → Mis extras cada mascota guarda una selección de tinte y otra de aura; se cambian o retiran por separado y se conservan al evolucionar. Con look, el aura sigue activa y el tinte queda en pausa; «Original» recupera el último tinte y el aura actual. Los flotantes retirados comparten casilla con el aura. Se leen las preferencias antiguas de un solo efecto y las copias de seguridad restauran ambos con comprobación de propiedad.
- **Objetos de escritorio para las 12 mascotas:** cualquiera puede llevar un objeto propio entre 20 compatibles (camas, juguetes, cuencos, plantas y lámparas) desde Inicio → Decorar o desde un artículo adquirido en Tienda → Hogar. La selección es independiente de la colocación en casa y del favorito de cuidados, no gasta monedas ni retira inventario; los cuatro expositores siguen siendo solo del hogar.
- **Vídeo voluntario de 6 monedas:** acceso «Vídeo publicitario · +6 monedas» en Inicio (bajo los botones de la mascota), Extras y Hogar cuando la oferta está disponible; abre Monedas → Ganar. «Preparar vídeo» solicita el anuncio y «Ver anuncio» lo reproduce tras la protección contra toques dobles. Un premio diario de 6 monedas, pausa de 10 minutos y sin iniciar anuncios al entrar en la tienda o consultar el saldo; se oculta durante guía, cuidados y edición. Sigue siendo opcional.
- **Objetos de escritorio en tienda y casa:** ficha con uso independiente para escritorio y hogar, y retirada o cambio sin coste.
- **Configuración de distribución:** tareas `checkMonetizationRelease`, `checkPlayBillingRelease` y `checkCoinVideoRelease`; validación de la clave pública RSA de Play antes de generar `BuildConfig`; documentación actualizada en README, `tools/release/README.md` y `release.local.properties.example`.

### Verificación
- 805 tests JVM debug y 794 release, sin fallos; `lintDebug`, `lintRelease`, `assembleDebug` y `assembleDebugAndroidTest` correctos; `checkMonetizationRelease` superado en el entorno de distribución. La documentación recoge 96 vistas de tintes/auras y 34 pruebas instrumentadas de objetos, tienda y vídeo en OnePlus. Release 2.7.32/67 verificada. Las recompensas de look y aurora siguen desactivadas en release; el vídeo de monedas usa la unidad local configurada.

## [2.7.31] — 2026-12-29

Rediseño de la tienda: más clara, rápida y accesible.

### Changed
- **Entrada fija y navegación:** cabecera con «Tienda», saldo y menú de opciones (ayuda y restaurar compras); se conservan Extras · Monedas · Hogar. Al tocar el saldo se abre Monedas y al entrar desde un producto se mantiene la referencia al artículo.
- **Extras:** escaparate con la mascota y el look ofertado, precio y acción visibles en la lista, filtros agrupados y acciones coherentes («Probar look», «Ver en casa», «Equipar», «Quitar», «Conseguir monedas»). El probador conserva etapa y vista previa; el saldo y la propiedad se actualizan sin comprar automáticamente.
- **Monedas:** separación entre Ganar y Comprar; tarjeta diaria («Hasta 58 por mascota en tareas diarias»), meta de ahorro por artículo, panel de recompensas renovado, packs con cantidad e importe localizado de Play y Pack Giga acreditando 2.625 monedas (bono del 5 %).
- **Hogar:** catálogo de mobiliario con miniatura real y precio en la lista, vista previa de la decoración en la habitación, ficha y compra desde la tienda, con caché de miniaturas acotada (3,375 MiB) y carga anticipada.
- **Rendimiento y accesibilidad:** selección directa de pestañas, reutilización de hasta dos páginas, preparación escalonada de tarjetas y primera entrada a Hogar casi cinco veces más rápida (de 425 a 96 ms en la documentación; cambios de pestaña de 246,5 a 30 ms). Se revisaron 36 configuraciones de saldo/packs, letra hasta 200 %, pantallas de 320 dp, temas claro/oscuro y TalkBack en emulador.
- **Invitación:** bono único de 10 monedas al invitar a un amigo desde la tienda o una postal, con el texto y enlace visibles antes de compartir.

### Verificación
- 801 tests JVM debug y 790 release, sin fallos; `lintDebug`, `lintRelease`, `assembleDebug` y `assembleDebugAndroidTest` correctos. La documentación recoge 44 pruebas instrumentadas dirigidas en OnePlus NE2213 para la tienda; incluye notas de rendimiento, memoria y validación de la tienda. Release 2.7.31/66 verificada. Las ofertas con anuncio en release siguen requiriendo configurar `PIXELPALS_ADMOB_REWARDS_ENABLED=true` y las unidades de AdMob; la revisión de declaraciones de publicidad/privacidad en Play sigue pendiente.

## [2.7.30] — 2026-12-29

Recompensas voluntarias, pases temporales e invitaciones.

### Added
- **Recompensas en Tienda → Monedas:** 6 monedas por un anuncio voluntario (una vez al día local), un pase de look de 30 minutos o una aurora de 60 minutos (una experiencia al día entre ambas opciones), con una pausa de 10 minutos entre premios y 7 días completos antes de repetir el pase de un mismo look. Las ofertas no aparecen si no hay inventario o publicidad configurada y nunca modifican necesidades, ánimo ni cuidados.
- **Invita a un amigo:** 10 monedas una sola vez por instalación al elegir una aplicación de destino para compartir PixelPals, independiente de los anuncios y disponible también al compartir una postal desde Inicio. No se guarda la aplicación elegida ni se leen contactos.
- **Pases temporales y aurora:** `TrialAppearance` y `RewardPolicy` permiten probar temporalmente looks y un ambiente especial; una compra durante el pase tiene prioridad, al caducar se restaura la selección anterior y el probador sigue siendo gratuito.
- **Persistencia Room 12:** nueva tabla `reward_record` para intentos, confirmaciones, cupos y recuperación de premios confirmados; los registros de intentos quedan fuera de la exportación de progreso.
- **Pack Giga:** acredita 2.625 monedas (2.500 + bono del 5 %), manteniendo SKU y precio de Play.
- **Privacidad y documentación:** política de privacidad actualizada para recompensas e invitaciones; plan, calculadora y notas de implementación en `docs/monetizacion/`.

### Verificación
- 790 tests JVM debug y 779 release, sin fallos; `lintDebug`, `lintRelease`, `assembleDebug` y `assembleDebugAndroidTest` correctos. Las pruebas instrumentadas nuevas viven en `feature.rewards` y las de interfaz/dibujo requieren la copia de QA `.backupqarewards`. Release 2.7.30/65 verificada. Las ofertas con anuncio en release requieren configurar `PIXELPALS_ADMOB_REWARDS_ENABLED=true` y las unidades de recompensa de AdMob; la activación en Play/AdMob y la revisión de declaraciones de publicidad y privacidad quedan pendientes.

## [2.7.29] — 2026-12-27

Muebles exclusivos animados, gestos táctiles y pulido de bienvenida y cuidados.

### Added
- **Muebles exclusivos en pantalla:** las 12 mascotas interactúan en Inicio con su mueble propio (hueso de Corgi, trepador de Ginger, árbol de Lumi, terrario de Moki, molinillo y regadera de Taro, estanque de Patito, farol de Bloop, arpa de Ángel, caja de Diablillo, trineo de Yuki, piedra de Menta y telar de Tela) con animaciones propias en ambas etapas y con o sin look equipado. Se corrigieron piezas recortadas, contactos, posiciones de retorno y detección de toques; las posiciones guardadas permanecen intactas.
- **Gestos de cuerpo:** en el escritorio se puede tocar para abrir la nube de cuidados, mantener y arrastrar con reacciones propias por especie. En Inicio, un toque acaricia y mantener pulsado permite levantar, mover y soltar; el levantamiento se desactiva con movimiento reducido y se cancela al salir de la habitación o iniciar un cuidado. `CarryMotion` mide inversiones y distancia sin añadir imágenes nuevas.
- **Bienvenida y guía de Inicio:** carrusel con flechas y puntos, textos que explican el crecimiento y el escritorio, bloqueo de adopción durante el desplazamiento, guía de permiso opcional y aviso de carga mientras se prepara la habitación.
- **Nube de cuidados:** mayor contraste y legibilidad de los seis controles en temas claro y oscuro, iconos propios y estados de caricia sugerida y medicina atenuada con umbral de alfa.

### Verificación
- 786 tests JVM debug y 775 release, sin fallos. `lintDebug`, `lintRelease`, `assembleDebug` y `assembleDebugAndroidTest` correctos. La documentación registra 52 recorridos de muebles en pantalla (4 instrumentadas específicas), 60 secuencias de gestos con 10.492 muestras y 22 pruebas instrumentadas de bienvenida/cuidados en OnePlus y emulador. Release 2.7.29/64 verificada. No se ejecutó la batería instrumentada completa.

## [2.7.28] — 2026-12-26

Estabilidad, memoria y cadencia de las animaciones.

### Added
- **Recuperación del escritorio:** `DesktopRecovery` comprueba el historial de salidas de Android (Android 11+) y solo restaura la mascota tras un cierre por falta de memoria si el PID, la sesión, el permiso y la activación coinciden. Ocultar manualmente o desactivar cancela la recuperación; no hay arranque automático ni bucles de reinicio.
- **Gestión de memoria:** `PixelPalsApplication` libera cachés gráficas prescindibles ante avisos de memoria baja; `MotionSheetCache` comparte las hojas de movimiento entre Inicio, escritorio y probador; se optimizó el uso de imágenes en Ginger y Lumi.
- **Cadencia de dibujo:** `DisplayFrameClock` y `FrameCadence` coordinan las actualizaciones con el refresco de Android (hasta 60 fps en interacción, 30 en movimiento suave, 12 en pausas y 10 en sueño programado), sin dobles dibujos en pantallas rápidas y con respuesta inmediata a toques y cuidados. `PetFramePacingPolicy` incluye el ajuste específico de Tela.
- **Ajustes de ventana del escritorio:** los desplazamientos autónomos pequeños se dibujan dentro del margen transparente, evitando mover la ventana de Android en cada paso; los toques, cuidados y efectos incompatibles recobran la alineación normal.

### Fixed
- **Lint:** el retrato de `HomeIdentity` ahora extiende `AppCompatImageView`, corrigiendo el único error de `lintDebug`/`lintRelease` que dejaba el CI en rojo.

### Verificación
- 751 tests JVM debug y 740 release, sin fallos. `lintDebug` y `lintRelease` en verde; `assembleDebug` y `assembleDebugAndroidTest` correctos. La documentación registra 37 métodos instrumentados aprobados en el OnePlus y 13 en un emulador Android 13 (pruebas dirigidas), 214 métodos en la ronda de estabilidad, además de las mediciones de CPU (hasta −19,4 % en Inicio y −7,5 % en escritorio) y memoria. No se ejecutó la batería instrumentada completa.

## [2.7.27] — 2026-12-26

Los doce conjuntos de las mascotas ya están disponibles.

### Added
- **Tienda de conjuntos completa:** los 12 looks se pueden probar gratis en el probador, comprar con monedas (una compra cubre bebé y adulto), equipar o retirar en el armario y conservar al evolucionar. Precios: 200 monedas para Corgi Explorador y Ginger Coquette; 250 para Guardián Astral (Lumi), Ninja Bambú (Moki), Jardinero (Taro), Marinero (Patito), Ilusionista (Bloop), Mensajero Celestial (Ángel), Pirata de Brasas (Diablillo), Aviador Polar (Yuki), Princesa del Rocío (Menta) y Costurera (Tela).
- **Arte y animación por mascota:** hojas de movimiento y cuidados propias por etapa, retratos de evolución, probador con poses representativas e integración en Inicio, escritorio, cuidados, evolución y retratos de la invitación de valoración.
- **Recuperación de los cinco primeros:** los recursos y animaciones de Corgi, Ginger, Lumi, Moki y Taro se recuperaron de `feat/extras-corgi` (480 archivos idénticos byte a byte), manteniendo el probador y las compras de la rama actual.

### Changed
- `PetLook`, el probador y la tienda quedan unificados para los 12 conjuntos. Los tintes y flotantes se pausan mientras la mascota lleva un conjunto; las auras permanecen.

### Verificación
- 742 tests JVM debug y 731 release, sin fallos. Validador de recursos: 439 fotogramas, 4.200.095 bytes y margen mínimo de 3 px. La documentación de las fases registra 59 pruebas JVM seleccionadas y 17 recorridos instrumentados de `AllLooksTest` (12 conjuntos y repetición de los 5 recuperados), además de 25 JVM y 10 instrumentados de `AtlasOutfitTest` para los 5 nuevos. Release 2.7.27/62 verificada. No se ejecutó la batería instrumentada completa.

## [2.7.26] — 2026-12-25

Invitación propia para valorar a PixelPals y mejor bienvenida de Inicio.

### Added
- **Invitación de valoración:** tarjeta dentro de Inicio o Aventuras con el retrato de la mascota activa (etapa, look equipado y cosmético), su apodo y una animación de bienvenida que respeta el movimiento reducido. Ofrece «Valorar en Google Play», «Quizás más tarde» y «No volver a mostrar»; la ficha se abre en Play o en el navegador y, si falla, se puede reintentar o cerrar.
- **Retratos de valoración:** usa el arte de las doce mascotas y los retratos completos de Corgi, Patito y Diablillo adultos; incluye las poses de los cinco looks equipados en la rama de extras (sin compra ni equipamiento nuevos) y el cosmético equipado. Si no hay retrato válido, usa el arte de etapa.
- **Onboarding y guía de Inicio:** renovación del carrusel de bienvenida, ilustración para llevar la mascota al escritorio, mensajes de permiso más claros y ajustes de la primera guía de Inicio y su acción de escritorio.

### Changed
- **Política de invitaciones:** 24 horas desde el primer uso, 3 sesiones en 2 días, 8 puntos de vínculo, un momento pendiente de 72 horas y hasta 3 invitaciones locales; tras «Quizás más tarde» pueden pasar al menos 14 días. Se aplaza durante cuidados, edición, introducción, diálogos, consentimiento y anuncios de apertura. Se elimina la dependencia de la API de reseñas de Google Play; el intento se registra al mostrar la invitación y la app no sabe si se valoró.
- **Ajustes → Valorar PixelPals:** pulsación corta abre la ficha (con alternativa en navegador); pulsación larga abre el diagnóstico local con el nuevo estado de invitaciones. En debug, «Ver invitación» permite inspeccionar el diseño sin gastar intentos ni guardar decisiones.

### Verificación
- 731 tests JVM debug y 720 release, sin fallos. 18 pruebas instrumentadas de valoraciones en copia `.backupqareview` (PendingReviewMomentStore 4, PlayReviewLauncher 8, ReviewJourney 1, ReviewArtwork 1, AdventuresEventPersistence 4) y 15 de onboarding/guía en `.backupqafirstdesk` (HomeIntroductionFlow 8, FirstHomeGuideDesktopAction 2, HomeContentVisibility 5). Release 2.7.26/61 verificada; no se envió ninguna reseña real.

## [2.7.25] — 2026-12-25

Valoraciones más fiables y diagnóstico local.

### Fixed
- **Solicitudes de valoración:** se aplazan mientras hay cuidados, edición, introducción, diálogos, consentimiento o anuncios de apertura, y se reevalúan al recuperar el foco. El momento pendiente dura 72 horas y solo se consume cuando Play confirma el flujo o caduca; un fallo revierte el intento. Hasta 3 intentos locales separados 30 días (antes 2 cada 90), 12 horas desde el primer uso, 3 sesiones en 2 días y 8 puntos de vínculo. Se reserva el turno antes de preguntar a Play para evitar lanzamientos dobles.
- **Ajustes → Valorar PixelPals:** la pulsación corta abre la ficha de Google Play con alternativa en el navegador y aviso si no está disponible; la pulsación larga abre un diagnóstico local en español o inglés con días, sesiones, intentos, último resultado y motivo del bloqueo, sin solicitar reseña ni recoger datos personales. En debug se usa el simulador de Play y el botón «Simular API» no gasta intentos.
- **Momentos de cuidado:** escritorio y habitación comparten `completedCareMoment` para registrar como máximo un momento por evento (recuerdo, ritual, hito, racha o cuidado).

### Verificación
- 730 tests JVM debug y 719 release, sin fallos. 20 pruebas instrumentadas de valoraciones en copia desechable `.backupqareview`: `PendingReviewMomentStoreTest` 4, `PlayReviewLauncherTest` 11, `AdventuresEventPersistenceTest` 4 y `ReviewJourneyTest` 1. Release 2.7.25/60 verificada. No se envió ninguna reseña real; la tarjeta debe validarse en internal con la cuenta del canal.

## [2.7.24] — 2026-12-24

Avisos claros al explorar muebles.

### Fixed
- **Motivo concreto al bloquear una visita:** al intentar explorar un mueble o iniciar la acción propia de la especie sin que la mascota pueda hacerlo, se explica el motivo (energía insuficiente, sueño programado, enfermedad, recuperación, hibernación, juego, comida, aseo, carga, edición, viaje, movimiento reducido o mueble no disponible) en un aviso contextual en lugar del Toast genérico «ahora necesita una pausa». En hibernación incluye la acción «Despertar».
- **Centralización y pruebas:** nuevo `FurnitureBlock`/`FurnitureNotice` con la elegibilidad de visitas compartida por toques, selector de muebles y acción de especie; pruebas unitarias e instrumentadas.

### Verificación
- 728 tests JVM debug y 717 release, sin fallos. `FurnitureNoticeTest` 2/2 y regresión dirigida 22/22 (`CompanionEnduranceTest` 11/11, `RoomToySceneTest` 2/2, `RosterInteractionTest` 2/2; `LauncherContinuityTest` se omite sin paquete desechable). Release 2.7.24/59 verificada.

## [2.7.23] — 2026-12-24

Gran pulido visual, hogares con vida propia, muebles exclusivos y tienda de extras.

### Added
- **Hogares y ambientes:** luz diurna/nocturna y ambiente por hora, detalles animados por especie, sombras de contacto adaptativas, camas de descanso programado y nubes de sueño ajustadas; mejor encuadre de los hogares y resumen de bienestar en Inicio.
- **Muebles y objetos:** muebles exclusivos con acciones propias para las 12 mascotas (disco de Corgi, árbol dorado de Lumi, terrario de Moki, regadera de Taro, estanque de Patito, farol de Bloop, arpa de Ángel, caja de Diablillo, trineo de Yuki, piedra de Menta y telar de Tela), visitas autónomas y recuerdos de mobiliario, trepador de Ginger e interacción con juguetes colocados.
- **Tienda y extras:** catálogo de 27 productos con filtros «Mis extras» y «Con mi saldo», tarjetas comparativas, siete auras y doce flotantes vectoriales, ocho tintes; ficha de Play Store y capturas actualizadas.
- **Interfaz:** microanimaciones en pestañas, botones, barras de bienestar, cuidados y editor; paleta visual por mascota y etapa.

### Fixed
- El juego autónomo con juguete ya no confirma invitaciones pendientes que el usuario no respondió, manteniendo los intervalos entre avisos.

### Verificación
- 725 tests JVM debug y 714 release, sin fallos. Selección instrumentada nueva (27 pruebas) y regresión dirigida (139); el único fallo, en `CompanionEnduranceTest`, se corrigió y reverificó (11/11). Validador de Play Store en verde. No se ejecutó la batería instrumentada completa ni la convivencia real de siete días. Release 2.7.23/58 verificada.

## [2.7.22] — 2026-12-24

Consolidación global de las 12 mascotas en Inicio y escritorio.

### Added
- **Regreso y autonomía:** la primera respuesta al volver a Inicio llega en una mediana de 5,5 s en las ocho mascotas ajustadas (antes 26,75 s, con casos de hasta 107 s); al ocultar una vista se reservan al menos 5 s antes de retomar iniciativas. Las actividades libres evitan repetir las dos últimas y recuperan variedad.
- **Movimiento y respuestas:** pasos e inclinación ligados a la distancia, frenadas y giros más naturales en las 12 especies; nueva respuesta local a caricias y cuidados completados con poses propias y sin abrir el panel; la nube de sueño se adapta al tamaño de cada mascota.
- **Play Store:** ficha corregida a 12 personalidades y capturas de móvil/tablet actualizadas en ES/EN; validador actualizado y en verde.
- **Validación:** revisión global documentada (autonomía, movimiento, respuestas, transiciones y visual) y nuevas pruebas de roster.

### Verificación
- 695 tests JVM debug y 684 release, sin fallos. Selección instrumentada dirigida de 26 clases: 84/84 con las animaciones del sistema activas donde la prueba lo requiere; se corrigió la dependencia horaria de `RosterInteractionTest`. No se ejecutó la batería instrumentada completa ni la convivencia real de siete días. Release 2.7.22/57 verificada.

## [2.7.21] — 2026-12-23

Última tanda: Yuki, Menta y Tela completan la identidad de las 12 mascotas.

### Added
- **Gestos de pausa propios:** Yuki con su copo, Menta con su hoja y Tela con sus hebras; variantes bebé/adulto y gestos tranquilos en Inicio y escritorio, con nuevas emociones, historias de tres capítulos y rituales (muñeco de nieve, flor y estrella de seda).
- **Arte y cuidado:** corregido el tamaño al crecer (Yuki 0,74; Menta 0,76; Tela 0,61 sobre 0,60 de especie), el pompón/nieve y la hoja térmica de Yuki, el contorno de Menta, la pata de Tela, objetos y camas/cuenco; Tela duerme dentro de la vista previa y Menta frena su recorrido para gestos y descanso.
- **Play Store:** capturas renovadas para móvil y tablet (Android 7/10, ES/EN), editor y validador actualizados.
- **Validación:** documentación de la cuarta tanda, auditoría de recursos y medidor para las 12 especies; pruebas nuevas de pausa, emociones, historias, arte y descanso.

### Verificación
- 675 tests JVM debug y 664 release, sin fallos. Selección instrumentada dirigida de 27 clases: 102/102; `LauncherContinuityTest` se omite sin paquete desechable. No se ejecutó la batería instrumentada completa ni la convivencia real de siete días, documentadas en `docs/companion/`. Release 2.7.21/56 verificada.

## [2.7.20] — 2026-12-23

Tercera tanda: Bloop, Angel y Diablillo ganan vida propia.

### Added
- **Gestos propios:** Bloop se asoma, se retrae y se vuelve translúcido; Angel aletea, recoge las manos y reparte luces; Diablillo prueba el soplido y lanza una llama breve. Variantes adultas y tranquilas en Inicio y escritorio.
- **Emociones, historias y rituales:** los tres amplían el registro emocional, las historias de tres capítulos, los rituales y los hábitos de las tandas anteriores, con pausa al volver a una vista y recuerdos que pasan entre Inicio y escritorio.
- **Arte y cuidado:** reconstruidos alas y llama de Diablillo bebé; recuperados los objetos recortados de Bloop/Angel/Diablillo y la estrella de la estantería; alineación de camas y nube, y escalas infantiles diferenciadas (Bloop 0,55; Angel 0,73; Diablillo 0,72).
- **Validación:** auditoría de recursos, documentación de la tercera tanda y medidor ampliado a nueve especies; pruebas nuevas de vuelo, arte, cuidado y continuidad.

### Verificación
- 661 tests JVM debug y 650 release, sin fallos. Selección instrumentada dirigida de 22 clases: 83/83; `LauncherContinuityTest` se omite sin paquete desechable. No se ejecutó la batería instrumentada completa ni la convivencia real de siete días, documentadas en `docs/companion/`. Release 2.7.20/55 verificada.

## [2.7.19] — 2026-12-23

Primera pasada de identidad y vida propia para Moki, Taro y Patito.

### Added
- **Instintos propios:** Moki observa y atrapa un insecto; Taro visita el molinillo (o su juguete inicial) y lo hace girar antes de volver a su rincón; Patito alterna paseo, despegue y aterrizaje. Funcionan de forma autónoma en Inicio y escritorio, en bebé y adulto, respetando energía, descanso y movimiento reducido.
- **Emociones, historias y rituales:** Moki, Taro y Patito comparten el registro emocional, las historias de tres capítulos y los rituales/hábitos del primer grupo, con poses propias y recuerdos que se conservan entre vistas y al crecer.
- **Arte y crecimiento:** corregidas las colas y la mirada de Moki, los atlas de Taro y Patito y la limpieza de Moki al cargar; escalas de bebé diferenciadas (Moki 0,72, Taro 0,74, Patito 0,78) y referencias de paseo de Patito restauradas.
- **Validación:** documentación de la fase 6 y herramientas de sesión ampliadas para las seis especies; pruebas de historias, emociones, arte y rendimiento.

### Verificación
- 648 tests JVM debug y 637 release, sin fallos. Selección instrumentada dirigida de 22 clases: 70/70; `LauncherContinuityTest` se omite sin paquete desechable. No se ejecutó la batería instrumentada completa ni la convivencia real de siete días, documentadas en `docs/companion/`. Release 2.7.19/54 verificada.

## [2.7.18] — 2026-12-23

Corgi, Ginger y Lumi completan su primera pasada de identidad y vida propia, con las fases 1–4 del plan y la validación local de la fase 5.

### Added
- **Identidad y expresión:** decisiones y gestos diferenciados por especie (reencuentro, juego, caricias, cansancio) en Inicio y escritorio, bebé y adulto; 60 combinaciones cubiertas en `SpeciesIdentityRenderingTest`.
- **Estados emocionales persistentes:** serenidad, entusiasmo, curiosidad y cercanía que orientan una rutina y caducan solos; se conservan en el backup v3 y se descartan si están vencidos o son futuros.
- **Historias emergentes:** preparación, acción, espera y cierre compartidos entre vistas con pelota, ovillo o estrella; se cancelan de forma segura ante cuidados, teclado, edición o descanso.
- **Rituales y memoria de infancia:** rutinas aprendidas por franja horaria (pelota de Corgi, rincón de Ginger, buenas noches de Lumi), recuerdo de la actividad de infancia al crecer y ficha de Carácter ampliada.
- **Validación y rendimiento:** continuidad con lanzador real, mediciones de CPU y descanso, y optimización del ritmo de dibujo en reposo (~66 % menos de CPU por segundo en la ventana de previsualización de Inicio). Documentación de fases 1–5 y herramientas de sesión de campo.

### Fixed
- Corregidas las condiciones que provocaban los cinco fallos de la primera pasada: siesta de Ginger durante el saludo, infancia de Corgi con perfil restaurado, caminata de Lumi con poca energía, petición de magia de Lumi con energía suficiente y orden/estado de los tests de contexto e identidad.
- Añadidas pruebas de reproducción aisladas (`DesktopReplay`, `QuietRenderingTest`, `LauncherContinuityTest`) para mantener la continuidad bajo control.

### Verificación
- 625 tests JVM debug y 614 release, sin fallos. Selección instrumentada dirigida de 21 clases: 102/102. `QuietRenderingTest` correcto; `LauncherContinuityTest` se omite si no se ejecuta en un paquete desechable. No se ejecutó la batería instrumentada completa ni la convivencia real de siete días, documentadas en `docs/companion/`. Release 2.7.18/53 verificada.

## [2.7.17] — 2026-12-22

Primera pasada de compañeros más expresivos y con memoria: Corgi, Ginger y Lumi reaccionan a lo que compartís.

### Added
- **Cuerpo y expresiones:** gestos y posturas propias, lenguaje corporal, reacciones al saludo, las caricias, el arrastre y el juego, y momentos especiales en Inicio y escritorio.
- **Vínculo y memoria:** saludos de reencuentro, rituales por franja horaria, recuerdo de caricias/juegos/comidas, carácter aprendido con panel «Carácter» y momentos especiales como el aniversario.
- **Rutinas compartidas:** detección de horarios estables en las últimas dos semanas, tarjeta «Nuestras rutinas» e invitaciones que requieren un toque y resaltan la acción propuesta.
- **Inicio y escritorio:** juego en la habitación (pelota de Corgi, ovillo de Ginger), inspección de objetos, descubrimientos, juguete de rutina en escritorio, estrella de Lumi para atrapar y ventanas de nube/juguete en cuidados.
- **Datos y compras:** el backup conserva pruebas de expediciones y objetos ganados; se refuerzan la reconciliación de derechos de Play y la limpieza de entitlements; anchors de cuidados de Ginger/Lumi y scripts de Ginger actualizados.

### Verificación
- 579 tests JVM en verde; debug, androidTest y release compilan. De las 19 clases instrumentadas nuevas (63 tests), pasan 58 y quedan 5 fallos conocidos: dos en `CompanionDetailTest`, uno en `CompanionInitiativeRenderingTest`, uno en `ContextRenderingTest` y uno en `LumiDesktopStarTest`. El wrapper Gradle 9.7.1 se descartó por incompatibilidad con AGP 8.13.2; se mantiene 8.13. Release 2.7.17/52 verificada.

## [2.7.16] — 2026-12-21

El avatar de Corgi bebé ya se ve completo y dentro del círculo.

### Fixed
- **Icono de Corgi bebé:** el generador recortaba `identity-corgi-baby.png` a un busto `(96,0,928,832)`, cortando patas y cola y descentrando la imagen hasta tocar el borde inferior. Ahora se usa el personaje completo, escalado a 460 px de alto, centrado en (256,256) y con márgenes de 26 px, como el resto de avatares bebé.
- **Pipeline y regresión:** `tools/corgi_baby/build_pack.py` actualizado; `test_pack.py` comprueba ahora márgenes, centrado, altura mínima y que no haya contenido tocando los bordes.

### Verificación
- `test_pack.py` (4 tests) y build debug/release en verde; QA visual en `dd68c88b` en la pestaña Compañeros: Corgi bebé se ve completo y dentro del círculo. Release 2.7.16/51 verificada.

## [2.7.15] — 2026-12-21

Patito ya se lee como un pato pequeño en todas las pantallas.

### Fixed
- **Tamaño de especie:** además del ajuste bebé/adulto, Patito usa ahora un factor de especie 0,72 en overlay, Inicio, cuidados y nubes de sueño. Su alto visible baja de ~216 a ~156 px en overlay y de ~186 a ~134 px en Inicio; la ventana táctil queda en 300 px para ambas etapas.
- **Descanso y cuidados:** `HomeRestArtwork` usa la misma cámara/escala que el movimiento para que Patito no crezca al dormirse, y `SpeciesCareRenderer` aplica `speciesSize` para que tampoco sea gigante en «Pasar tiempo juntos».
- **Debug:** incluido el interruptor de etapa Bebé/Adulto en Inicio (solo debug) añadido tras la 2.7.14.

### Verificación
- 494 tests JVM en verde; tests de Patito/escala/vuelo/overlay y 11 de cuidados en verde; el único fallo de la batería (`ScheduledSleepSpeciesSizeTest`) es preexistente. QA visual en `dd68c88b`: Inicio bebé y adulto claramente pequeños; overlay/ventana verificados por tests (300 px) y descanso proporcionado en la hoja de revisión. Release 2.7.15/50 verificada.

## [2.7.14] — 2026-12-21

Patito bebé ya no se ve gigante y conserva su tamaño al moverse.

### Fixed
- **Escala de Patito bebé:** el arte bebé llena más la celda que el adulto (alto visible ~213 px frente a ~175 px), pero overlay e Inicio le aplicaban la misma escala que al adulto. Nueva calibración por etapa (factor 0.822) en `PetArtworkScale`, `PetView`, ventana táctil del overlay, fallback de `BaseBehavior` y `HomeLocomotion`. El adulto y el resto de mascotas no cambian; la ventana táctil de Patito bebé pasa de 395 a 324 px en el dispositivo de prueba.
- **Movimiento estable:** revisadas la caminata de 6 poses, la cadencia, el balanceo/rebote y el vuelo/aterrizaje; `animScaleX/Y` permanecen constantes y el cuerpo no se escala al moverse. Nuevo test instrumentado `PatitoBabyScaleTest` y test JVM de escala/ventana.

### Verificación
- 494 tests JVM en verde; 15 tests instrumentados de Patito, vuelo, overlay y cuidados en verde (incluido `PatitoBabyScaleTest`); QA visual en `dd68c88b`: Inicio y overlay proporcionados, caminata estable y natural. Release 2.7.14/49 verificada.

## [2.7.13] — 2026-12-21

Lumi ya se comporta como un zorro mágico: su magia se ve y ocurre también en Inicio.

### Added
- **Aura y chispas mágicas:** Lumi lleva un halo suave, chispas doradas/cian orbitando y un resplandor del orbe que se intensifica al lanzar magia, tanto en Inicio como en el overlay de escritorio. Respeta el movimiento reducido (brillo estático, sin órbitas).
- **Magia autónoma:** de vez en cuando Lumi se detiene, lanza el clip `magic` y vuelve a su rutina, en Inicio y en el escritorio. En Inicio su clip de juego también es `magic` (en bucle).
- **Identidad:** textos ES/EN actualizados a «El Zorro Mágico / Curioso por todo lo que brilla», tarjeta de Compañero y ventaja premium con orbe reactivo.

### Verificación
- 493 tests JVM en verde (incluido el nuevo test de magia autónoma del controlador); 9 tests instrumentados de Lumi/copy en verde. `feature.overlay.behavior` 59 (1 fallo preexistente de Ginger) y `feature.home` 118 (9 fallos preexistentes de Corgi/Ginger/Tela), sin fallos nuevos. QA visual en `dd68c88b`: Inicio con aura, chispas y lanzamiento autónomo; overlay con cabeza completa y chispas. Release 2.7.13/48 verificada.

## [2.7.12] — 2026-12-20

El overlay de escritorio ya no recorta la cabeza de las mascotas con atlas y pivote inferior.

### Fixed
- **Recorte superior en el escritorio:** al llevar al escritorio a Lumi (u otra mascota con atlas de pivote bajo, como Ginger, Moki o Taro bebé), la ventana táctil de 1,25× el sprite dejaba la parte superior del frame fuera del borde y cortaba cabeza/orejas. `BaseBehavior` ahora ajusta verticalmente el dibujo lo justo para que el frame quepa en la ventana; el mismo desplazamiento se aplica al hit-test y a la base de cuidados (burbujas, sueño y objetos), sin agrandar la zona táctil.
- **Cobertura:** el ajuste es general para cualquier atlas con pivote; los frames legacy no cambian.
- **Versión interna:** sustituye a la 2.7.11 (46) en internal testing.

### Verificación
- 492 tests JVM en verde; 59 tests instrumentados del paquete `feature.overlay.behavior` (1 fallo preexistente de `GingerRestContinuityTest`, ajeno al cambio); QA visual en `dd68c88b` enviando a Lumi bebé al escritorio: cabeza y orejas completas. Release 2.7.12/47 verificada.

## [2.7.11] — 2026-12-20

Lumi ya no tiene cortes en el orbe de la cola ni en el pelaje.

### Fixed
- **Atlas adulto de Lumi:** el umbral de fondo del pipeline (72) se comía zonas crema y parte del orbe de la cola en varios frames de walk/turn (huecos de hasta 2 666 px). Reconstruido con umbral 28: orbes y pelaje completos, sin cortes; los huecos residuales (≤63 px) son fondo real entre patas.
- **Pipeline:** `tools/lumi/pipeline/build_atlas_v2.py` actualizado y regenerados frames, preview, atlas de `main` y copia debug.
- **Bebé y cuidados:** comprobados contra sus hojas crudas; sus huecos residuales también son fondo real entre patas/cola, no contenido perdido.
- **Versión interna:** sustituye a la 2.7.10 (45) en internal testing.

### Verificación
- `validate_atlas_v2.py` en verde; 492 tests JVM y tests instrumentados de Lumi/cuidados en verde; atlas revisado en claro/oscuro y QA en `dd68c88b` con Lumi en Inicio. Release 2.7.11/46 verificada.

## [2.7.10] — 2026-12-20

Auditoría de assets: cuidados bebé reconstruidos y hogares limpios de restos.

### Changed
- **Cuidados bebé:** reconstruidos desde sus hojas crudas los 8 packs con frames desbordados (Diablillo, Ginger, Menta, Moki, Patito, Taro, Yuki y Bloop): 24 poses con 16 px de margen, sin cortes ni fragmentos del vecino, y anclas remapeadas desde el pack adulto.
- **Tela y Yuki bebé en casa:** reconstruidos desde sus hojas crudas; Tela elimina el fondo magenta y los fantasmas, Yuki las barras blancas y los recortes.
- **Limpieza segura:** nuevo `tools/clean_pet_halo.py` para fragmentos de borde y halos finos en hogares y cuidados adultos, preservando brillos y detalles claros (Moki/Tela no se recortan).
- **Herramientas y auditoría:** `tools/audit_assets.py`, `tools/audit_asset_sheets.py`, `tools/rebuild_baby_care.py`, `tools/rebuild_baby_home.py` y `docs/ASSET-AUDIT.md` con hallazgos y pendientes.
- **Versión interna:** sustituye a la 2.7.9 (44) en internal testing.

### Verificación
- 492 tests JVM y 24 tests instrumentados de packs/cuidados/arte en verde; QA manual en `dd68c88b` de Inicio y Alimentar de Diablillo bebé.
- Auditoría deja pendientes el refresco de Play Store (contador 15→12 y capturas antiguas), el video/icono de tienda y recortes menores en algunos hogares. No se promociona a producción.

## [2.7.9] — 2026-12-20

Diablillo bebé ya no muestra restos blancos de fondo en su hogar.

### Changed
- **Atlas del hogar limpio:** se eliminaron 24 156 px blancos de fondo conectados a la transparencia y huecos entre alas, cuello, chaleco y patas, más 2 391 px del borde claro; se conservan ojos, colmillos, brillos y fuego.
- **Pipeline:** `tools/clean_diablillo_baby.py` (idempotente) limpia `pets/diablillo/baby/diablillo_frames.png` y `tools/evolution_baby/build_motion.py` lo ejecuta al regenerar el atlas.
- **Alcance:** el atlas se usa en Inicio y en el overlay de escritorio de Diablillo bebé.
- **Versión interna:** sustituye a la 2.7.8 (43) en internal testing.

### Verificación
- 492 tests JVM en verde; atlas revisado antes/después sobre fondo oscuro y reconstrucción desde el original idéntica píxel a píxel con la herramienta idempotente. Release 2.7.9/44 verificada.

## [2.7.8] — 2026-12-20

La solicitud de valoración llega antes y los momentos positivos no se pierden.

### Changed
- **Espera mínima:** se reduce de 2 días a 12 horas desde la primera sesión; se mantienen 3 sesiones, 2 días distintos, vínculo ≥ 8, 90 días entre solicitudes y un máximo de 2.
- **Momentos persistentes:** los cuidados completados en Inicio, la decoración del hogar, las expediciones y los cuidados completados desde el escritorio guardan un momento pendiente. Si aún no se es elegible o Play falla, se reintenta al volver a primer plano; solo se limpia cuando Play completa el flujo.
- **Escritorio:** completar un cuidado desde la nube registra el momento para la próxima apertura de la app.
- **Versión interna:** sustituye a la 2.7.7 (42) en internal testing.

### Verificación
- 492 tests JVM en verde; 15 tests instrumentados de reseña (lanzador, momento pendiente y eventos de expedición) en verde. La tarjeta de Play solo puede mostrarse en builds instaladas desde Play y Google decide si la muestra; el paquete debug no puede mostrarla, pero sí registrar y reintentar el momento. Release 2.7.8/43 verificada.

## [2.7.7] — 2026-12-20

El ovillo queda al lado de Ginger en Inicio, Cuidados y el escritorio.

### Changed
- **Posición al costado:** el centro del ovillo se dibuja a la altura del cuerpo bajo de Ginger en las tres superficies, en lugar de quedar a la altura de sus patas.
- **Separación al golpear y perseguir:** el ovillo arranca y termina cada persecución a 170 unidades de lado; Ginger aterriza y se detiene al costado con un hueco más claro, incluso junto a las paredes.
- **Inicio:** durante el acecho el ovillo sube suavemente desde su hueco hasta el costado de Ginger para no aparecer debajo de sus patas.
- **Versión interna:** sustituye a la 2.7.6 (41) en internal testing.

### Verificación
- 491 tests JVM en verde, incluidos el plan del escritorio y las trayectorias con ovillo al costado. Tests instrumentados de escena y render en verde; QA manual en el teléfono dd68c88b de Inicio, Cuidados y escritorio con la rutina animada. Release 2.7.7/42 verificada.

## [2.7.6] — 2026-12-20

El juego de la bola de hilo de Ginger se ve en Inicio, Cuidados y el escritorio; Inicio agrupa sus botones.

### Changed
- **Inicio · tocar la bola ya juega:** tocar la bola de hilo en el salón inicia la aproximación y la rutina reactiva en la habitación, sin abrir el panel de cuidados; el panel sigue disponible desde «Pasar tiempo juntos».
- **Cuidados · Jugar con la rutina reactiva:** la escena de Jugar usa el ovillo y la misma rutina de acecho, salto, persecución y brincos; al terminar completa el cuidado y muestra el resultado.
- **Escritorio · misma rutina desde la nube:** al pulsar el icono de Jugar en la nube de cuidados, la ventana de Ginger se mueve y una ventana overlay dibuja el ovillo con la misma rutina. Con animaciones desactivadas o movimiento reducido se mantiene el cuidado normal.
- **Bola más cerca:** los golpes y brincos tienen trayectorias más cortas para que el ovillo permanezca cerca de Ginger en los tres sitios.
- **Inicio · botones agrupados:** todas las acciones están juntas en un panel y la información de crecimiento, estado, favorito y economía queda debajo.
- **Versión interna:** sustituye a la 2.7.5 (40) en internal testing.

### Verificación
- Tests unitarios del plan del escritorio y de la rutina con trayectorias cortas; suite JVM completa (491 tests) en verde. Tests nuevos de toque de la bola, render, plan y panel agrupado en verde; QA manual en el teléfono dd68c88b de Inicio, Cuidados y escritorio. Release 2.7.6/41 verificada.

## [2.7.5] — 2026-12-20

La bola sigue rodando durante la persecución de Ginger.

### Changed
- **Persecución más fluida:** la bola empieza a salir con el golpe y sigue rodando y botando mientras Ginger corre tras ella; se detiene al final de la carrera.
- **Versión interna:** sustituye a la 2.7.4 (39) en internal testing.

### Verificación
- Test unitario adicional de que la bola sigue rodando durante la persecución; suite JVM completa (487 tests) y render del juego en Bebé y Adulta en verde. Release 2.7.5/40 verificada.

## [2.7.4] — 2026-12-20

Juego de hilo reactivo y aleatorio para Ginger.

### Changed
- **Golpe y persecución:** al aterrizar el salto, la bola sale despedida en ese mismo momento con rodada y un pequeño bote; Ginger la persigue hasta alcanzarla.
- **Brincos aleatorios:** después de cada persecución brinca a un punto aleatorio del salón. Encadena 2 o 3 golpes con trayectorias y saltos distintos.
- **Cierre:** el último golpe devuelve la bola a su hueco para que la decoración no quede desplazada; Ginger se queda en su último aterrizaje aleatorio.
- **Ginger Bebé y Adulta:** la misma rutina felina con sus clips de acecho, salto, aterrizaje y persecución en ambas etapas.

### Verificación
- Tests unitarios del estado aleatorio (semillas, límites, golpe inmediato y retorno de la bola), render del juego en Bebé y Adulta y test de escena del disparo, en verde; suite JVM completa. Release 2.7.4/39 verificada.

## [2.7.3] — 2026-12-20

Correcciones del trepador de Ginger y de la guía de inicio.

### Fixed
- **Trepador 3D de Ginger:** el hueco entre la plataforma media y la casita ahora es transparente y deja ver el salón, sin parche blanco.
- **Inicio:** "Llevar al escritorio" ya no aparece dos veces cuando la guía de primer hogar ofrece esa misma acción; el botón normal se oculta mientras la guía está visible y vuelve al completarla o saltarla.

### Verificación
- Suite JVM completa en verde; tests instrumentados del hueco del trepador y de la acción de escritorio de la guía en verde; QA manual en teléfono con la guía activa (un solo botón) y tras saltarla. Release 2.7.3/38 verificada.

## [2.7.2] — 2026-12-20

Decorar más simple en el hogar y nueva bola de hilo para Ginger.

### Added
- **Modo Decorar directo:** al pulsar "Decorar" se entra en edición sin menú de objetos. Una bandeja muestra los objetos guardados para colocarlos; los objetos de la casa se seleccionan con un toque y se mueven tocando un hueco libre. "Quitar" guarda el objeto seleccionado y "Listo" cierra la edición.
- **Acciones del hogar:** Ambiente, Tesoro y Tienda siguen disponibles desde el panel de edición.
- **Juguete de Ginger:** su juguete pasa a ser una bola de hilo 3D ("Bola de hilo"/"Yarn ball"). Cuando juega con ella hace movimientos felinos: acecha agachada, da dos saltos, aterriza, golpea el ovillo y lo persigue de ida y vuelta.

### Changed
- **Selección y movimiento:** el contorno verde marca el objeto seleccionado y las indicaciones cambian según se vaya a colocar o mover.
- **Nombre del juguete:** "Bola de hilo" sustituye a "Juguete de Ginger" en el hogar y favoritos.

### Verificación
- Suite JVM completa en verde; 6 tests instrumentados nuevos (4 de edición táctil, 1 de render de fases del juego y 1 de disparo de la rutina) y QA manual en teléfono del modo edición, Quitar, bandeja y Listo. Release 2.7.2/37 verificada.

## [2.7.1] — 2026-12-20

Trepador 3D para Ginger.

### Added
- **Trepador 3D de Ginger:** nuevo mueble 3D en su casa con base, casita, tres plataformas y pompón colgante, integrado con el salón.
- **Escalada:** el botón "Trepar" (EN "Climb") lleva a Ginger a acercarse, saltar a la plataforma baja, subir a la media y a la cima, descansar brevemente y saltar de vuelta al suelo.

### Changed
- **Casa de Ginger:** fondo actualizado para integrar el trepador 3D y retirar el trepador pequeño anterior.

### Fixed
- **Copias de seguridad:** un campo `growth` nulo se conserva como nulo al codificar y decodificar la copia.

### Verificación
- Suite JVM completa en verde, test instrumentado de la ruta de Ginger con render real y build debug; release 2.7.1/36 verificada.

## [2.7.0] — 2026-12-20

Evolución de mascotas: las 12 especies pueden empezar como bebés y crecer a Adulto.

### Added
- **Etapas Bebé/Adulto:** packs 2D completos para las 12 mascotas (identidad, 24 poses de cuidados, animación, icono y arte de cutscene bebé/adulto). Corgi y Bloop conservan sus packs propios.
- **Crecimiento:** tarjeta en Inicio con 7 días juntos, vínculo Inseparables (35) y los 5 cuidados básicos; confirmación, cutscene por mascota y persistencia de Adulto. La etapa es solo apariencia y no bloquea actividades.
- **Carrusel y Compañeros:** el carrusel de primera elección reproduce la animación de descanso bebé; Compañeros usa el icono bebé en mascotas nuevas o bloqueadas y el retrato adulto solo cuando ya son Adultas o legadas.

### Changed
- **Flag de crecimiento:** activado por defecto en debug y release.
- **Auto-adopción:** las mascotas base elegidas desde Pals arrancan en Bebé; el `firstSeenAt` de vista previa ya no bloquea el arranque bebé.
- **Compañeros:** el retrato cambia automáticamente al evolucionar; las mascotas Adultas existentes se conservan.

### Verificación
- 28 tests instrumentados de growth/packs + 8 de carrusel/catálogo, unit tests y `compileReleaseKotlin` en verde; QA manual en teléfono con las 12 mascotas, evolución real de Taro y carrusel.

## [2.6.9] — 2026-12-18

Hogar, objetos y aventuras en 3D, nuevo Bloop y mejoras de Yuki.

### Added
- **Hogar y decoración 3D:** fondos COZY por mascota, 24 decoraciones y sets personales de cama, juguete, cuenco e insignia, con fallback vectorial cuando falta arte.
- **Aventuras 3D:** recuerdos de expedición (bosque, noche y Pradera de susurros), retratos de selección y nubes de sueño en 3D.
- **Nuevo Bloop:** look 3D en Home, cuidados, escritorio y nube, con poses propias y preview estático en Home.
- **Cuidados 3D:** fondos, herramientas y poses 3D para las mascotas con arte; se conserva el arte 2D como fallback.

### Changed
- **Yuki:** deshielo térmico más sensible en Home y cuidados.
- **Arte:** limpieza de la sombra blanca de suelo en Patito y Taro.

### Removed
- **Roster:** se retiran Nube-Michi, Jelly y Piru; el roster queda en 12 mascotas. Los backups antiguos filtran sus filas y una selección guardada de una de ellas cae a Corgi. La compra premium de Piru deja de ofrecerse.

### Verificación
- Assets (280 frames), tests de cuidados, suite JVM y compilación de tests instrumentados en verde.

## [2.6.8] — 2026-12-18

Rediseño de Ginger bebé.

### Changed
- **Arte de Ginger:** nueva gatita naranja de ojos turquesa y marca de corazón en Home/escritorio, cuidados, retrato estático e icono; atlas y escala uniforme ajustados.
- **Movimiento y cuidados:** orientación canónica de caminar para girar correctamente; salto/aterrizaje/arrastre en perfil izquierdo; anclajes de herramientas recalculados; mirada de Alimentar pulida.
- **Copy:** «La Gatita del Corazón · Curiosa y cariñosa» / «The Heart-Kissed Kitten · Curious & affectionate», con Inicio y onboarding actualizados en ES/EN.

### Verificación
- Assets (245 frames), tests de cuidados, suite JVM y compilación de tests instrumentados en verde; revisión manual en Home, Pals y Alimentar.

## [2.6.7] — 2026-12-18

Deduplicación de interacciones (opción A).

### Changed
- **Pals:** las mascotas premium se desbloquean directamente desde Compañeros; se retira la pestaña Mascotas de Tienda, que duplicaba el mismo catálogo.
- **Decoración:** Tienda → Hogar queda como catálogo/compra y preview; ya no inicia la colocación. Inicio es el único sitio para colocar objetos.
- **Compañeros:** se retiran el botón de Inicio “Conocer a los demás compañeros” y el de Ajustes “Elegir compañero”; queda la pestaña Compañeros.
- **Álbum de tesoros:** se retira el acceso desde Ajustes; se mantiene en Aventuras.
- Copy de desbloqueo adaptada y tests de Pals, Tienda y Ajustes actualizados.

### Verificación
- Compilación, tests unitarios y de UI actualizados; ver detalle en la PR.

## [2.6.6] — 2026-12-18

Limpieza de pantallas y navegación (PR #44).

### Changed
- Home pasa a ser el único hub de hogar, cuidados y decoración; se retira la pantalla de estado duplicada (`PetDashboardActivity`) y sus accesos desde Pals, Ajustes y notificaciones.
- Las notificaciones de cuidado y la del servicio de escritorio abren Home; las de cuidado llevan la acción sugerida por deep link.
- Eliminadas `PetSelectionActivity`, `StoreActivity`, `CareOverlayController` y el código/tests muertos asociados.
- Decoración: un solo punto de entrada para añadir objetos y diálogo de preview compartido entre Home y la tienda.
- Tests obsoletos retirados y el resto ajustado a la nueva navegación.

### Verificación
- `testDebugUnitTest`, `assembleDebug`, `assembleDebugAndroidTest` y `compileReleaseKotlin` en verde; CI (`build` e `instrumented-core`) en verde en la PR #44.

## [2.6.5] — 2026-12-16 (en preparación)

Correcciones derivadas de las auditorías pre-producción de 2.6.4. Pendiente de build 2.6.5/30, verificación completa y subida a Play.

### Fixed
- **Dependencias/SDK:** `play-services-ads` 25.6.0 (hsdp 2.2.0: evita el posible crash de `HsdpShimActivity` en arranque/restauración y retira el aviso de SDK obsoleto), Billing 9.2.1, WorkManager 2.12.0, Room 2.8.5, AppCompat 1.8.0 y Lifecycle 2.11.1. `core-ktx` se mantiene en 1.18.0 porque 1.20.0 exige compileSdk 37/AGP 9.1.
- **Accesibilidad:** tarjetas de Tienda/Compañeros a fuente 2.0 (estado en su propia línea, botón de acción en una línea con autoSize, descripción hasta 3 líneas); una sola descripción TalkBack por tarjeta y botón con nombre de mascota; vistas táctiles con `performClick` (`CareOverlayController`, `CorgiCareCloudView`, `MokiPreviewView`); test instrumentado `PetCatalogAccessibilityTest`.
- **Rendimiento/batería (Tela):** Home de Tela a 30 fps; overlay de Tela autónomo a 30 fps (60 fps en cuidado, burbuja, tesoro o toque); `TelaWebOverlayController` evita relayouts/geometría/estado redundantes; `PetFramePacingPolicy` con `TELA_CALM_INTERVAL_MS` y tests.
- **Privacidad/copy:** el aviso de copia de progreso indica que no está cifrada; README y notas de Play actualizados; se retira la afirmación no verificada de «retirada instantánea UMP».
- **Docs:** informes de auditoría corregidos (falso positivo de `LogcatAnalyticsTracker`: release usa `NoOp`; `core-ktx` 1.20.0 incompatible con compileSdk 36) y evidencia de optimización de Tela.

### Verificación
- **484/484** unitarios (102 suites), lint 286 avisos / 0 errores / 0 accesibilidad; **suite instrumentada en OnePlus NE2213: 454 tests, 0 fallos, 54 saltados por diseño**, `PetCatalogAccessibilityTest` 2/2; release `2.6.5/30` firmada y verificada (AAB SHA-256 `3e49983a…`; APK `df950bad…`). Evidencia y pendientes en `docs/RELEASE-2.6.5.md`.

## [2.6.4] — 2026-12-16 (en pruebas internas)

Subida a pruebas internas de Google Play el 2026-12-16; pendiente de promoción a producción tras revisar Android Vitals y completar las declaraciones de Play Console. Incluye mejoras de interfaz y las ráfagas lógicas 1, 2 y 3.

### Fixed
- **Ráfaga lógica 2 (robustez y coherencia):**
  - Progreso/nivel: `PetProgress` se cablea como progreso global de cuidado (nivel/XP y estadísticas visibles en Dashboard; interacciones desde Inicio y Dashboard; eventos raros al descubrir tesoros nuevos); se retiran tamaño físico y comportamientos desbloqueables que nunca se aplicaban.
  - Expedición/review: el botín y los momentos de review pendientes sobreviven a pausa/rotación; la reserva de review es atómica (sin dobles lanzamientos), revierte si Play falla y el momento persistido solo se limpia cuando Play confirma el lanzamiento.
  - Tesoros/economía: cadencia corregida (primer tesoro a 3 interacciones/1 min y siguiente a 12/4, sin salto a 24/8); guarda monótona frente a reloj hacia atrás; la copy de economía aclara que las tareas son por compañero (58/día con cada uno); validación de rangos, duplicados y referencias del backup.
  - Overlay: se suprime durante el checkout de Play y se reevalúa al volver; el polling de 4 s sale del hilo principal y se pausa/ralentiza con pantalla apagada, keyguard o app propia; Tela recalcula su viewport al rotar; `PetView` pausa al desacoplarse y los temporizadores de burbuja/tesoro avanzan durante el descanso programado; reglas D2D/cloud excluyen todos los datos de la app.
  - Seguridad/cumplimiento: `setHideOverlayWindows` y `filterTouchesWhenObscured` en pantallas sensibles; activities/receptor debug dejan de estar exportados; IDs de producción de AdMob fuera del repositorio (config local/entorno); ficha de Play de acceso de uso alineada; Data Safety y política actualizadas; job de emulador en CI para instrumentados core.
  - Tests: 483 JVM (102 clases); en dispositivo, 40 instrumentados nuevos, regresiones de overlay/físicas/Tela/almacén/backup/review/cuidados/tienda y **suite completa 452/452 OK**. Los builds instrumentados omiten el formulario UMP (el release lo mantiene) para que los tests de UI no dependan de geografía/red; el test de scroll del álbum espera a que el flotado del ScrollView se estabilice.
- **Ráfaga lógica 1:** backup sin rollback de recompensas (fusión monótona + export acotado + decoración inicial/expedición recreada + import/export en IO con tope de 2 MB + restauración no cancelable y coordinada); saldo/`coinGain` desde el monedero global; compras con watchdog sin fallo falso, `PENDING`/ack/consume persistidos y reintentados, reconciliación sin revocar en vacío, compra con monedas preservada y fallback de mascota seleccionada revocada; recordatorios con opt-in explícito y migración, snooze real de 2 h, planificador con tope/cooldown/horas silenciosas, oferta en Dashboard y `petId` en la notificación; banner destruido y App Open descartado al revocar consentimiento; selección cambia overlay en vez de apagarlo, `Elegir compañero` sin exigir overlay y `pet_enabled` explícito/migrado/reconciliado; expedición reflejada en Dashboard/álbum/worker y `lastMedicineAt` congelado en inactividad; `firstSeenAt` inicializado.
- Contraste y modo oscuro (WCAG AA): nuevos tokens `on_brand`, `on_golden`, `price_text` y `coral_text`; botones primarios y dorados, precios, guía de primera vez, etiquetas de Ajustes y estados de permisos legibles en claro y oscuro. Test `UiColorContrastTest`.
- Barras de estado y navegación claras/oscuras según el tema en Inicio, Ajustes, panel y álbum.
- Copy: descripciones de mascotas separadas con «·»; plurales reales en economía y copia de seguridad; diálogo de nombre con «Cambiar»; guía «Seguir sin guía»; hint de onboarding sin contradicción sobre el nombre; español neutro (sin «vuestra/vuestro») para es-419.
- Tienda: pestañas con padding compacto (las cuatro caben en tamaño normal) y precios legibles; estado de permisos con colores accesibles.

### Changed
- **Ráfaga lógica 2:** tests nuevos de progreso, eventos/review, cadencia de tesoros, guarda de reloj, copy de economía, validación de backup, supresión de billing, polling, reglas D2D, físicas y Tela; CI incorpora job de emulador con los instrumentados core. Verificado en OnePlus NE2213: unitarios, lint, tests nuevos/regresivos y suite completa; build 2.6.4/29 firmada, verificada y subida a pruebas internas el 2026-12-16.
- **Ráfaga lógica 1:** tests actualizados (`SettingsOptionalPermissionsTest`, `SelectedPetStoreTest`, `CareSceneRepositoryTest`, `PetDashboardEnvironmentTest`, `CosmeticsPurchaseKeepsSelectedPetTest`) y nuevos tests de backup, entitlements, expedición, selección, recordatorios y billing. Verificación local: **450 tests JVM** y **70 instrumentados** en la pasada final, todos en verde; `lintDebug` sin errores.
- Compañeros: la tarjeta de la mascota seleccionada mantiene el borde destacado y el estado «Seleccionado», pero ya no muestra un botón de acción que parecía pulsable y no hacía nada; el resto de tarjetas conservan «Elegir»/«Desbloquear». Test `SelectedPetStateTest`.
- Iconos: se retira el emoji de los controles y precios (Ajustes, nivel de progreso, saldo y precios de Tienda/Cosméticos/Paquetes) y se sustituye por el icono vectorial `ic_coin`; la bandeja de cuidados ya usaba ilustraciones propias de la escena y se mantiene. El emoji queda reservado para contenido expresivo (burbujas, avisos, recompensas y tesoros).
- Tokens de UI: `dimens.xml` (espaciado, objetivo táctil, altura de botón, barra superior, radio de tarjeta) y estilo `PixelPalsSectionTitle`; adoptados en Ajustes, Inicio, `HomeUi` y la barra superior de Ajustes.
- App Open: solo puede abrirse en el primer primer plano de cada proceso (arranque en frío); volver desde segundo plano ya no reabre la ventana. Nuevo `AppOpenColdStartGate` con test unitario.
- Capturas automatizadas claro/oscuro: `AppJourneyRenderingReviewTest#captureSettingsHomeAndStoreInLightAndDark` genera Ajustes, Inicio y Tienda en claro y oscuro (salida en `cache/app-journey-review-theme`).
- Ajustes: una sola pantalla con barra superior (flecha + «Ajustes») y scroll único; secciones «Compañero», «Cuidados», «Escritorio y permisos», «Datos y privacidad» e «Idioma»; nombre, switches y rutina integrados en el scroll; «Opciones de privacidad» movidas desde la Tienda. Se elimina la cabecera fija y la UI heredada.
- Tienda: saldo compacto con «¿Cómo gano monedas?» desplegable; botón «Desbloquear» único (sin repetir precio); pestañas «Mascotas / Extras / Monedas / Hogar» que caben en 1.0 y 1.3; «Opciones de privacidad» fuera de la cabecera.
- Inicio: botón «Ajustes» en la cabecera; CTA principal «Pasar tiempo juntos» junto a la escena; economía en una línea compacta; acciones secundarias debajo; «Cambiar nombre» sin fila duplicada.
- Tests: `PetCatalogLocalePresentationTest` actualizado al separador «·»; verificados en dispositivo Ajustes/permisos, selector de idioma, catálogo localizado, tienda premium, visibilidad/introducción de Inicio, navegación raíz y diálogo de nombre.

## [2.6.3] — 2026-12-16 (en pruebas internas)

Subida a la pista de pruebas internas de Google Play el 2026-12-16; pendiente de promoción a producción. Incluye todo lo de 2.6.2 (que no llegó a publicarse en Play) más las mejoras de memoria y verificación de release.

### Changed
- Memoria (requisitos de Google Play, feb 2027): Inicio libera los atlas de la mascota al pasar a segundo plano y los recarga al volver, con protección frente a cargas tardías; el preview del carrusel mantiene su liberación al reciclar. Test instrumentado `HomeSceneReleaseTest`; política y mediciones en `docs/MEMORY-BITMAPS.md`.
- Memoria del overlay: al ocultarse y en `onTrimMemory(UI_HIDDEN)` se vacían las caches de frames/atlas/máscaras de mordida sin reciclar los bitmaps activos; `OverlayCacheTrimTest`. Tela confirmada como vista Canvas propia (sin WebView) y cubierta en `HomeSceneReleaseTest` (3/3).
- Verificación de release: `tools/release/verify_release.py` comprueba versión, firma JAR, certificado de upload, DEX, mapping R8 y manifiesto AAB/APK; CI valida versión, tests/lint de debug y release, compila `androidTest`, construye AAB/APK release con R8 y verifica los artefactos. README en `tools/release/README.md`.
- Documentación de memoria: requisitos de Play, mapa de dueños de bitmaps, política de Inicio/overlay, mediciones de Corgi/Tela/Lumi/Taro/Ginger y guía de Android Vitals en `docs/MEMORY-BITMAPS.md`.

### Added
- Notas de Play actualizadas para 2.6.3 en `play-store/release-notes/`.

## [2.6.2] — 2026-12-15 (sin publicar; incluida en 2.6.3)

### Added
- En el primer inicio, un carrusel a pantalla completa permite elegir entre las siete mascotas base. Corgi aparece primero y cada mascota muestra su animación de reposo. Tras la adopción se pregunta si quieres cambiar el nombre.
- Exportar/importar progreso ganado en JSON vía selector del sistema, con validación, checksum y confirmación antes de sobrescribir. El formato v2 excluye monedas, derechos de Play, mascotas/cosméticos comprados con monedas y decoración del hogar; incluye estado de tesoros, progreso XP, nombre y cosméticos equipados validados. Las copias v1 se leen ignorando sus campos monetarios y sin volver a pagar hitos de tesoros.
- Economía transparente en Hogar y tienda: monedas de cuidado al día (58) y cuánto falta, en monedas y días de cuidado, para la siguiente mascota. Sin cambiar precios ni recompensas.

### Fixed
- Consentimiento UMP: se solicita actualización en cada arranque (aunque haya consentimiento cacheado) y los anuncios esperan a ese refresco; la autoinicialización de AdMob queda desactivada y el SDK se inicializa solo tras `canRequestAds()`.
- Overlay: la ventana táctil se ajusta al sprite (con margen de animación) y todo su rectángulo responde a la mascota, eliminando el margen transparente que bloqueaba toques; cosméticos y burbujas se adaptan al tamaño de la ventana.
- Tienda: aviso de que los packs de monedas son consumibles ligados al dispositivo y no se restauran con «Restaurar compras».
- Compras: verificación local de la firma RSA (PKCS#1 v1.5) de los recibos de Google Play antes de acreditar o restaurar derechos; si falta la clave pública (`pixelpals.play.publicKey` / `PIXELPALS_PLAY_PUBLIC_KEY`), la tienda falla cerrada. Mitigación parcial sin backend: no cubre reembolsos ni dispositivos comprometidos; configuración y riesgo residual en README. Tests: `PurchaseSignatureVerifierTest`.
- El carrusel no se muestra si ya hay progreso. Se corrigen la selección en idiomas de derecha a izquierda y la presentación en horizontal, con TalkBack y con movimiento reducido.
- Tienda (layout): el ViewPager desbordaba su contenedor y ocultaba el aviso de consumibles tras el banner; la cabecera queda fija y el paginador ocupa el espacio disponible. Verificado en dispositivo.
- Tests instrumentados: actualizadas las llamadas de `CorgiCareCloudTest` a la firma actual de `CorgiCareCloudView` para que la suite compile; `TreasureAlbumUiTest` espera ahora a que el scroll se asiente antes de pulsar «Abrir nuestros tesoros» (en dispositivo, Espresso perdía el toque inyectado tras los gestos). Ambos verificados en dispositivo.

## [2.6.1] — 2026-12-15

### Fixed
- La nube de cuidados del overlay vuelve en la release ordinaria: tocar la mascota sobre otras apps muestra de nuevo alimentar, jugar, acariciar, limpiar, descansar y medicina, con sus animaciones de cuidado (comer, jugar con la pelota, bañarse…) tal cual, sin optimizar. Las escenas animadas y sus assets van siempre incluidos en release, sin depender de ningún flag de compilación; el cuidado funcional de Hogar queda como red de seguridad si un asset faltara. La medicina se ve atenuada cuando no está disponible y al tocarla explica por qué, como en Hogar. Regresión de la 2.6.0, compilada sin el flag de escenas.

## [2.6.0] — 2026-12-14 (sin publicar)

### Fixed
- QA exhaustiva 2.6.0 en dispositivo: banner de tienda ya usa la unidad real en release (antes heredaba la de prueba), App Open no se carga ni se muestra hasta resolver el consentimiento UMP, «Abrir permisos» del overlay lleva a la ficha de PixelPals, medicina explica por qué no está disponible, desbloquear sin monedas dice cuánto falta, la expedición muestra su botín (tesoro/monedas/vínculo/decoración), la oferta de recordatorios también aparece tras cuidar en Hogar, textos de vínculo/etapa/meta unificados, «Inicia a Corgi» corregido, modo noche básico con tokens, overlay oculto dentro de la propia app, y verdad comercial en tienda («mejor valor» en el pack correcto, sin «+5 % extra» no concedido, fichas «contiene anuncios»).
- Home care no longer depends on optional care-scene assets: if animated poses are unavailable in a normal release build, care falls back to functional automatic care instead of an assets error with disabled actions.
- In-app review prompt could never trigger for users who never renamed their pet; eligibility now uses real moments of value (care completed, memory unlocked, bond milestones, home decorated) after at least 3 sessions on 2 days, with a 90-day cooldown and at most 2 attempts. No incentives, no pre-question, never after errors, purchases or ads.

### Changed
- Care reminders are now opt-in: off by default on new installs, offered after caring for your pet, at most 1 per day, independent of the overlay and with guilt-free copy (ES/EN). Users who already granted the permission keep them.
- Prepared 13+ compliance alignment: Data Safety review for AdMob/UMP/Billing/In-App Review, privacy policy ES/EN, store listings and README.
- Added minimal Android CI for unit tests, lint and debug assembly.
- Hardened `.gitignore` for signing material and local secrets.

## [1.9.0] — 2026-08-12

### Added
- Controles persistentes para detener, ocultar y mostrar la mascota.
- Persistencia explícita del estado activo de la mascota.
- Pruebas de detección de foreground y persistencia del estado.

### Fixed
- La mascota ya no se inicia automáticamente al volver a abrir PixelPals.
- La mascota se detiene al quitar PixelPals de recientes y no se reinicia sola.
- El modo "Solo en el escritorio" conserva el último foreground conocido y oculta el overlay si el estado es desconocido.

## [Backlog]

### Planned
- Migración de marca a PixelPals (strings, theme, README)
- Eliminación de doble fuente de verdad del tesoro (PetProgress → Room)
- Atomicidad en PixelPalsRepository (`db.withTransaction`)
- Fix bug timezone en `getMemories`
- Cache de screen metrics en PetView
- Polling de foreground a 15 s
- Modularización Gradle (`:core`, `:data`, `:feature`)
- Hilt para inyección de dependencias
- Split de PixelPalsRepository en sub-repos
- Nuevo modelo de accesorios (slot + PetModifier)
- Catálogo de 18 accesorios (5 migrados + 13 nuevos)
- Tienda nueva con TabLayout (Monedas / Accesorios / Packs)
- IAPs one-time (coins_small, coins_medium, coins_large, coins_mega, 3 packs premium)
- Gadgets funcionales (alas celestiales, alas demoníacas, jetpack para Patito)

## [1.4.0] — 2026-08-03

### Changed
- `versionCode` 7. Stores listing.

## [1.0.0..1.3.x]

Releases incrementales no documentadas. Ver `app/build.gradle.kts` para los códigos históricos.
