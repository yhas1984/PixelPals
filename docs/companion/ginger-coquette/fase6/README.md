# Ginger Coquette · Fase 6

[Diseño](../README.md) · [Integración de las dos edades](../fase5/README.md) · [Resultados del OnePlus](pruebas.txt) · [Tiempos de la tienda](shop.csv)

Con Ginger seleccionada, abre **Tienda → Extras → Conjuntos → Probar gratis**. Puedes elegir Bebé o Adulta, comparar Original con Coquette y ver a Ginger sentada, caminando y girando. El cambio de edad es local al probador. Al comparar el aspecto original, el botón vuelve al vestido antes de ofrecer la compra. Con movimiento reducido se usan poses fijas.

![Catálogo, probador y armario de Ginger en el OnePlus](tienda.jpg)

**Una compra de 200 monedas cubre las dos edades.** La confirmación indica cuánto quedará en el monedero. La compra incorpora el conjunto a **Mis extras → Abrir armario**. Equiparlo o quitarlo es gratuito. El vestido se conserva al crecer. El armario guarda por separado el conjunto y el extra tradicional. Los tintes y flotantes se pausan mientras se usa el vestido y las auras se mantienen.

[Comparación en el diálogo](probador.jpg) · [Misma pose y cámara](comparacion.jpg) · [Frente durante el giro](giro.jpg) · [Confirmación y equipamiento](armario.jpg) · [Inicio en ambas edades](inicio.jpg)

## Cambios técnicos

- [PetLook](../../../../app/src/main/java/com/pixelpals/app/core/visuals/PetLook.kt) identifica el producto `look_ginger_coquette` y mantiene separado `look_corgi_explorer`. Los dos comparten [probador](../../../../app/src/main/java/com/pixelpals/app/feature/store/LookFittingRoom.kt), filtros y [estado de tienda](../../../../app/src/main/java/com/pixelpals/app/feature/store/StoreUiState.kt). Se descartan las confirmaciones de una mascota anterior.
- El [repositorio](../../../../app/src/main/java/com/pixelpals/app/data/repository/PixelPalsRepository.kt) comprueba especie y propiedad, valida el paquete antes de cobrar y registra débito y producto en una transacción de Room. La selección de la fase 5 era de prueba y no se convierte en una compra. Se retiró ese interruptor. La propiedad es local, como las demás compras con monedas.
- El [lector](../../../../app/src/main/java/com/pixelpals/app/core/visuals/GingerCoquette.kt) comprueba el manifiesto y las sumas SHA-256 de ambas edades. Los 95 WebP y el manifiesto ocupan 2.049.229 bytes. Coinciden con el paquete de fase 4 y con los recursos combinados de release. La vista previa vestida utiliza ocho bitmaps de 240 × 240, 1.843.200 bytes (1,76 MiB). Reutiliza esas imágenes cuando ya están en memoria. Esta medida excluye el aspecto original, el fondo y el resto del proceso.
- El giro frontal con vestido conserva la posición del lazo al cambiar de dirección. Los perfiles siguen reflejando el cuerpo y sus detalles. El aspecto original de la bebé conserva su giro sencillo porque su atlas carece de las dos poses de transición.

## Comprobaciones

Se compiló en una copia aislada con Gradle 8.13. Pasaron 733 pruebas JVM debug sin omisiones, la generación de los APK debug y AndroidTest, la compilación Kotlin de release y la combinación de sus recursos.

![Falta una moneda, confirmación, compra y equipamiento](compra.jpg)

En el OnePlus NE2213 se registraron **47 ejecuciones instrumentadas correctas** en las tandas finales. La [prueba del armario](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/ExplorerWardrobeTest.kt) utiliza monedas, preferencias y bases de datos de prueba.

| Caso | Resultado |
|---|---|
| Compra en bebé | Con 199 monedas no se cobró. Cancelar conservó 237. Confirmar dejó 37. Tres solicitudes concurrentes en otra base produjeron un solo débito. El crecimiento conservó el vestido. |
| Reinicio | Una nueva instrumentación tras detener la copia recuperó propiedad, selección, etapa adulta y 37 monedas. Al quitar el vestido se conservó el extra anterior. |
| Fallo simulado al guardar el producto | Room revirtió el débito y conservó las 237 monedas. |
| Compra en adulta | Se compraron y equiparon Coquette y Explorador por separado en una base temporal. Quitar Coquette dejó a Corgi equipado. Volver a bebé no exigió otra compra. |
| Paquete incompleto, dos ejecuciones | Una variante temporal sin adulta-C0.webp rechazó la compra en bebé. Con propiedad previa mantuvo la compra y el saldo y permitió dibujar el aspecto original. |
| Regresión de 40 pruebas | Incluye ocho de [Ginger Coquette](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/GingerCoquetteIntegrationTest.kt), movimiento, giro, descanso, cuidados, ovillo, trepador y Corgi Explorador. |
| Tienda visible | El [recorrido de la tienda](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/ExplorerLiveTest.kt) abrió el catálogo y el diálogo, cambió de edad, alternó 20 veces el aspecto por edad, canceló y confirmó, equipó y quitó el conjunto y volvió a Inicio. |

**Alcance.** Con los banners de debug activos apareció otra ventana y el diálogo perdió el foco durante el giro. Para completar el recorrido visible se desactivaron los banners únicamente en la copia de prueba. No se tomó ninguna decisión de consentimiento. Las pruebas del repositorio y las vistas aisladas usaron la configuración habitual. Las capturas combinan vistas de la app en el dispositivo y comparaciones fuera de pantalla. Se retiraron los dos paquetes temporales. No se sustituyó la instalación habitual ni se publicó ninguna versión.

Queda por comprobar la convivencia del diálogo con los avisos publicitarios, la superposición en el lanzador real y el consumo prolongado. No se ejecutó toda la batería instrumentada.
