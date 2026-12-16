# Roster 3D — 12 mascotas (rama feat/pets-3d)

**Decisión (2026-12-16):** el catálogo pasa de 15 a **12 mascotas** para la actualización 3D. Se retiran **Nube-Michi**, **Jelly** y **Piru**; no hay ventas previas que obliguen a mantenerlos.

## Roster resultante

- **Base (5):** Corgi, Bloop, Ginger, Patito, Moki.
- **Premium (7):** Querubín, Diablillo, Yuki, Taro, Menta, Tela, Lumi.

Criterio: calidad de arte/animación actual, solapamiento de concepto y coste de producción 3D.
- Nube-Michi: el arte más flojo, gato duplicado con Ginger y hábitat idéntico al de Querubín.
- Jelly: blob plano de mínima expresividad.
- Piru: redundancia invernal con Yuki (mismo gorro/bufanda roja y escena nevada); Yuki se queda como mascota de invierno.

Patito se mantiene: arte 3D correcto, hábitat de agua único y, al salir Piru, sin solapamiento de aves.
Querubín se revisará en concepto/hábitat, pero se conserva.

## Alcance ejecutado en esta rama

- `PetType` y catálogo: 12 mascotas; se eliminan behaviors, assets, strings, productos premium de Piru y tests específicos de las tres retiradas.
- Assets eliminados: `carePreview/assets/pets/{nube_michi,jelly,piru}`, `main/assets/pets/piru`, frames legacy `gato_*`/`jelly_*` y retratos de las tres.
- Validación: `tools/validate_pet_assets.py` → 245 frames de producción, sin huérfanos ni duplicados.
- **Datos existentes:** si la mascota seleccionada guardada era una retirada, `SelectedPetStore.load()` cae a Corgi. Las copias de seguridad antiguas (2.6.5) que contengan filas de Nube-Michi/Jelly/Piru se aceptan, se filtran esas filas y la selección retirada pasa a Corgi; los IDs desconocidos siguen rechazándose.
- El resto de filas huérfanas en Room de una instalación antigua no se muestran ni se exportan; no se ha añadido migración destructiva. Desaparecen al desinstalar/reinstalar o al purgar los datos de la app.

## Separación de la release

- `main` sigue en 2.6.5/30 con 15 mascotas.
- Este cambio vive en `feat/pets-3d`; no se ha fusionado ni subido a Play.
- Hay que retirar `pet_piru_premium` de Play Console si todavía existe (no hay ventas).
- Los textos de la ficha Play de esta rama ya dicen 12 compañeros; la ficha de `main` sigue siendo la de 2.6.5.

## Pendiente de producto

- Confirmar que Corgi (y no la última mascota restante) es el fallback de selección al actualizar; implementado Corgi.
- Retirar cualquier mención a las 15 mascotas en material externo/Play Console.
- Generar arte 3D: empezar por Corgi (adulto + bebé + evolución) y seguir el plan de la auditoría.
## Verificación (2026-12-16)

- `tools/validate_pet_assets.py`: **OK, 245 frames de producción**, sin huérfanos ni duplicados exactos.
- `tools/care/test_atlases.py`: **8/8 tests OK** (12 packs, 6 acciones, 288 poses).
- Unit debug: **450/450**; `lintDebug`: **286 avisos, 0 errores**; `assembleDebug`: OK.
- Instrumentada en OnePlus (NE2213, Android 16): **425 tests, 0 errores, 51 saltados**; único fallo `TreasureAlbumUiTest.dashboardExposesCollectionCardAndAlbumAction` por estado contaminado del dispositivo, que **pasa en instalación limpia**. Las pruebas de catálogo, backups (incluidos backups antiguos con mascotas retiradas), cuidados, hogar y física del roster pasan.
- En el emulador API 33 fallan varias pruebas de timing de hogar que pasan en el OnePlus; la única prueba de UI de cuidados emulator-only (`CareSceneRoomUiTest`) falló allí por el entorno, no por el roster.

## Siguiente paso

1. Look-dev de **Corgi 3D** (adulto + bebé + evolución) con Codex sobre esta rama.
2. Revisar estilo contra Tela/Lumi/Yuki y aprobar antes de producir el resto.
3. Sustituir el arte de Corgi, después el resto del roster y al final hogar/decoración.