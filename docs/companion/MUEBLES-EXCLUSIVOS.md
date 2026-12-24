# Un mueble propio en cada hogar

[Galería del OnePlus](../../artifacts/muebles-exclusivos/index.html) · [Recorridos](../../artifacts/muebles-exclusivos/signature.csv) · [Pruebas Android](../../artifacts/muebles-exclusivos/instrumentacion.csv)

En Inicio, toca la pieza de tu mascota o pulsa la acción correspondiente en el panel. El botón vuelve a mostrar la habitación si estaba fuera de pantalla. La mascota se acerca, interactúa y vuelve al lugar de partida. Para Tela el origen es un nudo de la red. Tanto estas once acciones como [Trepar para Ginger](INTERACCION-MOBILIARIO.md) se pueden pedir directamente. Las mascotas también pueden [iniciar una visita por sí mismas](AUTONOMIA-MOBILIARIO.md).

| Mascota | Acción en Inicio | Qué ocurre |
| --- | --- | --- |
| Corgi | Lanzar el disco | Se agacha, toca el disco y lo sigue al subir. |
| Lumi | Encender el árbol dorado | El árbol se ilumina y las hojas giran alrededor de la copa. |
| Moki | Trepar al terrario | Sube a la cúpula y observa el movimiento de las hojas. |
| Taro | Regar un brote | Inclina la regadera y las gotas hacen aparecer un brote. |
| Patito | Chapotear en el estanque | Salta entre los nenúfares, levanta gotas y deja ondas. |
| Bloop | Despertar la luz del farol | Se eleva con el destello que sale del farol. |
| Ángel | Pulsar las cuerdas del arpa | Abre las alas junto al arpa y las cuerdas vibran con destellos. El efecto es visual. |
| Diablillo | Hacer saltar la caja sorpresa | La caja rebota y la estrella desprende chispas. |
| Yuki | Pasear en trineo | Se monta, se desliza sobre la nieve y vuelve en el mismo trineo. |
| Menta | Tomar el sol en la piedra | Se enrosca sobre la piedra rodeada de hojas. |
| Tela | Tejer en el telar | Baja por la seda y acompaña el recorrido de la lanzadera. |

## Decisiones de diseño

Se reutilizan los once adornos originales del hogar y las poses de cada etapa. Cada pieza se sitúa en un lateral libre. Cuando ambos lados están llenos se usa una versión compacta en la esquina inferior. La pieza se oculta durante la edición. No consume inventario, mueve objetos del usuario ni concede premios de cuidado.

SignatureVisit coordina el recorrido con CompanionMotion o TelaHomeWeb. Los bebés tienen un ritmo de entrada diferente y los saltos son más cortos. En el trineo el recorrido máximo es de 189 unidades para el bebé y 285 para el adulto. SignaturePainter mueve el objeto y dibuja su respuesta en el mismo sistema de coordenadas. Las trayectorias se sincronizan con las poses de los atlas.

HomeSceneView interrumpe la visita cuando se abre un cuidado, cambia el lugar de la pieza o se oculta la escena. La edición, el descanso programado, el malestar, el movimiento reducido y la energía insuficiente impiden iniciar la acción. Las camas y estanterías mantienen sus visitas habituales.

## Alcance de las pruebas

SignatureReviewTest ejecuta las once especies en ambas etapas en una copia aislada del OnePlus NE2213. Cada caso usa siete capturas diurnas y una nocturna de la vista Android a 800 × 608. Las horas y los pasos de animación se controlan en la prueba. Se verifican el toque, el regreso, la interrupción, el bloqueo de una segunda visita y la colocación al lado opuesto. HomeContentVisibilityTest comprueba además el botón real de la mascota seleccionada desde la parte inferior de Inicio.

SignatureVisitTest cubre las 22 combinaciones en cuatro distribuciones, la sincronía de Yuki con el trineo y los fotogramas de Corgi. La validación visual se centra en dos distribuciones por combinación. Quedan fuera las demás distribuciones de muebles, los temas alternativos y la convivencia prolongada. La prueba de pausa explícita reservada al emulador se omite en el OnePlus.

Pasaron [714 pruebas JVM debug](../../artifacts/muebles-exclusivos/jvm-debug.csv), [703 release](../../artifacts/muebles-exclusivos/jvm-release.csv) y 44 ejecuciones instrumentadas en 17 tandas. Es una selección de pruebas de Android. Se repitió el grupo Corgi y Lumi después del último ajuste de los fotogramas del disco. La [compilación](../../artifacts/muebles-exclusivos/compilacion.log) produjo las APK de depuración e instrumentación. Ambas se retiraron del OnePlus al terminar.
