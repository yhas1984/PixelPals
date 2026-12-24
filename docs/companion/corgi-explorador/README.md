# Corgi Explorador · Diseño artístico

[Comparador interactivo](index.html) · [Plan del piloto](../PLAN-LOOKS-CORGI.md) · [Bebé antes y después](bebe.png) · [Adulto antes y después](adulto.png)

**Decisión de fase 1.** Conservar el chaleco verde salvia con ribete miel y las gafas redondas de montura chocolate para probar el movimiento. Las doce poses son estudios estáticos. Las zonas ajenas al vestuario también presentan pequeños cambios de dibujo, por lo que las láminas requieren preparación antes de entrar en un atlas de producción.

![Corgi Explorador en el fondo de su hogar](hogar.png)

## Ficha para la tienda

| Concepto | Propuesta |
|---|---|
| Nombre | Corgi Explorador |
| Texto de la tarjeta | Un chaleco de campo, unas gafas redondas y mil pistas por descubrir. |
| Precio del conjunto | **200 monedas** |
| Incluye | Chaleco y gafas juntos, para Corgi bebé y adulto en Inicio y escritorio |
| Prueba, cambio de etapa y volver a equipar | 0 monedas |
| Estado | Solo en la maqueta. Venta desactivada. |

Una compra incluye ambas prendas, sin coste adicional al crecer. Venderlas por separado exigiría preparar y validar otras dos variantes por etapa. Se mantiene una sola opción para medir la acogida del piloto.

El [catálogo actual](../../../app/src/main/assets/cosmetics_catalog.json) tiene ocho tintes a 40 monedas, siete auras a 60–80 y doce flotantes a 60–100. El [desbloqueo de otra mascota](../../../app/src/main/java/com/pixelpals/app/data/repository/PixelPalsRepository.kt#L126) empieza en 350. El conjunto equivale a dos extras de la franja alta y a dos [paquetes pequeños de 100 monedas](../../../app/src/main/java/com/pixelpals/app/data/catalog/MonetizationCatalog.kt#L26). El precio es una hipótesis para el piloto. Antes de diseñar otro look conviene evaluar cuántas personas lo prueban, lo adquieren y lo siguen usando una semana después, diferenciando a quienes tenían saldo suficiente.

## Revisión estática

Dos láminas RGBA, [bebé](explorador-bebe.png) y [adulto](explorador-adulto.png), de 1536 × 1024 px cada una. Seis celdas cuadradas por edad. Se tomaron como referencia los fotogramas de [bebé](base-bebe.png) y [adulto](base-adulto.png) con el orden siguiente.

| Pose | Revisión |
|---|---|
| M0 · Reposo | Se leen pupilas, hocico y pecho. El chaleco deja libres cola y patas traseras. |
| M20 · Giro | La montura acompaña la perspectiva. Comprobar la continuidad de las patillas al incorporar M21. |
| M22 · De frente | Las dos lentes dejan visibles los ojos. El cuello del chaleco enmarca la pechera. |
| M11 · Marcha | La sisa rodea la pata delantera. Falta observar su recorrido durante el ciclo completo. |
| M3 · Olfateo | El adulto conserva el pequeño montículo con hierba del original tras una segunda revisión. El bebé acerca el hocico al suelo sin ese objeto. |
| C19 · Descanso | Los párpados cerrados siguen siendo legibles. Las gafas permanecen puestas por continuidad. Ajustar el apoyo del adulto al entrar en reposo. |

La prueba compara [fondo oscuro](previa.png), [fondo claro](claro.png) y el [fondo del hogar](hogar.png) en un navegador local. Se aplicó la proporción de [Corgi bebé de 0,73](../../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt#L23) en la vista conjunta. El modo «Antes y después» compara cada etapa a igual tamaño. La escala es ilustrativa. El fondo es el recurso real del hogar sin el motor de Android, sus objetos ni sus animaciones.

### Control de bordes y posición

[Mediciones por pose](medidas.csv) · [Verificador de solo lectura](verificar.cpp) · [Instrucciones enviadas al generador integrado](prompts.md)

- Se midió el contorno con alfa superior a 12/255, en coordenadas equivalentes a una celda de 256 px. El margen mínimo visible fue de 8 px. No se aprecian cortes ni halos blancos en las tres vistas.
- Diez de las doce celdas tienen algún píxel de opacidad muy baja en el borde exterior. Antes de exportar, limpiar los residuos aislados fuera del personaje, conservando el suavizado de su contorno y la tierra de M3.
- La intersección sobre la unión de las siluetas original y vestida va del 94,01 % al 98,07 %. Este indicador mide solapamiento, sin acreditar igualdad de expresiones o colores.
- El extremo inferior difiere como máximo 1 px en once poses. En C19 adulto queda 2,5 px más abajo. Comparar el apoyo real con la cama y ajustar la posición al preparar la secuencia. El extremo inferior puede ser una pata, un objeto o el hocico.
- Antes de animar, recuperar el dibujo original fuera de las prendas, verificar el apoyo y repetir el control de márgenes. Revisar luego M10–13 y M0–20–21–22 en ambos sentidos, con especial atención al bolsillo, la montura y el pelaje.

Los PNG de revisión están fuera de la app. Su peso no representa el coste final del conjunto. Esta fase deja pendientes las pruebas de movimiento, la integración en Android, la validación en el OnePlus y la compra con monedas.
