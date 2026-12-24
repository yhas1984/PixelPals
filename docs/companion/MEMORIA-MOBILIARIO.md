# Recuerdos del mobiliario en Inicio

[Galería del OnePlus](../../artifacts/memoria-mobiliario/index.html) · [Resultados por edad](../../artifacts/memoria-mobiliario/memory.csv) · [Pruebas Android](../../artifacts/memoria-mobiliario/instrumentacion.csv)

## Qué cambia al jugar juntos

Las doce mascotas recuerdan por separado su [mueble exclusivo](MUEBLES-EXCLUSIVOS.md), las camas y los muebles detrás de los que se asoman. El recuerdo queda asociado al identificador de la pieza. Moverla a otro rincón conserva la asociación.

Durante el contacto puede aparecer una señal breve. El corazón indica cercanía, la hoja curiosidad, la luna serenidad y la estrella entusiasmo. La intensidad crece con la familiaridad. Si la mascota consolidó una asociación de bebé, cuando es adulta aparece una segunda señal más pequeña que conserva aquella emoción. La primera visita a un objeto desconocido empieza sin señal. Las postales, el editor y el movimiento reducido omiten estas señales.

| Momento | Comportamiento |
| --- | --- |
| Primera visita compartida completa | Aprende una asociación. Se ve a partir de la próxima visita. |
| Tres fechas en los últimos catorce días | La pieza se considera favorita. El mueble exclusivo puede anticipar su iniciativa hasta nueve segundos, respetando la espera mínima y el intervalo entre iniciativas. |
| Tres fechas como bebé dentro de esa ventana | Conserva la emoción predominante de esas primeras fechas para recordarla al crecer. |
| Cambian los juegos compartidos | La emoción más frecuente de la ventana sustituye a la anterior. En caso de empate gana la más reciente. |
| Pasan catorce días sin jugar juntos | Se pierde la preferencia reciente. El recuerdo consolidado de infancia permanece. |

El entusiasmo acelera el gesto y la serenidad lo alarga. En un momento tranquilo, sin otra emoción reciente, el recuerdo también puede orientar el ritmo de la [iniciativa autónoma](AUTONOMIA-MOBILIARIO.md). Se mantienen las restricciones de sueño, salud y energía. El recuerdo se fija al comenzar la animación para que no cambie a mitad del recorrido.

Ginger modifica el impulso del pompón y la pausa en la cesta. Corgi cambia el lanzamiento del disco y Yuki la distancia del trineo. Patito salpica con distinta intensidad. Moki, Menta y Lumi mueven las hojas de sus muebles. Taro puede hacer florecer el brote y Tela añade hileras de color. En Bloop, Ángel y Diablillo cambia el movimiento de la luz, del arpa y de la caja.

En «Explorar muebles», entre las camas y los escondites presentes, la pieza con más fechas compartidas aparece primero y lleva la indicación «Favorito» si llega al mínimo. En caso de empate se tiene en cuenta la última elección. La mascota sigue alternando objetos y puede priorizar la cama si necesita descansar.

## Datos y límites

- Una visita solicitada y completada registra como máximo una observación por mascota, objeto y fecha local. Repetir durante el mismo día conserva la primera asociación. Una salida autónoma o una visita interrumpida no añaden observaciones.
- Se consulta la emoción reciente sin consumirla. Si no está disponible, se usa la hora y el ánimo. La visita no concede cuidados, puntos ni recompensas.
- El historial local de cada objeto conserva hasta catorce fechas y una emoción de infancia. Las fechas antiguas se ignoran al leer y se purgan al volver a registrar una visita. Se conserva el aprendizaje de horarios anterior. Las visitas anteriores a esta fase no permiten reconstruir la emoción ni la etapa que se tenía entonces.
- La memoria corresponde a los muebles del hogar de Inicio. El escritorio no contiene estos muebles.

## Validación en el OnePlus NE2213

Se montó la vista de Inicio en una actividad de la copia de pruebas. Por cada mascota se recorrieron tres fechas de bebé, se volvió a cargar la habitación como adulta y se recorrieron otras tres con una emoción distinta. Las fechas y las emociones fueron controladas por la prueba. El objetivo fue comprobar la transición y la persistencia local en una sesión acelerada. La prueba no cambia el reloj del teléfono.

Las 24 combinaciones pasaron los controles del historial. Cada fila de la galería incluye la primera visita de la etapa, la segunda, el gesto con la preferencia ya aprendida, el regreso espontáneo, la estantería y la cama. Se revisaron las 144 imágenes. El símbolo se desplazó para separarlo de la cola de Moki y del fondo de Diablillo. En la siesta aparece junto a la cama para evitar que parezca asociado al mueble de detrás.

También se comprobó que la elección reciente de la cama no desplaza una estantería más visitada, que retirar la estantería permite elegir la cama, que interrumpir una visita por cuidados no añade un día y que la interacción deja disponible la emoción reciente. Las imágenes cubren la habitación con esta distribución. La etiqueta del selector de muebles y las demás distribuciones no forman parte de la captura.

La [compilación aislada](../../artifacts/memoria-mobiliario/compilacion.log) produjo la APK debug y la APK de instrumentación. Pasaron 723 pruebas JVM de [debug](../../artifacts/memoria-mobiliario/jvm-debug.csv) y 712 de [release](../../artifacts/memoria-mobiliario/jvm-release.csv), incluidas cinco pruebas de memoria en cada variante.

La selección de Android completó 41 ejecuciones en 18 tandas finales. La misma prueba visual se ejecutó en cuatro grupos de tres mascotas. Hubo [intentos interrumpidos](../../artifacts/memoria-mobiliario/historial/) con cierres forzados de la copia temporal. Se repitieron las tandas afectadas hasta obtener resultados completos. No se determinó el origen de estos cierres ni se ejecutó toda la batería instrumentada. Se retiraron los dos paquetes temporales y se conservaron las instalaciones originales.
