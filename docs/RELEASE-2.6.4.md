# Release 2.6.4 (versionCode 29)

## Estado

- **Build local preparada y verificada** (AAB/APK firmados con upload key); **pendiente de subir a pruebas internas de Google Play** por el usuario.
- Incluye las mejoras de interfaz de las ráfagas UI/UX y los arreglos de las ráfagas lógicas 1, 2 y 3 (ver `CHANGELOG.md` y `artifacts/logic-audit/REPORT.md`).

## Código y artefactos

- Commit de release: `bf61644e1822628e54277b6496595f3937c3b1d2` (`chore(release): PixelPals 2.6.4 (versionCode 29)`).
- Rama: `release/2.6.4`; tag: `v2.6.4`.
- AAB: `pixelpals-2.6.4-29-bf61644e.aab` — 85.319.314 bytes.
- SHA-256 del AAB: `1ef16af0e6c6c2737f4454fe93c0e3cde687e4a919f403726755635c6e6329e0`.
- APK de smoke: `pixelpals-2.6.4-29-bf61644e.apk` — 82.102.986 bytes; SHA-256 `57dc8c8672f20522f0673aa1bd316fd42d894f40709500284287d10ac32394ed`.
- Copia local: `artifacts/release-2.6.4/` (ignorado por Git); `SHA256SUMS.txt`, `build.log` y `verify.txt`.

```bash
mkdir -p ~/Documents/PixelPals/builds
cp artifacts/release-2.6.4/pixelpals-2.6.4-29-bf61644e.aab \
   artifacts/release-2.6.4/pixelpals-2.6.4-29-bf61644e.apk ~/Documents/PixelPals/builds/
```

## Verificación de firma y manifiesto

- Firmado con la upload key (`CN=YmiyDev`), certificado SHA-256 `83:F3:5E:A0:C2:5D:3E:65:F6:AA:2F:A9:FE:03:74:4B:4A:94:E5:A4:CB:4B:6A:A3:77:22:32:0B:6A:F1:B2:A9`; `jarsigner` = `jar verified`, un firmante; `apksigner` verificado.
- `package com.pixelpals.app`, **2.6.4 (29)**, `minSdk 26`, `targetSdk 36`, `debuggable=false`, `BILLING` presente; DEX 6.76 MB (<10 MB); mapping R8 8.13.19 incluido.
- Clave pública de Play incrustada (BuildConfig 392 caracteres; sin aviso de «not configured»).
- Anuncios: build local con `release.local.properties` (ignorado por Git, IDs de producción); `BANNER_ADS_ENABLED=true`, `APP_OPEN_ADS_ENABLED=true`, `ADS_ENABLED=true`. El AAB de CI no lleva IDs de producción (usa App ID de prueba y anuncios off).
- Verificación completa: `python3 tools/release/verify_release.py --aab ... --apk ... --bundletool ...` → `Release verification passed` (evidencia en `artifacts/release-2.6.4/verify.txt`).
- CI de la rama/PR de release: PENDIENTE de completar.

## Smoke y suite en dispositivo

- **Pendiente**: otro agente estaba usando el OnePlus NE2213 durante la preparación. No se instaló el APK release ni se repitió la suite instrumentada completa con el dispositivo libre.
- La suite completa previa a la release dio **451/452**; el único fallo (`TreasureAlbumUiTest#dashboardExposesCollectionCardAndAlbumAction`) coincidió con el cierre de la app por el uso concurrente del móvil. Repetir suite completa y smoke release en cuanto el dispositivo esté libre.
- Sin compras/restauración reales con Play, sin anuncios reales, sin UMP real ni worker WorkManager verificado en dispositivo en esta ronda.

## Cambios principales

- Interfaz: Ajustes en una pantalla, Tienda clara, Inicio jerárquico, iconos de moneda, contraste WCAG AA, estado seleccionado sin botón falso.
- Lógica 1: backup sin rollback de recompensas, monedero real, compras pendientes/ack, recordatorios opt-in y snooze 2 h, consentimiento UMP inmediato, selección/overlay, expedición y cooldown de medicina.
- Lógica 2: progreso/nivel visible, eventos de expedición/review persistentes, review atómico, cadencia de tesoros, guarda de reloj/economía por compañero, validación de backup, overlay oculto en checkout Play, polling fuera de main/adaptativo, D2D completo, endurecimiento tapjacking, rendimiento de overlay y viewport de Tela.
- Calidad/cumplimiento: IDs AdMob de producción fuera del repo, Data Safety/política/fichas actualizadas, CI con job de emulador para instrumentados core.

## Caveats / acciones del usuario

- Subir el AAB a pruebas internas en Play Console; revisar Data Safety/M7 (TFUA)/ficha de acceso de uso antes de producción.
- Repetir smoke release y suite instrumentada completa cuando el móvil esté libre; validar compra/restauración/UMP/anuncios reales en EEA.
- B7: cifrado local no implementado (riesgo aceptado/documentado); M8/M9/M7 requieren revisión legal/Play Console.
