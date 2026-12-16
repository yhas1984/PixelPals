# Release 2.6.3 (versionCode 28)

## Estado

- **En pruebas internas de Google Play** desde el 2026-12-16; pendiente de promoción a producción.
- Incluye todo lo de 2.6.2 (no llegó a publicarse) más las mejoras de memoria y verificación de release.

## Código y artefactos

- Commit de release: `69ed337` (`chore(release): PixelPals 2.6.3 (versionCode 28)`).
- Tag: `v2.6.3` (apunta a `69ed337`). Merge en `main`: `6a04ec1` (PR #36); rama `release/2.6.3` eliminada.
- AAB: `pixelpals-2.6.3-28-69ed337d.aab` — 85.238.915 bytes.
- SHA-256 del AAB: `b92fe83e9d8c3f02d139ce052e5e017edb3e8c5bc9bb06902fe8939da267765a`.
- Copia: `~/Documents/PixelPals/builds/pixelpals-2.6.3-28-69ed337d.aab` y `artifacts/release-2.6.3/` (local, ignorado por Git).
- APK de smoke: `artifacts/release-2.6.3/pixelpals-2.6.3-28-69ed337d.apk`.

## Verificación de firma y manifiesto

- Firmado con la upload key (`CN=YmiyDev`), certificado SHA-256 `83:F3:5E:A0:C2:5D:3E:65:F6:AA:2F:A9:FE:03:74:4B:4A:94:E5:A4:CB:4B:6A:A3:77:22:32:0B:6A:F1:B2:A9`; `jarsigner` = `jar verified`, un firmante.
- `package com.pixelpals.app`, **2.6.3 (28)**, `minSdk 26`, `targetSdk 36`, `debuggable=false`, `BILLING` presente.
- Clave pública de Play incrustada en el build (sin aviso de “not configured”); la tienda no queda en fallo cerrado.
- DEX: 6,71 MB (<10 MB; requisito de optimización DEX de Play no aplica); mapping R8 8.13.19 incluido.
- Verificación completa: `python3 tools/release/verify_release.py --aab ... --apk ... --bundletool ...` → `Release verification passed` (evidencia en `artifacts/release-2.6.3-verify.txt`).
- CI: PR #36 en verde (13m4s); `main` en verde (12m7s).

## Smoke final en dispositivo (APK release firmado con upload key)

- `versionCode=28`, `versionName=2.6.3`; modo avión (sin impresiones reales de anuncios).
- Onboarding: “Elige a tu compañero” → Corgi → “Adoptar a Corgi” → “¿Quieres cambiar el nombre de tu nueva mascota?” → “Dejarlo como Corgi”.
- Inicio con Corgi; background y vuelta redibujan correctamente.
- Memoria: Inicio 73,6 MB PSS / 32,5 MB Native; background +12 s 67,6 MB / 28,1 MB (GC aún asentando; los valores asentados de Corgi fueron ~60 MB / ~9 MB).
- Capturas: `artifacts/release-2.6.3/smoke/`. La release de prueba se desinstaló y se restauró la app debug/modo avión off.

## Notas de Play

- `play-store/release-notes/es-ES.txt` y `es-419.txt` (327 caracteres); `en-US.txt` (299 caracteres); límite de Play: 500.
- `python3 tools/validate_play_store_assets.py` OK.

## Siguientes pasos (Android Vitals)

1. Instalar la build desde Play internal testing en testers con “Uso y diagnóstico” activo (no sirve sideload/ADB).
2. Probar Inicio, background/vuelta, cuidados y overlay; esperar 24–72 h a que se actualicen los datos.
3. Revisar Play Console → Monitorizar y mejorar → Android vitals → Overview → Memory (P90 diario, ventana móvil de 7 días) y App bundle explorer (DEX).
4. Promover el mismo bundle a producción sin volver a subirlo; monitorizar memoria/bitmaps hasta al menos el 2027-02-15.
5. Al publicar en producción, actualizar `CHANGELOG.md` (quitar “en pruebas internas”) y este documento.

## Referencias

- [docs/MEMORY-BITMAPS.md](MEMORY-BITMAPS.md): requisitos, política y mediciones.
- [tools/release/README.md](../tools/release/README.md): gate de release.
- [Google Play Product Requirements](https://support.google.com/googleplay/android-developer/answer/19029379), [memoria](https://support.google.com/googleplay/android-developer/answer/18852573), [Android vitals](https://support.google.com/googleplay/android-developer/answer/9844486).
