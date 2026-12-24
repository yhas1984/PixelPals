# Tienda, extras y looks completos

[Catálogo](../../artifacts/tienda-extras/catalogue.png) · [Comparador](../../artifacts/tienda-extras/try.png) · [Corgi bebé](../../artifacts/tienda-extras/portraits-BABY.png) · [Corgi adulto](../../artifacts/tienda-extras/portraits-ADULT.png)

## Cambios realizados

El catálogo conserva los 27 productos, sus identificadores y precios. Permite combinar el tipo con «Mis extras» o «Con mi saldo». Esta última opción muestra artículos pendientes de compra que se pueden pagar con el saldo actual. Las tarjetas usan un fotograma de Inicio, compartido entre las filas. El comparador alterna el extra y el aspecto actual sin modificar el equipamiento. Para un extra ya equipado permite verlo sin efecto.

Las siete auras y los doce flotantes usan ilustraciones vectoriales propias. Los ocho tintes siguen aplicando filtros. La posición de los flotantes se calcula respecto al cuerpo. No hay seguimiento de las orejas, la nariz, el cuello ni la dirección de la mirada. Un sombrero flotante puede separarse de la cabeza al agacharse.

## Propuesta para ropa y gafas

Un look completo necesita su propio dibujo por pose y edad. Vender por conjunto permite decidir en cada fotograma dónde quedan el puente de las gafas, las patillas, el borde de la chaqueta y las patas que la tapan. Para combinaciones independientes, dos chaquetas y tres gafas darían seis combinaciones vestidas, además de las variantes con una sola prenda.

### Piloto recomendado para Corgi

| Recurso actual | Bebé | Adulto |
| --- | ---: | ---: |
| Movimiento, incluido giro, descanso y despertar | [23 poses](../../app/src/main/assets/pets/corgi/baby/corgi_motion_v2.json) | [23 poses](../../app/src/carePreview/assets/pets/corgi/corgi_motion_v2.json) |
| Cuidados | [24 poses](../../app/src/main/assets/pets/corgi/baby/care_v1.json) | [24 poses](../../app/src/carePreview/assets/pets/corgi/care_v1.json) |

Los cuatro PNG de referencia suman 5.520.580 bytes, unos 5,52 MB. Es el tamaño actual de las imágenes antes de empaquetar. El tamaño de una variante vestida depende de su compresión. El recuento excluye avatares, ilustraciones de crecimiento y miniaturas independientes.

1. Probar unas gafas redondas y un chaleco en reposo, perfil, giro, olfateo, sueño y caricia. Revisar su silueta y qué partes del cuerpo ocultan la ropa. Conservar los rasgos e identidad de Corgi.
2. Si funciona visualmente, completar las 94 poses. Mantener el orden de las celdas, los pivotes, las duraciones y los puntos de contacto. Comprobar el margen de las prendas y los recortes de las animaciones de cola y orejas.
3. Identificar cada conjunto por mascota y look, con ambas edades incluidas. La compra desbloquea el conjunto. La vista previa muestra una selección temporal. Equipar cambia los recursos activos y quitar restaura los originales. Evitar cualquier escritura sobre los archivos base.
4. Resolver los recursos por mascota, etapa, look y acción para Inicio, escritorio, descanso y cuidados. Incluir la variante en la clave de caché, preparar el cambio fuera del hilo de dibujo y conservar la fase del movimiento. Si falta una pieza, mantener la variante anterior y desactivar el cambio.
5. Revisar la transición bebé-adulto, la restauración del aspecto tras reiniciar y los recorridos de compra, cancelación y equipamiento. Probar ambos sentidos de marcha y cada animación sobre fondos claros y oscuros antes de habilitar una venta.

Esta propuesta no añade un producto a la tienda ni activa una compra real.
