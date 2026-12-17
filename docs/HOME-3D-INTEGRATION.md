# Integración 3D de hogar y objetos (rama `feat/home-objects-3d`)

Estado: **integración inicial montada, sin fusionar**. Esta rama parte de `feat/pets-3d` (roster de 12) y no se ha mezclado con `feat/pets-3d` ni con `main`. No hay push ni release.

## Qué se integra

- **Fondos 3D COZY** por mascota: 12 WebP en `app/src/main/assets/home3d/backdrops/<pet>_cozy.webp`, recortados al escenario 1000×760. Se dibujan en `HomeSceneView` cuando el entorno es `COZY`.
- **24 decoraciones del catálogo** como sprites 3D individuales en `app/src/main/assets/home3d/decor/<id>.webp`.
- **Sets personales**: 48 sprites en `app/src/main/assets/home3d/starters/<pet>_{bed,toy,bowl,signature}.webp`. En el hogar, `linen_bed`, `ball` y `ceramic_bowl` usan el sprite de la mascota; el objeto insignia se dibuja como pieza fija en la esquina inferior derecha.
- **Iconos de diálogo**: `DecorationPreview` carga el sprite 3D del objeto (variante de mascota para los starters).

## Cómo se carga

- `Home3dArtwork` carga bajo demanda en IO: fondo, 24 sprites de catálogo, 3 starters y la insignia. Si falta un archivo, se usa el `HomeScenePainter` vectorial como fallback.
- `HomeSceneView.loadPet` carga el arte junto al atlas de la mascota y `releasePet` lo suelta.
- La noche sobre COZY aplica un velo oscuro al fondo 3D; el resto de la escena mantiene el comportamiento existente.
- No se han modificado mascotas 3D, locomoción, bases de datos, backups, catálogo de tienda ni economía.

## Límites conocidos / siguiente pasada

- **`GARDEN` y `NIGHT`** siguen usando los fondos vectoriales hasta que existan sus assets 3D (decisión de arte pendiente: 3 entornos por mascota o variante de iluminación).
- **Insignia**: se ve en el hogar, pero aún no es un objeto de catálogo colocable/movible; queda para la pasada de objetos personales en UI/inventario.
- **Escenas de cuidado** (`CareStageView`/`CarePropPainter`) y **recuerdos/postales** (`MemoryIllustration`) siguen con el arte vectorial; el hogar, la edición y las postales de `HomeSceneView` ya usan el arte 3D.
- **Mascotas**: siguen con el arte actual; la integración 3D de mascotas es la siguiente fase.
- El recorte de fondos es central (1536×1024 → 1000×760); conviene revisar encuadres con el usuario antes de producción.
- Las hojas son look-dev: Tela se limpió con umbral de alfa; revisar bordes/sombras al 100 %.

## QA

- `Home3dArtworkTest` (androidTest): valida que las 12 mascotas resuelven fondo, 24 decoraciones, 3 starters e insignia, y guarda `home3d-render-all.png`.
- `:app:compileDebugKotlin`, `:app:testDebugUnitTest` y tests de hogar relacionados ejecutados en emulador; `Home3dArtworkTest`, `HomeSceneReleaseTest`, `SharedPropArtworkTest`, `GingerTreeRenderingTest`, `HomeFoodArtworkReviewTest`, `PinwheelConsistencyTest` y `OnboardingRestPreviewTest` en verde.
- El emulador `emulator-5560` mostró fallos intermitentes en `CompanionSceneTest`/`HomeRigidAnatomyTest`; los mismos tests pasan en `emulator-5580`.
- Tamaño de assets: 84 WebP, ~2,4 MB.

## No hecho todavía

- Merge o push a `main`/`feat/pets-3d`.
- Assets 3D de `GARDEN`/`NIGHT`, mascotas 3D, cuidados y recuerdos 3D.