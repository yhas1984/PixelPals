# Evolución de mascotas — estado y contrato de packs

Fecha: 2026-12-19. Rama: `feat/bebes-evolucion`. Último commit de esta fase: `32b1a88`.

## Regla de producto

- La etapa (`BABY` / `ADULT`) es solo apariencia y progreso; nunca bloquea actividades.
- Un pet nuevo/fresco empieza en **Bebé** solo si su pack está completo, el flag está activo y no tiene
  progreso previo real. Un adulto existente nunca se convierte en bebé.
- Se considera progreso real: vínculo > 0, racha > 0, minutos activos, recuerdos, diario o tareas diarias
  del pet. Un `firstSeenAt` creado por la vista previa del onboarding/Inicio **no** cuenta (se corrigió
  porque bloqueaba el arranque bebé desde la UI).
- La auto-adopción de una mascota base seleccionada desde Pals ocurre al entrar en su Inicio, solo si
  su pack está completo. Así una mascota nueva seleccionada fuera del onboarding arranca en Bebé.
- La evolución la decide el usuario: semana juntos (7 días completos), vínculo `35` y los 5 cuidados
  básicos (feed, play, pet, clean, rest). Medicina no se exige.
- Todo el flujo de crecimiento/evolución está detrás de `GROWTH_EVOLUTION_ENABLED`: debug = true,
  release = false. No activar release hasta tener los 12 packs y QA.

## Implementado y verificado

- **UI de crecimiento**: `GrowthCardView`, `GrowthDialogs`, `EvolutionActivity`,
  `EvolutionCutsceneView`, `EvolutionSprites`, `EvolutionViewModel` y recursos ES/EN.
  - Tarjeta en Inicio: días, vínculo, checklist de 5 cuidados, CTA Evolucionar / Seguir en Bebé y
    estado adulto compacto.
  - Confirmación, cutscene con `evolution/<pet>_baby.png` y `evolution/<pet>_adult.png`, resultado
    persistido, recarga de Home y `PetService.requestOverlayReload`.
- **Carga por etapa**:
  - Cuidados: `CarePoseLoader` con sobrecarga de etapa y carga automática por `PetStageRegistry`.
  - Hogar: `HomeLocomotion`, `HomeRestArtwork`, `HomeSceneView`, `HomeLegacyClips` (Bloop).
  - Overlay: `PetViewBridge.petType/petStage`, `BaseBehavior`, `CorgiBehavior`, `GingerBehavior`;
    `PetView` expone la etapa y `PetService` recrea el overlay.
  - Pals: el catálogo usa el icono de la etapa (bebé) en vez del retrato adulto.
  - `EvolutionSpritesLoader` es genérico por mascota.
  - Guards registrados para Angel, Patito, Ginger, Lumi, Menta, Moki, Taro, Tela y Yuki:
    se activarán solos cuando existan sus cuidados, su atlas de movimiento y sus imágenes de
    cutscene. `TelaBehavior` ya elige rest/motion por etapa.
  - Diablillo usa un atlas bebé de 10 frames (`diablillo_frames.json/png`) compatible con sus
    índices legacy; `ImpBehavior` lo carga automáticamente en etapa bebé en cuanto exista.
- **Packs activos**:
  - **Corgi**: cuidados 24 + `corgi_motion_v2` bebé, icono, imágenes de cutscene; guard y reglas.
  - **Bloop**: identidad/8 poses/cuidados bebé, frames de hogar y overlay, icono, imágenes de cutscene;
    guard (cuidados + evolución), auto-adopción y flujo completo.
- **QA en teléfono físico `dd68c88b`**:
  - Corgi nuevo arranca Bebé y muestra "Crecimiento de Corgi"; Bloop nuevo arranca Bebé desde Pals
    con auto-adopción; cuidados bebé de Bloop cargan; tarjeta lista (7/7 días, 35/35 vínculo, 5/5
    cuidados) → confirmación → cutscene "¡Bloop ha crecido!" → Adulto persistido y Home recargado.
  - 17 tests de crecimiento/Corgi (CorgiGrowthTest 11, GrowthCardViewTest 3, CorgiBabyPackTest 3) y
    10 tests previos de Bloop/arte en verde. Emuladores cerrados; solo teléfono.

## Estado de arte por mascota

Identidad = imagen 2D bebé; cuidado = atlas 24 poses (4x6); movimiento = atlas/hoja que usa la mascota
en hogar/overlay; icono = `pet_<pet>_baby.png`; cutscene = `evolution/<pet>_baby.png` y
`<pet>_adult.png`; guard/activación = `BabyPackGuard` + `PetStageVisuals`.

| Mascota | Identidad | Cuidado | Movimiento/overlay | Icono | Cutscene | Guard/activa |
| --- | --- | --- | --- | --- | --- | --- |
| Corgi | sí | sí | sí (`corgi_motion_v2`) | sí | sí | sí |
| Bloop | sí | sí | sí (frames propios) | sí | sí | sí |
| Patito | sí | sí | pendiente (`patito_motion_v2`) | sí | sí | registrado |
| Angel | sí | sí | pendiente (`angel_sheet_v4`) | sí | sí | registrado |
| Diablillo | sí | pendiente | pendiente (`diablillo_frames`) | sí | sí | registrado |
| Ginger | sí | sí | pendiente (`ginger_motion_v2`) | sí | sí | registrado |
| Lumi | sí | pendiente | pendiente (`lumi_motion_v2`) | sí | sí | registrado |
| Menta | sí | sí | pendiente (`menta_sheet_v1`) | sí | sí | registrado |
| Moki | sí | pendiente | pendiente (`moki_sheet_v1`) | sí | sí | registrado |
| Taro | sí | sí | pendiente (`taro_motion_v2`) | sí | sí | registrado |
| Tela | sí | pendiente | pendiente (`tela_motion_v2`) | sí | sí | registrado |
| Yuki | sí | pendiente | pendiente (`yuki_sheet_v1`) | sí | sí | registrado |

Fuentes en `tools/<pet>_baby/raw/identity-<pet>-baby.png`, `care-sheet.png`, `care_v1.png`.
Las **12 identidades bebé** y los 12 iconos están ya registrados en `PetStageVisuals.babyIconRes`.
La identidad de Tela y las hojas de cuidados de Ginger, Menta y Taro se recuperaron de imágenes
huérfanas generadas por los agentes antes de que el backend Codex cortara por límite
(`category: limit`). Quedan pendientes las hojas de cuidados de Diablillo, Lumi, Moki, Yuki y Tela,
y los atlas de movimiento/overlay de 10 mascotas.

## Cómo completar un pack

1. Generar identidad bebé (1024², fondo transparente/blanco, referencia adulta y estilo de
   `tools/corgi_baby/raw/identity-corgi-baby.png`).
2. Generar hoja de cuidados 4x6 (24 poses, mismas filas/orden que el atlas adulto), quitar fondo con
   `tools/bloop_2d/remove_white_background.py`, guardar `care_v1.png` y copiar el JSON adulto a
   `assets/pets/<pet>/baby/care_v1.json` cambiando `atlasPath` a la ruta bebé.
3. Generar el atlas/hoja de movimiento que usa la mascota (mismos nombres de JSON/clip que adulto):
   - Angel: usar `angel_sheet_v4`; el resto: `ginger_motion_v2`, `lumi_motion_v2`, `menta_sheet_v1`,
     `moki_sheet_v1`, `taro_motion_v2`, `yuki_sheet_v1`, `patito_motion_v2`.
   - Diablillo: crear `diablillo_frames.json/png` con 10 frames en el mismo orden que
     `diablillo_0..9` (y clips de hogar idle/walk/play/sleep); `ImpBehavior`/Home ya lo detectan.
   - Patito: crear `patito_motion_v2.json/png` bebé; `DuckBehavior` ya usa el atlas adulto y
     `BaseBehavior` lo resuelve por etapa.
4. Crear icono 512² y registrar `PetStageVisuals.babyIconRes`.
5. Crear `assets/evolution/<pet>_baby.png` y `<pet>_adult.png` 1024².
6. Añadir `BabyPackGuard.requiredAssets(pet)` y ejecutar los tests; activarás el arranque bebé al
   completar el guard.
7. Cuando los 12 estén completos: poner el flag de release a true, QA con el teléfono y preparar release.

## Notas de arte/limitación actual

- Codex mantiene el límite `category: limit` en las rondas 1, 2 y 3 (varios reintentos por ronda).
  Antes del corte se generaron 8 identidades (Angel, Diablillo, Ginger, Lumi, Menta, Moki, Taro,
  Yuki) y 2 hojas de cuidados (Angel, Patito); de imágenes huérfanas se recuperaron la identidad de
  Tela y las hojas de Ginger, Menta y Taro. **Las 12 identidades, iconos y assets de cutscene están
  completos; cuidados 7/12; movimiento 2/12.**
- Faltan hojas de cuidados de Diablillo, Lumi, Moki, Yuki y Tela, y los atlas de movimiento de
  Patito, Angel, Diablillo, Ginger, Lumi, Menta, Moki, Taro, Tela y Yuki. Reanudar en cuanto el
  límite de generación se libere.
- Código listo y verificado: guards registrados para las 12, auto-adopción, cutscene por mascota,
  Tela/Diablillo por etapa, 27 tests instrumentados en teléfono, unit tests de growth y
  `:app:compileReleaseKotlin` en verde. El flag de release sigue desactivado.
- Los atlas de cuidados usan los anchors del JSON adulto como primera aproximación; los del Bloop
  adulto/bebé se validaron visualmente y son correctos. Recalibrar anchors por pet si hace falta.
