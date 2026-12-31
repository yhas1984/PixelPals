# PixelPals · Plan de nuevos productos

**Propuesta de diseño y ejecución · Base local 2.7.32 (67), revisión a0599e4b · 12 mascotas · Bebé y adulto · Español e inglés**

[Explorar productos, armar una lista y simular ingresos](simulador.html) · [Catálogo de 60 fichas CSV](catalogo-propuesto.csv) · [360 escenarios de ahorro CSV](ritmo-de-compra.csv) · [Pruebas previas en el OnePlus](../tienda/README.md)

[Implementación y validación del piloto de seis artículos](VALIDACION-PILOTO.md) · [Cómo medir la respuesta de los usuarios](observacion/README.md) · [Estudio de tintes a ciegas](observacion/COLORES.md) · [Boceto interactivo de dos juguetes](juguetes.html)

## 1. Qué construir primero

Lanzaría **seis artículos por un total de 490 monedas**. Quiero que alguien vea una diferencia clara en menos de diez segundos al acariciar, mover o dejar tranquila a su mascota. Un usuario nuevo podrá probarlos con la mascota que ya tiene. Quien lleva semanas jugando encontrará una razón para volver a usar sus combinaciones favoritas.

El primer gesto que diseñaría es **Pétalos al roce**. Al completar una caricia, tres pétalos siguen el lado de la cara que se ha tocado. Ginger cierra los ojos y los pétalos pasan por fuera de sus bigotes. En Moki se interrumpe el efecto si empieza a camuflarse. En Tela los pétalos se hacen más pequeños y siguen el ángulo de su cuerpo. El mismo producto se adapta a las doce siluetas y se compra una vez.

**Primera decisión de inversión.** Producir una muestra de los seis efectos para Corgi, Ginger y Lumi y comprobarla también en Moki, Patito y Tela antes de completar la producción. La salida comercial incluye las doce mascotas. Dedicar el siguiente presupuesto artístico a lo que la gente conserve equipado, incluso si otro producto vende más el primer día.

### Cómo usar el documento

- Para decidir el primer lote, ir a las secciones 2 y 3. Para organizar el trabajo por entregas, ver la 4.
- Para diseñar una mascota o un artículo, consultar las secciones 5 y 6. El código corto coincide con la hoja de catálogo y el simulador.
- Para decidir precios y publicidad, leer las secciones 7 y 8. Para implementar, probar y decidir si ampliar, usar las secciones 9 a 13.
- El arte se describe como encargo para producción. Los nombres, identificadores, precios, plazos y criterios de salida de los productos nuevos son propuestas. Las cifras de la base proceden del proyecto. Ningún artículo de este plan está a la venta por el hecho de figurar aquí.

## 2. Qué hay y qué se añade

La [auditoría inicial](../README.md) describe un estado anterior a la separación de tintes y auras. La [fase de equipamiento](../fase-1/README.md) y la [validación de tienda y objetos](../tienda/README.md) describen la base de desarrollo que aprovecha este plan. La compra anterior en el OnePlus se comprobó en Google Play 2.7.29 (64) y la carga del bloque publicitario en una copia de pruebas de 2.7.31 (66). Tomamos como base la [versión local 2.7.32 (67)](../../../../CHANGELOG.md). Conviene comprobar la nueva tienda completa en pruebas internas antes de medir ventas de novedades.

| Familia | Base local | Nuevos | Total previsto | Precio nuevo | Suma nueva |
|---|---:|---:|---:|---:|---:|
| Tintes | 8 | 6 | 14 | 40–60 | 280 |
| Auras | 7 | 6 | 13 | 70–120 | 560 |
| Estelas | 0 artículos independientes | 6 | 6 | 80–130 | 590 |
| Efectos táctiles | 0 artículos independientes | 6 | 6 | 60–90 | 440 |
| Gestos opcionales de especie | 0 artículos independientes | 12 | 12 | 100–150 | 1.560 |
| Decoraciones de pago, incluidos juguetes | 17 | 8 | 25 | 100–200 | 1.150 |
| Ambientes de pago | 0 | 4 | 4 | 200–320 | 1.040 |
| Looks | 12 | 12 | 24 | 260–330 | 3.580 |
| **Personalización de pago** | **44** | **60** | **104** | | **9.200** |

- La personalización pasa de **4.770 a 13.970 monedas**. Con los siete desbloqueos de mascotas, el total teórico de artículos en monedas pasa de **8.070 a 17.270**. Se cuentan 111 compras posibles. Los packs de dinero real, los objetos incluidos, los de expedición y los flotantes retirados quedan fuera de la suma.
- **36 compras compartidas** cuestan 4.060 monedas. Incluyen 24 cosméticos, ocho juguetes y cuatro ambientes. **24 compras específicas** cuestan 5.140. Son un gesto y un segundo look por especie. Para una sola mascota el máximo de novedades aplicables son 38 artículos, entre 4.420 y 4.530 monedas según la especie. No hace falta completar el catálogo.
- **55 de 60** tienen uso en ambas superficies. Incluyen siete juguetes cuya visita de escritorio es más corta. Los cuatro ambientes y el teatro son exclusivos de Inicio. Si se entregan todos los juguetes, el catálogo del hogar tendrá 32 objetos contando los siete gratuitos o de expedición. La selección de visita pasará de 20 a 27. Los tres ambientes actuales se conservan.
- Una compra cubre bebé y adulto. No se repite al crecer ni por superficie. Mantener el saldo compartido, los cuatro packs, los precios vigentes, los cinco compañeros libres y las compras anteriores. No volver a ofrecer la corona, la varita ni otros flotantes retirados.
- **Límite comercial**. Conservar todos los cuidados, la respuesta natural a la caricia, las historias, la personalidad, el vínculo y las doce interacciones actuales de mobiliario. Los gestos nuevos ofrecen una variante expresiva. No se cobra por recuperar una reacción ya existente.

## 3. El piloto de seis productos

| Código | Nombre | Precio | Momento que debe enseñar el probador | Motivo para incluirlo |
|---|---|---:|---|---|
| R01 | Pétalos al roce | 60 | Caricia en la mejilla y apertura de tres pétalos | Compra alcanzable con cinco tareas y un vídeo |
| R02 | Aro de lluvia | 80 | Toque corto, dos ondas y acceso normal a la nube | Ver si se prefiere un efecto breve y discreto |
| E01 | Pasos de miel | 80 | Marcha, giro y parada con marcas de apoyo | Enseñar que cada especie se mueve de forma distinta |
| E02 | Cola de cometa | 100 | Desplazamiento rápido, curva y frenada | Probar si una estela más visible interesa en escritorio |
| A01 | Farolitos de papel | 70 | Reposo, cambio de lado y colocación detrás de la mascota | Alternativa tranquila para quien no suele interactuar |
| A02 | Prisma de luz | 100 | Giro con y sin ropa, reflejo en tres facetas | Probar un complemento de un look ya adquirido |

### Recorrido que tiene que funcionar de principio a fin

1. **Descubrimiento.** En Extras aparece una fila «Novedades para Ginger» con tres tarjetas y «Ver las 6». Alternar las posiciones de forma estable entre usuarios durante la prueba. Al volver a la tienda se conserva la posición del contenido.
2. **Prueba libre.** La tarjeta enseña la mascota actual y «60 monedas · Las 12 mascotas». Al abrir, mostrar Pétalos con la edad y el look reales. Un botón «Acariciar» reproduce el ejemplo con el mismo código que la escena. La persona también puede hacer el gesto. Permitir repetir y comparar con lo equipado. Abrir la prueba no cambia el armario ni carga publicidad.
3. **Saldo insuficiente.** Con 58 monedas se lee «Te faltan 2». Si se puede ofrecer el vídeo, añadir «Un vídeo opcional te da 6. Te quedarán 4 después de comprar». Permitir ir a Ganar, ver los cuidados pendientes, comprar monedas o volver. Si ya obtuvo el premio, mostrar el estado real y las alternativas.
4. **Vídeo.** Preparar al solicitarlo. Reproducir tras la acción explícita «Ver anuncio · +6 monedas». Si se recibe la confirmación, mostrar 64 y «Volver a Pétalos al roce». Cerrar antes de ganar, no disponer de anuncio o quedarse sin red mantiene el producto y no dispara una compra.
5. **Confirmación.** «Pétalos al roce · 60 monedas · Disponible para tus 12 mascotas · Saldo después de comprar 4». Informar del efecto que se retirará en esta mascota. Permitir «Comprar y usar», «Comprar y guardar» y cancelar. Si el saldo o la selección cambió, volver a calcular y pedir confirmación.
6. **Uso.** Mostrar una caricia de ejemplo al equipar. Al alternar entre Inicio y escritorio, el siguiente gesto del usuario activa la misma variante. Ginger conserva su look y su aura. Al cambiar a Corgi, Pétalos figura en Mis extras y se equipa gratis.
7. **Regreso.** Al día siguiente, mantener el producto comprado y la selección por mascota. Si se cambia de efecto, el anterior sigue en Mis extras. No multiplicar botones ni volver a anunciar un producto que la persona ya tiene.

### Diseño de la tienda

Mantener las tres pestañas actuales. **Extras** tendrá «Looks», «Color», «Auras», «Estelas», «Al tocar» y «Gestos» en el filtro existente. Conservar «Todo», «Mis extras» y «Me alcanza». **Hogar** separa objetos de ambientes y enseña la diferencia entre visita y juego completo. **Monedas** mantiene Ganar y Comprar. Un producto puede pertenecer a varias colecciones sin duplicarse en el inventario.

| Elemento | Comportamiento previsto |
|---|---|
| Tarjeta | Imagen reconocible, nombre de dos líneas como máximo con fuente normal, precio o estado, alcance y acción principal. Sin precio sobre la cara. A fuente grande, permitir más altura. |
| Probador | Escena central, «Probar movimiento», «Comparar», selector bebé/adulto y selector Inicio/escritorio solo para las superficies disponibles. La comparación conserva orientación y escala. |
| Mis extras | Una fila por casilla, vista de lo guardado y lo visible. Quitar solo una pieza. «Restablecer apariencia» pide confirmación y conserva la propiedad. |
| Deseos | Guardar el producto sin bloquear saldo. Destacar una meta activa en Ganar. Al volver, recuperar especie, etapa de prueba, filtro y desplazamiento. Si la mascota cambió, ofrecer volver a la original. |
| Disponibilidad | Una mascota bloqueada admite vista previa. Explicar el desbloqueo por separado antes de permitir gastar en un artículo exclusivo. En un artículo compartido indicar qué mascota recibirá el cambio. |
| Accesibilidad | TalkBack lee nombre, alcance, precio, estado y acción. Controles de al menos 48 dp, foco restituido, indicador adicional al color, animaciones reducidas y prueba accionable sin arrastrar. |

**Texto base ES / EN**. «Se puede usar con las 12 mascotas» / “Use with all 12 pets”. «Visita breve en el escritorio» / “Brief desktop visit”. «Solo en Inicio» / “Home only”. «Tinte guardado mientras lleva este look» / “Tint saved while this outfit is on”. «Ya lo tienes» / “Already owned”. «Volver a mi artículo» / “Back to my item”. Para importes y plurales usar recursos localizados.

## 4. Fases, esfuerzo y condiciones para avanzar

Estimación para una persona de Android, una de arte y animación, y apoyo de pruebas y producto a tiempo parcial. Semanas de trabajo de ese equipo por bloque, con revisión artística y técnica. Son rangos iniciales. Reestimar tras medir el tiempo real de producir una reacción, una estela, un juguete y el primer look. **No comprometer las 60 referencias antes de probar las seis primeras.**

| Entrega | Alcance | Semanas | Dependencia y condición de salida |
|---|---|---:|---|
| 0 · Línea base | Tienda, medición, inventario y saldo | 1–2 | Comprobar la candidata en un canal interno autorizado. Confirmar compra, cancelación, restauración y disponibilidad del vídeo. Dejar una referencia de rendimiento. |
| 1 · Primer escaparate | R01–02, E01–02, A01–02 · 490 monedas | 3–4 | Casillas nuevas, probador, seis efectos y 12 especies. Aprobar las pruebas de la sección 10 y el recorrido de 58 monedas. |
| Observación | Al menos dos ciclos semanales | 2–4 de calendario | Revisar D1 y D7, interés por categoría y errores. Se puede preparar boceto y prototipo durante esta ventana. Evitar producir en masa hasta decidir. |
| 2 · Efectos y color | R03–06, E03–06, A03–06, T01–06 · 1.380 | 3–5 | Producir por tandas de seis. Priorizar la familia que mantenga uso. Exigir diferencias visibles frente a los artículos actuales. |
| 3 · Expresión propia | G01–12 · 1.560 | 5–8 | Primero un gesto en Corgi, Ginger y Lumi. Luego Moki/Taro/Patito, Bloop/Ángel/Diablillo y Yuki/Menta/Tela. Los gestos base siguen funcionando. |
| 4 · Juguetes | J01–08 · 1.150 | 5–8 | Prototipo de tentetieso y peonza. A continuación barco, tambor y tren. Terminar con abanico, esfera y teatro. Contacto y reacción verificados por especie. |
| 5 · Hogares | H01–04 · 1.040 | 3–5 | Comenzar por Invernadero. Validar todas las interacciones propias y la persistencia de posiciones. Después autorizar los otros tres. |
| 6 · Armario | Múltiples looks, migración y cachés | 2–3 | Dos productos de prueba de una especie conviven. Comprar B no borra A. Cambiar etapa, cerrar, restaurar y volver mantiene la selección. |
| 6A · Vestuario piloto | L01–03 · 880 | 4–6 | Corgi Panadero primero. Validar dos edades y todas sus familias de poses antes de invertir en Ginger y Lumi. |
| 6B–6D · Vestuario | L04–12 · 860 + 890 + 950 | 3–5 por trío | Revisar cada trío antes del siguiente. Comprobar tamaño de descarga y memoria al alternar looks. |
| 7 · Colecciones | Cuatro escaparates con artículos existentes | 1–2 | El precio de lo que ya se posee es cero. Las colecciones permanecen accesibles y cada pieza se puede comprar por separado. |

**Horizonte orientativo.** El piloto interno requiere 4–6 semanas contando la preparación. La primera decisión comercial llegaría hacia las semanas 6–10 con una observación suficiente. Ejecutar el alcance completo en serie suma 36–58 semanas efectivas más la observación, publicación autorizada y esperas externas. Solo se puede adelantar arte cuando los anclajes y el coste estén confirmados. Si trabaja una sola persona, reestimar según horas y capacidad reales. La vía corta termina tras las fases 0–2 con 24 productos por 1.870 monedas.

### Primer ciclo ejecutable

| Momento | Responsable principal | Resultado demostrable |
|---|---|---|
| Días 1–2 | Producto y QA | Inventario de control, decisiones de precio, casos de usuario nuevo y veterano, compras de prueba y referencias visuales en fondos claro y oscuro. |
| Días 3–5 | Android | Dos casillas adicionales con indicadores de disponibilidad, lectura de perfiles antiguos, eventos de interacción de prueba y comprobación de propiedades. Arte prepara seis dibujos clave y define límites por pose. |
| Semana 2 | Arte y Android | R01 y E01 en Corgi, Ginger y Lumi, primero con aspecto original y después con look. Pruebas adversas de Moki oculto, Patito volando y Tela bebé. Vídeos comparables, coste y decisión de continuar. |
| Semanas 3–4 | Android y arte | Integrar R02, E02 y ambas auras. Conectar compra, guardado, retirada y retorno. Completar las doce especies, ambas edades, las dos superficies y los dos idiomas. |
| Hasta las semanas 5–6 | QA, producto y Android | Corregir fallos, medir el OnePlus, ejecutar regresión de compras y copias, revisar accesibilidad y acordar si se autoriza el piloto. Si el primer prototipo falla, corregirlo antes de ampliar. |

### Orden de lanzamiento del resto del catálogo

Publicar novedades visibles en grupos pequeños tras aprobar cada bloque. Por ejemplo, en fase 2 combinar A03, E03, R03, T01, T02 y T03. Continuar con A04, A05, E04, R04, R05 y T04. Cerrar con A06, E05, E06, R06, T05 y T06. Una colección puede destacarse durante dos semanas sin retirar su compra después.

Si la fase 1 atrae pruebas y pocas compras, revisar la diferencia entre representación y uso, el precio y la claridad del alcance. Si se compra y se desequipa rápido, corregir el arte y la intensidad. Si compiten demasiados efectos, simplificar cómo se combinan. Aplazar la familia afectada conserva la posibilidad de avanzar con otra que sí haya demostrado utilidad.

## 5. Guía de arte para las doce mascotas

El ejemplo de referencia es el trepador de Ginger. El objeto debe estar físicamente relacionado con la pose. Para cada interacción hay preparación, contacto, respuesta visible del objeto y vuelta a reposo. El instante de contacto se decide en la animación de esa especie. El contacto no se simula moviendo el retrato completo.

**Matriz de dirección artística.** La última columna describe la participación en un juguete compatible y se adapta a su mecánica. En el escritorio se utiliza la versión breve de la visita.

| Mascota y look existente | Movimiento al que se ancla la estela | Bebé | Adulto |
|---|---|---|---|
| Corgi · Explorador | Dos apoyos delanteros al trotar. La cola solo marca la dirección. | Baja el pecho un instante y acerca el hocico. | Devuelve el juguete con un empujón. Mantener el hueso ofrecido accesible. |
| Ginger · Coquette | Alternar apoyos ligeros. Suspender en trepador y salto. | Inclina la cabeza y tantea con una pata. | Acecha, golpea lateralmente y espera. No alterar la física del trepador ni el ovillo. |
| Lumi · Guardián Astral | Destellos bajos al andar. Separarlos del resplandor del orbe. | Mira la luz desde abajo. | Rodea el juguete y dirige un destello al contacto. La estrella tocable siempre gana. |
| Moki · Ninja de Bambú | Adhesiones sobre el plano de apoyo, incluso en pared. Cortar antes de ocultarse. | Mira con un ojo y retrocede un paso. | Se acerca despacio, toca y cambia de color. La lengua queda para los insectos. |
| Taro · Jardinero | Marca espaciada al transferir peso. Ninguna marca dentro del caparazón. | Asoma, olfatea y espera. | Empuja con el frente del caparazón y sigue la oscilación. Conservar el molinillo. |
| Patito · Marinero | Huellas palmeadas en tierra, ondas al nadar y trazo de aire en vuelo. | Da un picotazo corto. | Alterna picotazo y aleteo. El aterrizaje y el estanque tienen prioridad. |
| Bloop · Ilusionista | Espiral suspendida que se desvanece con el cuerpo, sin apoyo en suelo. | Oscila junto al objeto. | Flota alrededor, se oculta y asoma detrás. Preservar el juego del farol. |
| Ángel · Mensajero Celestial | Pulso de aire bajo las alas, fuera del halo y de las cuerdas. | Acerca las dos manos. | Aletea y guía el movimiento con una mano. El arpa conserva sus contactos. |
| Diablillo · Pirata de Brasas | Dos motas angulosas al cambiar de dirección, fuera de cuernos y cola. | Da un toque y se sorprende. | Finge retirarse y vuelve con la punta de la cola. Mantener libre la caja. |
| Yuki · Aviador Polar | Surco de nieve difuso al deslizarse. Cortar durante el trineo. | Se mece sobre su base. | Toma impulso y frena junto al juguete. No duplicar la nieve del trineo. |
| Menta · Princesa del Rocío | Curva continua al pasar el último segmento. Nunca usar huellas de patas. | Forma una curva corta y acerca la nariz. | Rodea el objeto y lo mueve con la cola. Dejar libre la piedra. |
| Tela · Costurera | Punto de seda en el hilo al balancearse o pequeños apoyos al andar. | Acerca dos patas delanteras. | Tensa un hilo breve y lo suelta al contacto. Evitar confusión con la red y el corazón de seda. |

**Edades.** Conservar las proporciones de los atlas actuales y su escala real. En bebé se admite un titubeo y menor alcance. En adulto se busca apoyo firme y final más definido. La intensidad se calcula a partir de la silueta visible, con un mínimo de legibilidad en Tela y Bloop. Evitar agrandar el cuerpo para que un efecto se vea. El probador solo alterna la vista, sin forzar una evolución.

**Silueta.** Decidir con capturas en ambos sentidos. Para ropa, documentar por pose el punto de apoyo, la capa trasera, el cuerpo, el accesorio que pasa por delante y la oclusión de extremidades. Mantener ojos, boca y la expresión originales. Evitar halos blancos o restos del fotograma vecino. Un único look compra también las dos etapas y la transición de evolución.

**Identidad.** En algunas cadenas en español la especie con identificador `angel` aparece como «Querubín». Conservar su clave interna y mostrar el nombre que ya ve el jugador junto al título del producto. Resolver esa diferencia editorial en ES y EN antes de preparar las miniaturas.

## 6. Catálogo artístico y funcional completo

Los códigos cortos permiten comparar los artículos con el [inventario bilingüe](catalogo-propuesto.csv). Los identificadores son propuestas locales para compras con monedas. No son productos de pago nuevos en Google Play.


### 6.1. Efectos táctiles

Se activa uno por mascota. El efecto se emite tras reconocer el gesto real. Un toque que abre la nube sigue abriéndola. Mover el dedo de lado a lado con rapidez no produce una lluvia de premios.

| Código | Producto | Monedas | Qué se ve y cuándo | Prueba decisiva |
|---|---|---:|---|---|
| R01 | Pétalos al roce | 60 | Al terminar una caricia, tres pétalos de cerezo se abren junto a la mejilla y caen en 0,7 s. | Mantener los pétalos fuera de los bigotes. Probar también el lado opuesto. |
| R02 | Aro de lluvia | 80 | Un toque breve reconocido dibuja dos círculos azul claro que se apagan en 0,55 s. | Se ve sobre fondo claro con borde azul oscuro. No intercepta la nube. |
| R03 | Campanillas | 60 | Al soltar con suavidad, dos siluetas de campana se inclinan y se disuelven en 0,6 s. | Respuesta visual silenciosa. No compite con una caída o una captura. |
| R04 | Lazo de luz | 70 | Una caricia dibuja una curva que se cierra como un lazo en el aire y desaparece en 0,65 s. | El trazo termina lejos de las orejas. Evitar que parezca un accesorio mal colocado. |
| R05 | Confeti de bolsillo | 80 | Tras el toque aceptado, cuatro rombos de papel salen en abanico durante 0,65 s. | Respetar la respuesta emocional. Sin disparo en una sacudida. |
| R06 | Deseo fugaz | 90 | Al finalizar una caricia, dos puntos se unen en un pequeño destello de cuatro puntas durante 0,8 s. | Distinguir de una estrella interactiva. No crear un segundo objetivo táctil. |

### 6.2. Estelas

Se equipa una por especie. El espaciado depende del recorrido relativo al tamaño del cuerpo. Un cambio de escena, dirección brusca, salto de posición o arrastre del usuario inicia un tramo limpio. En escritorio solo se muestra la parte que cabe en la ventana actual.

| Código | Producto | Monedas | Qué se ve y cuándo | Prueba decisiva |
|---|---|---:|---|---|
| E01 | Pasos de miel | 80 | Deja tres marcas ámbar según el apoyo de cada especie. Se borran en 0,55 s. | Se detiene al quedar quieto. Las huellas de patas solo aparecen en especies con ese apoyo. |
| E02 | Cola de cometa | 100 | Una curva índigo con punta de luz sigue el desplazamiento real durante 0,45 s. | Al girar se corta la curva anterior. Diferenciar del orbe de Lumi. |
| E03 | Tiza de colores | 80 | Trazos cortos en dos tonos se alternan con la distancia recorrida. Duración de 0,5 s. | Nada de líneas entre dos posiciones tras una teletransportación. |
| E04 | Arena dorada | 90 | Un fino abanico de arena sigue los cambios de apoyo y se asienta en 0,4 s. | En vuelo se convierte en polvo de luz sin gravedad hacia el cuerpo. |
| E05 | Compás de paseo | 110 | Tres signos musicales aparecen a intervalos de distancia y suben durante 0,7 s. | Sin audio. Evitar duplicar los signos del arpa de Ángel. |
| E06 | Cinta de seda | 130 | Dos líneas paralelas se trenzan detrás del movimiento y se disuelven en 0,6 s. | No dibujar sobre el hilo de Tela ni prolongar su red. |

### 6.3. Auras

Estas seis ocupan la casilla de aura actual, compatible con la ropa. Los flotantes antiguos comparten esa casilla. Las piezas se dibujan detrás de la mascota y nunca reciben gestos.

| Código | Producto | Monedas | Qué se ve y cuándo | Prueba decisiva |
|---|---|---:|---|---|
| A01 | Farolitos de papel | 70 | Dos farolitos de papel marfil oscilan a distinta altura tras el cuerpo, con ciclo de 4 s. | Sin contactos ficticios con la cabeza. No ocultan el farol fijo de Bloop. |
| A02 | Prisma de luz | 100 | Tres pequeños prismas translúcidos reflejan cian, oro y coral al cambiar la orientación. | Reservar contraste para ojos, halo y joyas. Sin destellos rápidos. |
| A03 | Cometas de papel | 80 | Dos cometas romboidales con cola corta suben y bajan en un ciclo de 5 s. | La cola termina en el propio icono. No parece atada a la mascota. |
| A04 | Pequeño planetario | 90 | Una esfera con anillo y una luna pequeña recorren una elipse posterior de 6 s. | Proteger el halo de Ángel. Usar siluetas distintas a las del aura estelar. |
| A05 | Brisa de verano | 100 | Dos trazos de aire y una espiral se reúnen y separan en la parte baja cada 5 s. | Evitar contacto con las patas y mantener la silueta móvil legible. |
| A06 | Vidriera viva | 120 | Tres fragmentos geométricos de vidriera forman un arco incompleto al detenerse. | Sin teñir la mascota ni superar el límite de reposo. |

### 6.4. Tintes

Cada nuevo tinte se compara a ciegas con los ocho actuales. Si no se distingue, se rediseña o se descarta. El filtro afecta al cuerpo original. Con ropa, el tinte permanece guardado y en pausa. Un color selectivo de prenda requeriría arte o máscaras adicionales y queda fuera de esta tanda.

| Código | Producto | Monedas | Qué se ve y cuándo | Prueba decisiva |
|---|---|---:|---|---|
| T01 | Cacao suave | 40 | Sombras avellana y luces vainilla con contraste suave. | Separar del pelaje marrón de Corgi. Mantener el blanco de los ojos. |
| T02 | Tinta azul | 40 | Sombras azul tinta de baja saturación, luces neutras. | Comparar con Aguamarina. Diablillo conserva sus rasgos rojos. |
| T03 | Melocotón | 45 | Luces de albaricoque con sombras cálidas. | Comparar con Tono Rosa y Atardecer, sobre todo en Ginger. |
| T04 | Salvia | 45 | Verde gris de hoja seca en medios tonos. | Comparar con Esmeralda. Comprobar el camuflaje de Moki. |
| T05 | Lila de nube | 50 | Luces lilas con sombra fría y gris azulado. | Conservar el contorno de Bloop y distinguirlo de Místico. |
| T06 | Grafito | 60 | Desaturación parcial con borde contrastado de ilustración a lápiz. | Conservar la expresión y distinguir a Yuki sobre fondos nevados. |

### 6.5. Gestos expresivos

[Revisión de gestos gratuitos de Corgi, Ginger y Lumi](VALIDACION-PILOTO.md#gestos-que-ya-están-disponibles) · [Comparativa en movimiento](../../../../artifacts/new-products-pilot/gestos-actuales.mp4). El precio propuesto de cada gesto requiere una secuencia nueva que se distinga de las acciones existentes. Se conservan las invitaciones, el aseo y la magia actuales. Los tres [prototipos de movimiento](VALIDACION-PILOTO.md#ensayo-de-los-gestos-g01-a-g03) ya se pueden [ver en las dos vistas](../../../../artifacts/new-products-pilot/gestos-g01-g03.mp4) sin habilitarlos en la tienda.

Una compra por especie cubre ambas edades. Cada gesto necesita un desencadenante alcanzable tanto en Inicio como en escritorio. La vista previa se puede repetir. En uso normal el gesto es ocasional y acompaña una emoción compatible. Ofrecer un botón de demostración en Mis extras.

| Código | Producto | Monedas | Qué se ve y cuándo | Prueba decisiva |
|---|---|---:|---|---|
| G01 | Corgi · ¿Jugamos? | 120 | Tras un saludo, baja el pecho, adelanta las patas y espera una respuesta. Bebé da un paso corto. Adulto hace una reverencia completa. | Conservar el hueso, el hocico y los cuatro apoyos. Duración 1,3 s. |
| G02 | Ginger · Amasadito | 120 | Tras la caricia, alterna las patas delanteras. Bebé hace dos apoyos y adulta cuatro lentos. | Comprobar el borde del vestido, las cuatro patas y la entrada al trepador. 1,6 s. |
| G03 | Lumi · Saludo del orbe | 150 | Al reencontrarse, su cola dibuja un arco de luz. Bebé lo mira de reojo y adulto hace una reverencia al final. | No desprender el orbe ni lanzar la estrella del juego. 1,5 s. |
| G04 | Moki · Cucú de hojas | 130 | Al reaparecer de un juego, asoma la cabeza. Bebé abre un ojo y adulto mira a ambos lados. | Respetar ocultación, lengua y espiral de cola. 1,4 s. |
| G05 | Taro · Doble saludo | 120 | Al agradecer una caricia, asoma levemente el cuello. Bebé titubea una vez y adulto asiente dos. | El caparazón permanece estable y el sombrero acompaña a la cabeza. 1,5 s. |
| G06 | Patito · Aleteo feliz | 100 | Tras un saludo en tierra, abre las alas. Bebé hace dos aleteos torpes y adulto añade un paso lateral. | Conservar la altura al pisar. Dar prioridad al aterrizaje. 1,1 s. |
| G07 | Bloop · Eco travieso | 120 | Al volver a verse, se esconde detrás de su propia silueta. Bebé reaparece arriba y adulto al lado. | No duplicar al personaje ni crear un blanco invisible al tocar. 1,3 s. |
| G08 | Ángel · Reverencia alada | 140 | Al agradecer, pliega las alas sobre el pecho. Bebé roza las puntas y adulto completa un pequeño arco. | Mantener el halo visible y despejar las cuerdas del arpa. 1,6 s. |
| G09 | Diablillo · Guiño cómplice | 130 | Después de jugar, la cola se curva y termina en un guiño. Bebé se sorprende y adulto mira al usuario. | Conservar cuernos, alas y punta de la cola dentro del encuadre. 1,2 s. |
| G10 | Yuki · Vuelta de nieve | 140 | Al frenar contento, pivota sobre su base. Bebé oscila y adulto gira media vuelta y regresa. | Sin rescalar el cuerpo. No competir con el lanzamiento del trineo. 1,4 s. |
| G11 | Menta · Corazón de rocío | 150 | Al recibir cariño, curva el cuello hacia la cola. Bebé forma una curva abierta y adulta sugiere un corazón. | Continuidad del cuerpo y sin cruces imposibles al deshacer el gesto. 1,8 s. |
| G12 | Tela · Saludo de seda | 140 | Al terminar un balanceo seguro, alza las patas delanteras. Bebé saluda una vez y adulta alterna las dos. | Ocho patas reconocibles e hilo continuo, sin deshacer la red. 1,4 s. |

### 6.6. Juguetes físicos

Cada artículo admite las doce especies en Inicio. J01–J07 tienen además una visita breve de escritorio. J08 se etiqueta «Solo en Inicio». Por defecto son juegos decorativos. No sustituyen la comida, el descanso, la tarea de jugar ni el mueble propio.

| Código | Producto | Monedas | Qué se ve y cuándo | Prueba decisiva |
|---|---|---:|---|---|
| J01 | Tentetieso de bellota | 100 | Al tocarlo se inclina hacia la mascota, oscila dos veces y recupera el apoyo. La mascota sigue la punta con la mirada. | Juguete de una celda. La base no se desliza. El contacto cambia de lado según la posición. |
| J02 | Barquito de papel | 110 | Una gota abre un charco breve. La mascota sopla o abanica y el barco cruza hasta el otro extremo. | No confundir con el estanque. El charco no sale del área libre. |
| J03 | Peonza de madera | 130 | La mascota empuja la punta. La peonza gira, se inclina al perder velocidad y se detiene. | El giro comienza en el contacto. Sin velocidad ilimitada al repetir. |
| J04 | Tambor de luna | 140 | Un golpe de la mascota hunde la membrana y hace rebotar dos bolitas de tela. | Versión visual silenciosa. Las bolitas vuelven al mismo cuenco. |
| J05 | Tren de bolsillo | 150 | Dos vagones siguen un arco corto dibujado por la mascota. El segundo frena tras el primero. | Ruta acotada al espacio libre. Sin mover otros muebles. |
| J06 | Abanico de plumas | 150 | Se abre al recibir el toque y sopla una pluma. La mascota intenta seguirla. | La pluma se posa en el abanico y no se confunde con un artículo equipable. |
| J07 | Bola de cristal | 170 | La mascota da un impulso. La nieve interior se eleva, cae sobre una casita y vuelve al reposo. | Todo el efecto queda dentro de la esfera. No requiere agitar el móvil. |
| J08 | Teatro de sombras | 200 | La mascota activa una lámpara y una miniatura de su silueta la saluda detrás del telón. | Solo Inicio. Una celda de apoyo y escena ampliada temporal. No promete una segunda mascota. |

### 6.7. Ambientes de Inicio

El [primer estudio de Invernadero](VALIDACION-PILOTO.md#invernadero-de-cristal-en-la-vista-de-inicio) permite revisar la iluminación y las interacciones con los fondos de prueba. El [ensayo de persistencia](VALIDACION-PILOTO.md#persistencia-del-invernadero-y-recuperación-del-ambiente-anterior) comprobó compra y recuperación sin mover los objetos. El [probador de H01](VALIDACION-PILOTO.md#probador-y-compra-del-invernadero) se verificó en la copia de ensayo. El [visor local](../../../../artifacts/new-products-pilot/invernadero.html) permite comparar las doce mascotas y las dos edades con y sin look. Aún no se vende.

Cada tema se compra una vez, se puede seleccionar por mascota y conserva el mobiliario colocado. Ofrecer vista de mañana, tarde y noche. Mantener el tema anterior si la escena no puede cargarse.

| Código | Producto | Monedas | Qué se ve y cuándo | Prueba decisiva |
|---|---|---:|---|---|
| H01 | Invernadero de cristal | 200 | Hojas grandes en el fondo, suelo de piedra y reflejos ámbar móviles al atardecer. | Suelo despejado para los 15 puntos de colocación. Contrastar con Jardín. |
| H02 | Biblioteca del ático | 240 | Estantes bajos, ventanal circular y luz de lectura que acompaña el ciclo diario. | Objetos pintados al fondo sin falsas zonas táctiles. Revisar trepador y telar. |
| H03 | Refugio de coral | 280 | Casa seca con un ventanal submarino. Siluetas de peces cruzan tras el cristal. | El suelo sigue siendo sólido para todas las especies. Reflejos detrás del personaje. |
| H04 | Observatorio de cobre | 320 | Cúpula abierta, mapas celestes y constelaciones de giro lento al anochecer. | No tapar el árbol de Lumi ni el vuelo de Patito. Diferente de la iluminación temporal Aurora. |

### 6.8. Segundos looks

**Actualización del catálogo local.** La [segunda colección integrada](../coleccion-02/README.md) sustituyó la propuesta L01 de Panadero por Corgi Bombero a 250 monedas. Los doce conjuntos suman 3.550 monedas. La tabla, el CSV y el simulador de este plan conservan el escenario inicial. Consulta [precios y resultados del OnePlus](../coleccion-02/oneplus-24/README.md) para la versión implementada.

Arte integrado por etapa. Se conserva la selección al cerrar y al crecer. Cada prenda requiere su propia cobertura de movimiento, giro, descanso, cuidados y poses especiales. El título de venta debe corresponder al arte final.

| Código | Producto | Monedas | Qué se ve y cuándo | Prueba decisiva |
|---|---|---:|---|---|
| L01 | Corgi Panadero | 280 | Delantal azul harina, pañuelo de cuadros y gorro de panadero bajo. Bebé lleva un peto corto y adulto dos bolsillos bordados. | Orejas descubiertas. El hueso llega al hocico y el delantal no une las patas al correr. |
| L02 | Ginger Pintora | 280 | Boina turquesa, blusa de pintora y pequeñas pinceladas bordadas. Bebé lleva mangas cortas y adulta un faldón abierto. | Preservar corazón, bigotes, cuatro patas, trepador, aseo y ovillo. |
| L03 | Lumi del Alba | 320 | Chaleco marfil, broche de sol y dos faldones color azafrán. Bebé tiene ribete simple y adulto bordado radial. | Orbe turquesa completo, pecho y cola libres. Probar giro, magia y árbol luminoso. |
| L04 | Moki Guardabosques | 300 | Chaleco oliva, bandana naranja y bolsillo con brújula bordada. Bebé lleva un parche y adulto un cuello vuelto. | La ropa participa del camuflaje sin borrar lengua, patas adhesivas ni hueco de cola. |
| L05 | Taro Cartógrafo | 300 | Arnés de cuero claro y mapa dibujado sobre una funda de caparazón. Bebé lleva un sendero y adulto una rosa de los vientos. | El cuello se retrae por completo. Funda estable al entrar y salir del caparazón. |
| L06 | Patito de Lluvia | 260 | Impermeable lima con forro de cuadros y capucha recogida. Bebé lleva un botón grande y adulto un cierre doble. | Alas libres. Dobladillo detrás de la línea de agua. Revisar aterrizaje y estanque. |
| L07 | Bloop Heladero | 270 | Gorro de papel a rayas y chaquetilla de heladería color frambuesa. Bebé lleva un pompón y adulto ribete de barquillo. | La tela se desvanece con el fantasma. La base translúcida sigue flotando. |
| L08 | Ángel Director de Orquesta | 320 | Frac azul noche, pajarita de satén y puños perlados. Bebé lleva chaquetilla redonda y adulto colas abiertas. | No añadir batuta flotante. Las alas, las manos, el halo y el arpa quedan libres. |
| L09 | Diablillo Estrella de Rock | 300 | Cazadora violeta con solapas fucsias y remaches pintados. Bebé lleva una estrella y adulto pespuntes en zigzag. | Cuernos, orejas, alas y cola conservan su forma al abrir la caja. Sin accesorios sueltos. |
| L10 | Yuki Guía de Montaña | 300 | Chaleco acolchado rojo, gorro de lana y gafas de nieve sobre el gorro. Bebé lleva punto grueso y adulto franjas de rescate. | Mantener la base apoyada en el trineo. Las gafas siguen la cabeza en todas las poses. |
| L11 | Menta Bailarina de Seda | 320 | Cuello de seda coral y bandas bordadas que siguen dos curvas del cuerpo. Bebé lleva una cinta y adulta un degradado doble. | No convertir bandas en patas. Las costuras siguen la curvatura al enrollarse y subir a la piedra. |
| L12 | Tela Relojera | 330 | Peto de cobre y reloj diminuto cosido al lomo. Bebé lleva una rueda bordada y adulta dos engranajes decorativos. | Mantener las ocho patas, el anclaje del hilo y la lectura de la silueta más pequeña. |


### 6.9. Cuatro colecciones sin cobrar dos veces

[Simular inventario y precio de las cuatro colecciones](simulador.html#colecciones). Marca «Ya lo tengo» junto a una pieza para descontarla o abre su nombre para consultar su efecto. La herramienta conserva la selección durante la sesión y permite pasar al cálculo de ahorro. [Pruebas del prototipo](VALIDACION-PILOTO.md#simulación-de-colecciones).
| Escaparate | Referencias | Total desde cero | Dirección de arte |
|---|---|---:|---|
| Fiesta de primavera | R01 · A03 · E03 · T04 | 265 | Pétalos, cometas, tiza y salvia. Contraste de silueta en el jardín. |
| Vacaciones en la laguna | R02 · E04 · J02 · H03 | 560 | Ondas, arena y barco en una casa con vistas al mar. |
| Noche de inventos | A04 · R06 · J03 · H04 | 630 | Planetas, destello, peonza y observatorio. Revisar la lectura nocturna. |
| Invierno de cuento | A01 · E06 · J07 · H02 | 610 | Farolitos, cinta, bola de cristal y biblioteca. Revisar contraste en Yuki. |

Son agrupaciones de productos, no cuatro compras adicionales. Empezar con una ficha que enseña las piezas y permite visitar cada una. Si se implementa «Completar colección», volver a calcular los faltantes en el momento de confirmar. Si ya se posee R01, Fiesta de primavera cuesta 205. Si se poseen las cuatro, la acción es «Probar combinación». Evitar una compra masiva hasta disponer de una única transacción que pueda revertirse por completo. Las piezas permanecen en Mis extras y se pueden quitar por separado.

## 7. Precios, ahorro y efecto real del vídeo

### Reglas que conservaría

- Una visita da 8, comida 14, juego 14, aseo 12 y descanso 10. Las cinco tareas suman 58 por mascota y día. Medicina aporta 0. Un tesoro ordinario aporta 10. Un ejemplo de 20 minutos de actividad de escritorio computada puede dar cinco hitos regulares. Es una condición de simulación, no una garantía por tiempo de reloj.
- El vídeo da 6 monedas una vez al día por instalación. La pausa de diez minutos entre premios de anuncios **no renueva la cuota de monedas**. La invitación aporta 10 una sola vez cuando Android comunica una selección válida. No contabilizarla como descarga atribuida.
- Los packs de la versión local dan 100, 350, 1.000 y 2.625 monedas. El último incluye 125 de bono. Consultar el precio localizado que devuelva Play. Mantener el saldo común y evitar exigir packs para comprar una categoría.
- La propuesta conserva una sola divisa y los precios ya publicados. Diferenciar el coste por el trabajo y la variedad perceptible. Mantener artículos baratos que se puedan conseguir con actividad normal para saber si el producto interesa.

### Días para comprar desde cero

Cada fila parte de saldo cero y supone que la mascota necesaria ya está desbloqueada. «Solo vídeo» requiere poder completar todos los días el anuncio. Las otras columnas muestran **sin vídeo / con un vídeo diario completado**. Se excluyen invitación, packs, expediciones y premios variables salvo la columna de cinco tesoros.

| Precio | Solo vídeo | Visita 8 | Visita y comida 22 | Cinco tareas 58 | Tareas y tesoros 108 | Tres mascotas 174 |
|---:|---:|---:|---:|---:|---:|---:|
| 60 | 10 | 8 / 5 | 3 / 3 | 2 / 1 | 1 / 1 | 1 / 1 |
| 80 | 14 | 10 / 6 | 4 / 3 | 2 / 2 | 1 / 1 | 1 / 1 |
| 100 | 17 | 13 / 8 | 5 / 4 | 2 / 2 | 1 / 1 | 1 / 1 |
| 120 | 20 | 15 / 9 | 6 / 5 | 3 / 2 | 2 / 2 | 1 / 1 |
| 150 | 25 | 19 / 11 | 7 / 6 | 3 / 3 | 2 / 2 | 1 / 1 |
| 200 | 34 | 25 / 15 | 10 / 8 | 4 / 4 | 2 / 2 | 2 / 2 |
| 280 | 47 | 35 / 20 | 13 / 10 | 5 / 5 | 3 / 3 | 2 / 2 |
| 300 | 50 | 38 / 22 | 14 / 11 | 6 / 5 | 3 / 3 | 2 / 2 |
| 330 | 55 | 42 / 24 | 15 / 12 | 6 / 6 | 4 / 3 | 2 / 2 |
| 490 | 82 | 62 / 35 | 23 / 18 | 9 / 8 | 5 / 5 | 3 / 3 |
| 1870 | 312 | 234 / 134 | 85 / 67 | 33 / 30 | 18 / 17 | 11 / 11 |
| 9200 | 1534 | 1150 / 658 | 419 / 329 | 159 / 144 | 86 / 81 | 53 / 52 |

Para reproducir el cálculo, tomar el precio que falta después del saldo y de cualquier bono realmente disponible. Dividir entre las monedas diarias y redondear hacia arriba. Si el ingreso es cero y aún falta saldo, el objetivo está fuera de alcance con ese perfil. El [CSV](ritmo-de-compra.csv) incluye además el mínimo de vídeos para alcanzar el día más temprano. Por ejemplo, para 120 con 58 al día bastan dos días y **un solo vídeo**. Con dos días de cuidados se llega a 116 y un premio eleva el saldo a 122.

### Qué haría con estas cifras

1. **Conservar R01 en 60.** El ejemplo 58 → 64 demuestra el beneficio de un anuncio. A quien tenga 22 le faltan 38 y el premio le dejará a 32. Expresar ambos resultados con honestidad.
2. **No basar el negocio en que todo el mundo vea vídeos.** Para el lote de 490, con cinco tareas se pasa de nueve días a ocho. Para un perfil de tres mascotas se tarda tres días con o sin anuncio. El beneficio para perfiles intensivos vendrá sobre todo de poder probar más combinaciones.
3. **No perseguir a los veteranos con subidas.** Una persona con 3.000 monedas puede comprar los 24 artículos de las fases 1 y 2 y conservar 1.130. Medir aparte las compras de saldos acumulados. Si esa cohorte compra mucho al principio y luego se detiene, revisar variedad, repetición y ritmo de contenidos.
4. **No regalar el catálogo por volumen de vídeos.** En 30 días el máximo de monedas de vídeo es 180. Con la invitación inicial serían 190. Sigue por debajo del look actual más barato de 200. Un complemento compartido de 60 se puede conseguir solo con diez vídeos repartidos en diez días.
5. **Ajustar antes de vender.** Si un gesto de 150 apenas se distingue del de serie, rehacerlo. Si el artículo atrae y el bloqueo es falta de saldo, simular una reducción de 10 o 20 antes de decidir. Probar primero la presentación con precio constante. Evitar precios personales y cambios retroactivos.

### Publicidad opcional

| Situación | Mostrar | Evitar |
|---|---|---|
| Disponible y faltan de 1 a 6 | «Con el vídeo ya te alcanza» con cantidad y saldo final | Abrir el anuncio al tocar el precio |
| Faltan más de 6 | Monedas que seguirán faltando, cuidados disponibles y meta guardada | Prometer que una visualización paga el artículo |
| Premio ya recibido | «Vídeo de hoy completado» y otras vías | Otro botón de reproducción o una cuenta atrás de diez minutos para monedas |
| Sin consentimiento resuelto, sin anuncio o sin red | Seguir comprando con saldo y proponer cuidados. Reintento cuando corresponda | Bloquear el probador o descontar el cupo al fallar la carga |
| Retorno o cierre del proceso | Recuperar solo el premio confirmado y el objetivo, una vez | Dar monedas por pulsar, cerrar o repetir el aviso de recompensa |

**Segunda vía opcional, condicionada a datos.** Si hay interés por probar un efecto fuera del probador, estudiar un pase de 30 minutos para un efecto compartido sin compra. Sería una alternativa dentro del cupo de experiencia. Los pases de look y Aurora están desactivados en la configuración de distribución revisada. Harían falta su propia configuración y validación. Un pase de efecto nuevo también necesitaría soporte del registro de premios, temporizador, restauración del elemento anterior y tratamiento de compra durante el pase. Mantener la prueba gratuita del escaparate.

## 8. Ingresos y decisión económica

El contenido aporta ingresos publicitarios solo si aumenta las impresiones válidas. Las monedas gastadas miden actividad interna. Con la cuota actual, vender diez artículos a alguien que ya completaba el vídeo diario puede producir **cero impresiones adicionales**.

**Modelo de 30 días para una oferta de monedas por día**. Usar usuarios activos diarios medios × 30 × proporción apta × proporción de aptos que solicita el vídeo × proporción de solicitudes que llegan a una impresión. Para estimar euros, multiplicar las impresiones por el eCPM en euros y dividir entre 1.000. Calcular las monedas emitidas por separado a partir de premios realmente acreditados. Reintentos y segundas oportunidades se miden por separado para no contar dos veces a la misma persona.

Ejemplos teóricos con 1.000 usuarios activos diarios. Se usan números redondos para analizar sensibilidad. No representan audiencia, precios de publicidad ni ingresos observados de PixelPals.

| Escenario | Aptos | Solicitan entre aptos | Impresión por solicitud | eCPM supuesto | Impresiones / 30 días | Ingreso bruto |
|---|---:|---:|---:|---:|---:|---:|
| Bajo | 50 % | 10 % | 70 % | 2 € | 1.050 | 2,10 € |
| Intermedio | 70 % | 25 % | 85 % | 5 € | 4.462,5 | 22,31 € |
| Alto | 80 % | 35 % | 90 % | 10 € | 7.560 | 75,60 € |

En el escenario intermedio, subir del 15 al 25 % de solicitudes entre aptos añade **unos 8,93 € brutos al mes** por cada mil activos diarios. Si los packs pierden 12 € netos mensuales, el cambio conjunto sería aproximadamente −3,08 € antes de costes. Para recuperar 300 € de producción con solo esos 8,925 € mensuales y sin otros cambios harían falta unos 34 meses. Es una razón para validar primero los efectos compartidos.

**Regla de inversión propuesta.** Anotar horas reales de arte, Android y QA por lote. Coste del lote = horas de cada especialidad × su coste por hora + gastos externos. Contribución mensual adicional = diferencia de ingreso de vídeos + diferencia de ingresos netos de packs − costes recurrentes adicionales. Comparar ventanas equivalentes y el mismo volumen de usuarios. Si la contribución es positiva, plazo de recuperación = coste del lote / contribución. Si es cero o negativa, no asignar fecha ficticia de recuperación. Valorar por separado una inversión editorial por retención. El [simulador local](simulador.html) permite sustituir todas las hipótesis comerciales.


## 9. Plan técnico sobre el proyecto Android actual

### 9.1 Dónde se trabaja

| Área | Archivos de partida |
|---|---|
| Datos | [CosmeticEffect.kt](../../../../app/src/main/java/com/pixelpals/app/data/catalog/CosmeticEffect.kt) · [CosmeticEquipment.kt](../../../../app/src/main/java/com/pixelpals/app/data/catalog/CosmeticEquipment.kt) · [CosmeticPreferences.kt](../../../../app/src/main/java/com/pixelpals/app/data/prefs/CosmeticPreferences.kt) |
| Compras y reanudación | [PixelPalsRepository.kt](../../../../app/src/main/java/com/pixelpals/app/data/repository/PixelPalsRepository.kt) · [CoinItemGoal.kt](../../../../app/src/main/java/com/pixelpals/app/feature/store/CoinItemGoal.kt) · [StoreUiState.kt](../../../../app/src/main/java/com/pixelpals/app/feature/store/StoreUiState.kt) |
| Escaparate y prueba | [ExtraFilters.kt](../../../../app/src/main/java/com/pixelpals/app/feature/store/ExtraFilters.kt) · [LookFittingRoom.kt](../../../../app/src/main/java/com/pixelpals/app/feature/store/LookFittingRoom.kt) · [DecorationsTabFragment.kt](../../../../app/src/main/java/com/pixelpals/app/feature/home/DecorationsTabFragment.kt) |
| Vista y gestos | [HomeSceneView.kt](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) · [SceneCosmeticPainter.kt](../../../../app/src/main/java/com/pixelpals/app/feature/home/SceneCosmeticPainter.kt) · [PetView.kt](../../../../app/src/main/java/com/pixelpals/app/PetView.kt) · [PetFramePacingPolicy.kt](../../../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/PetFramePacingPolicy.kt) |
| Hogar | [HomeModels.kt](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeModels.kt) · [CareDecorationSelection.kt](../../../../app/src/main/java/com/pixelpals/app/feature/home/CareDecorationSelection.kt) · [HomeAmbience.kt](../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeAmbience.kt) · [DesktopDiscovery.kt](../../../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/DesktopDiscovery.kt) |
| Vestuario | [PetLook.kt](../../../../app/src/main/java/com/pixelpals/app/core/visuals/PetLook.kt) · [TrialAppearance.kt](../../../../app/src/main/java/com/pixelpals/app/core/visuals/TrialAppearance.kt) · [MotionSheetCache.kt](../../../../app/src/main/java/com/pixelpals/app/core/visuals/MotionSheetCache.kt) |
| Recompensas | [RewardPolicy.kt](../../../../app/src/main/java/com/pixelpals/app/feature/rewards/RewardPolicy.kt) · [RewardLedger.kt](../../../../app/src/main/java/com/pixelpals/app/feature/rewards/RewardLedger.kt) · [RewardAds.kt](../../../../app/src/main/java/com/pixelpals/app/feature/rewards/RewardAds.kt) · [RewardPanel.kt](../../../../app/src/main/java/com/pixelpals/app/feature/store/RewardPanel.kt) |
| Compatibilidad | [ProgressBackup.kt](../../../../app/src/main/java/com/pixelpals/app/data/backup/ProgressBackup.kt) · [ProgressBackupManager.kt](../../../../app/src/main/java/com/pixelpals/app/data/backup/ProgressBackupManager.kt) · [CompanionRepository.kt](../../../../app/src/main/java/com/pixelpals/app/feature/home/CompanionRepository.kt) |

### 9.2 Propiedad, selección y aspecto que se dibuja

1. **Catálogo e identidad.** Cada producto tiene un ID estable, familia, nombre y descripción ES/EN, precio común, mascota o alcance global, superficies, dos edades, recursos por variante y condiciones de compatibilidad. Comprobar duplicados y referencias ausentes al compilar. Solo publicar cuando sean válidas todas las vistas prometidas. Los códigos R01 o L01 son para planificación.
2. **Propiedad.** Reutilizar la ruta de compra con monedas y sus validaciones. Los 60 artículos no requieren 60 productos de pago en Play. Registrar una sola propiedad por ID en el inventario correspondiente. Comprobar dentro de la transacción que el producto sigue a la venta, es compatible, el precio coincide, la propiedad está ausente y queda saldo suficiente. Registrar saldo e inventario juntos. El uso de un artículo adquirido es gratuito.
3. **Selección.** Una por especie en cada casilla de look, tinte, aura o flotante, estela, toque y gesto. La selección de ambiente, las posiciones en la habitación y el artículo de escritorio viven en el perfil del hogar. Guardar la elección por especie y derivar la apariencia para su edad, superficie, movimiento reducido, posición e interacción actual. No guardar un efecto oculto como borrado.
4. **Compatibilidad antigua.** La base clasificaba como animado lo que no era tinte. El piloto separa toque y estela para que no desplacen el aura. Leer las selecciones existentes y conservar el flotante histórico en su casilla. Migrar de forma repetible, dejando las nuevas casillas vacías. Probar perfiles sin selección, con dos piezas, con objetos retirados y con datos antiguos.
5. **Compra y equipamiento.** Verificar los recursos antes del cargo. Si falla guardar el equipamiento después de completar la compra, mostrar «Ya es tuyo. Volver a equipar» y mantener el derecho. En una segunda confirmación de un artículo poseído, abrir la acción de uso. Impedir cambiar el destinatario de una compra al cambiar rápido de mascota.
6. **Copias.** Mantener la compatibilidad con las copias anteriores. Añadir selecciones opcionales por casilla al formato y revalidarlas contra el inventario local. Respetar el tratamiento actual de hogares, saldo y derechos de compra. Una copia editada no debe conceder monedas ni derechos nuevos. Un artículo temporal nunca pasa a comprado al restaurar.

### 9.3 Animación y composición

- **Gesto reconocido.** Compartir un evento de interacción con especie, etapa, superficie, dirección y momento. Resolver una vez si fue toque corto, caricia, arrastre, sacudida, aterrizaje o acción sobre un objeto. R01 se dispara al terminar la caricia, R02 al confirmar un toque. Un evento cancelado no se procesa de nuevo al regresar de otra pantalla.
- **Estela.** Mantener un historial acotado de posiciones. En Inicio usar el espacio de la habitación. En escritorio convertir posiciones anteriores al espacio de la ventana móvil usando el desplazamiento de la ventana y el pivote del actor. Descartar muestras fuera del rectángulo. Borrar tras giro de pantalla, cambio de mascota, ocultación, arrastre o salto de coordenadas. Nunca abrir otra ventana ni agrandar el área que intercepta toques.
- **Orden de dibujo.** Fondo y suelo, estela, elementos de detrás, aura, cuerpo y vestuario con sus oclusiones, reacción breve, indicadores de acción y controles. Respetar los efectos propios que pasan por delante del cuerpo. Aplicar la opacidad del personaje al conjunto. Prevenir destellos residuales al desaparecer Bloop o camuflarse Moki.
- **Prioridades.** Compra o anuncio, arrastre y seguridad del usuario tienen prioridad. Después vienen cuidados, sueño, evolución, mobiliario propio e historias. Una variante de gesto se puede omitir si interfiere. No reanudar un efecto decorativo antiguo tras una interrupción. Probar y ajustar en conjunto los conflictos aura + estela + toque.
- **Intensidad.** Como punto de partida usar tres muestras de estela, hasta cuatro partículas de toque y tres motivos de aura nuevos. Reducir el aura durante 0,5 s cuando coincida con una reacción intensa. Omitir lo que no quepa en tamaños mínimos. Reutilizar buffers y pinceles en lugar de asignar objetos en cada dibujo.
- **Movimiento reducido.** En el probador indicar si el producto pierde movimiento. Dar una alternativa perceptible, por ejemplo una marca quieta y breve al finalizar el gesto. Permitir ocultar animaciones decorativas. No aumentar el ritmo de dibujo en reposo por una estela o un efecto que no se está ejecutando.
- **Gestos comprados.** Dispararlos solo con el evento y el estado emocional adecuados. Ensayar una separación de 45 s por mascota en uso normal y permitir repetición directa en el probador. Mantener la personalidad al cambiar de Inicio a escritorio. Evitar el doble saludo al alternar superficies.

### 9.4 Hogar y juguetes

Cada juguete necesita vista de tienda, miniatura del inventario, dibujo en habitación, punto de contacto y estados de reposo, aproximación, contacto, respuesta y retirada. En J01, por ejemplo, la bellota espera vertical. Al tocarla se calcula un punto libre al lado accesible. La mascota se aproxima en su locomoción normal. El apoyo de nariz, pata o cola marca el inicio del balanceo. Si se cancela antes del contacto, la bellota permanece vertical. Si se cancela después, termina de asentarse suavemente.

La interacción no debe atravesar la cama ni superponerse al mueble de especie. Si los dos lados están bloqueados, permitir ver la reacción del objeto al toque sin desplazar a la mascota y sugerir recolocarlo para el juego conjunto. Con las 15 posiciones ocupadas, permitir guardar sin colocar y ofrecer elegir un reemplazo sin borrarlo. No mover muebles automáticamente.

Usar una capacidad explícita por producto para la visita, la colocación, el juego decorativo y la compatibilidad con cuidados. La candidata ya separa el tipo visual de los usos mediante `DecorationUse` y permite [intercambiar un objeto con la sala llena](VALIDACION-PILOTO.md#hogar-lleno-y-objetos-de-escritorio). Los juguetes de prueba aún están fuera de la tienda. Se [comprobó la exclusión de J08](VALIDACION-PILOTO.md#teatro-de-sombras-y-bellota-después-de-la-compra) en ficha, selector, escritura y restauración tras adquirirlo en el catálogo de pruebas. Para J01 y J03 se probaron [las rutas de Corgi en Inicio y la visita corta en la vista de escritorio](VALIDACION-PILOTO.md#bellota-y-peonza-con-obstáculos). Repetir con el arte final, las ventanas reales y las demás mascotas. Mantener la lista de juguetes de cuidados actuales. En una visita de escritorio, respetar el tiempo y tamaño de la ventana actual. Un toque breve inspecciona el objeto y un arrastre sigue moviendo la mascota.

Los nuevos ambientes son temas de la habitación. Mantener el ambiente actual, el objeto de escritorio, la posición de cada mueble, el favorito y los tesoros como campos independientes. Reutilizar geometría, iluminación y apoyos de cada especie. Preparar una variante ligera para equipos que no puedan mantener todas las capas.

### 9.5 Dos looks por especie

**Estado previo a 6A.** En la base de referencia, `PetLook.forPet` devolvía la primera coincidencia. En el [piloto del armario](VALIDACION-PILOTO.md#armario-y-recuperación-del-aspecto) esa consulta identifica ahora la prenda histórica. `allFor` enumera las prendas y `byProduct` resuelve el ID exacto. Se probaron la migración, la recuperación y [dos compras de Corgi](VALIDACION-PILOTO.md#dos-compras-de-la-misma-mascota) con un segundo identificador de prueba. La propiedad y la confirmación se resuelven por producto. Aún hay una sola prenda real por mascota. Falta integrar el arte de la segunda, validar su compra desde las vistas y comprobar sus atlas y la elección en todas las superficies.

| Paso | Cambio previsto | Prueba decisiva |
|---|---|---|
| 1 | Enumerar los productos de una especie y resolver el artículo elegido por ID. Separar Original del look equipado. | Cambiar el orden del catálogo no cambia la selección. |
| 2 | Convertir un valor antiguo activo en el producto original de esa especie si se posee. Mantener la propiedad al desactivar. | Tras reiniciar con A comprado, probar B y cancelar recupera A. |
| 3 | Pasar el ID por ficha, confirmación, meta de ahorro, diálogo recuperado, retrato, Inicio, escritorio, cuidados y evolución. | A y B tienen miniaturas, ropa y precios correctos aun alternando rápido. |
| 4 | Incluir producto, etapa y familia de animación en la clave de caché. Cancelar entregas de arte que ya no correspondan a la selección. | Pasar de A bebé a B adulto no enseña un fotograma de A ni duplica los atlas vivos. |
| 5 | Resolver un eventual pase por producto y vigencia. Conservar la elección permanente por separado. | Caducar B con A comprado recupera A. Comprar B durante el pase mantiene B solo si el usuario lo elige. |
| 6 | Producir y validar Corgi Panadero. Repetir con los armarios específicos de Patito y Bloop antes de asumir que el resto se comporta igual. | Los dos looks y Original sobreviven al crecimiento, cambio de superficie y restauración. |

**Proceso artístico por look.** Aceptar primero la silueta y paleta bebé/adulto. Luego locomoción, giro y reposo. Añadir cuidados, expresión y acciones especiales. Optimizar recortes y memoria con revisión visual. Integrar todas las superficies y evolución. Terminar probador, compra, armario y validación prolongada. Las gafas de Yuki se dibujan integradas en el gorro por pose. Evitar ropa pegada sobre la pantalla o recoloreado integral de los atlas para simular una prenda nueva.


## 10. Validación y condiciones de salida

### Matriz mínima por entrega

| Familia | Combinación de control | Cobertura mínima prevista |
|---|---|---:|
| Piloto | 6 artículos × 12 especies × 2 edades × 2 superficies × Original o look vigente | 576 casos visuales |
| Otros efectos de fase 2 | 18 × 12 × 2 × 2 × 2 | 1.728 casos, incluidos los tintes guardados en pausa |
| Gestos | 12 específicos × 2 edades × 2 superficies × 2 apariencias | 96 casos |
| Juguetes | 8 × 12 × 2 × 2 en Inicio y 7 × 12 × 2 × 2 en escritorio | 384 + 336 casos y pruebas negativas de J08 |
| Ambientes | 4 × 12 × 2 × 2 apariencias × mañana, tarde y noche | 576 casos en Inicio |
| Segundo look | 12 × 2 edades × 2 superficies × Original, look A y look B | 144 estados por familia de poses |

Los recuentos describen una matriz futura. Las capturas son puntos de control. Para juzgar la continuidad de movimientos se necesitan secuencias. Al añadir el segundo look, repetir el escenario de mayor carga con cada especie, ambas edades y las dos superficies. Verificar todas las parejas de casillas, cambios de lado, suelo, pared y vuelo cuando correspondan. Una prueba de tinte en pausa debe comprobar persistencia y recuperación aunque el color visible no cambie.

### Casos que bloquean la salida

| ID | Preparación y acción | Resultado exigido |
|---|---|---|
| QA01 | Instalar sobre un perfil con look, tinte, aura, flotante anterior y objetos repartidos entre mascotas | Mismas propiedades y selección. Sin coste, borrado ni sustituciones involuntarias. |
| QA02 | Probar una novedad, rotar, cancelar y abrir escritorio | No se compra, no se cambian saldo ni elección anterior. |
| QA03 | Intentar comprar R01 con saldos 0, 53, 54, 58, 59, 60 y 61 | Faltantes correctos. Un vídeo basta de 54 a 59. Con 60 el saldo final es 0 y con 61 es 1. |
| QA04 | Abrir Ganar desde artículo, volver con y sin premio, interrumpir antes y después de confirmar | Una recompensa por señal válida. Objetivo recuperado. Sin gasto automático. |
| QA05 | Doble toque, dos pantallas o cambio de saldo mientras se confirma | Una compra válida como máximo. Reconfirmar si cambia el presupuesto. |
| QA06 | Sin red, sin anuncio, pausa, cuota agotada, cambio de día y permiso de privacidad modificado | No mostrar promesas imposibles. Ninguna pérdida de saldo por un intento. |
| QA07 | Alternar look A/B, tinte, aura, reacción y estela. Cambiar etapa, reiniciar y restaurar | Misma selección por especie. Tinte vuelve al quitar la ropa. Sin herencia accidental entre mascotas. |
| QA08 | Interrumpir con arrastre, sacudida, nube, cuidado, sueño, evolución, historia y pérdida de foco | La acción del usuario se conserva. Ninguna partícula queda detenida ni se genera una segunda reacción accidental. |
| QA09 | Ocultar escritorio, revocar superposición, detener el servicio y volver | No se crean ventanas auxiliares. Sin saltos ni restos del efecto anterior. |
| QA10 | Intentar equipar antes de comprar, usar el ID de otro artículo, restaurar una copia antigua o perder un recurso | Rechazo seguro. Conservar propiedad válida y alternativa visible. Sin cobro por arte incompleto. |
| QA11 | Intentar colocar J08 en escritorio, un hogar lleno, un escenario nocturno y cambio de tema | Restricciones respetadas, muebles intactos, controles accesibles. |
| QA12 | Licencia de prueba Play con rechazo, aprobación, compra pendiente, reanudación, restauración y repetición | Verificar importe correcto por SKU y crédito único. La prueba previa del Starter Pack en 2.7.29 no cubre automáticamente el cliente nuevo. |
| QA13 | ES/EN, anchos de 320 y 360 dp, fuente grande, TalkBack y movimiento reducido | Precios íntegros, aviso de alcance comprensible, sin controles ocultos ni animación obligatoria. |
| QA14 | Comprar R01 dos veces en diferentes mascotas, cambiar a otra edad y abrir Mis extras | En la segunda mascota solo se ofrece equipar. La primera mantiene su selección. |

### Arte y rendimiento

1. **Evidencia.** Conservar una lámina por especie de los cinco momentos del efecto, una grabación de inicio a fin de cada comportamiento distinto y registro de descartes. Revisar fondos claros, oscuros y complejos. Inspeccionar manos, patas, cola, nariz, ojos, alas, hilo, orbe y oclusión de vestuario.
2. **Dispositivos.** En el OnePlus usar una copia separada, sin alterar la partida, y distinguir vista dibujada fuera de pantalla de superposición real. Añadir un dispositivo más modesto o un emulador de memoria limitada. Mantener brillo, frecuencia de refresco, versión y condiciones térmicas comparables.
3. **Medición.** Comparar la misma compilación con el efecto desactivado, activado y con combinación máxima. Medir sin grabar, en ambos órdenes. Tres sesiones comparables. Incluir frío, diez cambios de pestaña, reposo, movimiento, cuidados y cambio de especie. Registrar tiempo hasta primer contenido, p95 de fotogramas, porcentaje de fotogramas fuera de plazo, PSS total, memoria gráfica y nativa, CPU de proceso y liberación de recursos.
4. **Resistencia.** Cuatro vueltas en un mismo proceso por las 24 variantes de edad y especie, alternando Inicio y escritorio. Repetir en orden inverso. Incluir Ginger/Lumi y Patito adulto ↔ Bloop bebé. Separar una sesión de 30 minutos de reposo y otra de 30 minutos activa. Un cambio de proceso invalida la comparación de retención.
5. **Presupuestos iniciales para el piloto.** Objetivos propuestos, sujetos a la variabilidad medida en fase 0. Añadir como máximo 1 MiB de descarga comprimida para los seis efectos juntos. En el mismo escenario, buscar menos de 5 MiB adicionales de PSS estable y 3 MiB gráficos. No sumar estas dos métricas porque pueden solaparse. Limitar el aumento relativo del p95 al 10 % y el de fotogramas fuera de plazo a 2 puntos porcentuales. Investigar un crecimiento sostenido entre vueltas o más de 1 punto adicional de CPU en reposo. Repetir una medición anómala antes de descartarla.
6. **Energía.** No extrapolar autonomía a partir del porcentaje del OnePlus con la batería deteriorada o conectado al cargador. Comprobar trabajo innecesario, despertares y CPU sin movimiento. Para estimar autonomía se necesita otro dispositivo con batería estable. Para looks y fondos medir por separado bytes comprimidos, atlas decodificados y picos de cambio. La referencia de cada look será su equivalente actual, no el límite de 1 MiB del piloto.

**Salida por versión.** Cero fallos conocidos de cobro, pérdida de objetos, premios duplicados, controles bloqueados o recortes importantes. Todas las rutas críticas pasan en la candidata. Registrar por separado incidencias previas, pruebas omitidas y cobertura del lanzador. Si una familia falla, ocultar solo la venta nueva con una configuración probada y mantener las compras y su uso. Si esa familia rompe la app, ofrecer el aspecto seguro de Original y conservar el derecho de todos los artículos hasta la corrección.

## 11. Qué medir antes de fabricar más productos

La configuración actual de analítica de la versión de distribución requiere atención. [AppServices](../../../../app/src/main/java/com/pixelpals/app/core/services/AppServices.kt) usa un receptor sin registro para la analítica propia en release. Los informes agregados de Play y AdMob ayudan a medir pagos e impresiones, pero no dicen qué usuario conserva una estela. Preparar métricas autorizadas y revisar privacidad antes de interpretar el uso. Mientras tanto se puede hacer un piloto observado con participantes voluntarios y datos sintéticos.

| Pregunta | Medición propuesta | Decisión |
|---|---|---|
| ¿Se entiende la tarjeta? | Usuarios que prueban / usuarios a los que se mostró la tarjeta. Separar primera fila y desplazamiento. | Si falla, revisar nombre, imagen y gesto de muestra. |
| ¿El precio frena o falta interés? | Compradores / usuarios que probaron, separado por saldo suficiente, falta de 1–6 y falta mayor. | Si quienes pueden comprar tampoco compran, revisar el producto antes de rebajar. |
| ¿Se utiliza después de comprar? | Compradores que siguen equipados D1 y D7 / compradores con ventana completa. Separar que no vuelvan de que se lo quiten. | Si vuelve y se desequipa rápido, investigar visibilidad, coste o saturación. |
| ¿Ayuda el vídeo? | Apertura de Ganar por origen, solicitud, carga, impresión, premio, retorno y compra del artículo. | Si la carga falla, corregir disponibilidad. Si falla el retorno, corregir navegación. |
| ¿Mejora el negocio? | Ingresos de vídeos por 1.000 días de actividad y ventas netas de packs para el mismo volumen. | Comparar el total y los ingresos por separado. Evitar confundir impresión, premio y compra. |
| ¿Se resiente la experiencia? | Retención D1/D7, uso de escritorio, abandonos de tienda, sesiones con fallo, incidencias de compra y accesibilidad. | Detener la ampliación ante perjuicio técnico o una caída persistente que el equipo no pueda explicar. |

### Piloto de decisión

- **Semana de referencia.** Medir al menos siete días completos, idealmente catorce. Registrar versión, región agregada cuando proceda y si se trata de personas nuevas o veteranas. Separar saldo acumulado alto. Los datos de QA no entran en ventas.
- **Prueba de interfaz.** Con suficiente tráfico y autorización, comparar oferta habitual frente a tarjeta con demostración del movimiento. Mantener los mismos artículos, precios y cupos. Asignación estable. Medir como resultado principal compras tras prueba entre quienes podían pagar. Las personas de ambos grupos pueden descubrir el vídeo.
- **Medición.** Si existe instrumentación aprobada, contar tarjeta visible, prueba iniciada y terminada, confirmación, cancelación, cobro, equipamiento, retirada y recuperación. Dimensiones mínimas de producto, versión, edad de la mascota, superficie y tramo de saldo. No registrar nombres personalizados, cuentas, tokens de compra, posiciones del escritorio, destinatarios ni identidades publicitarias en estos eventos.
- **Umbrales de trabajo.** En pruebas de comprensión, buscar que al menos 8 de 10 participantes puedan indicar el precio, si cubre las dos edades y cómo lograr las seis monedas. En un piloto con datos suficientes, investigar si menos del 15 % prueba una tarjeta vista, menos del 10 % de quienes probaron con saldo compra o menos del 40 % mantiene equipado D7 entre compradores que regresan. Son criterios iniciales, no tasas históricas ni pruebas estadísticas.
- **Poca audiencia.** Con pocos compradores, publicar los recuentos y no declarar ganadores por una diferencia de dos ventas. Para un experimento cuantitativo estimar antes tamaño de muestra según tasa base y efecto mínimo útil. En ausencia de volumen, usar entrevistas, repetición a siete días y pruebas de uso. No autorizar un lote grande solo por un porcentaje temprano.

## 12. Riesgos y alternativas

| Riesgo | Alerta | Acción |
|---|---|---|
| Efectos que parecen pegatinas | Pierden contacto al cambiar de dirección o escala | Corregir anclaje por especie y pose. Si sigue fallando, retirar de la tanda. |
| Premios que no aparecen | Botón ofrece seis aunque el bloque esté sin disponibilidad | Volver a consultar estado y tratar fallos sin consumir cuota. Mantener los cuidados visibles. |
| Publicidad que desplaza compras | Más impresiones, menor contribución conjunta | Revisar ubicación y propuesta de valor antes de modificar el cupo. |
| Catálogo agotado por saldos antiguos | Primer día con compras masivas y poco uso posterior | Priorizar gestos por especie, novedades espaciadas y combinaciones compartibles sin regalo adicional. |
| Demasiado trabajo artístico | Un look requiere más poses o memoria de la prevista | Reestimar después de Corgi. Reducir el siguiente lote. No vender etapas a medias. |
| Inventario incorrecto | A equivale a B, un pase reemplaza una compra o una copia desbloquea artículos | Bloquear la venta afectada y verificar la migración con copias antiguas. |
| Falta de medición | Solo se conocen impresiones y recaudación | Usar el piloto cualitativo y evitar decisiones irreversibles basadas en atribuciones supuestas. |
| Posible fatiga | Varias luces a la vez, movimiento continuo en reposo o uso frecuente de «Quitar» | Probar intensidad más baja, opción de pausa y referencias estáticas en movimiento reducido. |

## 13. Lista de entrega del primer lote

Avance de desarrollo local y pruebas en [Validación del piloto](VALIDACION-PILOTO.md). Las tareas con controles todavía sin cubrir siguen abiertas. La aprobación artística y la autorización del canal se registran aparte de la implementación.

- [x] Registrar la versión de referencia de tienda, los presupuestos medidos, los precios acordados y los seis IDs reservados.
- [ ] Aprobar las [seis fichas visuales](VALIDACION-PILOTO.md#revisión-artística-de-las-seis-fichas), los desencadenantes y las diferencias bebé/adulto en las doce mascotas.
- [x] Añadir casillas de toque y estela, migración, guardado, restauración y clasificación por superficie.
- [x] Demostrar R01 y E01 en ambos anfitriones. Comprobar giro, ocultación, vuelo y arrastre antes de fabricar el resto.
- [x] Integrar R02, E02, A01 y A02. Validar uso con look, sin look, con tintes y con efectos antiguos.
- [ ] Terminar probador, comparación, texto ES/EN, accesibilidad, compra, guardado y regreso desde Ganar.
- [ ] Probar las 576 combinaciones visuales básicas, secuencias en movimiento y casos QA01–QA14 que correspondan a la entrega. Registrar los pendientes de fases posteriores.
- [ ] Validar en un paquete de pruebas aislado y, con autorización, en el canal interno. Nunca probar clics comerciales ni cobrar con dinero real.
- [ ] Revisar evidencia, recopilar uso durante la ventana prevista y decidir por separado qué familia ampliar, corregir o aplazar.
- [x] Comprobar la [pausa y reapertura de cada familia en Android](VALIDACION-PILOTO.md#pausa-de-ventas-sin-perder-el-inventario) sin perder inventario, saldo o la referencia de vuelta desde Ganar en la copia aislada.
- [ ] Antes de distribuir, verificar en el paquete de distribución que no hay configuración de prueba, que siguen disponibles las compras anteriores y que se puede detener una familia sin perder inventario.

**Seguimiento del primer encargo.** El [informe del piloto](VALIDACION-PILOTO.md) reúne la demostración en movimiento, el coste medido, los ajustes de los seis efectos y los requisitos de validación que siguen abiertos. La incorporación al canal interno y la ampliación del catálogo siguen sujetas a las condiciones de las secciones 4, 10 y 11.
