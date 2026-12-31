# Corgi Bombero · Fase 3

[Visor con selección de acción y cámara lenta](index.html) · [Saltos, reacciones y hueso](oneplus/rescate.mp4) · [Seis cuidados](oneplus/cuidados.mp4)

Prototipo artístico ejecutado en un OnePlus NE2213 con Android API 36. La copia de prueba de 2.7.32-debug (67) usó los recursos de Bombero en lugar del Corgi base dentro de un paquete aislado. Las dos edades conservan sus proporciones, el uniforme azul marino y el casco amarillo. El cachorro lleva chaleco y pañuelo rojo. El adulto lleva chaqueta con mangas y linterna.

![Salto, rastro, saludo y confianza](oneplus/muestra.png)

## Secuencias

| Vídeo | Comienzo | Detalle que se puede comprobar |
|---|---:|---|
| Saltos y juego | 0,00 y 2,40 s | Flexión, impulso, vuelo, extensión, apoyo y recuperación en ambos sentidos. Vuelo de 495 ms en bebé y 610 ms en adulto. Los dibujos cambian de costado para ocultar el nudo y la linterna al volver. |
| Saltos y juego | 4,80 s | Baja el hocico, escarba, descubre un hueso y avisa. El cachorro hace varios avisos breves. En el adulto se ilumina la lente. |
| Saltos y juego | 7,20 s | Invitación a jugar y saludo con guiño. La respuesta se activa una sola vez por contacto en la pata levantada. La prueba rechaza un toque anticipado, otro fuera de la pata y un segundo toque. |
| Saltos y juego | 9,60 s | Acariciado sin casco, se relaja y enseña la barriga. |
| Saltos y juego | 12,00 s | El juguete del hogar se recoge, gira con la boca, se ofrece, responde al tirón y vuelve al suelo. El visor recoge la acción una vez alcanzado el juguete. |
| Cuidados | 0,00 y 5,60 s | El cuenco permanece en el suelo al levantar el hocico. En escritorio se ve el recorrido de la pelota y su rebote en el mismo espacio que la mascota. |
| Cuidados | 10,60 y 13,60 s | Caricia en la frente, esponja sobre el costado, espuma y sacudida. Se quita el casco para ambos cuidados. |
| Cuidados | 17,60 y 24,60 s | Descanso en el cojín. Para la medicina primero abre la boca, la cuchara se retira, traga y recupera la sonrisa. |

![Contacto con el cuenco, la mano, la esponja y la cuchara](oneplus/cuidados.png)

## Qué se comprobó en el teléfono

**[Siete pruebas instrumentadas superadas](oneplus/pruebas.log)** en el paquete temporal terminado en `backupqabombero3`. Se desinstalaron el paquete y su instrumentación. La debug habitual y sus datos quedaron aparte.

- [Vínculo en Inicio](oneplus/vinculo-home.png) y [en escritorio](oneplus/vinculo-desktop.png). De izquierda a derecha, mirar, invitar a jugar y olfatear después de caricia, juego y comida. La postura de invitación M2 de este uniforme funciona también en adulto. La prueba táctil separa caricia de toque simple.
- [Hueso en Inicio](oneplus/hueso.png). La vista HomeSceneView recibió los toques sobre el mueble y el hueso ofrecido con 1, 2 y 6 objetos en cada edad. Se comprobó el agarre, que la respuesta no abriera cuidados y el retorno a la posición inicial. Se guardó la acción con dos objetos a pasos de 40 ms, con [213 muestras de bebé](oneplus/BABY-hueso.csv) y [208 de adulto](oneplus/ADULT-hueso.csv). El encuadre del vídeo es un detalle de la habitación.
- [Cuidados](oneplus/samples.csv). 2 edades × 2 superficies × 6 acciones × (41 instantes normales + 3 con movimiento reducido) = 1.056 muestras. Inicio cubrió las 24 celdas por edad. Se usaron CareSceneRenderer y CorgiDesktopCareRenderer, los recursos de cuidado de PixelPals y el suelo medido en CorgiBehavior. Para la pelota del escritorio se compusieron las posiciones de ambas ventanas sobre un lienzo común. La primera pasada detectó 20 contactos del cuenco con el borde. Tras ajustar el apoyo y las herramientas, 0 de 1.056 muestras tenían píxeles de alfa ≥ 32 en el borde.
- [Gestos](oneplus/gestos.csv). 600 muestras animadas en el reproductor de prueba BomberoMotion. Se verificaron los apoyos, las siete poses de cada salto, el contacto y el encuadre. Otros diez dibujos estáticos comprueban el modo de movimiento reducido. Se comprobó la invariancia de la pose cada 5 ms.
- CorgiBehavior dibujó las poses de escritorio de [excavación](oneplus/BABY-discovery-4.png), [hallazgo](oneplus/BABY-discovery-5.png) y [confianza](oneplus/BABY-discovery-8.png) en bebé y [excavación](oneplus/ADULT-discovery-4.png), [hallazgo](oneplus/ADULT-discovery-5.png) y [confianza](oneplus/ADULT-discovery-8.png) en adulto. La funda turquesa se detectó solo en M5.

La instrumentación dibujó en lienzos de Android fuera de pantalla. Los vídeos reúnen las muestras del teléfono a 25 fps, con rótulos y fondos de comparación. Al terminar antes una acción, su último dibujo se mantiene hasta el final de la otra. La cadencia del vídeo no mide la fluidez de pantalla. Quedan pendientes el perfil de memoria, la conexión del nuevo reproductor a los gestos de la app habitual, la tienda y una prueba sobre el lanzador real.

## Material y reproducción

[Ocho originales transparentes](arte/) · [Instrucciones de arte](PROMPTS.md) · [Medidas por celda](medidas.csv) · [Anclajes de herramientas y mordida](anclajes.json) · [Herramientas de fase 3](../../../../tools/corgi_bombero/fase3/)

Hay 72 dibujos nuevos. El empaquetador reutiliza también originales de las fases 1 y 2. Los diez atlas de estudio contienen 74 celdas útiles por edad, repartidas entre movimiento (23), cuidados (24), saltos por costado (9 + 9) y reverso del hueso (9). Cada celda mide 256 × 256. Margen mínimo de 8 px al umbral de alfa 16/255 y alfa máximo de 2/255 en el borde. Con el factor de crecimiento 0,73, el bebé ocupa menos ancho y alto en las 74 parejas. Los atlas de estudio quedan fuera del paquete de distribución.

Ejecutar desde la raíz con JDK 17 o posterior, Node, Gradle 8.13 y sus dependencias locales, SDK Android 36, ADB, FFmpeg con Lato y Chrome. Los scripts de preparación y compilación usan las rutas del equipo de desarrollo. La preparación solo se hace una vez en un directorio de trabajo nuevo. El montaje falla si no reconoce el identificador de prueba.

```bash
t=tools/corgi_bombero/fase3
java -Djava.awt.headless=true "$t/Atlas.java"
bash "$t/prepare.sh"
node "$t/stage.mjs"
bash "$t/build.sh"
bash "$t/oneplus.sh"
```

El dispositivo y el servidor de ADB se pueden seleccionar con ANDROID_SERIAL y ADB_SERVER_PORT. Tras una ejecución satisfactoria, usar la ruta impresa después de «Ensayo en» como argumento de los dos exportadores.

```bash
node "$t/proof.mjs" "$ruta_del_ensayo"
node "$t/galeria.mjs" "$ruta_del_ensayo"
```

El visor local se comprobó sin conexión a 360, 768 y 1280 px de ancho, con acceso directo a los doce capítulos y reproducción a ¼ de velocidad.
