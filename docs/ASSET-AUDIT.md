# Auditoría de assets — 2026-12-20

Alcance: todos los assets raster de la app (main + carePreview + res), assets debug y material de Play Store. Rama `feat/bebes-evolucion`.

## Método

- `tools/audit_assets.py`: escaneo de 345 imágenes (183 assets de main/carePreview, 85 de res, 23 de debug y 54 de Play Store): transparencia, píxeles casi blancos junto al fondo, RGB bajo alfa 0, sombras inferiores, bordes de celda, rejillas JSON y saltos de línea de suelo.
- `tools/audit_asset_sheets.py`: hojas de contacto sobre fondo oscuro de hogares (bebé/adulto), cuidados, retratos, evolución, objetos 3D, iconos y capturas de tienda.
- Evidencia local en `artifacts/asset-audit/` (no versionada).

## Estado general

- Los 12 packs bebé están completos (`BabyPackGuard`): hogar, cuidados, evolución y retrato.
- 12 retratos de hogar 3D, 12 fondos, 48 objetos iniciales (4 por mascota), 24 objetos de decoración, 12 retratos de app, 24 retratos de evolución y 3 herramientas de cuidado están presentes y revisados.
- Los 12 cuidados adultos y los 12 hogares adultos tienen assets; no falta ningún archivo obligatorio.
- El estado publicado sigue siendo **internal 2.7.11 (46)**; producción y alpha permanecen en 34 (2.6.9).

## Hallazgos corregidos en 2.7.10 (45)

### 1. Cuidados bebé: frames desbordados y fragmentos del vecino

En 8 packs el PNG publicado era la hoja cruda de la IA copiada directamente: el sprite principal tocaba el borde inferior y había trozos de poses vecinas en la parte superior de las celdas (Diablillo, Ginger, Menta, Moki, Patito, Taro, Yuki y Bloop).

- Nuevo `tools/rebuild_baby_care.py`: limpia el fondo blanco, corta las 24 figuras por valles de proyección, las reencuadra con 16 px de margen, aplica una escala común y remapea las anclas `mouth/head/body/ground` desde el pack adulto.
- Resultado verificado: 0 celdas con el sprite principal tocando borde y 0 fragmentos sobrantes en los 8 packs; las 24 anclas siguen siendo válidas.
- QA en `dd68c88b` con Diablillo bebé: Inicio limpio y animación de Alimentar sin huecos ni cortes, con el cuenco alineado a la boca.

### 2. Tela y Yuki bebé en casa

- **Tela bebé**: el atlas tenía fondo magenta semitransparente (alfa 1–16), cuerpo a alfa ~252, fantasmas de frames vecinos y 34 frames tocando bordes. Reconstruido desde la hoja cruda extrayendo sus 40 componentes principales, normalizando alfa y recolocándolos con escala uniforme y margen (0 píxeles en bordes).
- **Yuki bebé**: tenía barras blancas arriba y recortes abajo. Reconstruido desde la hoja cruda (16 componentes) con 0 píxeles en bordes.
- Herramienta: `tools/rebuild_baby_home.py`.

### 3. Limpieza de halos y restos

- Nuevo `tools/clean_pet_halo.py`: elimina fragmentos desprendidos que tocan el borde, solo elimina componentes casi blancos **finos** conectados al fondo (nunca manchas claras gruesas del cuerpo), recorta 2 anillos de borde claro y descontamina el alfa. Los pets de cuerpo blanco (Bloop, Yuki, Angel) solo reciben limpieza de fragmentos y borde.
- Aplicado a: hogares bebé Ginger, Moki, Taro, Patito y Yuki; hogares adultos Tela y Taro; cuidados adultos Corgi, Patito, Taro, Moki y Tela.
- Se descartó la limpieza agresiva que borraba todos los blancos conectados al fondo: en Moki y Tela adultos recortaba brillos legítimos de cabeza/patas. La regla final de componentes finos conserva esos brillos.

### 4. Lumi adulto: cortes en el orbe y el pelaje (corregido en 2.7.11 (46))

El atlas adulto de Lumi (`pets/lumi/lumi_motion_v2.png`, usado en el hogar adulto y por el overlay de escritorio) tenía muescas transparentes dentro del orbe de la cola y del pelaje crema en varios frames de walk/turn: frames 5 y 10 con huecos de 2 666 y 2 357 px y frame 15 con 450 px.

- Causa: `tools/lumi/pipeline/build_atlas_v2.py` eliminaba el fondo con un umbral de distancia 72, que se comía zonas crema y el orbe; el arte crudo estaba completo.
- Corrección: umbral reducido a 28, atlas de 40 frames reconstruido desde los 10 tableros crudos y regenerados frames, preview, `main` y copia debug. Los huecos residuales máximos son 63 px y corresponden a fondo real entre patas (validado en la política estricta solo quedan los huecos documentados de frames 15/36; `validate_atlas_v2.py` en verde).
- Lumi bebé y cuidados bebé/adulto se compararon contra sus hojas crudas: no falta contenido; los huecos pequeños restantes son píxeles de fondo blancos en la fuente (entre patas/cola).

## Evidencia de verificación

- 492 tests JVM en verde.
- 24 tests instrumentados de packs, cuidados y arte en verde (`EvolutionPacksTest`, `CorgiGrowthTest`, `SpeciesCareRenderingTest`, `CorgiBabyPackTest`, `Home3dArtworkTest`).
- Prueba ampliada de continuidad/render: 43 tests ejecutados, 37 en verde. Los 6 fallos restantes son expectativas desactualizadas de Ginger/Tela ajenas a estos assets (ver Pendientes).
- QA manual en `dd68c88b`: Inicio de Diablillo bebé limpio y acción Alimentar con atlas reconstruido.
- Lumi 2.7.11: `validate_atlas_v2.py` y 7 tests instrumentados de Lumi/cuidados en verde; atlas reconstruido revisado en claro/oscuro y QA en `dd68c88b` con Lumi en Inicio.

## Pendientes prioritarios

| Prioridad | Hallazgo | Estado |
|---|---|---|
| Alta | Play Store: descripciones, gráficos destacados, 6 capturas (3 decks × 2 idiomas) y validador siguen anunciando **15** personalidades/mascotas; el roster tiene 12 y la propia descripción dice “12 compañeros”. | Pendiente |
| Alta | Capturas de Play Store desactualizadas: muestran el hogar 2D plano y UI anterior, no el hogar 3D actual; las capturas fuente tienen el usuario de prueba “you” en las diapositivas de Inicio. Requiere recaptura y regeneración completa. | Pendiente |
| Media | Video promocional de Play Store: es el video IA aprobado, pero incluye criaturas que no son del roster (pingüino, gato azul, slime). Revisar antes de producción. | Pendiente |
| Media | Icono de app/tienda usa el Corgi 2D antiguo, distinto del arte 3D/evolutivo actual. Decidir si se renueva. | Pendiente |
| Media | La auditoría inicial detectó 11 fotogramas de Ginger bebé en contacto con el borde. Moki (3), Taro (6) y Patito (3) ya tienen margen en la [fase 1.1](companion/FASE-1-RECURSOS-MOKI-TARO-PATITO.md#fase-11--correcciones-visuales). | Ginger pendiente de revisión |
| Baja | Cuidados adultos Moki/Tela y hogar adulto Tela conservan un borde claro fino tras la limpieza segura; retirarlo más recorta brillos legítimos. Requiere decisión de arte/regeneración. | Pendiente |
| Baja | 10 atlas tienen frames sin usar en sus clips (Corgi bebé/adulto, Diablillo bebé, Moki cuidados, Ginger rest/turn, Tela rest, etc.). No son visibles; limpieza opcional. | Pendiente |
| Baja | Assets debug (23 imágenes) incluyen duplicados exactos de main y pruebas de laboratorio; no salen en release. | Informativo |
| Baja | Deuda de validación: `tools/validate_pet_assets.py` falla por el Bloop legacy y no cubre packs bebé; `validate_play_store_assets.py` exige 15; `tools/care/test_atlases.py` aún exige que no haya `care_v1` en `main`; varios tests Python de Ginger/Patito/Bloop están obsoletos. | Pendiente |
| Baja | 6 fallos instrumentados preexistentes: Ginger (duración de giro esperada 0.50/0.30 vs 0.36; selección de atlas de posturas) y Tela (frames de sueño esperados [39–42] vs [38, 39] y `restFrameForHandoff` nulo). No los introdujo este pase de assets; son expectativas/código desincronizados. | Pendiente |

## Herramientas añadidas

- `tools/audit_assets.py`: escáner de calidad de assets.
- `tools/audit_asset_sheets.py`: hojas de contacto para revisión visual.
- `tools/rebuild_baby_care.py`: reconstrucción de cuidados bebé.
- `tools/rebuild_baby_home.py`: reconstrucción de Tela y Yuki bebé en casa.
- `tools/clean_pet_halo.py`: limpieza segura de halos y fragmentos.

## Reproducción

```bash
python3 tools/audit_assets.py
python3 tools/audit_asset_sheets.py
python3 tools/rebuild_baby_care.py
python3 tools/rebuild_baby_home.py
python3 tools/clean_pet_halo.py
```

Nota: `clean_pet_halo.py` y las reconstrucciones son pasos de un solo uso sobre estos assets; si se regenera un atlas desde su hoja cruda hay que volver a ejecutar la reconstrucción/limpieza correspondiente.
