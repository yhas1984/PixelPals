# Memoria y bitmaps: requisitos de Play (2027) y política de PixelPals

## Requisito de Google Play (deadline 2027-02-15)

Fuente: [Developer Program announcement (9 dic 2026)](https://support.google.com/googleplay/android-developer/answer/19029379),
[plazos](https://support.google.com/googleplay/android-developer/table/12921780) y
[Android vitals](https://developer.android.com/google/play/vitals).

- **Memoria (Anonymous RSS + Swap):** umbrales P90 diarios / 7 días según RAM y estado.
  En apps, para equipos de 4 GB: 2,00 GB foreground / 1,00 GB servicios percibidos / 1,00 GB background;
  sube con la RAM (8 GB: 2,25 / 1,50 / 1,50 GB). En equipos ≤4 GB no hay umbral de RSS.
- **Bitmaps:** 200 MB en servicios percibidos y background; 400 MB en cached; sin umbral en foreground.
- **DEX:** apps con >10 MB de DEX necesitan ≥25% de cobertura de optimización, shrinking y ofuscación (R8).
  Nuestro DEX de 2.6.2 es 6,71 MB: no aplica; el gate de release lo comprueba.

## Dónde se retienen bitmaps en PixelPals

| Componente | Atlases/bitmaps | Liberación |
|---|---|---|
| `HomeSceneView` (Inicio) | `HomeLocomotion` (frames + `HomeRestArtwork`) | **`releasePet()` en `LivingHomeFragment.onStop`; recarga en `onResume`** |
| `OnboardingPetAnimationView` | `HomeSceneView` rest preview | `release()` al reciclar holder / cerrar diálogo |
| Overlay `PetView` + `BaseBehavior` | atlas/frames por comportamiento | `destroy()` en `onDetachedFromWindow`; caches acotadas (FRAME 24 MB, ATLAS 64 MB, HIT 8 MB); **trim de caches al ocultarse y en `onTrimMemory(UI_HIDDEN)`** |
| Overlay `TelaWebOverlayController` | vista Canvas propia (hilo de seda), **no Android WebView** | `setVisible(false)` oculta la vista; `destroy()` al quitar overlay |
| `ScheduledPetSleep` | `HomeLocomotion` propio | se libera al destruirse `PetView` (overlay) |
| Cuidados (`CareStageView`) | poses de cuidado | suelta referencias al ocultar/cerrar |
| Store / Pals / Tesoros / postales | sprites de catálogo / bitmap de postal | vistas de corta vida; postal reciclada tras compartir |

## Política de Inicio

1. Al pasar la app a segundo plano (`onStop`), `LivingHomeFragment` cancela la carga, llama a
   `HomeSceneView.releasePet()` y marca el escena como liberada. Se sueltan los frames de
   `HomeLocomotion` y `HomeRestArtwork`, además de estado transitorio de Tela/Yuki/árbol.
2. Al volver (`onResume`), se reanuda la escena y se recarga la mascota actual con `loadScene`.
3. `HomeSceneView.loadPet` usa una generación: si hubo `releasePet()` o una carga más nueva
   mientras el atlas se decodificaba, el resultado tardío se descarta y no se retiene.
4. El ticker se cancela al liberar; no se dibuja ninguna mascota obsoleta.

## Política de overlay

1. Al ocultarse el overlay (`applyPetOverlayVisible(false)`: app propia en primer plano, pantalla apagada,
   sala de cuidados, expedición u ocultación manual), se pausa la animación y se llama a
   `PetView.trimMemoryCaches()`.
2. `BaseBehavior.trimMemoryCaches()` vacía `FRAME_CACHE`, `ATLAS_CACHE` y `HIT_MASK_CACHE` **sin reciclar**
   bitmaps: el comportamiento activo conserva sus propias referencias a frames/atlas, así que puede
   seguir dibujando; solo se sueltan las entradas no usadas para que las recoja el GC. Las caches se
   repueblan al volver a mostrarse, sin recargar el comportamiento activo.
3. `PixelPalsApplication.onTrimMemory(UI_HIDDEN)` repite el trim en background/cached.
4. `OverlayCacheTrimTest` verifica que el trim vacía las caches y que el comportamiento activo sigue
   dibujando sin crash (y se destruye después).

### Tela no usa WebView

`TelaWebOverlayController`/`TelaWebView` son una vista Canvas propia que dibuja el hilo de seda; Tela no
crea ningún WebView. El riesgo de memoria de Tela son sus assets (11 MB) y su atlas. `HomeSceneReleaseTest`
cubre el ciclo liberación/recarga de Tela (sin aserción de píxeles en el preview: su encuadre de reposo
no pinta en el harness desacoplado).

Sí existe un proceso sandbox de WebView de Chromium asociado al arranque de la app (consentimiento
UMP/anuncios; no de Tela): en la medición de abajo pesó **5,5 MB de PSS / 133,5 MB de RSS** y se creó
a la vez que el proceso principal. Lo sumamos aparte al total de la app.

## Medición local (release, OnePlus NE2213 8 GB, Corgi)

Antes del cambio (AAB 2.6.2):

| Estado | PSS | RSS | Native Heap | Graphics |
|---|---:|---:|---:|---:|
| Onboarding | 116,6 MB | 306,6 MB | 39,7 MB | 2,2 MB |
| Inicio | 78,2 MB | 269,3 MB | 30,9 MB | 3,6 MB |
| Background/cached sin overlay | 68,2 MB | 254,7 MB | 21,3 MB | 2,1 MB |
| Overlay activo | 92,9 MB | 277,2 MB | 39,5 MB | 2,9 MB |

Después del cambio (build release de la rama, mismo dispositivo y Corgi):

| Estado | PSS | RSS | Native Heap | Graphics |
|---|---:|---:|---:|---:|
| Inicio (Corgi) | 83,8 MB | 272,3 MB | 31,6 MB | 3,6 MB |
| Background +6 s | 76,5 MB | 265,2 MB | 31,2 MB | 2,3 MB |
| Background +25 s (tras GC) | 62,7 MB | 248,3 MB | 9,6 MB | 2,1 MB |
| Vuelta a Inicio (recarga) | 77,4 MB | 266,1 MB | 25,8 MB | 3,5 MB |

La vuelta a Inicio redibuja a Corgi en menos de ~0,65 s (capturas `return-*.png`), sin hueco visible.

**Nota de medición:** el A/B de `dumpsys meminfo` en background es ruidoso (GC, caches de
Java/anuncios y política del OEM); en una comparación larga el build antiguo también
terminó bajando de Native Heap al soltar la escena de cuidados, y las cifras de PSS
oscilaron entre ~57 y ~95 MB según el momento. Por eso **no atribuimos al cambio un delta
concluyente de PSS en Corgi**; lo que sí está verificado es la semántica de liberación/recarga
(`HomeSceneReleaseTest` 3/3, incluida Tela, y prueba manual de vuelta a Inicio). Para cuantificar
el efecto real: medir con mascotas de assets grandes y usar Android vitals tras internal testing
(P90 diario/7 días).

## Medición Tela (release de perfilado, OnePlus NE2213 8 GB)

Procedimiento: build release con el mismo R8/código y versión 2.6.2/27, firmada con la keystore temporal
y con `debuggable=true` **solo** para poder sembrar por `run-as` la propiedad de Tela (es premium:
`owned_product` con `source=soft_currency`, selección y filas por defecto de vínculo/estado/hogar; sin
compra real). Modo avión; sin impresiones de anuncios. Los numeros son de `dumpsys meminfo` del proceso
principal; el sandbox WebView de UMP/anuncios se mide aparte.

| Estado | PSS | RSS | Native Heap | Java Heap | Graphics |
|---|---:|---:|---:|---:|---:|
| Inicio Tela (foreground) | 101,1 MB | 297,7 MB | 28,4 MB | 19,5 MB | 3,6 MB |
| Tela background +30 s | 97,1 MB | 288,6 MB | 28,2 MB | 11,1 MB | 2,4 MB |
| Tela background +90 s | 93,1 MB | 273,8 MB | 22,0 MB | 9,7 MB | 3,4 MB |
| Tela vuelta a Inicio | 96,1 MB | 287,7 MB | 23,5 MB | 13,3 MB | 3,7 MB |
| Tela overlay activo +25 s | 138,8 MB | 324,1 MB | 62,4 MB | 13,0 MB | 2,7 MB |
| App en primer plano con overlay oculto (trim) | 138,3 MB | 323,7 MB | 60,9 MB | 13,4 MB | 3,2 MB |
| Vuelta a overlay activo | 136,3 MB | 321,7 MB | 60,5 MB | 12,5 MB | 2,5 MB |

- Sandbox WebView (UMP/anuncios, presente desde el arranque; no es Tela): **5,5 MB PSS / 133,5 MB RSS**
  (Native 1,6 MB). Sumado al proceso principal, el peor estado medido (overlay Tela activo) queda en
  **~144,3 MB PSS / ~457,7 MB RSS** totales de la app; el Native Heap (~62,4 MB) sigue lejos del umbral
  de 200 MB de bitmaps y el PSS lejos de 1,5–2,25 GB.
- Tela añade ~46 MB de PSS y ~23 MB de Native Heap respecto al overlay Corgi de la línea base; aun así
  el margen es amplio. Al volver a Inicio se redibuja en ~5 s de espera (sin medir latencia exacta).
- En la medición, el overlay oculto dentro de la app conserva el comportamiento activo (y sus bitmaps);
  el trim solo suelta caches no usadas, así que no se aprecia una bajada de PSS atribuible al trim.

**Caveats:** build de perfilado con `debuggable=true` (mismo R8; `BuildConfig.DEBUG=false`), una sola
pasada, `dumpsys` ruidoso y dispositivo/ROM concretos. La medición definitiva es Android vitals
(P90 diario/7 días) tras internal testing con una build release sin flags de depuración.

## Medición de otras mascotas grandes (release de perfilado, 8 GB)

Mismo procedimiento que Tela (release de perfilado con R8, `debuggable=true` solo para sembrar la
selección/propiedad por `run-as`; Taro y Lumi son premium, Ginger es base; modo avión).

| Mascota | Inicio foreground PSS / Native | Background +35 s PSS / Native | RSS foreground | Java foreground |
|---|---:|---:|---:|---:|
| Lumi (6,9 MB assets) | 96,2 / 26,0 MB | 89,0 / 19,7 MB | 297,4 MB | 16,8 MB |
| Taro (6,4 MB assets) | 105,3 / 24,8 MB | 92,2 / 23,8 MB | 294,4 MB | 29,0 MB |
| Ginger (7,6 MB assets) | 100,8 / 22,0 MB | 88,4 / 20,6 MB | 290,2 MB | 27,0 MB |

- Las tres quedan en el mismo rango que Corgi/Tela en Inicio y background; **el peor estado medido
  sigue siendo el overlay de Tela** (~144,3 MB PSS / ~457,7 MB RSS totales con WebView sandbox).
- No se midió overlay de Lumi/Taro/Ginger (solo Tela); Tela tiene los assets más grandes (11 MB) y
  el overlay es el estado más exigente, así que se usó como caso conservador.
- Vuelta a Inicio de Lumi: 93,4 MB PSS / 20,1 MB Native (redibuja correctamente).

## Cómo funciona Android vitals (para validar tras la subida)

- **Origen de datos**: usuarios que aceptan compartir "Uso y diagnóstico" en un subconjunto de
  dispositivos y versiones; solo builds instaladas desde Play; excluye dispositivos no certificados.
  La app no necesita integrar SDK: Play recoge las métricas. Se actualiza a diario; Play Console
  muestra 90 días y la Reporting API 3 años.
- **Agregación**: los muestreos diarios se resumen por percentiles (P50/P90/P99) y por bucket de RAM;
  por defecto se muestra un resumen de 28 días, y Play generalmente evalúa los últimos 28 días.
  Los **nuevos requisitos de memoria se evalúan con el P90 diario en una ventana móvil de 7 días**.
- **Estados** (por `oom_score_adj` del proceso, no por `RunningAppProcessInfo`): Foreground (0–199),
  User-perceived services (200–249), Background (250–699 y 800–899), Cached (700–799 y 900–999).
  Un proceso único justo tras `onPause/onStop` puede caer temporalmente en User-perceived services.
- **Métricas**: `Memory usage (Anonymous RSS + Swap)` = memoria no respaldada por fichero (Java/Kotlin,
  nativa, swap/zRAM), la parte no evictable; y `Bitmap memory usage` (asignaciones de bitmap).
- **Dónde verlo**: Play Console → Monitorizar y mejorar → Android vitals → Overview → Memory;
  detalle por estado/RAM/proceso. DEX: App bundle explorer (tamaño y % de optimización/shrinking/ofuscación).
- **Cómo validar antes de producción**: subir el AAB a internal testing (los testers deben instalar
  desde Play y tener "Uso y diagnóstico" activo). La ayuda de Performance Tuner indica que en internal
  track se muestran los datos sin el umbral mínimo de sesiones; en closed/open/producción se exige una
  muestra estadísticamente significativa. Para un P90 de 7 días representativo hace falta muestra y
  varios días; el profiling local (este documento) es una pre-comprobación, no la métrica oficial.
- **Si se supera el umbral**: avisos/alerta en Play Console y posible reducción de visibilidad o de
  capacidades de publicación (límites de actualización, pausa de nuevas instalaciones) desde febrero
  de 2027; Play avisa por email con pasos de resolución. Puede actuar antes ante picos.

## Pendiente / siguientes pasos

- **2.6.4/29 subido a internal testing el 2026-12-16.** Primera consulta de Android Vitals (16:58 UTC):
  0 filas en todas las métricas (aún sin muestras; ver `artifacts/vitals-2.6.4/REPORT.md`). Siguiente:
  testers instalan desde Play con "Uso y diagnóstico" activo, esperar 24–72 h y revisar Memory en Android
  vitals (P90 diario, ventana de 7 días) antes de promover a producción; consultas programadas a 24 h y 48 h.
- Aislar el efecto del trim de caches del overlay en release (visible → oculto → background); en la
  medición de Tela el overlay oculto conserva el comportamiento activo y no se pudo separar del GC.
- Baseline Profile (arranque/ART) y repetir medición con growth WIP antes de integrarlo.
- Si se mide overlay de Lumi/Taro/Ginger, usar el mismo procedimiento de perfilado.
