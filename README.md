# PixelPals

[Español](#español) | [English](#english)

Privacy Policy / Politica de Privacidad: [PRIVACY_POLICY.md](PRIVACY_POLICY.md)

---

## Español

PixelPals es una app Android de mascotas virtuales flotantes que viven sobre la pantalla mediante una superposición (overlay).  
Cada mascota tiene lógica de movimiento propia, animaciones, interacción táctil, cosméticos equipables y progreso persistente.

### Características principales

- **12 mascotas** con comportamientos personalizados (terrestres, voladoras, acuáticas y trepadoras de bordes).
- Servicio en primer plano para mantener el pet activo sobre otras apps, con visibilidad por política (solo lanzador con acceso de uso).
- Sistema de interacción táctil (tap, arrastre y fling con física por especie).
- **Tienda**: cosméticos (tint, aura, float), mascotas premium y monedas con monedero global (Room) + Google Play Billing.
- Álbum de tesoros con persistencia local (Room + `SharedPreferences`).
- Progreso de mascota (XP, minutos activos, interacciones, estado con decay, humor y vínculo).
- **Consumo mínimo**: frame pacing adaptativo (60/30/12 FPS), timestep fijo 1/60 s con acumulador, caches de bitmaps acotados (`LruCache`) y escrituras de progreso con batching.

### Stack técnico

- Kotlin
- `compileSdk 36`, `targetSdk 36`, `minSdk 26`
- Room (KSP) + Coroutines
- Foreground Service + Overlay (`SYSTEM_ALERT_WINDOW`, `specialUse`)
- Google Play Billing
- Release con R8 y `shrinkResources` activados; los frames se referencian directamente (`R.drawable.*`), sin `getIdentifier()`.

### Estructura del proyecto

- `app/src/main/java/com/pixelpals/app/`: `MainActivity`, `PetSelectionActivity`, `PetService`, `PetView` y soporte del overlay (`DesktopForegroundHelper`, `ScreenStateReceiver`).
- `app/src/main/java/com/pixelpals/app/core/`: dominio (`PetType`, `PetState`), física (`MotionEngine`, `PetBounds`, `MokiMotionController`), analytics y servicios (`AppServices`).
- `app/src/main/java/com/pixelpals/app/feature/overlay/behavior/`: lógica por mascota (`BaseBehavior` + 12 behaviors) y contrato con la vista (`PetViewBridge`).
- `app/src/main/java/com/pixelpals/app/feature/store/`: tienda (cosméticos, mascotas, monedas) y billing.
- `app/src/main/java/com/pixelpals/app/feature/treasure/`: álbum de tesoros.
- `app/src/main/java/com/pixelpals/app/data/`: catálogos, prefs y repositorios (`PixelPalsRepository`, `PetProgress`).
- `app/src/main/java/com/pixelpals/app/database/`: entidades Room y DAOs.
- `app/src/main/java/com/pixelpals/app/status/`: dashboard de estado, humor, cuidados y vínculo.
- `app/src/main/assets/pets/`: atlas por mascota (`*_sheet_v1.json` + PNG), referenciados desde los behaviors.
- `tools/`: scripts de importación y validación de assets (PIL).

### Versión en el repositorio (referencia)

Definidas en [`app/build.gradle.kts`](app/build.gradle.kts):

- `versionName`: `2.7.31`
- `versionCode`: `66` (versión del repositorio; no necesariamente la publicada en Play. Play exige subir el código en cada nuevo envío)

### Requisitos

- JDK 17 o superior (CI usa JDK 17; `gradle/gradle-daemon-jvm.properties` fija toolchain 21, que Gradle puede auto-provisionar)
- Android SDK (instalar la plataforma de `compileSdk`, p. ej. Android API 36)
- Gradle Wrapper incluido (`./gradlew`)
- Dispositivo físico o emulador Android 8.0+ (`minSdk` 26).

### Configuración local

Crea o verifica `local.properties`:

```properties
sdk.dir=/ruta/a/Android/Sdk
```

### Build e instalación

Debug:

```bash
./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

Release:

```bash
./gradlew :app:assembleRelease
./gradlew :app:bundleRelease
```

Salidas típicas:

- APK: `app/build/outputs/apk/release/`
- AAB: `app/build/outputs/bundle/release/`

Tests:

```bash
./gradlew testDebugUnitTest               # tests JVM (motor físico, etc.)
./gradlew connectedDebugAndroidTest       # tests instrumentados (requiere dispositivo/emulador)
```

### Publicidad (AdMob)

La app muestra un **App Open desde el tercer uso, como máximo una vez por proceso**, y la tienda conserva un **banner adaptativo no inmersivo** al pie (`StoreFragment`; `StoreActivity` solo redirige por compatibilidad). El App Open nunca se dispara al mostrar mascotas ni al abrir el overlay flotante. Funcionamiento por build:

- **Debug**: banner y App Open están habilitados. App Open usa siempre la unidad de prueba de Google, está activo por defecto en instalaciones debug, se desactiva automáticamente al construir pruebas instrumentadas (que tampoco muestran el formulario UMP, para que los tests de UI sean deterministas) y puede controlarse con `-Ppixelpals.ads.debugAppOpen=false`. El banner usa la unidad configurada por propiedad/entorno o, si no hay ninguna, el ID de prueba de Google; no configures IDs reales para probar en tus dispositivos.
- **Release**: los IDs de producción **no se versionan**. Se leen de `release.local.properties` (ignorado por Git; copia `release.local.properties.example`), de propiedades de Gradle o de variables `PIXELPALS_ADMOB_*`. Si faltan, el build release usa el App ID de prueba de Google con anuncios desactivados (fail-closed) y emite un aviso; el AAB de CI no es apto para producción. Con IDs configurados, banner y App Open quedan habilitados y App Open se muestra desde el tercer uso y como máximo una vez por proceso.

No existe una compra de monedas para eliminar anuncios; la tienda solo contiene mascotas premium, cosméticos y packs de monedas.

Para activar anuncios reales:

1. Crea la cuenta en [admob.google.com](https://admob.google.com) (se puede vincular a una cuenta AdSense existente). Si la app está en prueba cerrada y Play no la detecta, añádela manualmente con el nombre y paquete (`com.pixelpals.app`).
2. En AdMob: **Apps** → tu app → **Ad units** → crea un **Banner adaptativo** (anclado).
3. Configura las unidades en `release.local.properties` (recomendado; ignorado por Git, ver `release.local.properties.example`) o en `gradle.properties`/variables de entorno (NO comitear estos valores):

```properties
pixelpals.admob.appId=ca-app-pub-XXXXXXXXXXXXXXXX~XXXXXXXX
pixelpals.admob.bannerId=ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXX
pixelpals.admob.appOpenId=ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXX
```

Para el vídeo voluntario de 6 monedas, configurar una [unidad de recompensa independiente](docs/monetizacion/RECOMPENSAS-ANDROID.md). Ejecutar `./gradlew :app:checkMonetizationRelease --continue` en el entorno de distribución para validar el bloque de monedas y la clave pública de facturación.

3b. **app-ads.txt**: sube el archivo [`app-ads.txt`](app-ads.txt) (en la raíz del repo) a un dominio web propio y verifícalo en AdMob (**Settings → Website verification**). En apps Android este archivo NO puede ir dentro del APK: Google lo lee desde `https://tu-dominio.com/app-ads.txt`.

4. Antes de cualquier envío a Play, alinea **Contiene anuncios**, Advertising ID, Data Safety, público objetivo 13+, política de privacidad y ficha con el AAB exacto según [`play-store/data-safety-review.md`](play-store/data-safety-review.md). El SDK UMP ya está integrado para el consentimiento EEE/UK.

> **Importante**: durante pruebas con anuncios reales (closed testing incluida), no generar impresiones/clicks desde tus propios dispositivos (riesgo de suspensión de cuenta). Usa los test ads del build debug o [Ad Inspector](https://support.google.com/admob/answer/13072382).

### Verificación de compras (Play Billing)

Cada compra de Google Play se verifica en local antes de acreditar monedas, cosméticos o derechos: se comprueba la firma **RSA (PKCS#1 v1.5)** de `Purchase.originalJson` con la clave pública de Play. Si la clave no está configurada o no es válida, la tienda **falla cerrada**: no muestra packs ni permite comprar o restaurar, para no aceptar recibos sin verificar. El billing de prueba de los builds debug no pasa por esta verificación.

Cómo configurarla:

1. En Play Console: **Monetización con Play** → **Configuración de monetización** → **Licencias y facturación integrada en la app** → copia la **clave pública RSA codificada en Base64**.
2. Defínela como variable de entorno `PIXELPALS_PLAY_PUBLIC_KEY` o en `gradle.properties`:

```properties
pixelpals.play.publicKey=MIICIjANBgkqhkiG9w0BAQEFAAOCAg8A...
```

La clave pública no es un secreto; no la confundas con las contraseñas del keystore. Si compilas release sin ella, Gradle emite un aviso y la tienda queda deshabilitada hasta configurarla. Antes de publicar, prueba una compra con una cuenta de prueba de licencias y «Restaurar compras».

**Mitigación parcial (decisión 2026-12-15):** mientras no haya volumen de compras que lo justifique, se pospone el backend. Esta verificación local rechaza recibos manipulados, pero un APK modificado o un dispositivo rooteado puede saltársela; no cubre reembolsos/contracargos ni sincroniza entre dispositivos. La verificación definitiva de recibos y, si se decide, Play Games para progreso en la nube se retomarán cuando haya compras reales o crecimiento.

### Permisos sensibles

- `SYSTEM_ALERT_WINDOW`: necesario para mostrar la mascota flotante.
- `POST_NOTIFICATIONS`: para notificaciones (Android 13+).
- `PACKAGE_USAGE_STATS`: opcional; solo detecta si el lanzador está en primer plano para ocultar el pet sobre otras apps.
La app no está diseñada para capturar contraseñas, texto sensible ni contenido privado de otras apps.

### Google Play Submission Notes (ES)

Texto recomendado para la ficha o formulario de revisión:

**Uso de superposición (`SYSTEM_ALERT_WINDOW`)**
- La función principal de la app es mostrar una mascota virtual flotante en pantalla.
- Este permiso se usa exclusivamente para dibujar la mascota y sus animaciones sobre otras apps.
- No se utiliza para leer contenido de otras apps, capturar texto ni interactuar con contraseñas.

**Declaración de privacidad**
- No se venden datos personales.
- El usuario puede desactivar permisos en cualquier momento desde Ajustes.
- Si no se concede overlay, la app puede funcionar con experiencia limitada.

### Estado del proyecto

V1 estable; versiones recientes alineadas con **Google Play** (`targetSdk 36`, documentación y política de privacidad).  
Línea de trabajo actual: física por especies (perfiles terrestre/volador/acuático sobre el núcleo compartido `PetBounds` + `MotionEngine`).

---

## English

PixelPals is an Android virtual pet app that displays floating pets on top of other apps using an overlay.  
Each pet has its own movement logic, animation set, touch interactions, equippable cosmetics, and persistent progression.

### Main features

- **12 pets** with custom behaviors (ground, flying, aquatic, and edge-crawling species).
- Foreground service to keep pets active above other apps, with policy-based visibility (launcher-only when usage access is granted).
- Touch interactions (tap, drag, and species-aware fling physics).
- **Store**: cosmetics (tint, aura, float), premium pets, and coins with a global wallet (Room) + Google Play Billing.
- Treasure album with local persistence (Room + `SharedPreferences`).
- Pet progression (XP, active minutes, interactions, decaying stats, mood, and bond).
- **Low consumption**: adaptive frame pacing (60/30/12 FPS), fixed 1/60 s timestep with accumulator, bounded bitmap caches (`LruCache`), and batched progress writes.

### Tech stack

- Kotlin
- `compileSdk 36`, `targetSdk 36`, `minSdk 26`
- Room (KSP) + Coroutines
- Foreground Service + Overlay (`SYSTEM_ALERT_WINDOW`, `specialUse`)
- Google Play Billing
- Release with R8 and `shrinkResources` enabled; frames are referenced directly (`R.drawable.*`), no `getIdentifier()`.

### Project structure

- `app/src/main/java/com/pixelpals/app/`: `MainActivity`, `PetSelectionActivity`, `PetService`, `PetView`, and overlay support (`DesktopForegroundHelper`, `ScreenStateReceiver`).
- `app/src/main/java/com/pixelpals/app/core/`: domain (`PetType`, `PetState`), physics (`MotionEngine`, `PetBounds`, `MokiMotionController`), analytics, and services (`AppServices`).
- `app/src/main/java/com/pixelpals/app/feature/overlay/behavior/`: per-pet logic (`BaseBehavior` + 12 behaviors) and the view contract (`PetViewBridge`).
- `app/src/main/java/com/pixelpals/app/feature/store/`: store (cosmetics, pets, coins) and billing.
- `app/src/main/java/com/pixelpals/app/feature/treasure/`: treasure album.
- `app/src/main/java/com/pixelpals/app/data/`: catalogs, prefs, and repositories (`PixelPalsRepository`, `PetProgress`).
- `app/src/main/java/com/pixelpals/app/database/`: Room entities and DAOs.
- `app/src/main/java/com/pixelpals/app/status/`: status dashboard, mood, care, and bond.
- `app/src/main/assets/pets/`: per-pet atlases (`*_sheet_v1.json` + PNG), referenced from behaviors.
- `tools/`: asset import and validation scripts (PIL).

### Repository version (reference)

Defined in [`app/build.gradle.kts`](app/build.gradle.kts):

- `versionName`: `2.7.31`
- `versionCode`: `66` (repository version; not necessarily the version published on Play. Play requires a higher code for each new upload)

### Requirements

- JDK 17 or newer (CI uses JDK 17; `gradle/gradle-daemon-jvm.properties` pins a toolchain 21 that Gradle can auto-provision)
- Android SDK (install the `compileSdk` platform, e.g. Android API 36)
- Included Gradle Wrapper (`./gradlew`)
- Android 8.0+ device or emulator (`minSdk` 26).

### Local setup

Create or verify `local.properties`:

```properties
sdk.dir=/path/to/Android/Sdk
```

### Build and install

Debug:

```bash
./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

Release:

```bash
./gradlew :app:assembleRelease
./gradlew :app:bundleRelease
```

Typical outputs:

- APK: `app/build/outputs/apk/release/`
- AAB: `app/build/outputs/bundle/release/`

Tests:

```bash
./gradlew testDebugUnitTest               # JVM tests (physics engine, etc.)
./gradlew connectedDebugAndroidTest       # instrumented tests (requires device/emulator)
```

### Google Play (AAB)

Current Play policy requires **minimum target API 36**; this project uses `targetSdk 36`.

- Build: `./gradlew :app:bundleRelease`
- The release task requires the configured release keystore and writes
  `app/build/outputs/bundle/release/app-release.aab`.
- **Do not upload** an AAB signed only with the **debug** key; Play will reject it.
- Sign with your **release keystore** (or configure `signingConfigs.release` in Gradle and use Play App Signing).
- Each upload needs a **higher `versionCode`** than the last one accepted in the console.

### Advertising (AdMob)

The app shows an **App Open ad from the third use, at most once per process**, and the store shows a **non-intrusive adaptive banner** at the bottom (`StoreFragment`; `StoreActivity` is a compatibility redirect). The App Open ad is never triggered when pets are rendered or when the floating overlay opens. Behavior per build:

- **Debug**: banner and App Open are enabled. App Open always uses Google's test unit, is enabled by default in debug installs, is automatically disabled when building instrumented tests (which also skip the UMP form so UI tests are deterministic), and can be controlled with `-Ppixelpals.ads.debugAppOpen=false`. The banner uses the unit configured by property/environment or, if none is configured, Google's test ID; do not configure production IDs for testing on your own devices.
- **Release**: production IDs are **not versioned**. They are read from `release.local.properties` (gitignored; copy `release.local.properties.example`), Gradle properties or `PIXELPALS_ADMOB_*` environment variables. If missing, the release build falls back to Google test App ID with ads disabled (fail-closed) and logs a warning; the CI AAB is not production-ready. With IDs configured, banner and App Open are enabled and App Open shows from the third use, at most once per process.

There is no coin purchase to remove ads; the store only contains premium pets, cosmetics, and coin packs.

To enable real ads:

1. Create the account at [admob.google.com](https://admob.google.com) (can be linked to an existing AdSense account). If the app is in closed testing and Play does not detect it, add it manually with name and package (`com.pixelpals.app`).
2. In AdMob: **Apps** → your app → **Ad units** → create an **Adaptive banner** (anchored).
3. Configure the units in `release.local.properties` (recommended; gitignored, see `release.local.properties.example`) or in `gradle.properties`/environment variables (do NOT commit these values):

```properties
pixelpals.admob.appId=ca-app-pub-XXXXXXXXXXXXXXXX~XXXXXXXX
pixelpals.admob.bannerId=ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXX
pixelpals.admob.appOpenId=ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXX
```

For the optional six-coin video, configure a [dedicated rewarded unit](docs/monetizacion/RECOMPENSAS-ANDROID.md). Run `./gradlew :app:checkMonetizationRelease --continue` in the distribution environment to check the coin unit and the Play Billing public key.

3b. **app-ads.txt**: host the [`app-ads.txt`](app-ads.txt) file (repo root) on your own web domain and verify it in AdMob (**Settings → Website verification**). For Android apps this file CANNOT ship inside the APK: Google reads it from `https://your-domain.com/app-ads.txt`.

4. Before any Play submission, align **Contains ads**, Advertising ID, Data Safety, target audience 13+, privacy policy and store listing with the exact AAB as described in [`play-store/data-safety-review.md`](play-store/data-safety-review.md). The UMP SDK is already integrated for EEA/UK consent.

> **Important**: when testing with real ads (including closed testing), do not generate impressions/clicks from your own devices (account suspension risk). Use the debug build's test ads or [Ad Inspector](https://support.google.com/admob/answer/13072382).

### Purchase verification (Play Billing)

Every Google Play purchase is verified locally before coins, cosmetics or entitlements are granted: the **RSA (PKCS#1 v1.5)** signature of `Purchase.originalJson` is checked against the Play public key. If the key is missing or invalid, the store **fails closed**: it does not show packs and refuses purchases/restores instead of accepting unverified receipts. Debug builds use test billing and do not go through this check.

To configure it:

1. In Play Console: **Monetize with Play** → **Monetization setup** → **Licensing & in-app billing** → copy the **Base64-encoded RSA public key**.
2. Set `PIXELPALS_PLAY_PUBLIC_KEY` or add to `gradle.properties`:

```properties
pixelpals.play.publicKey=MIICIjANBgkqhkiG9w0BAQEFAAOCAg8A...
```

The public key is not a secret; do not confuse it with keystore passwords. Building a release without it emits a Gradle warning, and the store remains disabled until it is configured. Before publishing, test a purchase with a license-test account and try "Restore purchases".

**Partial mitigation (decision 2026-12-15):** the backend is deferred until purchase volume justifies it. This local check rejects tampered receipts, but a modified APK or rooted device can bypass it; it does not handle refunds/chargebacks or sync across devices. Server-side receipt verification and, if chosen, Play Games cloud progress will be revisited when real purchases or growth justify it.

### Sensitive permissions

- `SYSTEM_ALERT_WINDOW`: required to render floating pets.
- `POST_NOTIFICATIONS`: notifications support (Android 13+).
- `PACKAGE_USAGE_STATS`: optional; only detects when the launcher is in the foreground to hide the pet over other apps.
The app is not intended to capture passwords, sensitive text, or private content from other apps.

### Google Play Submission Notes (EN)

Suggested wording for store listing or review forms:

**Overlay permission (`SYSTEM_ALERT_WINDOW`)**
- The app's core feature is displaying a floating virtual pet on top of other apps.
- This permission is used strictly to render the pet and its animations.
- It is not used to read other apps' content, capture text, or interact with passwords.

**Privacy statement**
- No personal data is sold.
- Users can revoke permissions at any time in system settings.
- If overlay permission is denied, the app can still run with limited experience.

### Project status

V1 stable; recent releases aligned with **Google Play** (`targetSdk 36`, docs and privacy policy).  
Current work line: species-aware physics (ground/flying/aquatic profiles over the shared `PetBounds` + `MotionEngine` core).
