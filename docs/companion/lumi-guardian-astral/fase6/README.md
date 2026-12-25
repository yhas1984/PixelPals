# Lumi Guardián Astral · Fase 6

[Integración de la fase 5](../fase5/README.md) · [Pruebas y medidas](pruebas.txt) · [Fichas del conjunto](fichas.jpg)

Con Lumi seleccionado, abre **Tienda → Extras → Conjuntos → Probar gratis**. Elige Bebé o Adulto y alterna entre Original y Guardián Astral. La edad de la vista previa solo se aplica al probador. Puedes ver a Lumi de pie, en marcha, durante el giro y haciendo magia. Con movimiento reducido se muestran poses fijas.

![Catálogo, magia de bebé, equipamiento y armario de adulto en la tienda visible](tienda.jpg)

**250 monedas cubren las dos edades.** La confirmación indica cuánto quedará en el monedero. Puedes equipar o quitar el conjunto sin coste desde **Mis extras → Abrir armario**. La selección se mantiene al crecer. Las auras siguen activas. Los tintes y flotantes se pausan mientras se usa la capa y conservan la selección anterior.

## Revisión visual en el OnePlus

Las láminas de [bebé](poses-BABY.jpg) y [adulto](poses-ADULT.jpg) muestran cinco instantes de marcha, giro y magia con el traje en las tres primeras filas, y el aspecto original en las siguientes. Se dibujaron en las vistas de Android con tiempos fijos. En los 60 fotogramas revisados, patas y capa quedan dentro del encuadre. El giro vestido utiliza cinco pasos y mantiene centrado el frente sin añadir un orbe a una cola oculta. La [magia](magia.jpg) usa las coordenadas del orbe de cada aspecto y edad. El [giro](giro.jpg) del aspecto original conserva las poses de su propio atlas.

![Saldo insuficiente, confirmación, compra realizada y conjunto equipado](compra.jpg)

## Compra y persistencia

La [prueba del armario](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/ExplorerWardrobeTest.kt) usó fondos y datos de una copia independiente en el OnePlus NE2213 con Android 16.

| Comprobación | Resultado |
|---|---|
| Saldo y confirmación | Con 249 monedas faltó una. Cancelar conservó 287. Confirmar dejó 37. |
| Doble toque y concurrencia | Se protegió el botón de confirmación. Tres solicitudes concurrentes produjeron un solo cobro. |
| Fallo al guardar la propiedad | La transacción de Room revirtió el débito. |
| Ambas edades y reinicio | Se comprobó la compra desde cada edad. El crecimiento y el reinicio conservaron el conjunto. La selección de Corgi siguió siendo independiente. |
| Paquete incompleto | Una variante sin `adulto-C0.webp` bloqueó la compra desde bebé. Si el producto ya se tenía, conservó la propiedad y el saldo y permitió usar el original. |
| Movimiento reducido | La pose permaneció fija y cambiar la edad de prueba no cambió la etapa real. |

## Implementación y coste

- [PetLook](../../../../app/src/main/java/com/pixelpals/app/core/visuals/PetLook.kt) identifica el producto `look_lumi_guardian_astral`. El [repositorio](../../../../app/src/main/java/com/pixelpals/app/data/repository/PixelPalsRepository.kt) reutiliza la transacción de compra de conjuntos. Se retiró el interruptor experimental de la fase 5. Su preferencia de prueba no concede propiedad.
- [LumiAstral](../../../../app/src/main/java/com/pixelpals/app/core/visuals/LumiAstral.kt) valida las dos edades. Los 130 WebP y el manifiesto suman 2.079.747 bytes. Se compararon byte a byte con la fase 4, los archivos del APK debug y los recursos combinados de release.
- El [probador](../../../../app/src/main/java/com/pixelpals/app/feature/store/LookFittingRoom.kt) usa 16 bitmaps distintos de 216 × 216 con el traje y 17 de 192 × 192 del original. Se midieron 2.985.984 y 2.506.752 bytes respectivamente en cada edad, **5,24 MiB** al comparar ambos estilos de una edad. Se verificó la reutilización de las imágenes vestidas en movimiento. Estas cifras excluyen fondos, memoria transitoria y demás recursos del proceso.

## Alcance de las pruebas

Con Gradle 8.13 se generaron los APK debug y de instrumentación, se compiló Kotlin de release y se combinaron sus recursos. En la tanda inicial pasaron 736 pruebas JVM y 39 ejecuciones instrumentadas seleccionadas, incluidas 31 de regresión. Con el recorrido visible posterior se alcanzaron 40 ejecuciones instrumentadas correctas. La batería instrumentada completa queda fuera de esta tanda.

## Reintento en la tienda visible

El primer reintento reprodujo una selección inválida. El test seleccionaba a Lumi sin haberlo desbloqueado. Al comprobar la propiedad, la aplicación recuperó a Corgi y rechazó la compra del conjunto. La copia conservaba las 287 monedas y no tenía el producto. Se corrigió la preparación de [ExplorerLiveTest](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/ExplorerLiveTest.kt). En la copia temporal, la prueba desbloquea la mascota con monedas ficticias al precio del catálogo, comprueba el saldo inicial y verifica la selección antes de comprar el traje. La lógica de la aplicación permanece intacta.

**Recorrido completo sin banners, 31,543 s.** En el OnePlus se abrió la tienda, se compararon ambos aspectos 20 veces por edad, se canceló la primera compra y se confirmó la segunda. El saldo pasó de 287 a 37. Al cambiar a adulto el traje seguía disponible. Se quitó, se volvió a equipar y se verificó la vuelta a Inicio con el traje en ambas edades. [Compra y armario](armario.jpg) · [Mediciones](shop.csv)

![Inicio con Lumi bebé y adulto en el OnePlus](inicio.jpg)

**Repetición con la configuración habitual de debug.** También se comprobaron el cobro, el equipamiento de bebé y quitar y volver a equipar el conjunto de adulto. Android registró una detención forzada durante la captura del armario de adulto. Quedó sin verificar la última vuelta a Inicio en esta configuración. El registro no permite atribuir el cierre a los banners. [Capturas](armario-debug.jpg) · [Mediciones parciales](shop-debug-parcial.csv)

El lanzador real queda fuera de esta prueba de tienda.

Se retiraron la aplicación temporal y su paquete de pruebas. La instalación habitual se mantuvo intacta.
