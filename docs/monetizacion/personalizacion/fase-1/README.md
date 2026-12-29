# Fase 1 · Tinte y aura independientes

En **Tienda → Extras → Mis extras**, cada mascota tiene una selección de tinte y otra de aura. Al tocar una se abre su categoría. Se pueden cambiar y quitar por separado. La elección se conserva al pasar de bebé a adulto. Los artículos adquiridos siguen disponibles para las demás mascotas, que pueden llevar combinaciones diferentes.

![Mis extras y el probador de Corgi bebé con Explorador y con el aspecto original](wardrobe.jpg)

## Qué ve quien compra

| Acción | Resultado en Inicio y escritorio |
|---|---|
| Elegir un tinte con un aura equipada | Cambia el color y se conserva el aura. |
| Elegir un aura con un tinte equipado | Cambia la animación y se conserva el tinte. |
| Ponerse un look | Se conserva el color del arte del look. El aura sigue activa y el tinte queda en pausa. |
| Cambiar el tinte con el look puesto | El probador permite verlo sin ropa. La confirmación muestra el aspecto que quedará equipado e indica qué tinte se sustituye. |
| Volver a Original | Se recupera el último tinte guardado junto con el aura actual. |
| Usar un flotante antiguo | Ocupa la misma casilla que el aura y se pausa con ropa. Sigue disponible para quien ya lo tenía. |

Con los ocho tintes, siete auras y un look por especie hay **80 apariencias posibles** por mascota y etapa en cada superficie. Son 9 × 8 sin ropa y 8 con ropa, contando la opción de dejar cada casilla vacía. La [auditoría previa](../README.md) contaba 24. Este cálculo excluye los objetos retirados y las variantes de pose. Se mantienen los precios y las recompensas.

## Validación en el OnePlus

Se hicieron dos recorridos completos en un OnePlus NE2213 con Android 16. Cada recorrido cubrió 12 mascotas × 2 etapas × 2 apariencias × 2 superficies, **96 vistas** con Aguamarina y Corazoncitos guardados. Se comprobó que ambos efectos se aplicaban sin look y que solo aparecía el aura con look.

En cada lámina, las filas muestran primero la primera mascota bebé y adulta y después la segunda bebé y adulta. Las columnas, de izquierda a derecha, muestran **Inicio original, escritorio original, Inicio con look y escritorio con look**. Las imágenes corresponden al segundo recorrido.

| Mascotas | Capturas |
|---|---|
| Corgi y Ginger | [Ver 16 vistas](corgi-ginger.jpg) |
| Lumi y Moki | [Ver 16 vistas](lumi-moki.jpg) |
| Taro y Patito | [Ver 16 vistas](taro-patito.jpg) |
| Bloop y Ángel | [Ver 16 vistas](bloop-angel.jpg) |
| Diablillo y Yuki | [Ver 16 vistas](diablillo-yuki.jpg) |
| Menta y Tela | [Ver 16 vistas](menta-tela.jpg) |

La [prueba del dispositivo](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/CosmeticEquipmentDeviceTest.kt) abrió Inicio, comprobó el foco y verificó la mascota, etapa y efectos. Al volver al lanzador comprobó la ventana de superposición real, su actividad y el filtro de color. Para proteger la privacidad, las capturas registran solo las vistas de PixelPals. El fondo oscuro de las láminas sustituye la transparencia del escritorio. Las celdas están ajustadas para facilitar la inspección y no permiten comparar el tamaño físico entre superficies.

### Compras y compatibilidad

- Con Corgi bebé Explorador se compró Tono Rosa en lugar de Aguamarina. El saldo de prueba pasó de 100 a 60 monedas. [La confirmación](compra.png) muestra el look, Corazoncitos, el saldo posterior y la pausa del tinte. Se repitió la selección del artículo adquirido sin nuevo cobro. Se verificó la retirada individual de ambos efectos y el cambio entre Original y Explorador en el probador.
- Con Tela seleccionada se comprobó que cancelar una prueba conserva el saldo y que la compra del aura se aplica a Tela.
- Pasaron ocho pruebas adicionales de copias, propiedad y selección. Se leyeron las preferencias antiguas de un solo efecto, se añadieron los efectos complementarios y se restauraron las dos selecciones de Corgi y Ginger. La restauración comprueba la propiedad local de cada artículo. Una selección que una versión anterior ya había sobrescrito no se puede reconstruir.
- Compilaron la APK debug y la APK de pruebas. Pasaron 804 pruebas JVM de debug y 793 de release, sin fallos ni omisiones. La validación instrumentada fue específica de esta fase. Se retiraron los dos paquetes temporales de pruebas y se conservó la instalación habitual.

### Límites de la revisión

En algunas poses, los corazones rozan la silueta. Se aprecia en Moki y Taro adultos. Aguamarina oscurece a Diablillo adulto y los corazones se ven pequeños en Tela bebé en Inicio. Conviene revisar contraste y distancia por especie antes de producir nuevas auras. La matriz visual cubre una combinación representativa y el cambio a Rosa en la tienda. Quedan fuera las demás combinaciones, la caducidad de pases, el movimiento reducido y las mediciones prolongadas de consumo.

## Referencias de implementación

- [Reglas de combinación y pausa](../../../../app/src/main/java/com/pixelpals/app/data/catalog/CosmeticEquipment.kt), [preferencias](../../../../app/src/main/java/com/pixelpals/app/data/prefs/CosmeticPreferences.kt) y [restauración](../../../../app/src/main/java/com/pixelpals/app/data/backup/ProgressBackupManager.kt).
- [Tienda y confirmación](../../../../app/src/main/java/com/pixelpals/app/feature/store/CosmeticsTabFragment.kt), [probador](../../../../app/src/main/java/com/pixelpals/app/feature/store/LookFittingRoom.kt), [Inicio](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) y [escritorio](../../../../app/src/main/java/com/pixelpals/app/PetView.kt).
- [Pruebas de combinaciones y flotantes](../../../../app/src/test/java/com/pixelpals/app/feature/store/ExtraFiltersTest.kt) y [formato de copias](../../../../app/src/test/java/com/pixelpals/app/data/backup/ProgressBackupCodecTest.kt).
