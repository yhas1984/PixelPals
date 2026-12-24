# Looks integrados de PixelPals · Piloto con Corgi

**Estado** — Disponibles el [estudio artístico](corgi-explorador/README.md), el [ensayo de movimiento](corgi-explorador/fase2/README.md) y los [cuatro atlas maestros de la fase 3](corgi-explorador/fase3/README.md). La [fase 4](corgi-explorador/fase4/README.md) seleccionó las regiones de sustitución sin pérdida, con 2,73 MiB para ambas edades. La [fase 5](corgi-explorador/fase5/README.md) integra la vista de prueba en debug para Inicio, escritorio, cuidados y evolución. La [fase 6](corgi-explorador/fase6/README.md) sustituye el interruptor de prueba por el probador y el armario de la tienda. La compra local cuesta 200 monedas para las dos edades. Este plan amplía el [análisis de la tienda y los extras](TIENDA-EXTRAS-Y-LOOKS.md).

## Decisión recomendada

Vender un conjunto completo por mascota que incluya bebé y adulto. Al equiparlo, el motor recibe las mismas animaciones de siempre con Corgi ya vestido en cada fotograma. Así las gafas giran con el hocico y el chaleco pasa por detrás de la pata al levantarla. El dibujo resuelve la profundidad. El motor conserva los gestos, los tiempos y la personalidad.

Separar dos decisiones. El artista siempre aprueba imágenes completas. Para distribuirlas, empezar con hojas WebP sin pérdida y comparar su tamaño con el de guardar únicamente los cambios cuando tengamos arte real. Las dos opciones deben producir la misma imagen antes de animarla.

**Primer hito** — Revisar doce dibujos de «Corgi explorador» antes de invertir en la colección o conectar la compra. Si el conjunto solo convence de frente, se rediseña en ese punto.

## 1. Qué tenemos y cuánto ocupa

| Etapa | Movimiento | Cuidados | PNG actuales | WebP sin pérdida en la prueba |
|---|---|---|---:|---:|
| Bebé | [23 poses](../../app/src/main/assets/pets/corgi/baby/corgi_motion_v2.json) | [24 poses](../../app/src/main/assets/pets/corgi/baby/care_v1.json) | 2.957.603 B | 2.183.578 B |
| Adulto | [23 poses](../../app/src/carePreview/assets/pets/corgi/corgi_motion_v2.json) | [24 poses](../../app/src/carePreview/assets/pets/corgi/care_v1.json) | 2.562.977 B | 1.863.140 B |
| **Total** | **46** | **48** | **5.520.580 B** | **4.046.718 B** |

Son 94 celdas declaradas, con posibles reutilizaciones. Cada hoja mide 1024 × 1536 y contiene 4 × 6 celdas de 256 px. Conservar también el espacio de reserva en movimiento. Los adultos se empaquetan desde `carePreview` según [la configuración de Android](../../app/build.gradle.kts#L260). El cálculo excluye retratos, miniaturas, evolución y decoración.

### Medición local de las cuatro hojas originales

| Variante | Tamaño | Ahorro frente a PNG | Comparación tras decodificar |
|---|---:|---:|---|
| PNG actual | 5,26 MiB | — | Referencia |
| WebP sin pérdida | 3,86 MiB | 26,7 % | Todos los bytes RGBA coinciden |
| WebP con pérdida, calidad 95 | 1,72 MiB | 67,4 % | Alfa idéntico. Error de color p99 entre 13 y 23 de 255 según la hoja |
| WebP con pérdida, calidad 90 | 1,42 MiB | 73,1 % | Alfa idéntico. Error de color p99 entre 15 y 24 de 255 según la hoja |

Prueba en memoria con libpng 1.6.53 y libwebp 1.5.0, método 6 y [modo exacto](https://developers.google.com/speed/webp/docs/cwebp). Para cada píxel visible se midió la mayor diferencia absoluta de los tres canales de color premultiplicados por alfa. El percentil 99 describe el error numérico, sin determinar por sí solo si se percibe. [Datos por hoja](../../artifacts/plan-looks-corgi/measurements.csv) · [Medidor local](../../artifacts/plan-looks-corgi/probe.cpp) · [Identificación de los PNG](../../artifacts/plan-looks-corgi/originales.sha256).

**Límites de la medida.** Son bytes de archivos de Corgi sin vestir. Faltan el peso del look terminado, la descarga real, la memoria y el tiempo de carga en Android. [WebP transparente sin pérdida](https://developer.android.com/studio/write/convert-webp) es compatible con el mínimo de la app, API 26. Con [ARGB_8888](https://developer.android.com/reference/android/graphics/Bitmap.Config#ARGB_8888), cada hoja a resolución completa necesita 6 MiB de píxeles aunque el archivo ocupe menos. Dos hojas de una etapa suman 12 MiB antes de máscaras, copias, texturas y otras vistas.

## 2. Prueba artística · 12 dibujos

**Propuesta de estilo** — Chaleco corto verde salvia con ribete miel y gafas redondas de montura fina chocolate. El verde separa la tela del pelaje naranja. Mantener el pecho blanco reconocible y los ojos completamente legibles. Evitar textos, insignias laterales y reflejos intensos que delaten el volteo al caminar.

- **Bebé.** Entallar sobre su torso corto, dejar más pecho visible y ajustar el puente al hocico pequeño. Mantener la relación original entre cabeza, patas y cuerpo.
- **Adulto.** Alargar el corte siguiendo el torso. Ajustar el cuello al volumen del pelo y la perspectiva de la montura al perfil adulto.
- **En ambos.** Partir del fotograma original. Conservar los píxeles fuera de la zona de intervención. Recuperar mechones sobre el cuello, ocultar la patilla tras el pelo, estrechar la lente lejana al girar y dibujar la sombra de contacto bajo el ribete. Evitar sombras blancas exteriores. Mantener las gafas durante todo el primer ensayo para detectar desapariciones.

Hacer estas seis vistas en cada edad. Los índices empiezan en cero. M identifica movimiento y C identifica cuidados.

| Vista | Celda | Pregunta que debe resolver |
|---|---|---|
| Reposo | M0 | ¿Sigue siendo el mismo Corgi a tamaño de escritorio? |
| Giro intermedio | M20 | ¿La lente lejana cambia de ancho y la patilla se oculta de forma natural? |
| Final del giro | M22 | ¿La montura conserva su perspectiva al invertir la dirección? |
| Marcha | M11 | ¿El borde de la sisa respeta la pata y el hombro? |
| Olfateo | M3 | ¿El puente sigue al hocico sin deslizarse al bajar la cabeza? |
| Descanso | C19 | ¿Cuello y gafas encajan en el rostro recogido y dejan leer los párpados? |

**Entrega y decisión.** Lámina del antes y después en ambas edades, a escala de uso y ampliada, sobre fondos claro, oscuro y el hogar. Revisar silueta, pupilas, hocico, patas y márgenes. Si las gafas ocultan la expresión, probar una montura más abierta y comparar con el chaleco solo. Aprobar el diseño antes de completar la animación.

## 3. Probar movimiento antes de completar los atlas

1. Añadir M21 para cerrar el giro M0 → M20 → M21 → M22 y la vuelta. Completar M10–13 para la marcha y M15–19 para sentarse, parpadear y levantarse. Revisar M2 por separado en ambas edades.
2. Ensayar el ciclo de caricias C8–11 y la entrada a descanso C16–19. Inspeccionar qué debe quedar delante del chaleco. Comparar a velocidad normal y a un cuarto de velocidad. Repetir hacia ambos lados.
3. En una compilación de prueba, activar el conjunto solo en las secuencias completas del ensayo. Comprobar el movimiento de orejas y cola de [CorgiIdle](../../app/src/main/java/com/pixelpals/app/core/visuals/CorgiIdle.kt) y las deformaciones de [BodyLanguage](../../app/src/main/java/com/pixelpals/app/core/visuals/BodyLanguage.kt#L78). Cualquier costura, salto de montura o doble borde bloquea la siguiente fase.
4. Completar las 94 celdas si pasa el ensayo. Conservar los pivotes, el apoyo en el suelo, las escalas por edad, los márgenes y las duraciones. Comprobar cada índice aunque no aparezca en la lista de clips. [CorgiExpression](../../app/src/main/java/com/pixelpals/app/core/motion/CorgiExpression.kt#L6) usa M3 para olfatear y distingue la reverencia del bebé en M2 del paso del adulto.

**Entrega** — Cuatro hojas maestras sin pérdida, un inventario por índice y vídeos cortos de los ciclos. Conservar los originales y los archivos editables fuera del paquete de la app. Exportar una sola variante de distribución por conjunto.

## 4. Elegir el formato con el conjunto terminado

| Opción | Cuándo usarla | Coste o riesgo |
|---|---|---|
| A. Cuatro hojas WebP sin pérdida | Primera implementación y referencia visual | Cada look vuelve a incluir las zonas idénticas de Corgi |
| B. Regiones de sustitución sin pérdida | Si reducen al menos un 30 % el paquete completo frente a A y pasan la prueba de equivalencia | Preparación extra al cargar y dependencia de la versión del arte base |
| C. WebP con pérdida de alta calidad | Solo si A y B exceden el presupuesto y la comparación visual en dispositivo lo justifica | Posibles cambios de color en ojos, pelo, bordes y montura entre fotogramas |

**Objetivo provisional** — Hasta 4 MiB por conjunto completo de dos edades, incluidos metadatos y miniaturas, y hasta 2 MiB como objetivo para ampliar el catálogo. Medir aparte el incremento de descarga del paquete Android. Si A cumple y B apenas ahorra, mantener A. Si ninguna alternativa convence, revisar el diseño o la distribución antes de extenderlo al resto de mascotas.

Para B, generar automáticamente rectángulos de diferencia entre el original y la imagen vestida aprobada. Guardar los píxeles finales de cada región, su celda, coordenadas y versión exacta de la base. Al cargar, reconstruir una hoja privada fuera del hilo de interfaz, sustituyendo también los píxeles transparentes con modo `SRC`. Impedir cambios sobre bitmaps compartidos. Comparar los 94 resultados con A, incluido el alfa y los bordes premultiplicados en Android. Exigir cero diferencias visibles por píxel. Descartar B si añade tirones o exige mantener dos juegos de atlas residentes.

Para un catálogo amplio, evaluar [entrega bajo demanda de Google Play](https://developer.android.com/guide/playcore/asset-delivery) y agrupar por mascota según el tamaño real. Verificar la disponibilidad local al volver a abrir la app. Los paquetes pueden moverse o desaparecer. La propiedad del conjunto debe conservarse aunque falte el archivo. Resolver este paso antes de distribuir muchos looks en la instalación inicial.

## 5. Integrar un solo aspecto en todas las superficies

| Punto de integración | Cambio previsto |
|---|---|
| [PetStageVisuals](../../app/src/main/java/com/pixelpals/app/core/visuals/PetStageVisuals.kt#L18) | Resolver mascota, etapa, conjunto, tipo de hoja, versión y escala de decodificación. Reutilizar los JSON y la lógica de movimiento. |
| [HomeLocomotion](../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt#L508), [HomeRestArtwork](../../app/src/main/java/com/pixelpals/app/feature/home/HomeRestArtwork.kt#L44) y [CarePoseSpec](../../app/src/main/java/com/pixelpals/app/feature/care/CarePoseSpec.kt#L75) | Usar la variante en movimiento, descanso y los seis cuidados. Verificar las cargas directas desde JSON. |
| [BaseBehavior](../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/BaseBehavior.kt#L305) y [CorgiBehavior](../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/CorgiBehavior.kt#L278) | Incluir la variante en las cachés. Crear la máscara táctil y las deformaciones sobre el dibujo terminado. Conservar el tamaño de ventana y comprobar los toques. |
| [ExtraPortrait](../../app/src/main/java/com/pixelpals/app/feature/store/ExtraPortrait.kt) y [CompanionPreview](../../app/src/main/java/com/pixelpals/app/feature/home/CompanionPreview.kt) | Mostrar el aspecto real de la etapa elegida. Usar miniaturas pequeñas en catálogo y cargar la animación solo en el probador activo. |

Validar la integridad del conjunto antes de activarlo. Preparar únicamente la etapa y hoja necesarias, anticipar la siguiente acción y efectuar el cambio entre fotogramas conservando pose, orientación y progreso. Descartar cargas antiguas si el usuario cambia rápidamente de look. Evitar lecturas, descompresión y composición de prendas durante el dibujo. Si algo falla, conservar el aspecto anterior completo o recuperar el original de la etapa correcta. Evitar alternar vestido y desnudo durante una acción.

Los avatares estáticos, la escena de evolución y las ilustraciones de bienvenida se revisarán por separado antes de vender. Definir qué pantallas representan al Corgi equipado y cuáles enseñan la ficha original de la especie. No contar esos dibujos como cubiertos por los cuatro atlas.

## 6. Probador, compra y armario

[Resultado y límites de la validación en el OnePlus](corgi-explorador/fase6/README.md)

1. **Probar gratis.** Alternar original y look en la misma pose. Permitir ver bebé, adulto, marcha y giro. Cerrar el probador conserva el saldo, la selección y el escritorio.
2. **Desbloquear una vez.** Un solo producto para las dos edades y las dos superficies. Reutilizar la lógica de propiedad y compra con monedas de [PixelPalsRepository](../../app/src/main/java/com/pixelpals/app/data/repository/PixelPalsRepository.kt#L139). Validar especie y propiedad. Probar doble toque, saldo insuficiente e interrupción. El piloto utiliza 200 monedas.
3. **Equipar o quitar.** Guardar el look por mascota, separado del extra actual. Para el piloto, suspender tintes y flotantes incompatibles mientras se usa el conjunto, avisarlo en el probador y recuperar la selección al quitarlo. Revisar las auras por separado. Mantener los 27 productos existentes y las compras previas.
4. **Crecer y recuperar.** Cambiar de etapa con la misma compra. Probar reinicio, falta de espacio, paquete incompleto, reintento sin conexión y vuelta a la versión original sin perder propiedad ni cobrar otra vez.

## 7. Validación y criterio para ampliar

[Informe del piloto en OnePlus y Android 8](corgi-explorador/fase7/README.md), con los vídeos de ambas edades, las mediciones de fluidez y el seguimiento pendiente de memoria gráfica.

| Control | Evidencia necesaria para aprobar |
|---|---|
| Arte | 94 celdas cotejadas con el original, sin recortes, halos, gafas flotantes ni saltos de ropa. Diferencia de talla bebé/adulto conservada. |
| Uso real | OnePlus en Inicio y escritorio, ambas edades y ambos sentidos. Vídeos de marcha, giro, olfateo, orejas, juego con pelota, caricias, comida, limpieza, medicina, sueño y despertar. Probar arrastre, mobiliario, cambios de superficie y crecimiento. |
| Compatibilidad | Emulador API 26 y OnePlus. Verificar transparencia, escala, contactos, máscaras, carga en frío y recuperación tras matar el proceso. |
| Fluidez | Tres recorridos iguales de 60 s por combinación de etapa y superficie, con y sin look, tras calentamiento. Objetivo de aumento máximo del 5 % en el percentil 95 del tiempo de fotograma. Registrar también fotogramas lentos y latencia al equipar. |
| Memoria | Medir memoria del proceso, bitmaps y texturas. Objetivo de una sola hoja adicional de 6 MiB durante el cambio, sin conservar hojas duplicadas al estabilizarse ni crecimiento sostenido tras 20 cambios. |
| Distribución y tienda | Informar del peso del look, incremento real de descarga, almacenamiento local y primera carga. Verificar compra única, cancelación, restauración, retirada del look y conservación de extras. |

**Orden de inversión** — Aprobar la lámina de 12 dibujos, comprobar ciclos, completar el arte, elegir el formato, integrar el armario y medir en dispositivo. Solo después repetir con una segunda especie de anatomía distinta. Ginger y su trepador serían una buena prueba de oclusión antes de diseñar una colección para las doce mascotas.
