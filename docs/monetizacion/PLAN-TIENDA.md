# PixelPals · Rediseño de la tienda

**Propuesta de producto y diseño para Android** · Base anterior al rediseño 2.7.30 (65), revisión `274374ad`.

El plan original se conserva como referencia. Las cinco fases ya tienen implementación o pruebas técnicas. La prueba de comprensión con personas nuevas sigue pendiente. [Consulta los resultados y las limitaciones de la validación](VALIDACION-TIENDA.md).

Al entrar, la persona debería poder responder en cinco segundos **cuántas monedas tiene, qué puede conseguir para su mascota y cuánto cuesta**. Si le faltan monedas, debe poder ver sus opciones y volver al mismo artículo.

[Abrir la maqueta a tamaño completo](tienda-propuesta.png)

![Tres vistas propuestas. Corgi Explorador cuesta 200 monedas y el saldo es de 194. Ganar presenta las alternativas y Comprar separa los packs de pago.](tienda-propuesta.png)

Las tres vistas ilustran el mismo saldo antes de elegir una opción. Los importes en euros son ejemplos de diseño. Android mostrará el precio localizado que devuelva Google Play.

## 1. Qué cambiaría primero

| Observación en la versión actual | Decisión de diseño |
|---|---|
| En la captura de Monedas del OnePlus, el primer bloque empieza a unos 375 de 871 píxeles de alto en la copia reducida. Al bajar, desaparece el saldo. | Una fila fija con «Tienda», saldo y menú. Debajo se conservan **Extras · Monedas · Hogar** en su orden actual. |
| La cantidad del pack y el precio están en líneas distintas. El importe en euros también lleva un icono de moneda con signo de dólar. | Usar una moneda dorada con huella para la divisa del juego. En los packs, cantidad a la izquierda e importe de Play dentro del botón de compra. |
| «Ganas al menos 58 monedas/día» puede entenderse como un ingreso automático. Las condiciones ocupan espacio incluso al mirar ropa. | En Ganar, «Hasta 58 por mascota en tareas diarias». En el detalle, mostrar las cinco tareas, cuáles se completaron y qué queda por ganar. |
| Los dos filtros de Extras, los mensajes generales y «Restaurar compras» preceden a lo que se vende. En Hogar hay que abrir la ficha para consultar el precio. | Destacar la mascota, mostrar el precio en la lista, agrupar filtros y llevar la restauración al menú de la tienda y a la ayuda de compras. |
| Las recompensas, invitaciones, pases y packs compiten en una columna larga. | Dentro de Monedas, separar **Ganar** y **Comprar**. Los pases van en un bloque propio de experiencias temporales, fuera del saldo. |

**Alcance.** Conservar los precios actuales, el saldo compartido, los productos, los premios y sus límites. Mantener el desbloqueo de mascotas en Compañeros. La tienda funcionará para las doce mascotas, en bebé y adulto. El cambio afecta a la experiencia de compra dentro de la app. El escritorio y la nube de cuidados quedan libres de ofertas.

## 2. Jerarquía visual y lenguaje

- **Siempre visible.** Título corto, saldo y pestaña activa. Al tocar el saldo se abre Monedas. Al entrar desde un producto se mantiene la referencia al artículo. El menú «Más opciones» reúne ayuda y «Restaurar compras».
- **En la lista.** Ilustración real, nombre, coste o estado y una acción. Usar «Probar look», «Ver en casa», «Equipar», «Quitar» o «Conseguir monedas» según la situación. Una misma acción por artículo, aunque toda la fila sea pulsable.
- **Al decidir.** Enseñar el cambio visual, dónde se aplica, si sirve para las dos etapas, las incompatibilidades y el saldo tras la compra. Reservar las reglas largas para el detalle, con las limitaciones importantes junto a la acción correspondiente.
- **Después de actuar.** Actualizar el saldo una sola vez al confirmar la operación y explicar el resultado junto al artículo. Ejemplos «Has ganado 6 monedas · Saldo 200» y «Ya es tuyo · Equipar». Si falla el equipamiento, conservar la propiedad y ofrecer «Volver a equipar».

### Monedas, dinero y tiempo

| Significado | Presentación propuesta | Regla |
|---|---|---|
| Saldo compartido | Huella dorada · **194** | TalkBack leerá «194 monedas disponibles. Abrir Monedas». Si está cargando, usar un indicador en lugar de un cero provisional. |
| Precio del look | Huella dorada · **200** | Mantener el precio completo aunque falten monedas. Debajo, «Te faltan 6». |
| Recompensa | **+6 monedas** · Anuncio opcional | Usar el signo más para ganancias. Tras el abono, cambiar a «Recibidas hoy». |
| Compra de un pack | Huella dorada · **350** y botón **Comprar por 3,59 €** | El importe del botón procede de Play. Ninguna huella ni signo monetario añadido manualmente sobre el precio real. |
| Pase en uso | Reloj · **Quedan 18 min** | Identificarlo como temporal. Mantener separado de «En tu armario» y «Equipado». |
| Artículo propio | **En tu armario** o **En uso** | Sustituir el precio por el estado. Evitar cualquier segunda compra. |

**Dirección artística.** Conservar el fondo crema y el verde de PixelPals. Reservar el dorado para las monedas, el verde intenso para la acción principal y el lila suave para la selección o el probador. El protagonismo lo tiene la mascota con su arte actual. Usar márgenes de 16 dp, separaciones de 8–12 dp, títulos de 22–24 sp, nombres y cantidades de 17–20 sp y detalle de 14–16 sp. Evitar tarjetas dentro de tarjetas y bloques de texto centrados.

**Adaptación.** Controles de al menos 48 dp, contraste mínimo propuesto de 4,5 a 1 en texto normal y significado legible sin color. Cantidades enteras con agrupación local, singular y plural, sin abreviaturas como «2,6k». Con fuente grande o precios largos, pasar el botón a la segunda línea. Permitir que los nombres crezcan sin ocultar el precio. Mantener accesibles las acciones con barras del sistema, navegación inferior y banner cuando corresponda.

## 3. Recorrido de referencia

1. En **Extras**, se ve a Corgi Explorador, su precio de **200** y el saldo de **194**. «Probar look» abre la vista previa gratuita. Se puede comparar bebé y adulto sin cambiar la etapa real.
2. El probador indica **«Te faltan 6 monedas»**. Al pulsar «Conseguir monedas» se abre **Monedas → Ganar** con el objetivo y «Volver al probador». Si el acceso directo actual de +6 está disponible en el probador, conservarlo como opción secundaria.
3. La persona elige entre tareas, recompensa disponible, invitación o packs. Si completa el anuncio de +6, el saldo confirmado sube a **200**. Si elige la invitación válida de +10, sube a **204**. Al cancelar, conserva las **194**.
4. «Volver al probador» recupera producto, etapa y vista previa. Con 200, la confirmación dice **«Corgi Explorador cuesta 200 monedas. Te quedarán 0»**. Con 204, indica que quedarán 4. Solo «Confirmar compra» descuenta el coste.
5. Si el saldo cambia mientras se confirma, recalcular y pedir confirmación de nuevo. Si se cambia de mascota, retirar el objetivo que ya no corresponda. Aplicar el mismo retorno a cosméticos y decoración, conservando filtro y posición.

El probador ya conserva el look y la etapa y calcula el saldo posterior. La renovación aprovechará esas funciones. La navegación Atrás cerrará primero el detalle abierto, después volverá al producto de origen y finalmente al catálogo, evitando ciclos entre el probador y Monedas.

## 4. Fases de implementación

### Fase 1 · Cabecera, saldo y claridad de precios

**Prioridad máxima.** Es el primer cambio que llevaría a una versión de prueba. Se puede evaluar de forma independiente.

- Sustituir el bloque superior por una barra fija de 56 dp más 48 dp de pestañas a escala normal. Desplazar el contenido de cada sección, incluidos sus filtros. Reservar la explicación de los cuidados para Monedas y la ayuda.
- Crear una presentación común para saldo, coste, premio y cantidad de pack. Dibujar la huella como recurso vectorial propio de la moneda. Retirar el icono del precio de Play. Conservar «Restaurar compras» a dos toques desde cualquier pestaña.
- Revisar los mensajes equivalentes en Inicio y Tienda en español e inglés. Al tocar el saldo dentro de Monedas, conservar la vista actual y volver al comienzo, sin apilar pantallas.

**Cierre.** En el OnePlus con letra normal, el contenido de la sección empieza dentro del primer 20 % del alto útil. Al desplazarse hasta el final se siguen viendo el saldo y la sección activa. En el lector de pantalla se distingue «200 monedas» de «3,59 euros».

### Fase 2 · Escaparate de Extras y Hogar

- **Extras.** Abrir con el look de la mascota seleccionada si encaja con el filtro. Usar su retrato actual y reservar la animación para el probador. Mantener «Todo», «Mis extras» y «Me alcanza» a la vista. Reunir looks, tintes, auras y efectos flotantes en un filtro de tipo. Si una búsqueda queda vacía, ofrecer «Quitar filtros».
- **Compatibilidad.** Avisar antes de gastar si un tinte o efecto flotante quedará en pausa con el look. Las auras pueden convivir con él. Comprobar la apariencia efectiva durante un pase, además del estado de propiedad. Una vista previa local es gratuita. El pase permite llevar el look fuera del probador durante un tiempo limitado.
- **Hogar.** Mostrar el objeto en el ambiente de la mascota, el precio y «Ver en casa». Agrupar por función, por ejemplo camas, juguetes, comederos, plantas, expositores y luces. Distinguir «Incluido», «En uso», «Ya lo tienes» y los desbloqueos con requisitos. Una pieza con requisito y precio cero debe explicar cómo se consigue.

**Cierre.** El usuario puede comparar costes sin abrir cada ficha. La selección de la vista previa nunca modifica la etapa, el inventario o la habitación antes de confirmar. Los nombres largos de los doce looks quedan completos.

### Fase 3 · Ganar y comprar monedas

**Ganar** será la vista de entrada al tocar el saldo desde Extras u Hogar o al llegar por falta de monedas. **Comprar** estará al lado, a un toque. Abrir directamente los packs cuando el usuario elija expresamente comprarlos. Mostrar el objetivo en ambas vistas solo si se viene de un artículo.

| Bloque | Información y comportamiento |
|---|---|
| Tareas diarias | Visita +8, comida +14, juego +14, aseo +12 y descanso +10. Calcular el progreso con tareas confirmadas para la mascota seleccionada. Ejemplo tras visita y comida, «22 de 58 · Quedan 36». El saldo total sigue siendo común. |
| Monedas por anuncio | +6 una vez al día. «Preparar anuncio» pasa a «Ver anuncio · +6» cuando esté listo. Respetar consentimiento, disponibilidad y pausa de 10 minutos entre premios publicitarios. Si la opción no está habilitada, las tareas y la invitación siguen accesibles. |
| Invitación | +10 una vez por instalación. Vista previa y explicación antes del selector. El premio se acredita al elegir una aplicación de destino. La app desconoce si se envió el mensaje. Si ya se cobró, mostrar «Compartir de nuevo» sin prometer otro premio. |
| Pases | Un premio diario compartido entre look de 30 minutos y Aurora de 60 minutos. Explicar antes del anuncio que el tiempo sigue fuera de la app y que el mismo look se puede repetir tras siete días. Mostrar el tiempo restante mientras esté activo. |
| Packs | Cuatro filas de 100, 350, 1.000 y 2.625 monedas. En Giga, «2.500 + 125 de regalo (5 %)» dentro de la misma fila. Eliminar «Mejor valor» si no se ha comparado el precio local por moneda. Mostrar el aviso de consumibles antes de pagar. |

**Cierre.** Desde Extras u Hogar se llega al resumen de tareas en un toque sobre el saldo y a los packs en dos toques. Ninguna navegación inicia anuncios o pagos. Si Play no devuelve un precio, ofrecer «No disponible» y reintentar la consulta sin mostrar precios de ejemplo.

### Fase 4 · Confirmación, regreso y recuperación

- Ampliar el objetivo actual del probador con el tipo de artículo y su identificador, mascota, etapa de previsualización, pestaña, filtros y posición. Conservarlo al girar, al volver de Google Play o del selector de Android y al recrear la pantalla. Revalidar precio, propiedad y saldo antes de gastar.
- Mantener una sola operación de pago o recompensa activa. Si un pago está pendiente, indicarlo junto al pack y esperar la confirmación. Si una recompensa confirmada se está guardando, mostrar «Guardando recompensa». Evitar abonos optimistas y reintentos que dupliquen una operación.
- Al cancelar o perder la conexión, conservar la selección y ofrecer la salida apropiada. Conservar el mensaje hasta que pueda leerse. Anunciar la actualización del saldo una vez y devolver el foco al control de origen. Respetar movimiento reducido.

**Cierre.** Repetir el recorrido de Corgi con saldo insuficiente, exacto y sobrante. Probar también un aura y un objeto del hogar, doble toque, cancelación y recreación durante el pago. Cada operación válida genera un único cambio de saldo.

### Fase 5 · Validación antes de integrar

| Prueba propuesta | Criterio de aceptación |
|---|---|
| Comprensión con cinco personas nuevas | Tras cinco segundos en Extras, al menos cuatro identifican saldo, coste y cantidad que falta. Las cinco distinguen un gasto en monedas de un pago real antes de confirmar. Es una prueba cualitativa inicial. |
| OnePlus y emulador | Comparar capturas antes y después en Extras, Ganar, Comprar, Hogar y probador. Recorrer las 12 mascotas en bebé y adulto, con y sin look, para cubrir 48 combinaciones. Incluir pases activos y artículos propios. |
| Tamaño y accesibilidad | Probar anchos de 320, 360 y 411 dp, letra al 100 %, 130 % y 200 %, tema claro y oscuro, español e inglés, TalkBack y navegación Atrás. Sin recortes, controles inaccesibles ni información dependiente solo del color. |
| Economía | Probar saldos de 0, 1, 194, 199, 200, 204, 2.625 y 123.456. Verificar los cuatro packs, precios largos, ausencia de catálogo, pausa, premios agotados, pase vencido y el abono único de 2.625 en Giga. |
| Rendimiento | Comparar tiempos de apertura, fluidez durante el desplazamiento y memoria tras cinco vueltas por las tres secciones en el mismo dispositivo. Reutilizar miniaturas, cargar solo las visibles y comprobar que el probador libera sus recursos al cerrarse. |

Usar una copia de pruebas aislada, anuncios de prueba, un receptor local para compartir y facturación de prueba. Comparar los mismos recorridos con la versión base. Registrar capturas y resultados antes de considerar terminada cada fase.

## 5. Puntos de partida en el proyecto

| Área | Archivos de referencia |
|---|---|
| Cabecera desplazable, saldo, restauración y pestañas | [activity_store.xml, líneas 24–109](../../app/src/main/res/layout/activity_store.xml#L24) · [StoreFragment.kt](../../app/src/main/java/com/pixelpals/app/feature/store/StoreFragment.kt) · [RootNavigation.kt, línea 19](../../app/src/main/java/com/pixelpals/app/navigation/RootNavigation.kt#L19) |
| Precio real y cantidad del pack | [item_coin_pack.xml, líneas 52–56](../../app/src/main/res/layout/item_coin_pack.xml#L52) · [CoinPackAdapter.kt](../../app/src/main/java/com/pixelpals/app/feature/store/CoinPackAdapter.kt) |
| Texto de ganancias y cálculo | [strings.xml, línea 249](../../app/src/main/res/values-es/strings.xml#L249) · [strings_sprint.xml, líneas 21–23](../../app/src/main/res/values-es/strings_sprint.xml#L21) · [EconomyTransparency.kt, línea 23](../../app/src/main/java/com/pixelpals/app/core/economy/EconomyTransparency.kt#L23) |
| Catálogo, propiedad, filtros y probador | [ExtraFilters.kt](../../app/src/main/java/com/pixelpals/app/feature/store/ExtraFilters.kt) · [StoreUiState.kt, línea 549](../../app/src/main/java/com/pixelpals/app/feature/store/StoreUiState.kt#L549) · [LookFittingRoom.kt](../../app/src/main/java/com/pixelpals/app/feature/store/LookFittingRoom.kt) |
| Decoración y requisitos | [DecorationsTabFragment.kt, líneas 45–56](../../app/src/main/java/com/pixelpals/app/feature/home/DecorationsTabFragment.kt#L45) · [HomeModels.kt, línea 31](../../app/src/main/java/com/pixelpals/app/feature/home/HomeModels.kt#L31) |
| Ofertas, límites y retorno | [RewardPanel.kt](../../app/src/main/java/com/pixelpals/app/feature/store/RewardPanel.kt) · [StoreFragment.kt, línea 220](../../app/src/main/java/com/pixelpals/app/feature/store/StoreFragment.kt#L220) · [Reglas de recompensas en Android](RECOMPENSAS-ANDROID.md) |

Se puede conservar la navegación, las vistas Android, el estado observable, el probador y los repositorios existentes. La primera entrega se limita a la fase 1 para comprobar el beneficio de ganar espacio y distinguir ambas monedas antes de reorganizar el catálogo.
