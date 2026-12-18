# Limpieza de pantallas para producción

Rama: `release/cleanup-screens`, creada desde `main` (`56504a2`). Incluye solo la limpieza de pantallas; no incluye 3D, Bloop A ni el roster de 12 mascotas. Sin merge ni push.

## Incluye

- **Home único hub** de hogar, cuidado y decoración.
- **Retirada `PetDashboardActivity`** ("Tu compañero" / "El rincón de X") y su layout, junto con los botones de "Estadísticas de tu mascota" de Pals y Ajustes.
- **Notificaciones**: las de cuidado y la del `PetService` abren Home. Las de cuidado llevan la acción sugerida por deep link a `LivingHomeFragment`, que abre el panel de cuidados.
- **Código muerto eliminado**: `PetSelectionActivity`, `StoreActivity`, `CareOverlayController` y `CareSceneOverlayUiTest`; entradas del manifest retiradas.
- **Decoración**: un solo punto de entrada para añadir objetos en Home; Home y la tienda comparten el constructor del diálogo de preview (`DecorationDialogs.showStore` / `buildDialog`). La tienda mantiene catálogo/compra y Home la colocación.
- **Tests**: eliminados los que dependían de las pantallas retiradas (`CareSceneRoomUiTest`, `PetDashboardEnvironmentTest`, `CareSceneOverlayUiTest` y los de continuidad de cuidados basados en el dashboard); ajustados `TreasureAlbumUiTest`, `SpeciesCareRenderingTest` y `DecorationPreviewLifecycleTest`.

## No incluye

- Assets o integración 3D (`home3d`, Bloop A, previews de cuidados/escritorio/nube).
- Roster de 12 mascotas: en producción siguen las 15 actuales.
- La retirada de la pantalla de estado es intencional: Home y Pals conservan el estado básico. Si se quiere una vista detallada de estadísticas, debería añadirse dentro de Home.

## Verificación

- `:app:compileDebugKotlin`, `:app:compileDebugAndroidTestKotlin`, `:app:testDebugUnitTest`, `:app:assembleDebug`, `:app:assembleDebugAndroidTest` y `:app:compileReleaseKotlin`: en verde.
- Pendiente antes de release: pruebas instrumentadas en emulador y comprobación manual del deep link de notificación con una mascota adoptada.
- Pendiente de decisión: bump de `versionCode`/`versionName` y firma/release.

## Estado

No se ha hecho merge ni push. La rama está lista para revisión; `main` no se ha tocado.