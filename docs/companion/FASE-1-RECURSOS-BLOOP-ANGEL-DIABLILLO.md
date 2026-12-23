# Bloop, Angel y Diablillo · Recursos y corrección visual

## Fase 1.1 · Resultado

En Inicio y escritorio las tres crías son más pequeñas que sus adultos. Las [medidas del OnePlus](../../artifacts/tercera-tanda/fase-1.1/oneplus-third-poses.csv) indican alto visible en píxeles de bebé / adulto, con alfa superior a 16. La [lámina de comparación](../../artifacts/tercera-tanda/fase-1.1/oneplus-third-stage.png) usa un destino base de 208 px en Inicio y un sprite de 192 px en escritorio.

| Mascota | Inicio | Escritorio | Cuerpo dormido en escritorio | Área bebé respecto al adulto en la primera pose de escritorio |
| --- | ---: | ---: | ---: | ---: |
| Bloop | 88 / 156 | 74 / 130 | 61 / 88 | 73 % |
| Angel | 113 / 167 | 109 / 156 | 105 / 154 | 57 % |
| Diablillo | 106 / 151 | 114 / 157 | 101 / 142 | 71 % |

- [PetArtworkScale](../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt) aplica factores fijos por etapa de 0,55 para Bloop, 0,73 para Angel y 0,72 para Diablillo. Bloop bebé es redondo, así que calibré su escala por superficie además de altura. [BloopBehavior](../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/BloopBehavior.kt) carga la etapa de la vista, evitando que el dibujo y la escala consulten etapas distintas.
- El [generador de Diablillo](../../tools/evolution_baby/build_motion.py) conserva el centro de cada pose y añade 16 px por lado. En escritorio se compensa el nuevo tamaño de celda de 416 px frente a 384. Se reasignaron los extremos de las alas a la pose 1 y 333 píxeles de llama de la 7 a la 8. El empaquetado compara cada región RGBA con su origen y exige al menos 8 px libres. [Diez poses en ambas orientaciones](../../artifacts/tercera-tanda/fase-1.1/oneplus-third-details.png).
- El [exportador](../../tools/companion/third_group_objects.py) y el inventario comparten [cinco divisiones verificadas](../../artifacts/tercera-tanda/fase-1.1/seams.csv). En los nuevos límites se pasó de 202, 206, 133, 52 y 82 cruces a cero. Se recuperaron [la cama, el cuenco, la caja y el farolillo de Bloop, el halo y el arpa de Angel y la hamaca de Diablillo](../../artifacts/tercera-tanda/fase-1.1/oneplus-third-objects.png), además de la [estrella superior de la estantería compartida](../../app/src/main/assets/home3d/decor/star_shelf.webp). Se mantienen las sombras propias de los objetos.
- [SpeciesCareRenderer](../../app/src/main/java/com/pixelpals/app/feature/care/SpeciesCareRenderer.kt) alinea el colchón con el cuerpo de Bloop y Angel. Ajusta la nube de Bloop y reserva espacio lateral para los tres estallidos del tridente cuando faltan los objetos 3D. Las ventanas táctiles conservan su regla de tamaño. [Paneles de Inicio](../../artifacts/tercera-tanda/fase-1.1/oneplus-third-panels.png) y [límites de escritorio en cian](../../artifacts/tercera-tanda/fase-1.1/oneplus-third-care.png).

### Reproducción y alcance de la fase 1.1

Desde la raíz, con Python, Pillow, NumPy e ImageMagick 7 con WebP, los dos primeros comandos regeneran los recursos. El último solo escribe informes en `artifacts/tercera-tanda/fase-1.1`.

```sh
python3 -B tools/evolution_baby/build_motion.py diablillo
python3 -B tools/companion/third_group_objects.py
python3 -B tools/companion/audit_third_group.py
```

La segunda generación reprodujo los [diez archivos de salida](../../artifacts/tercera-tanda/fase-1.1/assets.sha256). El [inventario de la APK debug aislada](../../artifacts/tercera-tanda/fase-1.1/inventario.log) comprobó 101 archivos y 212 poses sin contactos de borde. Pasaron [649 pruebas JVM debug y 638 release](../../artifacts/tercera-tanda/fase-1.1/jvm.txt), además de [tres pruebas del importador](../../artifacts/tercera-tanda/fase-1.1/diablillo.txt).

En el OnePlus, [ThirdGroupArtworkTest](../../artifacts/tercera-tanda/fase-1.1/oneplus.txt) compara 258 dibujos y exige que las seis comparaciones por especie tengan menor alto y área en bebé. [ThirdGroupCareProbe](../../app/src/androidTest/java/com/pixelpals/app/feature/home/ThirdGroupCareProbe.kt) conserva las dimensiones del panel al dibujar sobre 64 px de margen adicional. El [registro](../../artifacts/tercera-tanda/fase-1.1/oneplus-third-care.csv) contiene 6.060 muestras de Inicio a 320 × 220 y 240 × 240, y 3.030 de escritorio. Incluye seis acciones, dos modos de movimiento, objetos predeterminados y alternativos, y los picos de los tres estallidos. Ninguna muestra tuvo píxeles con alfa superior a 16 fuera de la vista. Pasaron otras [28 pruebas dirigidas](../../artifacts/tercera-tanda/fase-1.1/regresion.txt).

Se dibujó fuera de pantalla en una instalación temporal. Al terminar se retiraron la copia y su instrumentación. Se verificó que seguían instalados los tres paquetes originales del OnePlus. Quedan fuera el lanzador en uso diario, todas las combinaciones de muebles personalizados, la batería instrumentada completa y los paquetes de distribución. Las evidencias de Android son locales. Los hallazgos y referencias de líneas que siguen corresponden a la auditoría previa a la corrección.

## Fase 1 · Diagnóstico original

**Decisión.** Las tres mascotas tienen poses suficientes para iniciar la diferenciación. Antes de animar gestos nuevos conviene aislar las poses de Diablillo bebé, recuperar los objetos completos y hacer perceptible el crecimiento en ambas vistas. Esta auditoría conserva el arte y la ejecución de la app.

Base local `6f16957`, 2.7.19 (54). Los índices de poses y las coordenadas de origen empiezan en cero. Las evidencias son locales y Git las ignora. Las rutas cortas de Kotlin parten de `app/src/main/java/com/pixelpals/app/`.

### Prioridad 1 · El fragmento junto a Diablillo

En la [lámina de Android](../../artifacts/tercera-tanda/recursos/oneplus-third-details.png) la segunda fila muestra las poses 5 a 9. **La tercera de esa fila es la 7**, justo antes de escupir fuego. El arco naranja de la derecha corresponde al extremo izquierdo de la llama de la 8. Son 333 píxeles con alfa >16 entre las columnas 376 y 383 de la celda 7, separados del cuerpo por 36 columnas vacías. La celda 8 empieza con la llama cortada. El escritorio reproduce 7, 8 y 9 al interactuar según [ImpBehavior](../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/ImpBehavior.kt#L221). Inicio usa otros índices para jugar.

El mismo [atlas bebé](../../app/src/main/assets/pets/diablillo/baby/diablillo_frames.png) reparte las puntas de las alas de la 1 entre sus vecinas 0 y 2. En la 0 quedan cuatro píxeles aislados y en la 2 quedan tres. El punto de la 0 altera el recuadro que [Inicio calcula por transparencia](../../app/src/main/java/com/pixelpals/app/feature/home/HomeSpriteFrames.kt#L25). Los cinco contactos de borde del inventario están en estas dos secuencias. Las poses dibujadas caben en la ventana de escritorio. Los defectos ya están en el PNG.

[El generador](../../tools/evolution_baby/build_motion.py#L116) ajusta la hoja completa a 5 × 2 celdas de 384 px, limpia el fondo y comprueba contenido mínimo. En la fase 1.1 hay que recuperar las siluetas desde [la hoja original](../../tools/diablillo_baby/raw/diablillo_frames.png) antes de separar las celdas. Reunir la llama con la boca en la 8 y las dos alas con el cuerpo en la 1. Conservar pivote y escala entre poses. Verificar el recorrido 0–3 y 7–9 en ambas orientaciones sobre fondos claros y oscuros.

### Prioridad 2 · Objetos recortados

Las tres hojas de 1.254 × 1.254 se dividieron en cuadrantes en la coordenada 627. En cuatro divisiones el dibujo cruza la línea con alfa >16 en ambos lados. [Comparación de los doce WebP cargados por Android](../../artifacts/tercera-tanda/recursos/oneplus-third-objects.png) y [mediciones de los cortes](../../artifacts/tercera-tanda/recursos/seams.csv).

| Hoja y separación | Efecto en los objetos de 192 px | Evidencia |
| --- | --- | --- |
| [Bloop](../../tools/bloop_objects_3d/raw/objects-sheet.png), izquierda, horizontal | La caja sorpresa pierde parte de la tapa y los destellos. Debajo de la cama queda una franja ajena. | 202 columnas cruzan el corte. La franja ocupa 261 píxeles en las filas 177–183 del WebP de la cama. |
| Bloop, derecha, horizontal | Se corta el asa del farolillo y queda bajo el cuenco de niebla. | 206 columnas cruzan el corte. La franja ocupa 617 píxeles en las filas 169–183 del cuenco. |
| [Angel](../../tools/companion/sources/third-group/starters-angel.png), derecha, horizontal | El extremo superior del arpa queda plano. Aparece un arco dorado debajo del halo de juguete. | 133 columnas cruzan el corte. El arco ocupa 268 píxeles en las filas 173–181. La sombra intermedia del halo es independiente. |
| [Diablillo](../../tools/companion/sources/third-group/starters-diablillo.png), arriba, vertical | La hamaca pierde la punta del ala derecha. | 52 filas cruzan el corte. El último tramo visible del ala termina en una línea vertical de 16 px. Los globos empaquetados no muestran un trozo de ala separado. |

[El exportador de Bloop](../../tools/bloop_objects_3d/build_objects.py#L14) separa las celdas antes de medir sus márgenes. En las otras dos hojas se revisó el [extractor local](../../artifacts/home3d-app-staging_extract.py#L59). El margen exterior de un WebP ya exportado no permite detectar por sí solo esta pérdida. Recuperar cada objeto desde su silueta completa, con sus brillos y sombras. Comprobar juntos cama, cuenco, juguete y objeto personal en [Inicio](../../app/src/main/java/com/pixelpals/app/feature/home/Home3dArtwork.kt#L87). Las dos edades comparten estos archivos. No encontré este cruce en la otra columna de Angel ni en la fila inferior de Diablillo.

#### Decoración compartida

En las 24 decoraciones comunes se detectó otro recorte. A la [estantería de estrellas](../../app/src/main/assets/home3d/decor/star_shelf.webp) le falta la punta de la estrella central. En [la hoja original](../../tools/companion/sources/third-group/decor-display-v2.png) empieza en la fila 601, por encima de la división 627. En esa línea 82 columnas cruzan el límite, 74 de ellas con alfa ≥128. En el helecho y el girasol solo cruzan sombras con alfa menor de 128. No se confirmó pérdida de las plantas.

### Prioridad 3 · Diferencia de edad

[Comparación visual](../../artifacts/tercera-tanda/recursos/oneplus-third-stage.png) y [medidas](../../artifacts/tercera-tanda/recursos/oneplus-third-poses.csv). Cada par representa bebé / adulto, en píxeles de ancho × alto con alfa >16. La superficie es el número de píxeles visibles del cuerpo, sin contar el fondo.

| Mascota | Inicio, primera pose | Escritorio, primera pose | Superficie bebé / adulto en escritorio | Sueño, cuerpo en escritorio |
| --- | --- | --- | ---: | --- |
| Bloop | 124×159 / 78×156 | 106×134 / 66×130 | 2,41 veces | 144×111 / 124×88 |
| Angel | 146×154 / 146×167 | 141×149 / 135×156 | 1,07 veces | 130×144 / 127×154 |
| Diablillo | 141×148 / 108×151 | 151×158 / 112×157 | 1,37 veces | 120×141 / 107×142 |

[PetArtworkScale](../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt#L20) devuelve 1 para las tres crías. El adulto de Bloop es más alargado y estrecho. El bebé ocupa más del doble de superficie pese a que su altura es parecida. Angel bebé es algo más bajo y sus alas ocupan casi la misma anchura. En Diablillo, la anchura medida incluye el punto de ala ajeno. Corregir el atlas antes de calibrar su tamaño. Conviene comparar también la superficie y el cuerpo sin alas, llama ni objetos, evitando redimensionar cada pose por separado.

### Recursos aprovechables

| Mascota | Inicio | Escritorio | Primer gesto que permite el arte actual |
| --- | --- | --- | --- |
| Bloop | Seis imágenes por etapa en [HomeLegacyClips](../../app/src/main/java/com/pixelpals/app/feature/home/HomeLegacyClips.kt#L16). Flota, se asoma, se esfuma y alterna risa y susto al jugar. Duerme con 16–18 de cuidados. | [BloopBehavior](../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/BloopBehavior.kt#L31) carga ocho imágenes por edad. Añade timidez y ternura. Consulta el registro global al crear el comportamiento, mientras Inicio recibe la etapa explícita. | Asomarse junto a la caja, desaparecer brevemente y volver con una risa o un gesto tierno. |
| Angel | 16 poses y ocho clips por etapa. Flota con 0–3, planea con 6–7, juega con 8–11 y descansa con 10–11. El giro reutiliza la flotación. | [AngelBehavior](../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/AngelBehavior.kt#L395) añade aleteo 4–5, contacto 12, arrastre 13 y recuperación 14–15. | Planear hacia el halo, detenerse y ofrecer un saludo con las alas. |
| Diablillo | Diez celdas bebé y seis clips. Juega con 4–5. El adulto carga cuatro PNG y reutiliza 0–1 en el juego. Ambos duermen con 3, 17 y 9 de cuidados y alas dibujadas por código. | [ImpBehavior](../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/ImpBehavior.kt#L58) usa el atlas bebé o diez PNG adultos. Vuelo 0–3, escalada 4–6 y soplido 7–9. | Preparar un soplido y reaccionar a un globo tras reparar la secuencia. Evitar que el salto de dibujo ilustrado a volumen 3D dependa de la vista. |

Los seis bancos de cuidados incluyen 24 poses y los anclajes de boca, cabeza, cuerpo y suelo. En Diablillo, 0, 4, 7, 8, 18 y 19 quedan fuera de los clips JSON de cuidados. Los índices de movimiento son independientes. Revisar también [las sustituciones de descanso](../../app/src/main/java/com/pixelpals/app/core/care/scene/SpeciesRestRecovery.kt#L12). [CompanionBond](../../app/src/main/java/com/pixelpals/app/feature/home/CompanionBond.kt#L30) e [InstinctClock](../../app/src/main/java/com/pixelpals/app/core/motion/SpeciesInstinct.kt#L51) aún no activan las historias y rituales de estas tres mascotas.

### Cuidados y límites de la ventana

[Comparación de escritorio en el OnePlus](../../artifacts/tercera-tanda/recursos/oneplus-third-care.png). La línea cian marca el límite. Arriba se ve la etapa bebé y abajo la adulta. De izquierda a derecha aparecen los globos habituales, la alternativa con tridente, el descanso de Bloop y el de Angel. También se exportó [el panel de descanso de Inicio a 320 × 220 px](../../artifacts/tercera-tanda/recursos/oneplus-third-panels.png). En ese panel Angel bebé ocupa más espacio que el adulto y Bloop adulto queda sobre la capucha de la cama. Revisar la línea de apoyo junto con el tamaño.


La [prueba de encuadre](../../app/src/androidTest/java/com/pixelpals/app/feature/home/ThirdGroupCareProbe.kt) toma 21 instantes por acción, con y sin movimiento reducido y con dos conjuntos de objetos. Son [3.024 dibujos](../../artifacts/tercera-tanda/recursos/oneplus-third-care.csv) en total. En la columna `edges` se suman los valores 1 para izquierda, 2 para arriba, 4 para derecha y 8 para abajo. El recuento incluye efectos y utensilios. La referencia de escritorio usa un sprite de 192 px, ventana de 266 px en Bloop y 240 px en Angel y Diablillo, con la línea de apoyo de la pose inicial. Un margen de diagnóstico de 64 px permite detectar salidas. Las nubes de sueño adaptan su posición al lienzo en [PetDreamPainter](../../app/src/main/java/com/pixelpals/app/feature/care/PetDreamPainter.kt#L23). Para interpretar los límites hay que contrastar cada muestra ampliada con la ventana de referencia.

- Con los objetos predeterminados cargados por [SpeciesDesktopCare](../../app/src/main/java/com/pixelpals/app/feature/care/SpeciesDesktopCare.kt#L86), los globos de Diablillo caben en la ventana. [SpeciesCareRenderer](../../app/src/main/java/com/pixelpals/app/feature/care/SpeciesCareRenderer.kt#L204) muestra el juguete WebP. La ruta de tres estallidos y tridente solo se dibuja si faltan los objetos 3D. Conviene decidir qué gesto se quiere mostrar antes de diseñar una historia sobre tres estallidos.
- En la alternativa con tridente el dibujo supera la ventana hasta 22 px de bebé y 32 px de adulto en movimiento normal. En movimiento reducido el adulto alcanza 6 px. [ImpBalloonPlayTest](../../app/src/androidTest/java/com/pixelpals/app/feature/care/ImpBalloonPlayTest.kt#L29) prueba un lienzo de 320 px con sprite de 180 px. El servicio asigna 225 px para ese sprite antes del límite de pantalla según [PetService](../../app/src/main/java/com/pixelpals/app/PetService.kt#L687) y [PetArtworkScale](../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt#L64). El resultado de la prueba existente es compatible con los recortes medidos.
- En el cuidado de descanso de Bloop y Angel hay contacto con el borde inferior en la ventana de referencia. En el ensayo ampliado la salida inferior llega a 7 y 4 px para Bloop bebé y adulto, y 7 y 10 px para Angel. La cama se coloca alrededor de la línea de apoyo en [SpeciesCareRenderer](../../app/src/main/java/com/pixelpals/app/feature/care/SpeciesCareRenderer.kt#L158). Revisar de nuevo tras separar los restos de la cama de Bloop. El sueño programado usa otra ruta. La comparación de cuerpos dormidos excluye la cama y el globo de sueño.

### Reproducción y alcance original

1. Ejecutar `python3 -B tools/companion/audit_third_group.py` desde la raíz con Pillow y NumPy. Añadir `--aapt2 "$ANDROID_HOME/build-tools/36.0.0/aapt2"` y una opción `--package ruta` por APK o AAB. El lote comprende nueve atlas con sus nueve JSON, 26 PNG sueltos de movimiento, 30 recursos auxiliares de especie, tres utensilios de cuidados y 24 decoraciones comunes. Los [101 archivos](../../artifacts/tercera-tanda/recursos/inventario.log) coinciden en la compilación debug aislada 54, la APK release y el AAB release locales, y en una APK debug anterior 53. Se compara el contenido de assets y se resuelven los nombres abreviados de drawables en la APK, descartando diferencias RGB bajo transparencia total.
2. [El inventario](../../tools/companion/audit_third_group.py) comprueba [212 poses](../../artifacts/tercera-tanda/recursos/frames.csv), 68 de movimiento y 144 de cuidados. Valida dimensiones, pivotes, índices, duración, anclajes y [franjas separadas](../../artifacts/tercera-tanda/recursos/images.csv). Los recuentos de blanco junto a transparencia incluyen el cuerpo de Bloop y las plumas de Angel. Evitar una limpieza general por color. Las hojas originales de Angel y Diablillo son archivos locales opcionales del directorio de artefactos.
3. Ejecutar [ThirdGroupArtworkTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/ThirdGroupArtworkTest.kt) con AndroidJUnitRunner en una copia aislada y recuperar `cache/third-*`. Se midieron 248 dibujos a tamaño de referencia con los cargadores de Android, incluidos los seis cuidados a mitad de acción en ambos modos. El destino de movimiento en Inicio mide 208 px antes del factor de especie y etapa. Los fondos y los desplazamientos dinámicos quedan fuera de la medición. La prueba registra los defectos visuales para comparación y falla si faltan poses o no se cargan los recursos.
4. En el emulador Android 13 pasaron [28 pruebas dirigidas](../../artifacts/tercera-tanda/recursos/regresion.txt) y [la comparación de arte](../../artifacts/tercera-tanda/recursos/final.txt). También pasaron [tres pruebas del importador de Diablillo](../../artifacts/tercera-tanda/recursos/diablillo.txt) con `python3 -B -m unittest tools.diablillo.test_import_care`. La [prueba final en el OnePlus](../../artifacts/tercera-tanda/recursos/oneplus.txt) (NE2213, Android 16) reprodujo las medidas de las seis poses iniciales y generó las láminas con la copia aislada. Se desinstalaron los dos paquetes temporales del teléfono y se comprobaron las instalaciones originales. Quedan fuera el lanzador real, la batería instrumentada completa y la observación prolongada.

**Diferencias con el inventario anterior.** [audit_motion.py](../../tools/companion/audit_motion.py#L20) aún describe el juego de Bloop como 2 y 0. [HomeLegacyClips](../../app/src/main/java/com/pixelpals/app/feature/home/HomeLegacyClips.kt#L26) usa 2 y 3. El mismo [informe antiguo](../../tools/companion/audit_motion.py#L132) asigna los cuidados a variantes opcionales. [Gradle](../../app/build.gradle.kts#L260) incluye `carePreview` en la fuente principal y los paquetes revisados contienen estos recursos.
