# Bloop A — preview debug-only

Rama: `demo/bloop-a-debug` (creada desde `feat/home-objects-3d`; no fusionada ni publicada).

## APK

- Archivo: `artifacts/bloop-a-debug/PixelPals-2.6.5-bloopA-debug.apk`
- Paquete: `com.pixelpals.app.debug` (firma debug; re-firmada con la misma clave que la instalación previa para permitir `adb install -r`).
- SHA-256: `e3bf1491325ed20e77486286dc2a5ab8b5d4621bab4c4a05ab4c248cd69a2cd9`
- Instalación: `adb install -r artifacts/bloop-a-debug/PixelPals-2.6.5-bloopA-debug.apk` o pasando el APK al dispositivo.

## Qué incluye

- La integración 3D de hogar y objetos de `feat/home-objects-3d` (commit `a06cfd7`).
- Preview de Bloop A en builds **debug** (`BuildConfig.DEBUG`):
  - **Hogar**: Bloop A en lugar de la animación 2D (ya existente).
  - **Cuidados** (`CareStageView` / `CareSceneRenderer`): fondo 3D, Bloop A con poses por acción, cama/juguete/cuenco 3D y herramientas 3D; iconos de la bandeja de acciones también 3D.
  - **Escritorio** (`PetView`): Bloop A en reposo/camino, pose de dormir en descanso programado y render 3D en cuidados de escritorio.
  - **Nube de cuidados** (`CorgiCareCloudView`): iconos de acciones 3D (cuenco, juguete, cama, mano, esponja, cuchara).
- Release no se ve afectada: todo el camino de Bloop A está bajo `BuildConfig.DEBUG`.
- Ficheros nuevos: `home3d/pets/bloop_a_*.webp`, `home3d/care/{pet_hand,clean_sponge,medicine_spoon}.webp` y `Bloop3dPreview.kt`.

## Cómo verlo

1. Abrir la app y entrar en Inicio con **Bloop** como mascota activa.
2. Probar el hogar (Bloop A), abrir **Spend time together** (cuidados 3D) y **Take to my desktop** (escritorio); tocar la mascota flotante abre la nube de cuidados 3D.

## Límites

- Bloop A usa **poses estáticas** (idle, feliz, tímido, dormido, juguetón, cuidado) extraídas del piloto de poses; no son aún las hojas de animación de producción.
- Las herramientas de cuidado de la nube/bandeja usan el cuenco, juguete y cama de Bloop para Feed/Play/Rest, y mano/esponja/cuchara 3D genéricas para Pet/Clean/Medicine.
- El retrato de Bloop en onboarding/selección y el dream-cloud de sueño siguen con el arte anterior.
- El resto de mascotas, `GARDEN`/`NIGHT`, recuerdos/postales y cuidados de otras especies siguen igual.
- Rama aislada; **sin merge, sin push y sin release**.