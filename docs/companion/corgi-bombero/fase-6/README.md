# Corgi Bombero · Fase 6

**Una compra de 250 monedas desbloquea el uniforme de bebé y adulto.** Explorador sigue costando 200. Las dos compras se conservan al cambiar de atuendo. La tienda muestra dos fichas de Corgi y un único traje equipado.

![Catálogo, confirmación y armario](oneplus/tienda.png)

## Cómo probarlo

1. Selecciona a Corgi. En **Tienda → Extras → Looks**, abre **Corgi Bombero**.
2. Cambia entre **Bebé** y **Adulto**. Compara el conjunto con **Original**. El probador tiene su propia edad y animación. Saltar aparece con el uniforme.
3. Pulsa **Comprar por 250 monedas**. Comprueba el saldo restante y confirma. Si Corgi lleva Explorador, lo mantiene hasta que pulses **Equipar**.
4. Abre Explorador desde el armario. Puedes volver a equiparlo sin pagar. Para recuperar el pelaje original, abre el conjunto equipado y pulsa **Quitar**.

![Comparación de las dos edades y las cuatro poses](oneplus/prendas.png)

![Cambio de conjunto sin perder el anterior](oneplus/cambio.png)

## Selección y recursos

El identificador de Bombero es `look_corgi_bombero`. La selección permanente se guarda en `product/CORGI` y la restauración reconoce el indicador antiguo de Explorador. El interruptor temporal de la fase 5 se retiró. Un pase de prueba puede mostrar un conjunto sin modificar la propiedad ni la selección guardada.

Los [15 archivos](../../../../app/src/main/assets/looks/corgi_bombero/) del paquete ocupan 1.869.179 bytes. Se comparó cada archivo del APK con el original de la fase 4. La comprobación previa al cobro revisa el manifiesto, los tamaños, la geometría y los metadatos de ambas edades. El probador lee ocho poses de movimiento, tres del lado opuesto y siete de salto.

| Edad | Poses del uniforme | Memoria de los mapas de bits |
|---|---:|---:|
| Bebé | 18 | 2.230.272 B · 2,13 MiB |
| Adulto | 18 | 3.115.008 B · 2,97 MiB |

Estas [mediciones](oneplus/frames.csv) suman `allocationByteCount` de las imágenes distintas del uniforme en el probador. Excluyen el traje original, otras vistas, memoria temporal de decodificación y texturas de GPU.

## Validación en el OnePlus NE2213

Se compiló la variante aislada 2.7.32-debug (67) con Gradle 8.13. El SHA-256 del APK ensayado fue `fb86a7dd8f1828f69df3461f00d4e3163bdf7dc5058559be9f14d5d7fc423504`.

- [124 pruebas JVM en 22 clases](oneplus/jvm.csv) de tienda, Corgi y armario. Todas pasaron.
- [7 pruebas instrumentadas](oneplus/instrumentacion.txt) en el teléfono. El recorrido usó el adaptador de la tienda, el probador, el modelo de la tienda y una base de datos de pruebas.
- Con 249 monedas, la compra se rechazó. Con 287 se probaron el saldo desactualizado, la cancelación, el doble toque y la confirmación. Solo la confirmación descontó 250. Volver a solicitar el producto ya comprado conservó las 37 restantes.
- Se comprobó la migración desde Explorador, el reinicio en otro proceso, la evolución y la restauración de los 13 productos con un máximo de uno equipado por mascota. Se verificó que quitar tarde un conjunto anterior deja intacto el nuevo.
- Se comprobaron los textos del probador en español e inglés con escala de fuente al 200 %, en anchos de 286 y 760 dp. Se amplió el salto y se corrigió la pérdida de nitidez de la tarjeta de Explorador al elegir Bombero.

El teléfono estaba ocupado. Las capturas son dibujos de las vistas Android en el propio dispositivo, fuera de pantalla y con tiempos de animación controlados. Las fichas y el probador se comprobaron por separado. El pase se simuló localmente. No se abrió publicidad ni se usaron pagos reales. Quedan para la fase 7 el recorrido visible de tienda, la ventana sobre el lanzador real y la medición prolongada de memoria. Se retiraron los paquetes temporales y se conservó la instalación habitual.

### Pases temporales

Cada pareja muestra el dibujo de Inicio a la izquierda y el del escritorio a la derecha, con superficies de prueba de tamaño fijo. Se verificaron los 13 looks en ambas edades. Estas imágenes corresponden a los dos de Corgi.

![Bombero en ambas edades](oneplus/pase.png)

![Explorador en ambas edades](oneplus/pase-explorador.png)

## Repetición

Desde la raíz, con las dependencias Android en la caché local y el OnePlus disponible por ADB, se puede reproducir la validación con los siguientes comandos.

```bash
bash tools/corgi_bombero/fase6/stage.sh
bash tools/corgi_bombero/fase6/unit.sh
ADB_SERVER_PORT=5217 bash tools/corgi_bombero/fase6/oneplus.sh
```

El último comando exige que la copia temporal terminada en `backupqabombero6` esté ausente al comenzar. Guarda las capturas individuales y los resultados en `build/corgi-bombero/fase6/android/run-*/` y retira la copia al terminar.
