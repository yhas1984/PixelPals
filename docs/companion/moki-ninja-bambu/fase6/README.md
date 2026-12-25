# Moki Ninja de Bambú · Fase 6

[Integración previa](../fase5/README.md) · [Pruebas](pruebas.txt) · [Medidas del OnePlus](shop.csv) · [Fichas](fichas.jpg)

Selecciona a Moki y abre **Tienda → Extras → Conjuntos → Probar gratis**. Puedes elegir Bebé o Adulto, alternar entre Original y Ninja de Bambú y probar cinco poses y acciones. La edad de la vista previa se limita al probador.

**250 monedas cubren las dos edades.** La confirmación indica el saldo restante. El conjunto se guarda en el armario y tú decides cuándo equiparlo. Puedes quitarlo o volver a ponérselo gratis desde **Abrir armario**. La selección se mantiene al crecer. Las auras siguen activas. Los tintes y flotantes conservan su selección y se pausan mientras se usa la túnica.

![Catálogo, caza, equipamiento y armario del adulto en el OnePlus](tienda.jpg)

## Ajustes visuales

- El [probador](../../../../app/src/main/java/com/pixelpals/app/feature/store/LookFittingRoom.kt) usa el ciclo de caza de Moki y las coordenadas de la lengua de cada edad. Respeta el movimiento reducido y pausa el reloj cuando el diálogo pierde el foco.
- El traje incorpora una línea de suelo común. Las celdas del aspecto original tienen márgenes distintos. En la primera revisión el bebé rozaba el borde inferior y cambiaba de altura durante la marcha. Ahora [el encuadre](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt) apoya las patas visibles en el mismo suelo y mantiene el zoom al cambiar de aspecto.
- La [marcha y el giro](giro.jpg) muestran el cambio a la otra edad desde cada una de las dos sesiones. El giro vestido utiliza tres poses propias y sus reflejos. El original pasa por la vista frontal. También se revisaron [caza y camuflaje](especiales.jpg) y la [vuelta a Inicio](inicio.jpg) con el retrato y el personaje equipados.
- Las láminas de [bebé](poses-BABY.jpg) y [adulto](poses-ADULT.jpg) contienen 80 muestras dibujadas a tiempos fijos en Android. Las primeras cuatro filas muestran marcha, giro, caza y camuflaje con el traje. Las cuatro inferiores repiten las acciones con el aspecto original.

## Compra y armario

![Confirmación, compra, retirada y equipamiento](armario.jpg)

| Caso comprobado | Resultado |
| --- | --- |
| [Saldo insuficiente](compra.jpg) y cancelación | Con 249 monedas faltó una. Cancelar mantuvo las 287 monedas de prueba. |
| Confirmación, doble toque y concurrencia | La confirmación dejó 37 monedas. Se ignoró el segundo toque inmediato. De tres compras simultáneas solo una descontó monedas. |
| Interrupción entre débito y entrega | La transacción se revirtió. |
| Edad y persistencia | Se probó comprar como adulto y también comprar como bebé, evolucionar y restaurar el conjunto en otro proceso. |
| Selección independiente | Se impidió equipar sin compra y se conservó el conjunto de la otra mascota. |
| Paquete incompleto | Se omitió adulto-C0.webp en una variante de prueba. Se bloqueó el cobro incluso para bebé. Una compra anterior siguió en el inventario y se usó el arte original. |

El [catálogo](../../../../app/src/main/java/com/pixelpals/app/core/visuals/PetLook.kt) identifica el conjunto como `look_moki_ninja_bambu`. La tienda sustituye al interruptor debug de la fase 5. La preferencia del armario es independiente de aquella prueba. Los 96 WebP y su manifiesto ocupan 1.324.060 bytes. Se compararon con el [paquete optimizado](../fase4/pack) en el APK debug y en los recursos combinados de release.

## Alcance de las pruebas

El [contrato del armario](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/ExplorerWardrobeTest.kt) mide por edad 14 imágenes de 192 × 192 del traje (2.064.384 bytes) y 11 originales (1.622.016 bytes). **3,52 MiB** es la suma de esas imágenes al comparar ambos estilos. Excluye la interfaz, el resto del proceso y las copias temporales. Las imágenes del traje se comparten con Inicio. El comparador se vacía al cambiar de edad y al cerrar el probador.

En el [recorrido visible](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/ExplorerLiveTest.kt) del OnePlus NE2213 con Android 16 se alternó 20 veces por edad entre original y traje. El diálogo quedó listo en 183 ms para bebé y 137 ms para adulto. Los cambios de aspecto tardaron hasta 67 ms en esta ejecución. Son tiempos hasta que la vista estuvo lista y con foco. El CSV también recoge muestras del proceso completo.

La primera ejecución produjo una lámina estática y falló al iniciar el terrario. Se aisló la configuración de movimiento del ensayo y se añadió una comprobación de que la primera y la tercera muestra de cada fila difieren. La causa inicial exacta no quedó confirmada. La regresión del terrario y la caza pasó en las dos repeticiones posteriores.

La ejecución final pasó 738 pruebas JVM debug y 21 instrumentadas seleccionadas, incluidas las dos variantes de paquete incompleto y el recorrido visible. Se compiló Kotlin de release. Se retiraron la copia temporal y su paquete de pruebas. Se usaron monedas de prueba sin tocar la instalación habitual. La superposición en el lanzador real y la estabilidad prolongada quedan para la fase 7.
