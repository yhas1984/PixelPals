# Taro Jardinero · Fase 6

[Integración previa](../fase5/README.md) · [Pruebas](pruebas.txt) · [Mediciones](shop.csv) · [Fichas](fichas.jpg)

Con Taro seleccionado, abre **Tienda → Extras → Conjuntos → Probar gratis**. Puedes cambiar entre bebé y adulto y comparar Original con Jardinero sin cambiar la edad de tu mascota. **250 monedas desbloquean las dos edades.** La confirmación indica cuánto te quedará. La compra guarda el traje en el armario. Pulsa **Equipar** para usarlo o **Quitar** para volver al aspecto original. Volver a equiparlo es gratis.

![Catálogo y probador del OnePlus con ambas edades](tienda.jpg)

## Revisión visual en el OnePlus

- El [probador](../../../../app/src/main/java/com/pixelpals/app/feature/store/LookFittingRoom.kt) ofrece cinco opciones. De pie muestra la vista frontal. [Marcha y giro](giro.jpg) permiten comprobar las patas y el sombrero. [Caparazón y molinillo](especiales.jpg) muestran cómo se recoge Taro y cómo reacciona al juguete. El bebé mantiene el factor de crecimiento 0,74.
- En la primera revisión, la pose erguida M24 hacía que el original pareciese crecer a mitad del giro. El giro original ahora reproduce M12 a M15 a 300 ms por celda. El traje usa las siete posiciones de Inicio. El [encuadre](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt) mantiene el suelo del traje y ajusta el original a las patas visibles. La cámara reserva sitio para las aspas en la acción del molinillo.
- Las láminas de [bebé](poses-BABY.jpg) y [adulto](poses-ADULT.jpg) reúnen 80 muestras a tiempos fijos dibujadas por la vista Android. Cada bloque muestra marcha, giro, caparazón y molinillo. Arriba aparece el traje y abajo el original. En la repetición se ve el giro a la misma altura, con el sombrero y las patas dentro del encuadre.
- Las capturas de tienda proceden de las vistas de la actividad y el diálogo durante el recorrido instrumentado. Se comprobó la pausa al perder el foco, la reanudación, el [movimiento reducido](movimiento-reducido.jpg) y la [vuelta a Inicio](inicio.jpg) con el retrato y la mascota equipados.

## Compra y armario

![Comparación con el original, confirmación y equipamiento](compra.jpg)

| Prueba | Resultado |
| --- | --- |
| Saldo insuficiente y cancelación | Con 249 monedas faltó una. Cancelar dejó las 287 monedas de prueba intactas. |
| Confirmación y concurrencia | Quedaron 37 monedas. La confirmación accidental inmediata se ignoró. De tres compras concurrentes solo una descontó monedas. |
| Fallo al guardar la compra | Al provocar un fallo tras descontar el saldo, la transacción devolvió las monedas y el artículo siguió sin comprar. |
| Recurso ausente | Se omitió `adulto-C0.webp` en una copia de prueba. Se bloqueó la compra desde bebé sin cobrar. Con compra previa se conservó la propiedad, se impidió equipar el paquete incompleto y se usó el original. |
| Evolución y reinicio | El traje comprado y equipado en bebé siguió activo tras evolucionar y abrir otro proceso. También se probó la compra desde adulto y el cambio a bebé. |
| [Armario](armario.jpg) | Quitar y volver a equipar conserva el saldo y la selección de otra mascota. El tinte y los flotantes quedan en pausa mientras se usa el traje. Las auras siguen activas. |

El [catálogo](../../../../app/src/main/java/com/pixelpals/app/core/visuals/PetLook.kt) identifica el conjunto como `look_taro_jardinero`. El [lector](../../../../app/src/main/java/com/pixelpals/app/core/visuals/TaroGardener.kt) comprueba el manifiesto y los archivos de ambas edades antes de completar la compra. La selección se guarda en `pixelpals_wardrobe` con la clave `taro_jardinero`. El antiguo interruptor de pruebas quedó retirado y su preferencia se ignora.

## Peso y memoria

Los 127 archivos de la fase 4 ocupan 2.288.684 bytes, con 2.273.215 bytes de contenido comprimido en la APK debug. Se comprobó la igualdad de los archivos con el paquete original y los recursos combinados de release. El probador conserva la comparación de la edad visible. Cada aspecto usa 26 imágenes de 192 × 192, que suman 3.833.856 bytes por aspecto y 7,31 MiB juntos. Las 24 celdas de movimiento y los dos giros del traje se comparten por referencia cuando también están en uso en Inicio.

| Sesión | Apertura | Mediana de 20 cambios de aspecto | Rango | Máximo PSS muestreado | Máximo gráfico muestreado |
| --- | ---: | ---: | ---: | ---: | ---: |
| Bebé | 140 ms | 8 ms | 3–132 ms | 237.875 KiB | 5.544 KiB |
| Adulto | 116 ms | 6 ms | 4–117 ms | 209.991 KiB | 5.596 KiB |

Los tiempos miden hasta que la vista está lista y tiene el foco. Los máximos de [shop.csv](shop.csv) corresponden al proceso de prueba, incluidas las capturas. El PSS y la categoría gráfica de Android miden conceptos distintos del coste de los bitmaps.

## Alcance

Se usaron una instalación temporal en el OnePlus y monedas de prueba. Pasaron 740 pruebas JVM debug y 29 instrumentadas seleccionadas, incluido el recorrido de tienda. Se compiló Kotlin de release y se combinaron sus recursos. La regresión incluye la vista de escritorio instrumentada. La [fase 7](../fase7/README.md) documenta la validación con la superposición en el lanzador real y los cambios repetidos de vestuario. No se publicó ninguna versión.
