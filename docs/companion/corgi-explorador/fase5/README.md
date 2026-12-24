# Corgi Explorador · Fase 5

[Plan del piloto](../../PLAN-LOOKS-CORGI.md) · [Paquete de origen](../fase4/README.md) · [Resultado del OnePlus](oneplus.txt)

En una compilación debug con Corgi seleccionado, abre **Inicio → DEBUG · Corgi Explorador**. El interruptor está junto al de etapa y queda deshabilitado durante los cuidados. La elección se guarda para las dos edades en una preferencia de prueba. Activarla o quitarla no cambia el crecimiento, los extras guardados ni las monedas. La compra y el armario quedan para la fase 6.

![Bebé y adulto en Inicio, seguidos de cuatro poses de escritorio por edad](comparativa.jpg)

## Qué se comprobó en el OnePlus NE2213

Las imágenes proceden de una instalación temporal aislada. Las pruebas dibujan las vistas y los renderizadores Android en lienzos fuera de pantalla. Se retiraron los dos paquetes temporales. La partida y la instalación habitual permanecieron intactas.

| Evidencia | Lectura |
|---|---|
| [Inicio](home.png) | Bebé a la izquierda y adulto a la derecha. Se rechazó una carga obsoleta. El cambio válido conserva el controlador de movimiento y al desactivar el conjunto se recupera la imagen de partida píxel a píxel en la pose probada. |
| [Escritorio](desktop.png) | Bebé arriba y adulto abajo. Posición de pie, marcha, giro y sentado con las medidas de la ventana táctil. Se verificaron un punto exterior y el cuerpo, y la vuelta a la imagen original. |
| [Sueño programado](sleep.png) | PetView antes de dormir, en la cama y después de despertar. El reloj avanza por pasos controlados. La vista y el sueño comparten la misma variante. |
| [Cuidados](care.png) | Bebé a la izquierda y adulto a la derecha. Fondo crema en Inicio y oscuro en escritorio. Comida, juego, caricias, aseo, descanso y medicina. Se capturó un instante de cada acción. En el juego de escritorio se ve la pose del actor, la pelota viaja en una ventana aparte. |
| [Evolución](evolution.png) | Fotograma a 900 ms y final del crecimiento simulado. Se conservan las gafas y el chaleco al cargar la etapa adulta. Se reutiliza la pose de pie, con menos resolución que las ilustraciones de evolución originales. |

La primera pasada reveló que el borde inferior de la cama quedaba recortado y que el bebé se separaba de su sombra. El encuadre de la cama 3D de Corgi ahora reserva espacio para el borde tanto en Inicio como en escritorio, también con el aspecto original. El recorte de evolución alinea las patas de las dos etapas y mantiene una proporción aproximada del 73 % en reposo. La prueba comprueba el margen inferior de la cama en ambas superficies.

## Carga y compatibilidad

- El [lector](../../../../app/src/main/java/com/pixelpals/app/core/visuals/CorgiExplorer.kt) valida el manifiesto, los originales, los JSON y las piezas de las dos edades. El paquete de 2,73 MiB está en los recursos de debug. Si falla la validación se mantienen los recursos originales.
- En segundo plano se preparan movimiento y cuidados de la etapa activa antes de sustituir el dibujo. Las dos hojas de 1024 × 1536 usan 12 MiB decodificadas en conjunto. Las vistas comparten esas hojas mediante referencias débiles en la caché. El catálogo puede leer solo la miniatura de 128 px. La evolución recibe copias privadas y puede liberarlas sin afectar a Inicio.
- La máscara de toque se calcula sobre la silueta vestida. Inicio y escritorio conservan las auras y suspenden tintes y flotantes mientras está activo el conjunto. El probador de extras permite previsualizarlos. Las fichas de especie y las ilustraciones de bienvenida mantienen el arte base.
- La escena de Inicio intercambia los dibujos sin reiniciar su movimiento. Si el servicio de escritorio está activo se solicita la reconstrucción de su vista, que puede reiniciar el gesto en curso.

## Verificación y límites

Gradle 8.13 sin conexión en una copia de pruebas. Compilaciones debug y AndroidTest correctas. **728 pruebas JVM debug** sin fallos ni omisiones. Compilación Kotlin de release y combinación de sus recursos correctas, sin el paquete Explorador. No se generó una publicación.

**17 pruebas instrumentadas dirigidas** en cinco clases, incluidas las cuatro de [CorgiExplorerIntegrationTest](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/CorgiExplorerIntegrationTest.kt). La prueba exporta las imágenes en el directorio privado files/explorer de la copia de pruebas.

Quedan por comprobar el cambio desde el interruptor con la superposición activa sobre el lanzador real, la continuidad al reiniciar el proceso, la evolución iniciada por una partida con requisitos cumplidos y el acabado ampliado en pantallas grandes. No se ejecutó toda la batería instrumentada.
