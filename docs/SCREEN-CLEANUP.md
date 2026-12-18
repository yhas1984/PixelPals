# Limpieza de pantallas — hogar, cuidados y decoración

Rama: `refactor/cleanup-screens` (desde `demo/all-pets-3d`). Sin merge ni push.

## Aplicado

- **Home = único hub** de hogar, cuidado y decoración.
- **Retirado `PetDashboardActivity`** ("Tu compañero" / "El rincón de X") y su layout. Ya no hay un segundo hub con `CareScenePanel`; el estado básico sigue en Home/Pals.
- **Eliminados** los botones "Estadísticas de tu mascota" de Pals (`activity_pet_selection.xml`) y Ajustes (`activity_main.xml`), junto con su código.
- **Notificaciones de cuidado** (`PetCareNotificationManager`) abren ahora `MainActivity` en Home con la acción sugerida; `MainActivity` la entrega a `LivingHomeFragment` y este abre el panel de cuidados. La notificación del `PetService` también abre Home.
- **Código muerto eliminado**: `PetSelectionActivity`, `StoreActivity`, `CareOverlayController` y `CareSceneOverlayUiTest`. Sus layouts compartidos se conservan donde se reutilizan (p. ej. `PetsFragment` usa `activity_pet_selection.xml`).
- **Decoración**: quitado el botón duplicado "Añadir objeto" del modo edición de Home; queda un solo punto de entrada ("Decorate") y "Listo" para terminar. La tienda y Home comparten ahora el constructor de diálogo de preview (`DecorationDialogs.buildDialog` / `showStore`).
- **Tests**: eliminados los que dependían del dashboard/overlay retirados (`CareSceneRoomUiTest`, `PetDashboardEnvironmentTest`, `CareSceneOverlayUiTest`); ajustados `CareRestResultContinuityTest`, `TreasureAlbumUiTest`, `SpeciesCareRenderingTest` y `DecorationPreviewLifecycleTest`.

## APK debug

- Archivo: `artifacts/cleanup-screens-debug/PixelPals-2.6.5-cleanup-debug.apk`
- SHA-256: `33c96a5cacbe75adb7c21a76ca501efc7ce2d5071bbe10dc6439a259e1ba7578`
- Instalada en el móvil OnePlus NE2213 (paquete `com.pixelpals.app.debug`, app "PixelPals Test").
- Incluye guard de carga en `HomeSceneView` y `CareStageView`: mientras se decodifican los assets 3D se muestra el fondo neutro de la tarjeta en lugar de los assets vectoriales/2D antiguos; elimina el flash de "viejo → nuevo" al abrir/cambiar de mascota.

## Verificación

- `:app:compileDebugKotlin`, `:app:compileDebugAndroidTestKotlin`, `:app:testDebugUnitTest`, `:app:assembleDebug` y `:app:assembleDebugAndroidTest`: en verde.
- Los emuladores se apagaron antes de esta pasada, así que no se repitieron los tests instrumentados de UI; el deep link se comprobó en el móvil hasta la pantalla de onboarding con datos nuevos y el APK arranca sin crash.
- Pendiente de verificación con una mascota adoptada: deep link de notificación → panel de cuidados, y ejecución de los tests instrumentados en emulador.

## Pendiente / no tocado

- `GARDEN`/`NIGHT`, `MemoryIllustration`/postales, nube de sueño y look-dev 3D de mascotas no relacionadas con esta limpieza.
- Strings/recursos de la pantalla retirada quedan unused; se pueden limpiar en otra pasada.