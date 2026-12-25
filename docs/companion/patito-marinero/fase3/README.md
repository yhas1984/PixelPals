# Patito Marinero · Fase 3

[Vídeo de cuidados · 24 s](oneplus/cuidados.mp4) · [Cuidados en Inicio](oneplus/home.png) · [Cuidados en el escritorio](oneplus/desktop.png) · [Emociones](oneplus/emociones.png) · [Mobiliario](oneplus/hogar.jpg) · [Antes y después](oneplus/ajustes.png)

El prototipo utiliza una copia de PixelPals con las ilustraciones de Patito sustituidas en ambos bancos. El paquete de prueba y su instrumentación se desinstalaron tras cada sesión. La app habitual, la selección de looks, la tienda y los precios se mantienen intactos.

## Dibujos y comportamiento

| Banco | Bebé | Adulto | Uso |
|---|---|---|---|
| Movimiento | [16 celdas](movimiento-bebe.png) | [16 celdas](movimiento-adulto.png) | Marcha, vuelo, reacciones, objetos y estanque |
| Cuidados | [24 celdas](cuidados-bebe.png) | [24 celdas](cuidados-adulto.png) | Comida, juego, caricias, baño, descanso y medicina |
| Puntos de contacto | [Bebé](anclajes-bebe.json) | [Adulto](anclajes-adulto.json) | Coordenadas normalizadas para el manifiesto de cuidados |

Se añadieron 20 dibujos por etapa. Se conservaron, píxel a píxel, M0–M15 y C16–C19 de la fase 2. Las celdas de cuidado miden 256 × 256 px, con al menos 16 px de margen y apoyo en y = 238. [Mediciones disponibles](medidas.csv). El bebé se distingue por el gorro blando y las patas cortas. El adulto lleva una visera con cordón dorado.

En el estanque se sustituye el paseo por M0 → M2 → M1 → M3 → M1 → M2 → M0. El borde delantero oculta la parte sumergida. La onda del entorno va detrás del personaje para dejar visible la cara. Al salir se recupera el movimiento terrestre. La prueba incluye entrada, salida, regreso, interrupciones y el estanque al otro lado de noche.

![Estanque de día, bebé arriba y adulto abajo](oneplus/estanque.png)

La exploración y los juguetes conservan los gestos en tierra. Se verificaron el velero, el molinillo, el helecho y la lámpara, incluido el recuerdo del juguete preferido y su uso autónomo. Curiosidad, entusiasmo, cercanía y serenidad aprovechan las secuencias existentes de InstinctExpression y el nuevo vestuario. Las pruebas ejercitan la transferencia de la reacción entre Inicio y escritorio en los dos sentidos.

## Validación en un OnePlus NE2213

Las [cinco pruebas instrumentadas](oneplus/tests.log) pasaron en la tercera ejecución. La primera mostró 43 muestras con el nido adulto en el borde inferior del escritorio. Al limitar la línea de apoyo se desplazan nido y mascota juntos. El cuenco permanece en el suelo al levantar el pico, y la cuchara alcanza la boca. En [la comparación](oneplus/ajustes.png) la primera fila muestra la primera ejecución y la segunda, la última.

- [1.056 muestras](oneplus/samples.csv) de SpeciesCareRenderer en modo automático. Dos edades, dos superficies, seis acciones, 41 instantes por acción y tres adicionales con movimiento reducido. Se observaron las 24 poses en cada combinación de edad y superficie. Ninguna muestra final tuvo píxeles con alfa de 32 o más en la primera o última fila o columna.
- [24 capturas del estanque](oneplus/signature.csv) y [resultados de los objetos](oneplus/objects.csv) con HomeSceneView. Se revisaron las capturas del dispositivo, incluidos los dos tamaños del personaje.
- El vídeo se montó a partir de las 984 muestras de movimiento normal, respetando la duración de cada acción. Los fondos oscuros y los títulos son de comparación. Las vistas del escritorio usan PetView y el lienzo de cuidados con la ventana de referencia de 300 px. Queda pendiente comprobar la superposición en el lanzador real, los cuidados manuales, otros tamaños de ventana y la integración del look equipable. No se midió memoria ni rendimiento en esta fase.

## Reproducción del ensayo

Las [herramientas](../../../../tools/patito_marinero/fase3/) se ejecutan desde la raíz. Se necesita un proyecto de ensayo en `build/patito-marinero/fase3/android` con las fuentes de la app y el sufijo de debug `.backupqamarino3`. El directorio de ensayo debe ser una copia física independiente.

1. Ejecutar `bash tools/patito_marinero/fase3/stage.sh` para regenerar los bancos y aplicar `preview.patch` exclusivamente en la copia. La variante de ensayo solo contiene el arte vestido de Patito. Al integrar, condicionar los ajustes al look y conservar los contactos originales del Patito base.
2. Compilar `:app:assembleDebug :app:assembleDebugAndroidTest` en la copia con Gradle 8.13. Con el teléfono de pruebas disponible, `oneplus.sh` instala ambos APK temporales, ejecuta las cinco pruebas, extrae las imágenes y elimina los dos paquetes.
3. Ejecutar `bash tools/patito_marinero/fase3/proof.sh` para montar las láminas y el vídeo con ImageMagick y FFmpeg. La comparativa histórica requiere además las capturas de la primera pasada.
