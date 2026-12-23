# Fase 1 · Recursos de Yuki, Menta y Tela

**Resultado.** Las seis combinaciones de mascota y etapa cargan en Inicio y escritorio. Conviene corregir el crecimiento, los cortes y el cambio de identidad de Yuki con calor antes de añadir gestos. Esta auditoría añade dos herramientas de diagnóstico y documentación. Mantiene intactos los dibujos y el comportamiento de la app.

Las láminas y los CSV enlazados se guardan en la carpeta local [artifacts/cuarta-tanda/recursos](../../artifacts/cuarta-tanda/recursos/), excluida de Git. Los índices de poses empiezan en cero.

## 1. Crecimiento y continuidad

[Comparación de las seis variantes](../../artifacts/cuarta-tanda/recursos/oneplus-fourth-stages.png) · [Habitaciones de Inicio](../../artifacts/cuarta-tanda/recursos/oneplus-fourth-rooms.png) · [Mediciones por pose](../../artifacts/cuarta-tanda/recursos/oneplus-fourth-poses.csv)

Altura visible en píxeles **bebé / adulto** en el mismo encuadre, con alfa superior a 16. Inicio usa una base de 208 px para comparar etapas y escritorio una base de 192 px en una ventana de 240 × 240. El sueño de escritorio mide solo el cuerpo con la escala y línea de apoyo del escritorio. La columna inicial de Tela usa la marcha sobre la red.

| Mascota | Inicio | Paseo | Descanso en Inicio | Escritorio, pose 0 | Sueño en escritorio |
|---|---:|---:|---:|---:|---:|
| Yuki | 166 / 164 | 156 / 148 | 157 / 151 | 163 / 156 | 145 / 139 |
| Menta | 152 / 167 | 79 / 82 | 123 / 108 | 139 / 150 | 114 / 99 |
| Tela | 85 / 68 | 88 / 69 | 76 / 68 | 86 / 66 | 69 / 58 |

- **Tela** presenta la inversión más clara. La silueta bebé de escritorio ocupa 4.900 px frente a 2.933 px de la adulta, un 67 % más. El factor 0,60 mantiene pequeña a la especie en conjunto.
- **Yuki** bebé ocupa un 15 % más de superficie en esa pose. Además, su centro horizontal cambia 29,5 px entre las poses 0 y 3 con anclaje fijo. Revisar la secuencia de parpadeo en movimiento antes de recentrarla.
- **Menta** bebé empieza más pequeña y supera a la adulta al dormir en ambas vistas. Cambiar solo el tamaño de la marcha dejaría la inversión al descansar.

[PetArtworkScale.kt, líneas 13–45](../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt#L13) aplica el mismo factor de crecimiento 1 a estas tres especies en ambas etapas. Para la fase 1.1 conviene calibrar por separado cuánto llena cada dibujo su celda y cuánto debe crecer el personaje. Comparar área y altura en poses equivalentes, con las patas o el cuerpo apoyados y sin variar la escala durante el paso. La [escena de Inicio](../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt#L1400) adapta el tamaño al espacio disponible, así que los píxeles de la tabla son referencias de prueba.

## 2. Recursos disponibles y problemas del dibujo

[Inventario por fotograma](../../artifacts/cuarta-tanda/recursos/frames.csv) · [Márgenes de imágenes y avatares](../../artifacts/cuarta-tanda/recursos/images.csv) · [Selección de comportamientos](../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/PetBehaviorFactory.kt#L22)

Se revisaron 347 celdas. Las 291 activas suman 147 poses de movimiento y 144 de cuidados, 24 por variante. Ninguna llega al borde de la celda con alfa superior a 16. Tampoco llegaron al borde de la ventana las 147 poses de escritorio ni sus reflejos. Hay tres contactos en la hoja antigua de Tela, índices 0, 1 y 9. Los seis avatares tienen al menos 21 px de margen. **Un dibujo ya recortado antes del empaquetado puede conservar márgenes transparentes perfectos.**

### Yuki · [Bebé](../../artifacts/cuarta-tanda/recursos/oneplus-fourth-yuki-baby.png) y [adulto](../../artifacts/cuarta-tanda/recursos/oneplus-fourth-yuki-adult.png)

- Cada etapa tiene 16 poses en `yuki_sheet_v1`. Hay marcha 4–5, salto 6–7, alegría 8–11, calor 14 → 13 → 12 y sueño 15. El escritorio utiliza `YukiRuntimeBehavior`.
- **Calor en cuidados.** En la [secuencia térmica](../../artifacts/cuarta-tanda/recursos/oneplus-fourth-heat.png) se ve el mismo adulto en ambas filas al derretirse. [YukiMeltArt.kt, línea 26](../../app/src/main/java/com/pixelpals/app/feature/care/YukiMeltArt.kt#L26) fija la ruta adulta y [CareStageView.kt, línea 191](../../app/src/main/java/com/pixelpals/app/feature/care/CareStageView.kt#L191) carga el recurso sin distinguir etapa. Las poses 12–14 del bebé muestran la bufanda sobre la cara. Definir la reacción térmica del bebé y revisar la caché al cambiar de etapa. Mantener la prioridad del calor y del enfriamiento.
- **Dibujo adulto.** La pose 14 del [atlas](../../app/src/main/assets/pets/yuki/yuki_sheet_v1.png) tiene el pompón plano por arriba, con un tramo de 36 px de alfa ≥128 en la fila 34. En las poses 12 y 13 se ven muescas transparentes a la derecha del charco. Recuperar esos contornos sin borrar la nieve.

### Menta · [Bebé](../../artifacts/cuarta-tanda/recursos/oneplus-fourth-menta-baby.png) y [adulta](../../artifacts/cuarta-tanda/recursos/oneplus-fourth-menta-adult.png)

- Las dos hojas `menta_sheet_v1` tienen 16 poses. Reposo 0–2, parpadeo 3, derecha 4–7, izquierda 8–11, subida 12–13 y bajada 14–15. El [comentario de MentaBehavior.kt, líneas 13–16](../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/MentaBehavior.kt#L13) aún describe estiramiento, toque y sueño. La [selección real](../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/MentaBehavior.kt#L148) usa esos índices para viajar. [Inicio](../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt#L459) aprovecha la marcha horizontal y el reflejo. [El descanso](../../app/src/main/java/com/pixelpals/app/feature/home/HomeRestArtwork.kt#L36) utiliza cuidados 16–18. Conservar la ondulación ligada a la distancia.
- **Contorno claro.** En la adulta se distingue un perfil gris blanquecino alrededor de las curvas y la cola. El 89,4 % de su borde duro es claro frente al 58,3 % en bebé. La métrica cuenta píxeles de alfa ≥128 junto a un vecino ortogonal de alfa <16, con los tres canales por encima de 185 y diferencia máxima inferior a 25. Es una señal para inspección sobre fondos de distinto color. En Yuki adulto también da 76 % por la nieve. Evitar cualquier limpieza global del blanco.

### Tela · [Bebé](../../artifacts/cuarta-tanda/recursos/oneplus-fourth-tela-baby.png) y [adulta](../../artifacts/cuarta-tanda/recursos/oneplus-fourth-tela-adult.png)

- El bebé usa `tela_motion_v2` con 40 poses y descanso 38–39. La adulta carga [tela_rest_v2](../../app/src/carePreview/assets/pets/tela/tela_rest_v2.json) con 43 poses, descanso 39–42 y despertar inverso. Se inventariaron también las alternativas adultas de 40 y 16 poses. [Inicio](../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt#L1430) prioriza la marcha en la red mientras está despierta. La columna de juego forzado sirve para inspeccionar arte. La lámina de habitaciones incluye la caza de una mosca.
- **Pata cortada en la escalada adulta, pose 15.** El borde superior de la pata queda recto durante 32 px en la fila 48. En la [hoja original](../../tools/tela/pipeline/raw/04_wall_climb.png) la pata inferior derecha rebasa la división horizontal de 512 px. El [extractor](../../tools/tela/pipeline/build_atlas_v2.py#L106) divide antes de normalizar y el corte ya aparece en el [fotograma intermedio](../../tools/tela/pipeline/atlas_v2/frames/tela_15_climb_03.png). El [generador de descanso](../../tools/tela/build_rest_atlas.py#L141) reutiliza el movimiento. Recuperar solo el fragmento perdido en los bancos afectados y conservar la limpieza posterior.

## 3. Cuidados y objetos

[Límites de las ventanas en cian](../../artifacts/cuarta-tanda/recursos/oneplus-fourth-bounds.png) · [Paneles de cuidados](../../artifacts/cuarta-tanda/recursos/oneplus-fourth-panels.png) · [Objetos empaquetados](../../artifacts/cuarta-tanda/recursos/oneplus-fourth-objects.png)

En [9.072 muestras](../../artifacts/cuarta-tanda/recursos/oneplus-fourth-care.csv), [336 excedieron el área visible](../../artifacts/cuarta-tanda/recursos/oneplus-fourth-overflow.txt). El recuento incluye varias fases del mismo gesto con movimiento normal y reducido.

| Elemento | Muestras | Inicio 320 × 220 | Escritorio 240 × 240 |
|---|---:|---|---|
| Cama de Yuki | 164 | 7 px por abajo | Hasta 27 px bebé y 18 px adulto |
| Cama de Menta | 164 | 7 px por abajo | Hasta 25 px bebé y 21 px adulta |
| Juego de Yuki sin objeto 3D | 8 | Sin exceso | Hasta 13 px por la derecha |

En Inicio cuadrado de 240 × 240 y en todas las pruebas de Tela no hubo desbordes. Revisar el [desplazamiento vertical de cuidados](../../app/src/main/java/com/pixelpals/app/feature/care/SpeciesCareRenderer.kt#L160) y ajustar el conjunto al espacio sin agrandar la ventana táctil. A mitad de la comida el cuenco tapa un ojo de Menta bebé y parte de un ojo de Yuki bebé. Revisar también el punto de contacto con la boca.

Las [divisiones de las hojas originales](../../artifacts/cuarta-tanda/recursos/seams.csv) revelan otro origen de cortes. El [extractor local](../../artifacts/home3d-app-staging_extract.py#L59) separa los objetos en x = 627. Los objetos son compartidos por ambas etapas.

- **Menta.** Cama de hoja, cuenco, aro trenzado y piedra. En la [hoja](../../artifacts/codex/home-decor-3d/starters-menta.png) la base de la piedra cruza el corte en 144 filas con alfa ≥128. En el [cuenco](../../app/src/main/assets/home3d/starters/menta_bowl.webp) quedan 237 píxeles aislados en las columnas 175–181, a 12 columnas vacías del objeto principal. La piedra perdió ese lado de su base.
- **Yuki.** Cama, cuenco, bola y trineo. La [hoja](../../artifacts/codex/home-decor-3d/starters-yuki.png) cruza la división superior en 171 filas sólidas en el extremo de la cama y la inferior en 23 junto al trineo. Reextraer cada silueta completa con margen independiente.
- **Tela.** Hamaca, cuenco, carrete y telar. Tras filtrar el velo de la [hoja](../../artifacts/codex/home-decor-3d/starters-tela.png) quedan 0 y 11 filas sólidas que cruzan la división. Revisar la sombra inferior antes de modificarla. El conteo por sí solo no confirma una pieza perdida.

## 4. Verificación y siguiente fase

1. Ejecutar `python3 -B tools/companion/audit_fourth_group.py` desde la raíz. Añadir `--debug-apk RUTA_APK --aapt2 RUTA_AAPT2` para contrastar el paquete. El [inventario](../../artifacts/cuarta-tanda/recursos/inventory.txt) confirmó 85/85 coincidencias en debug y paridad de los bancos fuente de debug y release. Las hojas originales de decoración son opcionales y locales.
2. [Compilación debug y androidTest](../../artifacts/cuarta-tanda/recursos/build.txt) con Gradle 8.13 en una copia aislada. El paquete de prueba conservaba el identificador de versión 2.7.19-debug (54). El repositorio estaba en e31cd97, 2.7.20 (55). Se [compararon byte a byte](../../artifacts/cuarta-tanda/recursos/source-check.txt) los árboles de Kotlin, pruebas instrumentadas y recursos de main, debug y carePreview empleados. Esta comprobación no valida el APK publicado.
3. En OnePlus NE2213 ejecutar [FourthGroupArtworkTest#auditBothSurfaces](../../app/src/androidTest/java/com/pixelpals/app/feature/home/FourthGroupArtworkTest.kt). Recoger los archivos `cache/fourth-*` de la copia temporal con el prefijo `oneplus-`. [Una prueba de diagnóstico completada](../../artifacts/cuarta-tanda/recursos/oneplus.txt) con 324 muestras de poses, 12 láminas y seis acciones de cuidados en tres encuadres, dos modos de movimiento, dos variantes de objetos y 21 instantes. Registra defectos visuales aunque termine en verde.
4. [Diez pruebas de regresión superadas](../../artifacts/cuarta-tanda/recursos/regresion.txt) en MentaTravelTest, TelaRestRouteTest, TelaSleepContinuityTest, YukiHomeHeatRenderingTest, TelaHomeWebRenderingTest y YukiThermalMemoryTest. Se dibujó en lienzos controlados con las vistas y renderizadores Android. Quedan fuera el lanzador en vivo y la batería instrumentada completa. Se desinstalaron los dos paquetes temporales.

**Orden para la fase 1.1.** Primero preservar la etapa de Yuki bajo calor y corregir las proporciones al crecer. Después restaurar los contornos y objetos a partir de sus originales, ajustar camas y cuencos y revisar el perfil de Menta sobre fondos claros y oscuros. Repetir las mediciones con las mismas dimensiones y comprobar en el lanzador que los bebés siguen siendo menores al moverse, descansar y cambiar de vista.
