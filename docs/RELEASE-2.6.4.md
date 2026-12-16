# Release 2.6.4 (versionCode 29)

## Estado

- **Build local preparada, verificada y con smoke offline** (AAB/APK firmados con upload key); **pendiente de subir a pruebas internas de Google Play** por el usuario.
- Incluye las mejoras de interfaz de las ráfagas UI/UX y los arreglos de las ráfagas lógicas 1, 2 y 3 (ver `CHANGELOG.md` y `artifacts/logic-audit/REPORT.md`).

## Código y artefactos

- Commit de código de release: `5033346afcd92771f88bda7c6e619f66564ef1f7` (`fix(test): omitir UMP en builds instrumentados y estabilizar scroll del álbum; suite completa 452/452`); commit de versión: `bf61644e1822628e54277b6496595f3937c3b1d2`.
- Rama: `release/2.6.4`; tag: `v2.6.4`.
- AAB: `pixelpals-2.6.4-29-5033346a.aab` — 85.319.306 bytes.
- SHA-256 del AAB: `61c3cc37eb7326f8318b8d81c205f959307e5a7a23314649d8cf37087a3e60ee`.
- APK de smoke: `pixelpals-2.6.4-29-5033346a.apk` — 82.102.986 bytes; SHA-256 `f522e98d6b2a7d53078a75fdf8a1b3fcda0716450cfc88d669b43b8d2ec2b16f`.
- Copia local: `artifacts/release-2.6.4/` (ignorado por Git); `SHA256SUMS.txt`, `build.log`, `verify.txt` y capturas XML del smoke.

```bash
mkdir -p ~/Documents/PixelPals/builds
cp artifacts/release-2.6.4/pixelpals-2.6.4-29-5033346a.aab \
   artifacts/release-2.6.4/pixelpals-2.6.4-29-5033346a.apk ~/Documents/PixelPals/builds/
```

## Verificación de firma y manifiesto

- Firmado con la upload key (`CN=YmiyDev`), certificado SHA-256 `83:F3:5E:A0:C2:5D:3E:65:F6:AA:2F:A9:FE:03:74:4B:4A:94:E5:A4:CB:4B:6A:A3:77:22:32:0B:6A:F1:B2:A9`; `jarsigner` = `jar verified`, un firmante; `apksigner` verificado.
- `package com.pixelpals.app`, **2.6.4 (29)**, `minSdk 26`, `targetSdk 36`, `debuggable=false`, `BILLING` presente; DEX 6.76 MB (<10 MB); mapping R8 8.13.19 incluido.
- Clave pública de Play incrustada (BuildConfig 392 caracteres; sin aviso de «not configured»).
- Anuncios: build local con `release.local.properties` (ignorado por Git, IDs de producción); `BANNER_ADS_ENABLED=true`, `APP_OPEN_ADS_ENABLED=true`, `ADS_ENABLED=true`, `UMP_FLOW_ENABLED=true`. El AAB de CI no lleva IDs de producción (App ID de prueba y anuncios off).
- Verificación completa: `python3 tools/release/verify_release.py --aab ... --apk ... --bundletool ...` → `Release verification passed` (evidencia en `artifacts/release-2.6.4/verify.txt`).
- CI de la PR de release: build y job de emulador en verde en la ejecución previa (10m32s / 7m32s); ejecución final sobre el commit de documentación en curso.

## Suite y smoke en dispositivo

- **Suite instrumentada completa: 452/452 OK** en OnePlus NE2213 (231,9 s), tras desactivar UMP solo en builds instrumentados (`UMP_FLOW_ENABLED=false`) y estabilizar el scroll del test del álbum; el release y el debug normal mantienen UMP activo.
- **Smoke del APK release (modo avión, sin red):** instalado `2.6.4 (29)`; onboarding «Elige a tu compañero» → Corgi → «Dejarlo como Corgi» → Inicio; Ajustes abre con todas las secciones; Tienda abre con la copy por compañero («Ganas al menos 58 monedas/día con cada compañero»); sin crash/FATAL; App Open no elegible en el primer lanzamiento (`Launch 1; eligible=false`); errores de red de UMP esperados por modo avión.
- **No verificado en real:** compra/restauración con Play, UMP online en EEA, impresiones reales de banner/App Open, worker WorkManager en dispositivo, transferencia D2D/OEM.

## Cambios principales

- Interfaz: Ajustes en una pantalla, Tienda clara, Inicio jerárquico, iconos de moneda, contraste WCAG AA, estado seleccionado sin botón falso.
- Lógica 1: backup sin rollback de recompensas, monedero real, compras pendientes/ack, recordatorios opt-in y snooze 2 h, consentimiento UMP inmediato, selección/overlay, expedición y cooldown de medicina.
- Lógica 2: progreso/nivel visible, eventos de expedición/review persistentes, review atómico, cadencia de tesoros, guarda de reloj/economía por compañero, validación de backup, overlay oculto en checkout Play, polling fuera de main/adaptativo, D2D completo, endurecimiento tapjacking, rendimiento de overlay y viewport de Tela.
- Calidad/cumplimiento: IDs AdMob de producción fuera del repo, Data Safety/política/fichas actualizadas, CI con job de emulador para instrumentados core.

## Caveats / acciones del usuario

- Subir el AAB a pruebas internas en Play Console; revisar Data Safety/M7 (TFUA)/ficha de acceso de uso antes de producción.
- Validar compra/restauración/UMP/anuncios reales en EEA; repetir smoke online cuando interese (sin generar impresiones/ clics propios).
- B7: cifrado local no implementado (riesgo aceptado/documentado); M8/M9/M7 requieren revisión legal/Play Console.
