# Corgi Bombero · Archivo del uniforme rojo

[Concepto de las dos edades](concepto.png) · [Vista de las doce poses](revision.png) · [Volver al uniforme elegido](README.md)

Alternativa a [Corgi Panadero](../../monetizacion/personalizacion/coleccion-02/README.md#l01--corgi-panadero--280-monedas). La propuesta conserva las dos etapas en un mismo look. El catálogo, los precios y la aplicación siguen sin cambios.

## Identidad y ajuste

- **[Bebé](poses-bebe.png)**. Chaleco rojo corto, sisas azul marino, una banda amarilla y un cierre de latón. Los hombros, las patas y la punta blanca de la cola quedan libres.
- **[Adulto](poses-adulto.png)**. Chaqueta de rescate con cuello vuelto, dos cierres y mangas cortas. La banda del costado se oculta detrás de la manga cuando la pata avanza. El bajo sube antes de la cadera.
- **En ambos**. Casco rojo entre las orejas, visera oscura por debajo y escudo dorado con huella. Sin botas ni correa en el hocico. Para dormir, conservar la ropa y retirar el casco. La transición de sueño sigue por diseñar.

![Seis poses en dos etapas](revision.png)

## Revisión visual de la fase 1

Las referencias son las seis celdas del [piloto de vestuario](../PLAN-LOOKS-CORGI.md#2-prueba-artística--12-dibujos). El comparador presenta las poses juntas para ver el cambio de edad. Cada dibujo es una prueba estática independiente.

| Celda | Observación | Al preparar la animación |
|---|---|---|
| M0 · Alerta | Orejas visibles y visera sobre las cejas. A 80 dp se reconoce la silueta. La huella se lee peor en el bebé. | Conservar el contraste de la banda y el casco. Simplificar la huella en las miniaturas. |
| M20 · Medio giro | El escudo sigue el ángulo de la cabeza. En el adulto aún se ve bastante costado. | Revisar la rotación entre M20 y M22 con M21 y el sentido inverso. |
| M22 · Frente | Se distingue el cierre único de los dos del adulto. La cola asoma por la izquierda. | Mantener la continuidad de la cola al invertir la orientación. |
| M11 · Marcha | Las cuatro patas se distinguen. La manga queda delante del costado. La oreja del adulto conserva 10 px de margen arriba en la celda de 512 px. | Revisar los cuatro apoyos y el borde de la visera durante el ciclo completo. |
| M3 · Olfateo | Se corrigió una quinta pata bajo el hocico del adulto. Los ojos quedan visibles. El adulto se dibujó sin el montículo de tierra del original. | Volver a situar la mandíbula y probar el agarre del hueso en movimiento. Revisar la tierra en la variante que la requiera. |
| C19 · Descanso | Cabeza apoyada y ojos cerrados. Al igualar el ancho, el adulto mide 103 px de alto frente a 115 y el bebé 121 frente a 129 en una celda de 256. | Recuperar el volumen del lomo al dibujar la bajada y la subida. Resolver la retirada del casco antes de cerrar los ojos. |

En el visor, **Comparar** coloca el original encima del bombero. **Anclaje del hueso** dibuja las coordenadas de [CorgiBonePlay](../../../app/src/main/java/com/pixelpals/app/feature/home/CorgiBonePlay.kt#L123) antes de la deformación de la mandíbula. El círculo ayuda a detectar desvíos y queda cerca de la mejilla en el olfateo adulto. Falta validar el juguete con el motor de la app.

## Medición y procedencia

Las hojas son PNG RGBA de 1536 × 1024, tres columnas por dos filas. Los originales se leen de [bebé](../corgi-explorador/base-bebe.png) y [adulto](../corgi-explorador/base-adulto.png) y se comprueban contra los atlas de Android en RGBA premultiplicado. El visor ajusta cada pose a su caja original con escala uniforme y base alineada. Estos ajustes por dibujo sirven exclusivamente para comparar los bocetos. La animación necesitará una escala común por secuencia y anclajes estables.

- La [prueba de transparencia](transparencia.json) y las [medidas por pose](medidas.js) separan el alfa residual del contenido visible. Con alfa ≥ 8/255 el margen mínimo es 28 px en bebé y 10 px en adulto. Hay píxeles de alfa 1/255 en algunos bordes. Los PNG se conservan íntegros para el siguiente pase.
- El modo Hogar usa el [fondo de Inicio](../../../app/src/main/assets/home3d/backdrops/corgi_cozy.webp) y la referencia de 290 unidades sobre 1000 × 760. El modo escritorio usa la base de 80 dp a 1 píxel CSS por dp. Se aplica el factor de crecimiento [0,73](../../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt#L22) del bebé y las [escalas de cámara](../../../app/src/main/java/com/pixelpals/app/core/motion/CorgiArtworkScale.kt) de marcha y descanso.
- Se revisaron las capturas sobre claro, oscuro, Hogar y escritorio simulado. En Chrome local a 360, 768 y 1280 px se comprobaron las tres opciones de vestuario, los cuatro fondos o escalas y los marcadores. Las pruebas corresponden al visor. Quedan pendientes los ciclos animados, Android y OnePlus.
- Para reproducir las mediciones, ejecutar `python3 docs/companion/corgi-bombero/validar.py --rojo` desde la raíz con Pillow instalado. El script comprueba las referencias, el canal alfa, los márgenes y la talla relativa. Solo escribe `medidas.js`.
- Arte conceptual generado con ImageGen integrado a partir de las ilustraciones de PixelPals. [Referencias e instrucciones exactas](PROMPTS.md). Las dos hojas se mantienen fuera del paquete de Android.
