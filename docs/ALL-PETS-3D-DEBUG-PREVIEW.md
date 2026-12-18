# Todas las mascotas — preview debug 3D (hogar, objetos, cuidados, escritorio y nube)

Rama: `demo/all-pets-3d` (creada desde `demo/bloop-a-debug`; no fusionada ni publicada).

## APK

- Archivo: `artifacts/all-pets-3d-debug/PixelPals-2.6.5-allPets3D-debug.apk`
- Paquete: `com.pixelpals.app.debug` (firma debug de la instalación previa).
- SHA-256: `1017aab394258e77f7b724a5440b79ec9d98fc4a5a80dc567a249505e61c22ed`

## Qué cambia

- **Hogar**: los 12 hogares COZY y los 24 objetos del catálogo usan ya los assets 3D; los sets personales (cama, juguete, cuenco, insignia) son 3D por mascota.
- **Cuidados**: fondo 3D por mascota, cama/juguete 3D (incluidos los objetos comprados del catálogo), cuenco y herramientas 3D, y bandeja de acciones con iconos 3D para las 12 mascotas.
- **Nube de cuidados**: iconos 3D por mascota (cuenco, juguete, cama, mano, esponja, cuchara).
- **Escritorio**: los cuidados de escritorio usan props 3D por mascota (incluido Corgi con su renderer propio).
- **Bloop A**: conserva la preview de mascota A (poses estáticas) en hogar/cuidados/escritorio. El resto de mascotas mantiene su arte actual de mascota; sus objetos, herramientas y hogares son los nuevos 3D.
- Todo este camino está bajo `BuildConfig.DEBUG`; release no se ve afectada.
- Ficheros: `PetCare3dPreview.kt` (cargador unificado), `PetCare3dPreviewTest.kt`, cambios en `CareStageView`, `CareSceneRenderer`, `SpeciesCareRenderer`, `SpeciesDesktopCare`, `CorgiDesktopCare`, `CorgiDesktopCareRenderer`, `CorgiCareCloudView`, `CareToolDrawable`, `CareScenePanel` y `PetView`.

## QA

- `PetCare3dPreviewTest`: las 12 mascotas resuelven fondo, starters, 24 decoraciones y las 6 acciones; los 72 iconos de nube resuelven.
- `:app:testDebugUnitTest`, `assembleDebug` y `assembleDebugAndroidTest` en verde.
- Dependencias de cuidados/escritorio/nube verificadas en emulador con Bloop y Corgi (incluida la acción Feed con cuenco 3D).

## Límites

- Las otras 11 mascotas no tienen todavía look-dev 3D de mascota aprobado; usan su arte actual.
- `GARDEN`/`NIGHT` siguen usando fondos vectoriales; solo hay assets 3D de los 12 hogares `COZY`.
- Journal/postales (`MemoryIllustration`), retrato de selección/onboarding, nube de sueño y cuidados de otras especies en pantallas antiguas quedan pendientes.
- Rama aislada; sin merge, sin push y sin release.