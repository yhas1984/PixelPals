# Bloop Ilusionista · Fase 3

[Cuidados en vídeo](oneplus/cuidados.mp4) · [Escondite, ritual y travesura](oneplus/magia.mp4) · [Ajustes visuales](oneplus/ajustes.png) · [Reacciones](oneplus/emociones.png) · [Farol](oneplus/farol.png) · [Juguetes](oneplus/juguetes.png) · [Hogar](oneplus/hogar.jpg)

Esta fase es un prototipo de arte y comportamiento en una copia de PixelPals. El paquete temporal `com.pixelpals.app.backupqailusion3` usa las ilustraciones de Ilusionista para Bloop. La selección de vestuario, el catálogo y los recursos de la app habitual se mantienen intactos.

## Dibujos y contacto

| Etapa | Movimiento de fase 2 | Cuidados nuevos | Contactos normalizados |
| --- | --- | --- | --- |
| Bebé | [Atlas](../fase2/atlas-bebe.png) | [24 celdas](cuidados-bebe.png) | [Anclajes](anclajes-bebe.json) |
| Adulto | [Atlas](../fase2/atlas-adulto.png) | [24 celdas](cuidados-adulto.png) | [Anclajes](anclajes-adulto.json) |

Las [cuatro hojas de origen](fuentes/) se convierten en dos atlas de 4 × 6 celdas de 256 px. Cada fila contiene cuatro poses para una acción, en orden de comida, juego, caricias, baño, descanso y medicina. El margen mínimo de los 48 dibujos es de 18 px y la base está en y = 238. Se midieron boca, cabeza y cuerpo por pose. [Mediciones](medidas.csv).

En cuidados, la cama de niebla se dibuja por separado. La capa se pliega sobre Bloop al dormirse. En la última pose del bebé la tela tapa el broche y parte de la mejilla. Durante el juego una burbuja con una estrella viaja desde el juguete hacia la mano y sube. Se omite con movimiento reducido.

## Movimiento y vínculo

- El prototipo carga las ocho poses F0–F7 del [atlas de fase 2](../fase2/README.md) en el orden de `FlightFrames`. Se utiliza la espiral propia del adulto y se desactivan los recortes específicos de los dibujos antiguos. En Inicio se mantiene un eje fijo con apoyo en (192, 320) sobre celdas decodificadas de 384 px.
- La travesura autónoma del escritorio conserva la secuencia de asomarse, desaparecer, reaparecer, dar un susto, reírse y buscar cariño. En el escondite compartido aparece un destello junto a la chistera. En el ritual dos estrellas rodean la burbuja de corazón.
- La serenidad del adulto usa la sonrisa de ojos cerrados. Los corazones distinguen la cercanía. Se probaron también curiosidad y entusiasmo, el consumo de la reacción entre superficies en ambos sentidos y la continuación hacia el juego.
- En la visita al farol, tres destellos dorados acompañan la luz por el lado exterior. Se comprueban llegada, regreso, cambio de lado, noche e interrupciones. El recorrido de objetos incluye el juguete inicial, el molinillo, la estrella, el helecho y la lámpara de papel. El ensayo comprueba que la preferencia aprendida influye en la siguiente elección autónoma.

## Alcance de las capturas

Las imágenes proceden de lienzos Android del OnePlus NE2213. Se usaron `HomeSceneView`, `PetView`, `SpeciesCareRenderer`, `HomeLocomotion` y `BloopBehavior`. En el ensayo de magia, el gesto que avanza el comportamiento de escritorio alimenta también el dibujo de Inicio para comparar el mismo instante. La travesura autónoma se evalúa por separado en escritorio. El montaje mantiene la última pose cuando una edad termina antes que la otra.

El ensayo de cuidados usa un panel de 540 × 380 px y ventanas simuladas de 300 px para el bebé y 333 px para el adulto, con sprite de referencia de 240 px. Los vídeos añaden títulos y fondos de comparación. Quedan para la integración las pruebas de arrastre manual de utensilios, el servicio sobre el lanzador real, otros tamaños de ventana y la selección del look. No se midió memoria ni consumo energético.


## Resultado en el OnePlus

Las [seis pruebas seleccionadas](oneplus/tests.log) pasaron en la tercera ejecución. La primera mostró que la comida ocultaba parte del ojo del bebé, la cuchara se desviaba a la mejilla y la luz cruzaba el rostro. En la segunda se corrigieron los contactos, la altura de la cama del adulto, la posición de las caricias y la trayectoria del farol. En la tercera se giró 58° el mango de la cuchara alrededor de la boca y se añadió la burbuja del juguete. La [comparación](oneplus/ajustes.png) reúne las capturas primera y final.

| Evidencia | Resultado |
| --- | --- |
| [Cuidados](oneplus/samples.csv) · [Inicio](oneplus/home.png) · [Escritorio](oneplus/desktop.png) | 1.056 muestras automáticas. Seis acciones, dos edades y dos superficies, con 41 instantes normales y tres de movimiento reducido por combinación. Las 24 celdas aparecen en cada edad y superficie. |
| [Magia](oneplus/flight.csv) · [Lámina](oneplus/magia.png) | 234 muestras del escondite, 260 del ritual y 330 de la travesura. Los 13 instantes con opacidad cero en cada edad quedaron vacíos al umbral de revisión. |
| [Farol](oneplus/signature.csv) | Ocho capturas por edad, incluida la visita al otro lado de noche. Se probaron las interrupciones por cuidados, edición, movimiento reducido, energía baja y retirada de la decoración. |
| [Objetos](oneplus/objects.csv) | Cuatro recorridos con dos edades y dos juguetes adicionales. Se comprobó la elección autónoma después de aprender la preferencia. |

En las 1.880 muestras de cuidados y magia, ninguna primera o última fila o columna tuvo píxeles con alfa de 32/255 o superior. Se revisaron las capturas y fotogramas de los vídeos de 24 s y 15,05 s. Los dos paquetes temporales se retiraron del teléfono tras cada sesión.

## Cómo repetir la revisión

Desde la raíz, con JDK 17, Android SDK, Gradle 8.13, Node.js, rsync, ImageMagick 7 y FFmpeg. La [preparación](../../../../tools/bloop_ilusionista/fase3/prepare.sh) requiere una carpeta de ensayo nueva y usa las dependencias de la caché local. En esta máquina faltaban UI Automator y Room Testing. Se aislaron los casos que no requieren esas bibliotecas y se usó ViewPager2 1.1.0-beta02 de la caché en la copia. La validación no cubre la batería instrumentada completa.

```sh
bash tools/bloop_ilusionista/fase3/prepare.sh
bash tools/bloop_ilusionista/fase3/stage.sh
bash tools/bloop_ilusionista/fase3/build.sh
bash tools/bloop_ilusionista/fase3/oneplus.sh
bash tools/bloop_ilusionista/fase3/proof.sh
```

[El montaje del prototipo](../../../../tools/bloop_ilusionista/fase3/stage.mjs) aplica las modificaciones Kotlin únicamente en la copia. [Las pruebas](../../../../tools/bloop_ilusionista/fase3/IlusionistaReviewTest.kt) generan los datos de cuidados y magia. La comparativa histórica requiere las imágenes de la primera pasada. Al integrar el look habrá que condicionar sus efectos, anclajes y cámaras al vestuario seleccionado.
