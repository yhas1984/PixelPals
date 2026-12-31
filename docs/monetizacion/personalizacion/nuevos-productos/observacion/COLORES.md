# Comparación de color sin nombres

[Abrir el estudio local](../../../../../artifacts/new-products-pilot/tintes.html) · [Ejemplo en una pantalla de 412 px](../../../../../artifacts/new-products-pilot/emu/tints/prueba.png)

El objetivo es averiguar si se justifica añadir Cacao suave, Tinta azul y Melocotón a la oferta. Los tres se mantienen en el área de pruebas. Esta actividad no concede monedas, no abre la tienda y no establece un resultado comercial.

## Sesión voluntaria

1. Abrir la página local sin mostrar las láminas etiquetadas. Usar la misma pantalla y el mismo brillo durante todo el bloque. Explicar que se puede abandonar en cualquier momento.
2. Asignar el siguiente bloque disponible del 1 al 24. Cada bloque presenta 30 parejas. Se aleatorizan el orden y el lado de cada foto.
3. Pedir una respuesta sobre el color en cada pareja. Dejar que la persona elija «Tengo dudas» si no puede decidir. Puede corregir la última respuesta. No sugerir la respuesta esperada.
4. Si se desea conservar los resultados, solicitar autorización y descargar el CSV al terminar. No escribir nombres, cuentas ni identificadores. Mantener los datos de participantes fuera del repositorio. Salir y borrar elimina la sesión abierta. Una descarga ya creada se gestiona por separado.
5. Tras el bloque, preguntar qué detalles de la mascota resultaban difíciles de ver. Anotar por separado problemas de contraste, diferencias de pantalla y comentarios sobre ojos, nariz, contorno y manchas.

## Lectura de resultados

Cada bloque contiene las 24 parejas de tres propuestas frente a ocho tintes, tres parejas frente a Original y tres controles con dos imágenes idénticas. Tras los 24 bloques se habrán presentado 576 comparaciones con los tintes existentes, 72 con Original y 72 controles. Hay una sola presentación de cada combinación específica de mascota, etapa, propuesta y tinte existente por vuelta completa. Repetir las vueltas para comprobar si se reproduce una confusión concreta.

La salida contiene bloque, orden, mascota, etapa, tonos A y B y respuesta. Los códigos de los bocetos son T01 para Cacao suave, T02 para Tinta azul y T03 para Melocotón. Las otras columnas usan los ID actuales o `original`. Para comparar pares, ignorar el orden de A y B. Separar las cuatro respuestas e informar los recuentos, incluyendo dudas y controles. Una persona que distingue dos colores puede no querer comprar ninguno. Si los controles idénticos reciben muchas respuestas «Distintos», revisar primero el entorno de la prueba.

Comprobar Cacao con el pelaje de Corgi, Tinta con Aguamarina y el rojo de Diablillo, y Melocotón con Rosa y Atardecer en Ginger. El estudio usa retratos del cuerpo original y luz neutra. El look deja el tinte en pausa. Queda la revisión de movimiento, fondos y estados especiales antes de incorporar cualquier propuesta.

## Reproducción

Ejecutar [SecondWaveArtStudyTest#blindTintSamples](../../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/SecondWaveArtStudyTest.kt) con `-e study true` y la identificación de la copia aislada de [validación](../VALIDACION-PILOTO.md). Extraer únicamente la carpeta `files/study/colours` de esa copia. El HTML se empaqueta a partir de las 24 hojas PNG y el manifiesto sin alterar los píxeles de Android. No requiere red, cuentas ni instalación.

```bash
python3 -B tools/store/tint_study.py artifacts/new-products-pilot/emu/tints/colours artifacts/new-products-pilot/tintes.html
python3 -B -m unittest discover -s tools/store
```

[Pruebas de la interfaz](../../../../../artifacts/new-products-pilot/emu/tints/interfaz.log) con respuestas sintéticas en tres anchos, corrección, salida, descarga y reinicio sin HTTP. No se han recogido respuestas de participantes.
