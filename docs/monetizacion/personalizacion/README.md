# PixelPals · Fase 0 de personalización

> La [fase 1 de tintes y auras](fase-1/README.md) incluye los cambios posteriores a esta auditoría y las capturas de las 12 mascotas en el OnePlus.
> Consulta también el [resultado de la integración de objetos, tienda y anuncios](tienda/README.md). El inventario y la matriz enlazados abajo reflejan la situación al inicio de la auditoría.

**Revisión de la rama `feat/tienda` en `1eba44b1`, [2.7.31 (66)](../../../app/build.gradle.kts#L36).** Auditoría del proyecto Android. Se conservan las compras, precios, anuncios y funcionamiento de la aplicación.

[Inventario con identificadores y precios](catalogo.csv) · [96 casos por mascota y superficie](matriz.csv) · [143 escenarios económicos](economia.csv)

## Decisión recomendada

**Empezar por combinar mejor lo que ya hay.** Separar tinte y aura permitiría pasar de 24 a 80 configuraciones por mascota y etapa en cada superficie. Se aprovecharían los dibujos actuales de ambas edades. Mantendría el tinte general en pausa con ropa y permitiría elegir un aura independiente. El siguiente producto que probaría sería una reacción breve al tocar o soltar, adaptada a cada especie.

La primera decisión económica es mantener precios y cupos mientras se mide el uso real. Las seis monedas de publicidad pueden adelantar una compra cuando falta poco. Para quien usa el escritorio o cuida varias mascotas, la posibilidad de experimentar con un aspecto distinto tiene más potencial que otro pago pequeño. Es una hipótesis para probar.

### Hallazgos que afectan a las siguientes fases

| Prioridad | Evidencia y consecuencia | Criterio de salida |
|---|---|---|
| Alta | Al comprar un tinte con look y aura se sustituye el aura por un tinte en pausa. Hay aviso de pausa. El resultado visible puede ser la pérdida del único efecto que se veía. | Mostrar en la confirmación cómo se verá en uso. Conservar el aura al guardar un tinte y el tinte al cambiar de aura. |
| Alta | La selección de look se resuelve por especie y un indicador sí/no. La primera coincidencia gana. Un segundo producto de la misma especie podría comprar, probar o cargar el recurso equivocado. | Resolver por identificador de producto en tienda, probador, pase, equipamiento, evolución, Inicio y escritorio. |
| Alta | Nueve mascotas carecen del selector de objeto de escritorio. Las otras tres admiten una visita corta. | Etiquetar superficie y especie en la ficha. Probar las nueve rutas pendientes antes de ofrecerles esa prestación. |
| Alta para monetización | El registro de eventos interno de release se descarta. El cálculo histórico del catálogo incluye los doce flotantes retirados. | Medir el uso de ofertas y el gasto neto de monedas con datos agregados antes de introducir una nueva divisa o cupo. |
| Media | Los efectos animados cambian el ritmo de dibujo en reposo. El tamaño de la mascota y el formato de la ilustración varían mucho. | Probar contacto, visibilidad, cierres de caché, movimiento reducido y reposo con las cuatro variantes de cada mascota. |

## 1. Qué puede comprar una persona hoy

| Familia | Productos comprables | Precio en monedas | Total | Alcance de la propiedad |
|---|---:|---:|---:|---|
| Tintes | 8 | 40 | 320 | Compartidos entre mascotas, selección por especie. |
| Auras | 7 | 60 u 80 | 480 | Compartidas, compatibles con el look. |
| Looks | 12 | 200 o 250 | 2.900 | Uno por especie. Una compra incluye las dos etapas. |
| Hogar | 17 | 30–100 | 1.070 | Inventario compartido. Posición independiente por mascota. |
| **Personalización** | **44** | | **4.770** | Se cuenta cada producto una vez. |
| Desbloqueo de mascotas | 7 | 350–600 | 3.300 | Acceso al compañero, separado del vestuario. |
| **Total si se usa la vía de monedas** | **51** | | **8.070** | Partida sin adquisiciones previas. |

En Extras se puede ofrecer **un look y quince cosméticos** para la mascota seleccionada. No se navegan los doce looks a la vez. Las quince compras compartidas suman 800 monedas. Para una sola mascota ya disponible, completar Extras cuesta 1.000 o 1.050 y añadir todo Hogar cuesta otras 1.070. Cada especie adicional ya desbloqueada añade 200 o 250 una vez comprados los artículos comunes.

- **Doce flotantes retirados**, entre ellos la corona y la varita. El JSON conserva sus precios históricos, que suman 1.040. Se preserva el uso previo en la colección de artículos propios y se rechazan nuevas compras. El [plan de la versión 2.7.29](../PLAN-RECOMPENSAS.md) usaba 9.110. La [calculadora actual](../calculadora.html) descuenta los 1.040 y usa 8.070.
- **Hogar tiene 24 artículos** de seis familias. Incluye de partida cojín, pelota, cuenco y expositor de roble. Las expediciones dan flores silvestres, setas y cama lunar. Quedan 17 con precio. La habitación admite 15 posiciones en una cuadrícula de 5 × 3. El mobiliario característico y los tres ambientes de fondo se cuentan aparte.
- **Las cinco mascotas sin coste de desbloqueo** son Corgi, Ginger, Moki, Patito y Bloop. Las demás tienen el precio indicado en la matriz. Los packs acreditan 100, 350, 1.000 y 2.625 monedas. Giga ya incorpora 125 de bonificación sobre 2.500. Los importes en dinero dependen de la oferta de Play.

Fuentes de catálogo y compra. [ES](../../../app/src/main/assets/cosmetics_catalog.json) · [EN](../../../app/src/main/assets/cosmetics_catalog_en.json) · [Retirada](../../../app/src/main/java/com/pixelpals/app/data/catalog/CosmeticEffect.kt#L108) · [Filtros](../../../app/src/main/java/com/pixelpals/app/feature/store/ExtraFilters.kt#L39) · [Looks](../../../app/src/main/java/com/pixelpals/app/core/visuals/PetLook.kt#L31) · [Corgi](../../../app/src/main/java/com/pixelpals/app/core/visuals/CorgiExplorer.kt#L25) · [Hogar](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeModels.kt#L31) · [Cuadrícula](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeModels.kt#L86) · [Inventario y colocación](../../../app/src/main/java/com/pixelpals/app/feature/home/CompanionRepository.kt#L109) · [Desbloqueos](../../../app/src/main/java/com/pixelpals/app/data/repository/PixelPalsRepository.kt#L125) · [Packs](../../../app/src/main/java/com/pixelpals/app/data/catalog/MonetizationCatalog.kt#L24).

## 2. Cobertura de las doce mascotas

Las columnas B/A indican bebé y adulto. El factor de crecimiento se aplica antes de otros ajustes de cámara y especie, con adulto = 1. Los KiB corresponden a los archivos WebP del look de esa etapa, redondeados. Excluyen los manifiestos y los dos archivos independientes de evolución de Corgi. No miden RAM. Cada fila tiene recursos base y de vestuario de ambas etapas para Inicio y escritorio. La columna de visita se refiere solo al objeto de inventario que se puede elegir para el escritorio.

| Mascota | Acceso | Look y monedas | Factor bebé | KiB B/A | Interacción propia en Inicio | Visita B/A | Primera reacción propuesta en ambas superficies |
|---|---:|---|---:|---:|---|---|---|
| Corgi | Libre | Explorador · 200 | 0,73 | 1481 / 1313 | Busca y ofrece el hueso | Sí / Sí | Dos huellas al aterrizar, dejando libre el hocico. |
| Ginger | Libre | Coquette · 200 | 0,70 | 1006 / 984 | Trepador | Sí / Sí | Pétalos al acariciarla, fuera del lazo y la cola. |
| Lumi | 600 | Guardián Astral · 250 | 0,76 | 996 / 1013 | Árbol luminoso | Sí / Sí | Destello breve junto al orbe que respeta la estrella atrapable. |
| Moki | Libre | Ninja de Bambú · 250 | 0,72 | 667 / 608 | Terrario | — | Hojas al reaparecer, sin revelar el camuflaje ni cubrir la lengua. |
| Taro | 450 | Jardinero · 250 | 0,74 | 1041 / 1170 | Brote y juego con molinillo | — | Semillas al asomar del caparazón, sin mover el sombrero. |
| Patito | Libre | Marinero · 250 | 0,78 | 478 / 501 | Estanque | — | Ondas al posarse, desactivadas durante el vuelo. |
| Bloop | Libre | Ilusionista · 250 | 0,55 | 286 / 341 | Farol | — | Burbujas al aparecer que sigan la opacidad. |
| Ángel (Querubín) | 400 | Mensajero Celestial · 250 | 0,73 | 396 / 454 | Arpa | — | Una pluma al soltarlo, separada del halo y las alas. |
| Diablillo | 350 | Pirata de Brasas · 250 | 0,72 | 292 / 358 | Caja de sorpresas | — | Chispas cortas al cambiar de dirección, fuera de cuernos y cola. |
| Yuki | 500 | Aviador Polar · 250 | 0,74 | 390 / 376 | Trineo | — | Nieve al frenar, solo durante el deslizamiento final. |
| Menta | 450 | Princesa del Rocío · 250 | 0,76 | 283 / 327 | Piedra | — | Gotas al estirarse, con brillo suave durante el gesto. |
| Tela | 550 | Costurera · 250 | 0,61 | 580 / 578 | Telar y red | — | Pulso de seda al soltarla, siguiendo el hilo en vez del suelo. |

**Diferencias que importan al vender un objeto**

1. En Inicio la decoración se coloca por mascota. El objeto permanente de especie es independiente del inventario de pago. El juguete base `ball` puede representar otro objeto según la especie. El juego de cuidados admite además ovillo y estrella para Corgi y Ginger, y molinillo para Taro. Comprar otra decoración no garantiza que sustituya al objeto de cuidados. [Presentación](../../../app/src/main/java/com/pixelpals/app/feature/home/DecorationPresentation.kt#L9) · [Selección de cuidados](../../../app/src/main/java/com/pixelpals/app/feature/home/CareDecorationSelection.kt#L7) · [Mobiliario fijo](../../../app/src/main/java/com/pixelpals/app/feature/home/SignatureVisit.kt#L10) · [Molinillo](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt#L1331).
2. En escritorio se elige **un solo objeto propio** entre 20 elegibles, de los que 14 se venden. Se excluyen los cuatro expositores. La visita ocurre dentro de la ventana existente y dura parte de una rutina. La interfaz y la creación de esa rutina están limitadas a Corgi, Ginger y Lumi. Las otras nueve conservan sus animaciones y cuidados. [Selector](../../../app/src/main/java/com/pixelpals/app/feature/home/LivingHomeFragment.kt#L1158) · [Visibilidad](../../../app/src/main/java/com/pixelpals/app/feature/home/LivingHomeFragment.kt#L1185) · [Especies admitidas](../../../app/src/main/java/com/pixelpals/app/feature/home/CompanionBond.kt#L30) · [Rutina](../../../app/src/main/java/com/pixelpals/app/PetView.kt#L167) · [Visita](../../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/DesktopDiscovery.kt#L33).
3. El criterio de guardado admite cualquier objeto con acción antes de consultar la restricción de escritorio. Un futuro acceso directo desde tienda podría guardar una elección que el escritorio no muestra. Conviene centralizar la capacidad por especie y superficie, sin extender indiscriminadamente `CompanionBond.supports`, que también rige otras conductas. [Guardado](../../../app/src/main/java/com/pixelpals/app/feature/home/CompanionRepository.kt#L123).
4. Hay una diferencia de nombre para la misma especie. En español se muestra [Querubín](../../../app/src/main/res/values-es/strings.xml#L343) y el producto se llama [Ángel Mensajero Celestial](../../../app/src/main/res/values-es/strings_outfits.xml#L2). El identificador es `angel`. Antes de ampliar las colecciones conviene unificar la denominación visible.

La [matriz](matriz.csv) desglosa las 12 × 2 etapas × 2 superficies × 2 apariencias. Los recuentos de poses corresponden a la fuente principal de movimiento base, sin sumar clips adicionales. Un archivo de atlas puede contener muchas poses. La matriz repite los bytes de una misma etapa en cada superficie para facilitar el filtrado. Sumarlos por superficie duplicaría el tamaño del paquete. [Escalas](../../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt#L13) · [Recursos de bebé](../../../app/src/main/java/com/pixelpals/app/core/stage/BabyPackGuard.kt#L22) · [Fotogramas separados](../../../app/src/main/java/com/pixelpals/app/core/visuals/FlightFrames.kt#L17).

## 3. Economía y publicidad voluntaria

### Qué se acredita

| Origen | Regla local | Implicación |
|---|---|---|
| Tareas diarias | Visita 8, comida 14, juego 14, aseo 12, descanso 10. Medicina 0. Cada tarea paga una vez al día por mascota. | Hasta 58 por mascota en tareas. Todas alimentan el mismo monedero. Cambiar de etapa o superficie no duplica el día. |
| Tesoros | 10 por hallazgo, incluidas repeticiones. Hitos de 5, 10, 15 y 19 distintos suman 25, 50, 75 y 150 adicionales. | Otros 300 en hitos a lo largo de la colección. Hay rutas de vínculo, actividad y expedición. |
| Escritorio | Hito regular cada cuatro minutos activos contabilizados por mascota. Puede haber un primer hallazgo al minuto si aún no hay tesoros. | En 60 minutos activos computados caben 15 hitos regulares, 150 monedas. El tiempo de reloj con el teléfono conectado puede diferir. El sueño programado y los cuidados tienen retornos anticipados. |
| Expediciones | Una a la vez. Pradera 5 min, bosque 15 min y sendero de estrellas 30 min. Cada viaje terminado con éxito entrega un tesoro, también al repetir el destino. | El viaje breve ya aporta 10. La mascota que viaja deja de generar actividad normal durante el viaje. |
| Anuncio de monedas | +6 una vez al día por instalación. | Con una mascota y cinco tareas suma un 10,3 % adicional. Con cinco mascotas suma un 2,1 %. |
| Anuncio de experiencia | Un look 30 min **o** aurora 60 min, en un cupo diario compartido. El mismo look espera siete días. La mascota debe estar disponible y el look pendiente de compra. | Look temporal en Inicio y escritorio. La aurora es iluminación ambiental de Inicio, fuera del modo edición. Es independiente de las siete auras equipables. |
| Invitación | +10 una vez por instalación al seleccionar una aplicación de destino en el selector de Android. | Se conoce la elección de destino. El envío y la instalación del invitado quedan sin verificar. |

Los dos cupos de anuncios tienen una pausa de diez minutos entre premios y dependen de la configuración, consentimiento y disponibilidad. La entrega se activa al recibir la señal de recompensa. La reserva, confirmación y liquidación permiten recuperar pendientes y evitar cobros dobles. Comprar durante el pase conserva la selección. Los fragmentos y el tercer anuncio diario siguen siendo propuestas.

Fuentes de ingreso. [Tareas](../../../app/src/main/java/com/pixelpals/app/data/repository/PixelPalsRepository.kt#L827) · [Medicina y expedición](../../../app/src/main/java/com/pixelpals/app/data/repository/PixelPalsRepository.kt#L296) · [Actividad de escritorio](../../../app/src/main/java/com/pixelpals/app/PetView.kt#L1494) · [Hitos de actividad](../../../app/src/main/java/com/pixelpals/app/data/repository/PixelPalsRepository.kt#L1323) · [Importe de tesoro](../../../app/src/main/java/com/pixelpals/app/data/repository/PixelPalsRepository.kt#L1390) · [Intervalos](../../../app/src/main/java/com/pixelpals/app/data/repository/PixelPalsRepository.kt#L1453) · [Medallas](../../../app/src/main/java/com/pixelpals/app/feature/treasure/TreasureModels.kt#L38) · [Viajes](../../../app/src/main/java/com/pixelpals/app/feature/home/CompanionRepository.kt#L204) · [Duración](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeModels.kt#L70).

Fuentes de recompensa. [Reglas](../../../app/src/main/java/com/pixelpals/app/feature/rewards/RewardPolicy.kt#L7) · [Estado y liquidación](../../../app/src/main/java/com/pixelpals/app/feature/rewards/RewardLedger.kt#L30) · [Anuncios](../../../app/src/main/java/com/pixelpals/app/feature/rewards/RewardAds.kt#L58) · [Señal de premio](../../../app/src/main/java/com/pixelpals/app/feature/rewards/RewardAds.kt#L189) · [Invitación](../../../app/src/main/java/com/pixelpals/app/feature/rewards/InviteReceiver.kt#L16) · [Caducidad del pase](../../../app/src/main/java/com/pixelpals/app/feature/rewards/RewardCenter.kt#L132) · [Aurora](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeAmbience.kt#L51).

### Cuándo ayuda el anuncio

Cálculo desde saldo cero. Cada celda muestra **días sin anuncio / días con un anuncio de seis monedas cada día**. Se excluyen packs, invitación, expediciones y tesoros salvo los minutos activos indicados. Se supone acceso a la mascota objetivo. Cada columna se calcula por separado.

| Actividad diaria | Base | Tinte 40 | Aura 60 | Look 200 | Look 250 |
|---|---:|---:|---:|---:|---:|
| Solo visita | 8 | 5 / 3 | 8 / 5 | 25 / 15 | 32 / 18 |
| Visita y comida | 22 | 2 / 2 | 3 / 3 | 10 / 8 | 12 / 9 |
| Cinco tareas de una mascota | 58 | 1 / 1 | **2 / 1** | 4 / 4 | **5 / 4** |
| Las mismas tareas y 20 min activos de escritorio | 108 | 1 / 1 | 1 / 1 | 2 / 2 | 3 / 3 |
| Cinco tareas de tres mascotas | 174 | 1 / 1 | 1 / 1 | 2 / 2 | 2 / 2 |
| Cinco tareas de cinco mascotas | 290 | 1 / 1 | 1 / 1 | 1 / 1 | 1 / 1 |

La [tabla de escenarios](economia.csv) usa 11 perfiles y 13 objetivos. Divide el precio por los ingresos diarios y redondea hacia arriba. Para la actividad se toman bloques completos de cuatro minutos y se excluye el primer hallazgo excepcional. El perfil de solo anuncio deja vacíos los días sin ingreso. Si el usuario únicamente cobrase seis monedas diarias tardaría 34 o 42 días en reunir 200 o 250. Los días iguales pueden incluir ahorro de tiempo dentro del día o saldo sobrante.

**Comprar todo desde cero.** Simulación diferenciada para contemplar que inicialmente hay cinco mascotas libres. Se completan las cinco tareas de hasta N mascotas disponibles, se desbloquean las restantes de menor a mayor precio al final del día y se conserva todo el sobrante. Las nuevas pueden producir desde el día siguiente. Después se reúnen las 4.770 de personalización. Sin premios variables, invitación ni compras reales.

| Máximo de mascotas atendidas al día | Días para desbloquear las siete, sin / con anuncio | Días acumulados para los 51 productos, sin / con anuncio |
|---|---:|---:|
| 1 | 57 / 52 | 140 / 127 |
| 3 | 19 / 19 | 47 / 45 |
| 5 | 12 / 12 | 28 / 28 |
| Hasta 12 según se desbloquean | 8 / 8 | 15 / 15 |

Estos plazos miden posibilidades del sistema. El último exige hasta 60 tareas diarias y no representa un promedio observado. Los premios variables pueden acelerar el recorrido y los días sin actividad lo alargan.

### Decisiones para monetizar sin agotar el catálogo

- **Conservar las seis monedas.** Cuando el saldo es 58 y el aura cuesta 60, el usuario puede comprarla hoy y guardar cuatro. Ese es un ejemplo claro para usar el [aviso de saldo insuficiente existente](../../../app/src/main/java/com/pixelpals/app/feature/store/RewardPanel.kt#L116). Mantener la confirmación final y el regreso al artículo.
- **Probar el valor de una experiencia.** Un piloto de reacción al toque podría ofrecerse durante 30 minutos como alternativa en el cupo de experiencia. Mantener el probador gratuito. La compra permanente con monedas debe estar visible y el usuario debe saber qué se conserva al expirar. El ejemplo de precio para probar es 60, a la altura de un aura básica. El alcance compartido o por especie debe constar antes de confirmar.
- **Aplazar los fragmentos.** Con un fragmento por anuncio y un canje a cinco, un tinte de 40 rendiría el equivalente a 8 monedas por anuncio. Un look de 250 a cincuenta rendiría 5. Con un intento diario ese look tardaría 50 días frente a los 4–5 días de cinco tareas. Los canjes fijos de 5, 10, 20, 35 o 50 necesitan comparación con el avance orgánico y con la pérdida de ventas de packs.
- **Medir antes de aumentar la frecuencia.** Comparar la oferta actual y el nuevo pase con el mismo límite diario. Separar elegibilidad, oferta vista, elección, impresión, premio concedido, uso en ambas superficies, compra posterior y permanencia del artículo a siete días. Seguir también saldo, monedas creadas por origen, monedas gastadas, retención y compras de packs. Evitar ofertas sobre el lanzador, durante cuidados y en la bienvenida.
- **Ingreso real pendiente.** El [proveedor interno](../../../app/src/main/java/com/pixelpals/app/core/services/AppServices.kt#L95) usa Logcat en debug y un [registrador vacío](../../../app/src/main/java/com/pixelpals/app/core/analytics/LogcatAnalyticsTracker.kt#L12) en release. Los eventos de carga, impresión y entrega de ese canal no dan una serie de producción. Esto no determina qué mide AdMob por su cuenta. Para estimar el efecto neto hacen falta impresiones e ingresos por unidad, usuarios activos elegibles y ventas netas comparables. Calcular por país y unidad `impresiones × eCPM / 1.000` y contrastar el cambio con el de packs. No se consultaron cuentas ni se estimaron euros sin datos.

## 4. Qué ampliar primero y qué exige trabajo de arte

### Caso de compra que debe cubrir la fase 1

1. Equipar Corgi Explorador y Aura Estelar. En la lista de Extras, abrir la confirmación de Tono Rosa.
2. La [ficha](../../../app/src/main/java/com/pixelpals/app/feature/store/CosmeticCatalogAdapter.kt#L190) y la [confirmación](../../../app/src/main/java/com/pixelpals/app/feature/store/CosmeticsTabFragment.kt#L328) avisan de que el tinte se pausará. El probador activa [un modo especial](../../../app/src/main/java/com/pixelpals/app/feature/home/CompanionPreview.kt#L13) que puede mostrar el tinte aun cuando el dibujo normal lo omite.
3. Al confirmar, [la compra equipa el artículo](../../../app/src/main/java/com/pixelpals/app/feature/store/StoreUiState.kt#L339) y [sobrescribe el único identificador](../../../app/src/main/java/com/pixelpals/app/data/repository/PixelPalsRepository.kt#L151) de cosmético de Corgi. En [Inicio](../../../app/src/main/java/com/pixelpals/app/feature/home/LivingHomeFragment.kt#L901) y [escritorio](../../../app/src/main/java/com/pixelpals/app/PetView.kt#L1411), con look solo pasa el aura. El resultado deducido del código es Explorador sin efecto visible. Se conserva la propiedad del aura y el tinte aparece al quitar el look. La secuencia queda pendiente de reproducción visual en dispositivo.

Hoy existen **16 opciones sin ropa** (ninguna, ocho tintes o siete auras) y **8 con ropa** (ninguna o siete auras). Son 24 estados nominales de apariencia por mascota, etapa y superficie, o 1.152 en la matriz. Se excluyen retirados, decoración, estados emocionales y pases equivalentes. Con tinte y aura independientes habría **9 × 8 + 8 = 80** estados por contexto, 3.840 en total. El cálculo expresa combinaciones posibles, sin afirmar que todas se distingan igual en cada pose.

### Requisitos técnicos para ampliar el armario

- **Separar propiedad, selección y aspecto visible.** Mantener los identificadores actuales de propiedad. Cada mascota guardaría su look, tinte y aura. La etapa decide qué arte cargar. Conservar los flotantes anteriores en modo de compatibilidad. Un único cálculo de la apariencia efectiva debe alimentar probador, confirmación, Inicio, escritorio, cuidados y retratos. Al quitar el look o caducar el pase, restaurar la combinación previa salvo cambios explícitos.
- **Migrar sin recomprar.** Al leer la preferencia actual, resolver el tipo de cosmético y asignarlo a su casilla. Mantener el producto realmente seleccionado. Evitar inventar una selección anterior ya sobrescrita. La [copia manual](../../../app/src/main/java/com/pixelpals/app/data/backup/ProgressBackupManager.kt#L36) deja el saldo y los derechos de producto en el dispositivo y [revalida el cosmético seleccionado](../../../app/src/main/java/com/pixelpals/app/data/backup/ProgressBackupManager.kt#L426). El futuro formato debe leer copias antiguas y respetar esa separación.
- **Preparar varios looks por especie antes de producir otra colección.** [PetLook](../../../app/src/main/java/com/pixelpals/app/core/visuals/PetLook.kt#L119) devuelve el primero por mascota. El [pase temporal](../../../app/src/main/java/com/pixelpals/app/core/visuals/TrialAppearance.kt#L9) conserva una mascota en memoria aunque el [registro duradero](../../../app/src/main/java/com/pixelpals/app/feature/rewards/RewardLedger.kt#L55) conoce el producto. Las primeras cinco especies tienen [selección observable propia](../../../app/src/main/java/com/pixelpals/app/core/visuals/PetLook.kt#L62) y [cambio específico en Inicio](../../../app/src/main/java/com/pixelpals/app/feature/home/LivingHomeFragment.kt#L749). Patito y Bloop usan armarios especializados y los otros cinco comparten `AtlasOutfit`. Probar dos identificadores para una especie en la misma sesión, durante un pase y al reiniciar. Mantener la [compra transaccional y validación del arte](../../../app/src/main/java/com/pixelpals/app/data/repository/PixelPalsRepository.kt#L179).
- **Respetar el coste de dibujo.** [SceneCosmeticPainter](../../../app/src/main/java/com/pixelpals/app/feature/home/SceneCosmeticPainter.kt#L14) comparte una ilustración en torno al actor. El [tinte](../../../app/src/main/java/com/pixelpals/app/data/catalog/CosmeticEffect.kt#L17) afecta al sprite completo y compite con filtros de luz y emoción en [Inicio](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt#L2196) y [escritorio](../../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/BaseBehavior.kt#L693). Proteger ojos, pelaje, orbe y adornos exige máscaras o variantes de arte. El [ritmo del escritorio](../../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/PetFramePacingPolicy.kt#L48) puede pasar de 83 a 33 ms en reposo ordinario con un efecto animado. Estos intervalos indican cuándo se pide el siguiente dibujo. El consumo exige una medición aparte. Limitar la duración y cantidad de partículas y liberar los recursos al cambiar de mascota.

| Oportunidad | Esfuerzo relativo | Enfoque y límite |
|---|---|---|
| Separar tinte y aura | Medio | Reutilizar filtros y pintor. El trabajo principal es persistencia, compatibilidad y fidelidad del probador. |
| Auras nuevas y reacciones breves | Bajo a medio | Usar vectores y gestos ya detectados. Evitar tapar cara, objetos interactivos o la nube. El pintor tiene un mapa explícito de ilustraciones. |
| Huellas, polvo, estelas | Medio | Coordinar con apoyo, vuelo, deslizamiento y suspensión. En escritorio solo cabe un tramo local en la ventana móvil. Evitar ampliar el área táctil o añadir otra ventana. |
| Iluminación y variantes de hogar | Medio | Reutilizar capas de [ambiente](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeAmbience.kt#L38) y [fondos](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt#L2000). Ofrecerlas como artículos de Inicio. |
| Mobiliario funcional ampliado | Medio a alto | Mantener libres las interacciones propias. Comprobar colisión, contacto, juguete de cuidados y selector de escritorio por separado. |
| Colores selectivos de prendas | Alto | Máscaras por pieza y pose o variantes optimizadas. Probar primero un único look en ambas edades. |
| Gafas, sombreros y ropa ajustada | Alto | Crear arte integrado o anclajes y oclusión por pose, etapa y orientación. Revisar giro, vuelo, trepada, descanso y cuidados. Descartar coordenadas fijas sobre el retrato. |
| Colecciones temáticas | Medio después de separar casillas | Agrupar artículos compatibles. Descontar los ya adquiridos, explicar el alcance de cada elemento y evitar doble cobro. |

## 5. Verificación y alcance

- Se compararon los dos catálogos localizados por identificador, producto, precio y efecto. Coinciden las 27 entradas. Se encontraron las 19 ilustraciones de auras y flotantes. [Mapa de ilustraciones](../../../app/src/main/java/com/pixelpals/app/feature/home/SceneCosmeticPainter.kt#L69).
- Se comprobaron los recursos combinados por Gradle en debug y release, incluida la [fuente adicional de cuidados](../../../app/build.gradle.kts#L277). Los 550 archivos de `looks` coinciden byte a byte entre origen y variantes. Son 517 WebP y 33 JSON, **16.591.538 bytes (15,82 MiB)** antes del empaquetado. Se verificaron 473 huellas SHA-256 de los cinco primeros conjuntos. Para los otros siete se comprobó la referencia y geometría de los dos atlas por etapa.
- Se decodificaron con Pillow 726 imágenes distintas por ruta. Se revisaron las dimensiones de los atlas, el número de celdas, las dos edades, los retratos de evolución base, los recursos de hogar y los 24 atlas base de cuidados de 24 fotogramas. Los recursos comunes de mascota difieren en el JSON de Lumi adulto por dos campos adicionales de control de calidad en debug. Los datos de poses y el PNG coinciden.
- Se ejecutaron de nuevo `:app:testDebugUnitTest` y `:app:testReleaseUnitTest` con Gradle 8.13 sin conexión. **801 pruebas de debug y 790 de release**, sin errores, fallos ni omisiones. También finalizaron las tareas de combinación de recursos de ambas variantes. Gradle avisó de que esta compilación local carece de la configuración de verificación de recibos para release y rechazaría compras reales. [Advertencia de compilación](../../../app/build.gradle.kts#L106). No permite inferir el estado de la versión distribuida.
- La auditoría comprueba archivos, reglas de código y modelos numéricos. Las filas de la matriz no representan nuevos recorridos físicos. Las referencias previas del OnePlus son la [tienda](../VALIDACION-TIENDA.md#L16), las [capturas de los doce looks](../../companion/looks12/README.md) y la [prueba de memoria de atlas](../../companion/looks12/atlas-global/README.md). En esta fase no se instaló nada, no se realizaron compras ni se activaron anuncios.

### Comprobaciones antes de ampliar el catálogo

1. Ejecutar el caso de Corgi y repetir con Lumi y Bloop para cubrir formatos distintos. Verificar selección independiente, quitar y recuperar el look, cambio de mascota, reinicio, restauración, pase y evolución sin doble cobro.
2. Recorrer los 96 casos de la matriz con controles de tinte solo, aura sola, ambos, ninguno y pausa por ropa. Incluir movimiento reducido, modo noche, cuidados, arrastre y reposo. Registrar discrepancias entre confirmación y resultado real.
3. Medir con y sin efecto la primera carga, las transiciones de tienda, la memoria tras liberar los atlas, la fluidez y el tiempo de CPU en reposo en el mismo dispositivo. Conservar la [caché compartida](../../../app/src/main/java/com/pixelpals/app/core/visuals/MotionSheetCache.kt#L8) y la ventana táctil actual.
4. Si el usuario entiende y utiliza las combinaciones, ensayar reacciones de Corgi, Ginger y Lumi con las propuestas de la matriz. Extenderlas a las otras nueve solo después de comprobar el coste y el uso real. No condicionar los cuidados ni el crecimiento a publicidad.
