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

`TelaWebOverlayController`/`TelaWebView` son una vista Canvas propia que dibuja el hilo de seda; no hay
`android.webkit.WebView` en la app, así que no hay proceso de renderer ni overhead de WebView. El riesgo
de memoria de Tela son sus assets (11 MB) y su atlas. `HomeSceneReleaseTest` cubre el ciclo
liberación/recarga de Tela (sin aserción de píxeles en el preview: su encuadre de reposo no pinta en
el harness desacoplado).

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
(`HomeSceneReleaseTest` 2/2 y prueba manual de vuelta a Inicio). Para cuantificar el efecto
real: medir con Tela/WebView y mascotas de assets grandes, y usar Android vitals tras
internal testing (P90 diario/7 días).

## Pendiente / siguientes pasos

- Medir Tela y mascotas con assets grandes (Tela 11 MB, Ginger 7,6, Lumi 6,9, Taro 6,4) en release real.
  Tela ya está cubierta en el test de liberación; falta el dato de PSS/bitmaps en dispositivo.
- Medir el efecto del trim de caches del overlay en release (visible → oculto → background).
- Baseline Profile (arranque/ART) y revisión de Android vitals tras internal testing.
- Repetir medición con growth WIP antes de integrarlo.
