# Data safety review — PixelPals

**Review date:** 2026-12-16
**App version in repo:** 2.6.4 (`versionCode` 29) — en pruebas internas desde 2026-12-16
**Audience route prepared:** 13+
**Status:** Internal preparation only. Do not submit Play Console declarations from this document without checking the exact AAB, SDK versions and Play Console form preview. Local 2.6.4/29 AAB verified 2026-12-16 (`docs/RELEASE-2.6.4.md`) and uploaded to **internal testing** on 2026-12-16; Play Console declarations not submitted yet; review against the final AAB before production. **Nota 2.6.5:** AAB 2.6.5/30 construido localmente (Ads 25.6.0, Billing 9.2.1); las categorías de datos no cambian, pero esta declaración debe revisarse contra el formulario y el AAB final antes de subir/promover.

## SDK inventory

| SDK | Version in repo | Purpose |
|---|---:|---|
| Google Mobile Ads (AdMob) | `play-services-ads:25.4.0` | App Open and store banner advertising |
| User Messaging Platform (UMP) | `user-messaging-platform:4.0.0` | Consent and privacy options where required |
| Google Play Billing | `billing-ktx:9.1.0` | Coin packs and compatible premium entitlements |
| Google Play In-App Review | `review:2.0.2`, `review-ktx:2.0.2` | Official review flow after a positive moment |
| AndroidX WorkManager | `work-runtime-ktx:2.11.2` | Local scheduling of opt-in care reminders |

Release builds use no first-party analytics or crash-reporting SDK. Pet progress, homes, journal, coins, cosmetics, settings and review-eligibility state are stored on the device unless a Google SDK described below transmits data. Users may create a local progress copy from Settings; it is written to a destination they choose and is never sent to the developer.

## Proposed Play Console declarations

### Contains ads

- **Yes.** The app contains third-party ads: an App Open ad and a store banner.
- Declare Advertising ID use if the production configuration collects it through the Mobile Ads SDK. Purposes: advertising/marketing and, where applicable in the form, analytics and fraud prevention/security/compliance.

### Data Safety — AdMob / UMP

Google states that the Mobile Ads SDK automatically collects and shares IP address, user product interactions, diagnostic information and device/account identifiers for advertising, analytics and fraud prevention. Map that behaviour to the current form as follows and confirm each label in the form preview:

| Data type | Collected | Shared | Purposes to select/evaluate | Notes |
|---|---:|---:|---|---|
| Location → Approximate location | Yes | Yes | Advertising/marketing; Analytics; Fraud prevention, security and compliance | Derived from IP address. PixelPals does not request GPS location. |
| App activity → App interactions | Yes | Yes | Advertising/marketing; Analytics; Fraud prevention, security and compliance | App launches, taps and ad/product interactions handled by the SDK. |
| App info and performance → Diagnostics | Yes | Yes | Analytics; Advertising/marketing; Fraud prevention, security and compliance | SDK/app performance, hang rate, launch time and energy diagnostics. |
| App info and performance → Crash logs | Evaluate: likely yes | Evaluate: likely yes | Analytics; Fraud prevention, security and compliance | Current Google guidance includes crash logs in diagnostic information; confirm whether the form expects a separate declaration for this SDK/version. |
| Device or other IDs | Yes | Yes | Advertising/marketing; Analytics; Fraud prevention, security and compliance | Advertising ID, App Set ID and, if applicable, identifiers related to signed-in accounts on the device. |

For each declared type:

- **Encrypted in transit:** Yes, TLS for Mobile Ads SDK traffic.
- **Required or optional:** Do not mark optional merely because consent choices exist. Decide from the actual production flow: if ads are active and the user cannot use the relevant app experience without the SDK collecting the data, treat it as required for that functionality.
- **Deletion:** PixelPals has no account and can delete local app data by clearing storage/uninstalling. That does not delete data Google holds for ads or purchases. Do not promise in-app deletion of Google-held ad data unless a real request process exists; explain Google controls and the privacy contact instead.

### Google Play Billing

- PixelPals does not receive or store card details. Payment is handled by Google Play.
- The app receives purchase/entitlement state and purchase tokens, stores the local entitlement/balance needed to deliver the purchase, and returns tokens to Google Play to consume or acknowledge purchases.
- **Purchase history:** evaluate in the current form. If declared, mark collected for app functionality; do not claim sharing beyond Google Play's role in completing the transaction without confirming the form's service-provider/user-initiated transfer guidance.
- Restoring purchases only restores compatible non-consumable entitlements. Coins, Play entitlements, coin-bought pets/cosmetics and home decorations are local to the device; clearing app storage or uninstalling loses them unless the user restores compatible purchases from Google Play. The optional progress copy restores only earned progress (home/adoption details, diary, bonds, care stats, treasures, selected pet, optional name and equipped cosmetics already owned on the device) and excludes coins, purchases, coin-bought items, home decorations, payment data and purchase tokens.

### Google Play In-App Review

- PixelPals requests the official review flow after a positive in-app moment.
- The app does not receive the rating, review text or completion result.
- Eligibility state is local: last request timestamp, last app version requested, request count and a short-lived pending local event.
- Before submission, confirm the current Google Play SDK Index entry for `com.google.android.play:review` and update this review if it requires a declaration.

### Local-only data

The following are not declared as collected while they remain only on the device: selected pet, nicknames, progress, bond, homes/layouts, decorations, journal/memories, treasures, coin balance, cosmetic ownership, overlay preferences, reminder settings and review-eligibility state. They must still be explained in the privacy policy.

Overlay and usage-access signals are processed locally to draw the pet and adapt visibility. PixelPals must not upload names, text or content from other apps. The progress copy is created and imported only at the user's request, to a file or provider they select, and is not transmitted to the developer. If that behaviour changes, this review and the privacy policy must change before release.

## Cambios de la revisión 2.6.4 (2026-12-16)

- **Copia de progreso v2 (A1/A2):** el archivo contiene solo progreso ganado (hogares, diario, vínculos, estados, tareas, tesoros/colección, `PetProgress`, mascota seleccionada, nombre y cosméticos equipados). Sigue sin incluir monedero, derechos de Play, compras con monedas, decoración del hogar, datos de pago ni tokens de compra. La restauración conserva monedas/compras y fusiona el estado de recompensas de forma monótona para que una copia antigua no permita repetir tareas, hitos ni regalos; los starters y la decoración de expedición se recrean. El checksum detecta corrupción accidental, no autentica el archivo: es un archivo local elegido por el usuario, no un canal de confianza.
- **Compras pendientes:** la app guarda localmente en preferencias una marca de compras `PENDING`/liquidación pendiente (token y producto) para reintentar consume/acknowledge con Google Play. No se envía al desarrollador ni se incluye en la copia de progreso; se usa solo para completar la compra.
- **Publicidad UMP:** las opciones de privacidad están también en Ajustes; al retirar el consentimiento se destruye el banner ya cargado y se descarta el App Open retenido. App Open solo puede mostrarse en el primer primer plano del proceso, desde el tercer uso y dentro de una ventana breve. No cambia el inventario de SDKs ni se añaden analíticas propias.
- **Recordatorios:** opt-in explícito (aceptar la oferta tras cuidar o activar el switch); conceder el permiso de notificaciones por sí solo no activa avisos. La programación es local con WorkManager; no se recogen datos nuevos.
- **Acceso de uso:** se procesa localmente para ocultar la mascota cuando otra app está en primer plano (y mostrarla en el lanzador). La ficha de Play se ha alineado con este comportamiento real. No se leen ni suben nombres, texto o contenido de otras apps.
- **TFUA / edad:** la audiencia declarada es 13+. No se activa `setTagForUnderAgeOfConsent` ni tratamiento infantil por defecto; si se cambia la audiencia, se dirige a menores o la jurisdicción lo exige (p. ej. EE. UU./leyes estatales), hay que activar el tratamiento correspondiente en UMP/AdMob, revisar la política y actualizar Data Safety con asesoría legal.
- **Datos locales y D2D:** la base Room y las preferencias van sin cifrado adicional dentro del sandbox de Android; la copia JSON es sin cifrar y se guarda donde elige el usuario. `android:allowBackup=false` y las reglas de extracción excluyen el contenido de la app de cloud backup y device transfer. No hay backend ni sincronización.
- **ID de AdMob:** los IDs de producción ya no se versionan; se configuran en `release.local.properties` (ignorado por Git) o variables `PIXELPALS_ADMOB_*`. El AAB de release para Play debe construirse con esos IDs y comprobar que `BANNER_ADS_ENABLED`/`APP_OPEN_ADS_ENABLED` están activos; sin configuración, release usa el App ID de prueba con anuncios desactivados.

## Release gate

No release may ship until all of the following match the exact AAB:

1. Contains ads declaration.
2. Advertising ID declaration.
3. Data Safety form and public preview.
4. Target audience 13+ and content-rating questionnaire answers.
5. Privacy policy ES/EN published at the URL in Play Console.
6. Store listing ES/EN.
7. SDK versions in this document.

Any new SDK, major SDK update, new ad format, analytics/crash reporting, account system or server sync requires a fresh Data Safety and privacy review before release.

## Sources

- Google Mobile Ads SDK — Google Play data disclosure: https://developers.google.com/admob/android/privacy/play-data-disclosure
- Play Console Help — Manage target audience and app content settings: https://support.google.com/googleplay/android-developer/answer/9867159
- Play Console Help — Prepare your app for review: https://support.google.com/googleplay/android-developer/answer/9859455?hl=en-AU
