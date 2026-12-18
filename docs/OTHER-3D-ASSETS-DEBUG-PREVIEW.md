# Otros assets 3D — recuerdos, retratos y nube de sueño (preview debug)

Rama: `refactor/cleanup-screens` (rama de pruebas; sin push, merge ni release). Versión de la rama: 2.6.5 (30).

## APK de revisión

- `artifacts/phase4-other-assets/apk/PixelPals-2.6.5-phase4-debug.apk`
- Paquete: `com.pixelpals.app.debug`; requiere permitir downgrade si el teléfono tiene 2.6.7-debug instalada (`adb install -r -d`).
- SHA-256: `f6448e822a1e80a4e76ef2c22195451e51d6e591d53752602ae6e019409e47f3`
- APK de tests: `artifacts/phase4-other-assets/apk/PixelPals-2.6.5-phase4-debug-test.apk`.

## Qué cambia

- **Diario (`MemoryIllustration`)**: escenas 3D para expedición Bosque y Noche, Cuidados y Vínculo/adopción; en Cuidados se conserva la herramienta por especie/acción encima de la escena para no perder las ilustraciones específicas. Objetos y expedición Meadow mantienen la ilustración vectorial.
- **Nube de sueño (`PetDreamPainter`)**: tres sprites 3D (luna, corazón, pelota) en Home, overlay/escritorio, cuidados, escritorio nativo y sueño programado. Si el asset no carga o no es debug, se dibuja la nube vectorial de siempre.
- **Retratos (Pals + onboarding)**: los 12 retratos 3D se usan en las tarjetas de Pals. En onboarding se usan como fallback si la animación de descanso no está disponible; la animación principal sigue siendo el preview REST actual.
- **Carga**: `Other3dArtwork` (DEBUG-only) decodifica en segundo plano y cachea. Las escenas y retratos nuevos se usan solo con `BuildConfig.DEBUG`; release conserva el arte anterior.
- **Assets**: `app/src/main/assets/home3d/{memories,dreams,portraits}` (4 escenas, 3 nubes, 12 retratos).

## Origen del arte

- Generado con Codex imagegen (subagentes Codex) el 18 dic 2026; originales, prompts de referencia, recortes y hojas de revisión en `artifacts/codex/phase4-other-assets/`.
- Retratos: dos láminas 3×2, cuerpo completo, 384 px normalizados; identidad contrastada con los sprites 2D actuales.
- Escenas: 4 viñetas 2×2, 627 px; nubes: 3 estados, fondo eliminado a alfa.

## QA

- `:app:compileDebugKotlin`, `:app:compileDebugAndroidTestKotlin`, `:app:testDebugUnitTest`, `:app:assembleDebug` y `:app:assembleDebugAndroidTest`: OK.
- Emulador: `Phase4ArtworkTest` (2/2), `PetDreamRenderingTest` (1/1), `JournalCareArtworkTest` (1/1), `JournalObjectPresentationTest` (2/2), `PetCatalogAccessibilityTest` (2/2), `PetCatalogLocalePresentationTest` (1/1), `SelectedPetStateTest` (1/1), `SelectionLargeTextLayoutTest` (1/1), `HomeIntroductionFlowTest` (6/6), `OnboardingRestPreviewTest` (2/2), `ScheduledSleepSpeciesSizeTest` (1/1) y `SleepArtworkReviewTest` (1/1).
- `CompanionSceneTest`: 5/7. Los dos fallos (`BLOOP did not reach REST`, `changingDepthAndBondDoesNotResizeActor`) ya aparecen en `artifacts/asset-audit-2.6.5/roster-instrumented*.log` y `artifacts/audits-2.6.4/fixes-connected-tests2.log`; no son regresión de esta fase.
- Capturas: `artifacts/phase4-other-assets/shots/01-home.png`, `02-pals.png`, `03-journal.png` y `04-dreams-review.png`.

## Límites y siguiente pasada

- Los retratos son look-dev (384 px, cuerpo completo). Para producción conviene aprobar encuadre y generar versión final 512²; algunos conservan textura de pelo.
- La página de onboarding mantiene la animación de descanso; el retrato 3D solo actúa como fallback. Si se quiere el retrato como arte principal, es un cambio de diseño aparte.
- Recuerdos de objeto y expedición Meadow siguen en vector; se puede generar una quinta escena o componer el objeto 3D sobre una escena.
- Las herramientas de cuidados superpuestas en el diario siguen siendo las vectoriales por especie/acción.
- `GARDEN`/`NIGHT` y las otras 11 mascotas 3D siguen pendientes de sus fases correspondientes.