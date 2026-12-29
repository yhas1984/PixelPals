# PixelPals · Recompensas por publicidad y por compartir con amigos

**Propuesta para Android, basada en la versión 2.7.29 (64), revisión `5dca58d`.** Esta propuesta conserva los cálculos iniciales. La implementación actual y la configuración de los anuncios se documentan en [Recompensas en Android](RECOMPENSAS-ANDROID.md). La maqueta funciona en el navegador con los retratos del proyecto. No usa AdMob, Google Play Billing ni datos de la partida.

[Probar las doce mascotas](recompensas.html) · [Calcular ingresos y ritmo de desbloqueo](calculadora.html)

> **Catálogo vigente.** El [inventario de la tienda](personalizacion/README.md) y la calculadora excluyen los 12 flotantes retirados. Los 51 productos disponibles por monedas suman 8.070. Las tablas de esta propuesta histórica incluyen 1.040 monedas de esos productos retirados.

## 1. Qué verá la persona que juega

En **Tienda → Monedas**, colocar una sección estable de **Recompensas**. Al abrir la tienda la persona puede ver cuánto le falta para un objetivo que ha elegido y cómo conseguirlo. La misma oferta de monedas aparece en el probador cuando una sola recompensa basta para alcanzar el precio. Nadie tiene que salir del probador para cobrarla.

> **Lumi Guardián Astral**  
> Tienes 244 de 250 monedas. Te faltan 6.  
> **Ver anuncio · +6 monedas**  
> Cómo conseguir monedas

Una vez confirmada la recompensa, el saldo pasa a 250. El probador conserva la etapa, el look y la vista previa. El botón permite comprar por 250 y pide la confirmación habitual. Si faltaban dos monedas, se entregan igualmente seis y las cuatro sobrantes permanecen en el monedero.

La tienda recuerda como máximo un objetivo local, elegido expresamente mediante «Guardar como meta». La meta es opcional, se sustituye o borra manualmente y se retira al adquirir el producto. Mostrar su progreso al volver a Monedas. La versión inicial puede usar solo el producto abierto en el probador. En Inicio, el acceso existente al saldo puede llevar a Monedas, sin abrir anuncios. El escritorio, la nube de cuidados, los avisos del sistema y la bienvenida quedan libres de estas ofertas.

## 2. Reglas de recompensa

| Opción | Qué se recibe al completar un anuncio | Límite por instalación |
|---|---|---|
| Monedas extra | 6 monedas en el saldo compartido | Una vez por día local |
| Pase de look | 30 minutos de uso en Inicio y escritorio para una mascota propia y un look aún sin comprar | Una experiencia al día y siete días completos antes de repetir ese look |
| Aurora | 60 minutos de ambiente especial en Inicio, con variante estática de movimiento reducido | Comparte el único cupo de experiencia con el pase |

Cada día se puede ganar **una recompensa de monedas y una experiencia** con anuncios, en cualquier orden. Hay 10 minutos de pausa después de cada premio publicitario, incluso al cambiar de día. Ambos cupos son globales para las 12 mascotas, sus dos etapas y todas las pantallas. Los cupos sin utilizar no se acumulan. No hay rachas publicitarias, sorteos, cadenas de anuncios, multiplicadores ni premios por tocar la publicidad, instalar, comprar o valorar la app.

- El probador y la comparación visual siguen gratuitos. El pase permite convivir con el look fuera del probador. Se identifica como temporal y se comprueba que el arte carga correctamente antes de ofrecerlo. No entrega la mascota asociada.
- La experiencia empieza al concederse y el tiempo sigue corriendo fuera de la app. Informarlo antes de aceptar. Mostrar el tiempo restante de forma discreta. Cambiar de mascota o crecer conserva el plazo original. Una compra durante el pase tiene prioridad sobre la caducidad. Al terminar el pase, restaurar la selección anterior si la persona no la ha cambiado. Respetar cualquier decisión posterior.
- La aurora da una opción útil incluso con todos los looks comprados. Reutiliza el sistema de ambiente de Inicio, no altera las necesidades, no requiere permisos ni otro atlas y no sustituye un artículo adquirido. Priorizar una versión visual barata y comprobar su coste en el dispositivo.
- Si el pase no está disponible, ofrecer únicamente la alternativa realizable. Al cambiar de día con una experiencia activa, esperar a que termine antes de ofrecer otra. Evitar solapamientos, prórrogas y cobros por reiniciar.
- Tras un cierre sin premio o un fallo, mantener saldo y cupo. Evitar reintentos automáticos. Un nuevo intento exige una nueva acción explícita. Si hay fallos repetidos, aplicar espera de carga y ofrecer las rutas habituales.

### Invita a un amigo · 10 monedas una sola vez

Dar **10 monedas en el monedero común** la primera vez que Android confirme que se ha elegido una aplicación de destino para compartir PixelPals. Una sola concesión por instalación para todas las mascotas y etapas. Funciona sin publicidad, incluso durante su pausa. No consume ni renueva los dos cupos diarios. No requiere que el destinatario instale, abra, valore o compre nada.

1. **Tienda → Monedas → Invita a un amigo.** Mostrar «Gana 10 monedas una sola vez al elegir una app para compartir PixelPals». La acción «Ver invitación» enseña el texto y enlace antes de abrir el selector de Android. Se puede volver atrás sin perder la oportunidad.
2. **Inicio → Compartir una postal.** Ofrecer la misma invitación como opción explícita junto a la postal actual. Mantener «Solo postal» sin añadir publicidad, enlaces ni premios. Si se adjunta una postal, mostrar el resultado real y el texto al usuario para que pueda confirmar lo que va a compartir. Usar por defecto el nombre de la especie para la invitación, sin incluir apodos personales.
3. **Probador.** Si faltan entre 7 y 10 monedas y el bono sigue disponible, mostrar la invitación. Si faltan hasta 6, priorizar la opción de anuncio cuando esté lista. Ofrecer la invitación si falta inventario, hay pausa, ya se cobró el premio publicitario o la publicidad está desactivada. En Monedas, las opciones siempre son independientes.
4. **Regreso.** Al reconocer el destino, abonar una sola vez y actualizar el saldo sin gastar nada automáticamente. Mostrar «Has ganado 10 monedas por tu primera invitación». En adelante se puede seguir compartiendo con la indicación «Bono ya recibido». No insistir, importar contactos, seleccionar destinatarios ni mandar mensajes automáticamente.

La invitación incluiría el enlace público sin códigos de seguimiento.

> ¿Te gustaría tener una mascota en el escritorio de tu móvil? Prueba PixelPals conmigo.  
> https://play.google.com/store/apps/details?id=com.pixelpals.app

**Qué se puede comprobar.** El selector de Android comunica la elección de destino y en ciertos casos puede omitir el aviso. No confirma el envío final ni la lectura por un amigo. Si se cancela dentro de la aplicación elegida, el bono ya recibido se conserva. No se presenta la selección como una recomendación enviada o una instalación conseguida. [Selector de Android y resultado de la elección](https://developer.android.com/reference/android/content/Intent#EXTRA_CHOSEN_COMPONENT_INTENT_SENDER) · [Política de Google Play contra el spam](https://support.google.com/googleplay/android-developer/answer/9899034?hl=es)

## 3. Economía y velocidad de progreso

Los valores provienen del código de la revisión indicada. Las cinco tareas diarias de una mascota suman **58** monedas (visita 8, comida 14, juego 14, aseo 12, descanso 10). Cada mascota tiene tareas propias y el monedero es común. La medicina no puntúa. Los tesoros suman 10 por hallazgo, con hitos adicionales de 25, 50, 75 y 150. Se excluyen del cálculo básico para aislar el efecto de los anuncios.

| Destino | Precios actuales | Total en monedas |
|---|---|---:|
| 7 mascotas desbloqueables | Diablillo 350, Ángel 400, Taro y Menta 450, Yuki 500, Tela 550, Lumi 600 | 3.300 |
| 12 looks para ambas etapas | Corgi y Ginger 200 cada uno, los otros diez 250 | 2.900 |
| 27 cosméticos del catálogo | Entre 40 y 100 | 1.840 |
| 17 decoraciones con precio positivo | Entre 30 y 100 | 1.070 |
| **Suma de precios** | Una unidad de cada producto con precio en monedas | **9.110** |

Los paquetes de compra real contienen 100, 350, 1.000 y 2.625 monedas. El último incluye las 125 monedas del bono del 5 % sobre 2.500. Sus precios se obtienen de Google Play. La suma de 9.110 es el coste teórico de catálogo desde cero. El gasto pendiente de cada jugador depende de sus productos adquiridos.

### Por qué seis monedas

Se fijan dos criterios de diseño. Un mes de 30 días de anuncios por sí solo debería quedar por debajo del look más económico. Una persona que complete las cinco tareas de una mascota y use la oferta debería poder conseguir el look de 250 en cuatro días.

- El primer criterio exige `30 × premio < 200`. El máximo entero es 6, incluso 31 días darían 186.
- El segundo exige `4 × (58 + premio) ≥ 250`. El mínimo entero es 5.
- Elegir **6** da un 10,34 % adicional sobre las cinco tareas de una mascota, o el 9,38 % de las 64 monedas combinadas. Con cinco mascotas se añade un 2,07 % sobre 290. Con doce se añade un 0,86 % sobre 696.
- Dos premios diarios de 10 emitirían 600 al mes. Con seis, el límite es 180. La experiencia adicional busca generar otra impresión sin incrementar el saldo.

**Efecto de la invitación.** En 30 días se pueden obtener 180 monedas de anuncios y 10 por compartir, en total **190**. En 31 días, 196. Incluso con el bono sigue sin alcanzarse el look de 200 solo con estas vías. En los siguientes periodos, una vez cobrado el bono, solo quedan las 6 diarias. Con una mascota, cinco tareas y publicidad diarias, el bono adelanta un look de 200 del cuarto al tercer día (3 × 64 + 10 = 202). El look de 250 sigue requiriendo cuatro días. Las tablas siguientes aíslan la publicidad y excluyen el bono. Las calculadoras permiten incluirlo en la columna «Todo».

| Objetivo | Solo tareas de una mascota | Tareas y 6 diarias | Solo publicidad |
|---|---:|---:|---:|
| Equivalente a 100 monedas | 2 días | 2 días | 17 días |
| Look de 200 | 4 | 4 | 34 |
| Look de 250 | 5 | 4 | 42 |
| Diablillo, 350 | 7 | 6 | 59 |
| Lumi, 600 | 11 | 10 | 100 |
| Todas las mascotas desbloqueables y los looks, 6.200 | 107 | 97 | 1.034 |

Cada fila parte de cero y redondea hacia arriba. El coste del look presupone que ya se posee la mascota. El progreso gratuito actual por sí mismo puede ser muy rápido. Una persona que completa las cinco tareas con las cinco mascotas iniciales ya genera 290 monedas cada día.

### Prueba de esfuerzo del catálogo

Simular cada día desde cero. Se empieza con cinco mascotas disponibles. Se completan las cinco tareas de hasta el número indicado, se suma el premio opcional y se compran las mascotas más económicas en cuanto alcanza el saldo. Las nuevas cuentan desde el día siguiente. No hay compras reales, tesoros ni hitos. Al comprar productos, su coste se descuenta una sola vez.

| Mascotas cuidadas al día | Días para desbloquear las 7 sin / con anuncio | Días para mascotas y looks sin / con anuncio | Días para 9.110 sin / con anuncio |
|---|---:|---:|---:|
| 1 | 57 / 52 | 107 / 97 | 158 / 143 |
| 2 | 29 / 28 | 54 / 51 | 79 / 75 |
| 5 | 12 / 12 | 22 / 21 | 32 / 31 |
| Todas las disponibles | 8 / 8 | 12 / 12 | 17 / 16 |

La última fila es una simulación intensiva, no un tiempo de juego observado. Por eso el sistema no multiplica lo ganado con cada cuidado ni duplica los tesoros de las expediciones. Antes de cambiar la economía base, estudiar cuántas mascotas se cuidan de verdad y qué proporción del catálogo queda pendiente. Mantener los precios, los cuidados y las compras previas durante el piloto.

## 4. Ingresos y criterio de negocio

La invitación no genera una impresión ni un ingreso directo. Contabilizar por separado 10 monedas por cada primer bono concedido. No atribuir nuevas descargas a la selección de una aplicación de destino. Medir el uso del bono en pruebas sin guardar qué aplicación o persona se eligió.

La [calculadora](calculadora.html) funciona sin conexión. Sus tres escenarios son ejemplos, sin datos de cuentas privadas. Introducir el promedio de usuarios activos diarios, la proporción apta, el interés diario por cada opción dentro del grupo apto, la proporción que llega a impresión y el eCPM de los anuncios con recompensa.

```text
Impresiones mensuales = usuarios diarios × 30 × aptos × (interés en monedas + interés en experiencia) × llegada a impresión
Ingreso estimado = impresiones mensuales × eCPM / 1.000
Aporte incremental = ingreso estimado − ventas netas desplazadas − pérdidas de otras unidades − costes nuevos
Monedas emitidas = impresiones de monedas × proporción de premios confirmados × 6
```

Usar proporciones decimales. Cada persona puede participar en ambos cupos. La estimación contempla una oportunidad por tipo y día, sin sumar reintentos. Para calcular con cifras reales, sumar por país y unidad cuando los eCPM difieran. Una impresión facturable y una recompensa concedida son eventos distintos. [Cómo interpreta AdMob el eCPM](https://support.google.com/admob/answer/15337570?hl=es)

En el ejemplo intermedio hay 1.000 usuarios diarios, 80 % aptos, 25 % de interés por monedas, 10 % por experiencias, 55 % de paso a impresión y 5 € de eCPM. Resultan 4.620 impresiones y **23,10 €** en 30 días. Las monedas aportan 16,50 € y las experiencias 6,60 €. Si esas ofertas desplazaran 10 € de ventas netas y 2 € de otras fuentes, quedarían 11,10 € antes de impuestos y ajustes.

Para estimar los usuarios necesarios, dividir el objetivo mensual más las pérdidas y costes previstos entre el ingreso mensual estimado por usuario activo diario. Redondear al entero superior. Con el ejemplo anterior y sin pérdidas, 10 € adicionales requieren 433 usuarios diarios. El objetivo real se decide con los datos del piloto. No hay una relación garantizada entre aumentar el premio y aumentar el eCPM.

**Regla de decisión.** Mantener el sistema solo si mejora el ingreso conjunto por jornada de usuario y preserva la capacidad de disfrutar de la app sin publicidad voluntaria. Si las impresiones son escasas, comprobar primero cuántas personas llegan a la oferta, el inventario disponible y los fallos de presentación. Si las monedas desplazan compras, comparar 5 y 6 en periodos separados, sin cambiar una oferta ya aceptada. Si el catálogo se agota, priorizar experiencias renovables.

## 5. Recorrido, mensajes y protección de la experiencia

| Situación | Respuesta de la app |
|---|---|
| Faltan 1–6 monedas | Mostrar precio, saldo, diferencia exacta y la oferta de 6 si está disponible. Conservar «Cómo conseguir monedas». |
| Faltan más de 6 | Dar acceso a Monedas con el objetivo seleccionado. Mostrar cuidados, tesoros y packs. Evitar insinuar que un anuncio cubre el precio. |
| Saldo suficiente o artículo adquirido | Mantener la acción normal de compra o equipamiento. No presentar el anuncio en su lugar. |
| Usuario pulsa «Ver anuncio · +6 monedas» | Mostrar únicamente la unidad elegida si está lista, con la tienda en primer plano y sin otra operación en curso. |
| No hay inventario o conexión | «Ahora mismo no hay anuncios disponibles. Tu cupo sigue igual». Ofrecer las rutas normales. Evitar mostrar un anuncio más tarde por sorpresa. |
| Anuncio abandonado sin premio | Conservar el saldo. Permitir volver al punto anterior y mantener el cupo. |
| Recompensa confirmada | Actualizar el saldo una sola vez. Mostrar «Has recibido 6 monedas» y la cantidad total. No comprar ni abrir el siguiente anuncio. |
| Pausa o cupo completo | Mostrar la próxima disponibilidad con texto discreto. Al terminar el día, actualizar al volver a la pantalla. |
| Publicidad desactivada o solicitud no permitida | Ocultar la oferta y descartar anuncios precargados. Mantener el resto de la tienda operativo. |
| La app ya reconoció un premio pero está pendiente de escritura | «Estamos guardando tu recompensa». Impedir otro intento sobre el mismo cupo y recuperar la operación sin exigir otro anuncio. |

Usar la apariencia actual de PixelPals, los retratos disponibles y textos ES/EN. Asegurar controles de 48 dp o más, contraste, TalkBack, movimiento reducido, navegación Atrás, restauración del foco y fuentes hasta 200 %. Presentar las tarjetas en la lista desplazable de Monedas. Distinguir las compras reales mediante el importe y la moneda de Google Play. No colocar controles junto al banner. Ocultarlo en la vista de recompensas durante el experimento y medir su impacto.

La mascota no suplica, enferma, pierde afecto ni se entristece por rechazar publicidad. Mantener libres el descanso, la comida, la medicina, la evolución, la interacción en el escritorio y los rituales. Evitar asociar la publicidad a reseñas, permisos o recuperación de la mascota.

## 6. Implementación prevista en Android

### Base que se puede reutilizar

Las rutas Kotlin parten de [la carpeta de la aplicación](../../app/src/main/java/com/pixelpals/app/).

| Componente actual | Evidencia y adaptación |
|---|---|
| [AppOpenAdController.kt](../../app/src/main/java/com/pixelpals/app/core/ads/AppOpenAdController.kt#L125) y [AppOpenLaunchGate.kt](../../app/src/main/java/com/pixelpals/app/core/ads/AppOpenLaunchGate.kt#L8) | Apertura desde el tercer arranque válido, una oportunidad por proceso y ventana de cinco segundos. Coordinar con recompensas, UMP, valoración y Google Play Billing. |
| [StoreFragment.kt](../../app/src/main/java/com/pixelpals/app/feature/store/StoreFragment.kt#L321) y [CoinsTabFragment.kt](../../app/src/main/java/com/pixelpals/app/feature/store/CoinsTabFragment.kt#L43) | Tienda con banner y lista de paquetes. Añadir tarjetas como cabecera desplazable con estado independiente de los precios de Play. |
| [LookFittingRoom.kt](../../app/src/main/java/com/pixelpals/app/feature/store/LookFittingRoom.kt#L216) y [CosmeticsTabFragment.kt](../../app/src/main/java/com/pixelpals/app/feature/store/CosmeticsTabFragment.kt#L187) | El probador calcula la diferencia y actualmente se cierra al ir a Monedas. Conservar el contexto para el retorno y ofrecer el acceso directo cuando falten hasta seis. |
| [PetLook.kt](../../app/src/main/java/com/pixelpals/app/core/visuals/PetLook.kt#L21) y [CorgiExplorer.kt](../../app/src/main/java/com/pixelpals/app/core/visuals/CorgiExplorer.kt#L26) | Productos, etapas, precios y retratos. Resolver el aspecto temporal por separado de la propiedad permanente. |
| [PixelPalsRepository.kt](../../app/src/main/java/com/pixelpals/app/data/repository/PixelPalsRepository.kt#L117) | Monedero y precios de mascotas. Revisar también las líneas 281–315, 746–761, 806–849, 1144–1163 y 1369–1432. La función genérica de sumar monedas carece de recibo de anuncio. |
| [Catálogo de cosméticos](../../app/src/main/assets/cosmetics_catalog.json), [HomeModels.kt](../../app/src/main/java/com/pixelpals/app/feature/home/HomeModels.kt#L31) y [MonetizationCatalog.kt](../../app/src/main/java/com/pixelpals/app/data/catalog/MonetizationCatalog.kt#L22) | Productos con saldo local, decoraciones y paquetes de monedas. No alterar los identificadores de facturación. |
| [AppServices.kt](../../app/src/main/java/com/pixelpals/app/core/services/AppServices.kt#L95) | El registro actual escribe en Logcat en debug y no envía eventos propios en release. Medir datos agregados con las consolas y separar cualquier nueva telemetría del piloto. |

### Entrega del bono de invitación

- Reutilizar [LivingHomeFragment.kt](../../app/src/main/java/com/pixelpals/app/feature/home/LivingHomeFragment.kt#L1309) y [PostcardExporter.kt](../../app/src/main/java/com/pixelpals/app/feature/home/PostcardExporter.kt#L15). Hoy la postal se envía al selector sin escuchar el resultado. Para invitar desde la tienda basta un mensaje de texto. En Inicio se puede adjuntar la imagen compartida mediante el proveedor de archivos existente. No cambiar el comportamiento de «Solo postal».
- Para la invitación, usar `Intent.createChooser(send, title, intentSender)` con un receptor propio no exportado, asociado a un intento válido de un solo uso. En Android 15/API 35 o posterior aceptar únicamente un [resultado de selección de componente](https://developer.android.com/reference/android/service/chooser/ChooserResult#RESULT_SELECTED_COMPONENT) con destino válido. En API 26–34 comprobar la presencia de `EXTRA_CHOSEN_COMPONENT`. Abrir la hoja, volver a la actividad, copiar, editar o recibir una respuesta vacía no concede monedas. Si falta la confirmación, permitir reintentar sin declarar un envío fallido.
- Guardar un recibo local de clave única `first_invite` sin día, mascota, etapa, canal ni versión. En la misma transacción de Room, insertar el recibo y sumar 10 únicamente si la inserción fue nueva. No reutilizar la clave diaria de anuncios. El recibo permanece tras cambiar de día, reiniciar, actualizar o importar una copia. El borrado completo de datos o la reinstalación quedan fuera de la garantía del sistema local.
- Preparar mensajes ES/EN y confirmar siempre el contenido y los destinatarios. Evitar permisos de contactos, seguimiento del enlace, registros de aplicaciones de destino y cualquier acceso al contenido de los chats. Evitar que la vuelta del selector dispare un anuncio o la invitación a valorar PixelPals.

### Entrega de una recompensa publicitaria

1. **Configuración.** En [app/build.gradle.kts](../../app/build.gradle.kts#L199) añadir una bandera independiente para recompensas y unidades diferenciadas por beneficio. Incluirlas en la activación general de anuncios. Habilitar individualmente solo las unidades configuradas. En debug usar anuncios de prueba. En release sin identificador válido, desactivar esa oferta. No escribir credenciales ni identificadores privados en el repositorio.
2. **Elegibilidad.** Una política común resuelve el día local protegido contra retroceso, cupo diario, pausa, inventario de productos, permiso de solicitud y disponibilidad de la vista. Cargar solo con la tienda visible. Renovar el estado de consentimiento con el gestor UMP existente y verificarlo antes de cargar y mostrar. Ante un cambio, invalidar la carga anterior. Conservar premios ya ganados.
3. **Presentación.** Un coordinador compartido mantiene como máximo un anuncio listo, ligado al tipo de premio y a su vigencia. Mantener en memoria únicamente lo necesario. Si una opción requiere carga, mostrar «Preparar anuncio» y pedir la acción explícita «Ver anuncio» cuando esté listo. No iniciar la reproducción por regresar a la app. Exclusión mutua con apertura, banner visible en la misma superficie, facturación, diálogos de privacidad, bienvenida y reseña. Suspender interacciones del overlay durante el anuncio y restaurar el estado previo al cerrar.
4. **Reserva.** Justo antes de presentar, registrar en Room un intento con ID aleatorio, tipo, producto si aplica, valor ofrecido, versión de oferta, día de inicio y estado. Reservar un único intento a la vez. Comprobar que la unidad y el valor coinciden con la promesa antes de habilitar el botón. Para dos experiencias de duración diferente usar unidades específicas o una configuración inequívoca. Nunca reutilizar un anuncio mostrado.
5. **Confirmación.** El evento de premio del SDK (`onUserEarnedReward`) activa la entrega. El cierre, el clic, el paso del tiempo y la impresión por sí solos no generan premio. Conservar la oferta aceptada si cambia la configuración durante la presentación. Registrar discrepancias y detener nuevas ofertas mal configuradas. Separar el ciclo de vida de la entrega del ciclo de vida de la pantalla.
6. **Registro duradero.** En [AppDatabase.kt](../../app/src/main/java/com/pixelpals/app/database/AppDatabase.kt#L26) planificar una migración aditiva desde la versión 11, revisando la versión efectiva al implementar. Guardar recibos con ID de intento único y restricción de una entrega por par `(día, cupo)`. La reserva es distinta de un recibo concedido. Guardar la señal de premio y procesar en una transacción la inserción del recibo, la suma al monedero o activación temporal y el marcado como entregado. Un duplicado devuelve el resultado previo sin sumar. El cliente no elige la cantidad. Releer el saldo en la misma transacción para evitar perder un cuidado o una compra concurrente.
7. **Regreso y recuperación.** Refrescar el estado de tienda tras confirmar la escritura. Si se rota o se destruye la pantalla, continuar el abono en el ámbito de aplicación. Reprocesar señales duraderas pendientes al reiniciar. Un intento abandonado antes de la señal nunca se paga por deducción. En el piloto usar solo inventario de Google. Antes de añadir mediación, cubrir señales tardías, mantener la reserva hasta resolverlas y conciliar el resultado. Una caída del proceso antes de persistir la señal puede perder un premio en un sistema puramente local. No prometer recuperación absoluta.
8. **Tiempo y copias.** Imputar un premio que cruza medianoche al día reservado y aplicar la pausa desde el abono. Usar tiempo monotónico dentro de cada arranque, conservar plazos al reiniciar y evitar que el reloj atrasado renueve un cupo. Mantener recibos, pases, saldo y límites fuera de la [copia portátil](../../app/src/main/java/com/pixelpals/app/data/backup/ProgressBackupManager.kt#L36). Una importación no borra el control local. El límite es por instalación. Sin cuentas ni servidor, adelantar el reloj, reinstalar o usar otro dispositivo limita las garantías.
9. **Looks y rendimiento.** Aplicar el pase al resolver el aspecto de la mascota activa en Inicio, escritorio, cuidados y evolución, sin insertar un producto adquirido ni escribir la selección definitiva. Invalidar la caché solo del aspecto afectado en los cambios de vigencia. Invalidar también al reanudar, recargar el servicio si existe y restaurar el arte normal en un punto seguro de la animación. Si una entrega temporal queda impedida por un fallo de carga, conservar el derecho pendiente y permitir activarlo al recuperarse, sin repetir el anuncio.

### Políticas y privacidad

- El formato elegido es voluntario, con beneficio y condiciones visibles antes de cada anuncio. Mantener el valor dentro de PixelPals, sin transferencias, dinero real, azar, petición de clics ni penalización por rechazar. [Condiciones de anuncios con recompensa de AdMob](https://support.google.com/admob/answer/7313578?hl=es)
- Utilizar los callbacks de Android, unidades de prueba, vigencia de cargas y controles de privacidad documentados. [Google Mobile Ads para Android](https://developers.google.com/admob/android/rewarded) · [Consentimiento UMP](https://developers.google.com/admob/android/privacy)
- Antes de activar en release, actualizar el texto ES/EN de [privacidad](../../PRIVACY_POLICY.md#L79), la documentación de publicidad, las declaraciones de datos que correspondan y la audiencia real en Play. La ficha local declara 13+. Revisar expresamente los requisitos aplicables si se incluye público infantil o mixto. [Políticas de Familias](https://support.google.com/googleplay/android-developer/answer/9893335?hl=es)
- Considerar verificación del lado del servidor si hay pérdidas, abuso o premios de mayor valor. Vincular el identificador de operación y conciliar eventos repetidos sin un segundo abono. Requeriría un servicio adicional y revisar privacidad y costes. [Verificación de recompensas de Google](https://developers.google.com/admob/android/ssv)

## 7. Ejecución por fases

| Fase | Entrega | Criterio para avanzar |
|---|---|---|
| 0 · Referencia | Registrar actividad diaria, formatos actuales, ingresos por producto y país, precios y saldo inicial de escenarios de prueba. Definir control y periodo de observación. | Tasas, importes, fechas y moneda documentados. Separar cifras observadas de supuestos. |
| 1 · Economía local | Política de cupos y reloj, recibos Room, migración, proveedor falso, simulación de fallos y compra concurrente. | Un único abono por intento, sin pérdida del saldo anterior ni reinicio por cambiar de etapa o mascota. |
| 1.1 · Compartir con amigos | Integrar la invitación de texto y la postal opcional. Probar con receptor local de pruebas sin mensajes reales. | Solo un abono de 10 por instalación entre todos los accesos. Cancelar mantiene la oportunidad y no altera los cupos de anuncios. |
| 2 · Piloto de monedas | Una tarjeta en Monedas, acceso con diferencia de 1–6, retorno al producto, exclusión de pantallas y anuncios de prueba. | Las 24 combinaciones de etapa y mascota pueden completar, omitir o rechazar sin bloquear la tienda. |
| 3 · Prueba interna | Comprobar migración, rotación, conectividad, UMP, facturación, reseña, fluidez y superposición en el OnePlus con copia aislada. | Cero cobros simulados dobles, cero premios confirmados persistidos sin resolver y cero anuncios inesperados. |
| 4 · Medición limitada | Tras autorizar el lanzamiento, activar solo monedas. Mantener apertura y precios. Comparar tendencias de ingreso total, retención y compras con la referencia. | Demanda voluntaria y entrega estable. Ante datos insuficientes, ampliar el periodo sin afirmar que hay mejora. |
| 5 · Experiencias | Validar primero un pase de Corgi, Ginger y Lumi con caducidad, compra durante el pase y reinicio. Completar las doce mascotas y añadir la aurora como alternativa. | Las 24 variantes cambian y vuelven correctamente en ambas superficies. La propiedad permanente nunca caduca. |
| 6 · Consolidación | Comparar el ingreso incremental de las experiencias y su coste de mantenimiento. Ampliar gradualmente solo con autorización. | Mantener, ajustar o desactivar cada oferta de manera independiente. Preservar todos los premios entregados. |

### Pruebas y medición

- **Invitación.** Probar selección, cancelación, copiar, editar, resultado nulo, aplicación no disponible, doble aviso, dos accesos simultáneos, giro y proceso recreado. Verificar los dos grupos de API. Alternar etapas y mascotas, importar una copia y cambiar de fecha. Comprobar el saldo al recibir el bono y las 6 monedas publicitarias en cualquier orden. La prueba no debe enviar invitaciones a contactos reales.

- **Economía.** Ensayar diferencias de 0, 1, 5, 6, 7 y 250. Probar doble toque, señal repetida, cierre antes y después de ganar, concurrencia con compra y cuidados, medianoche, zona horaria, reinicio, restauración y falta de almacenamiento. Inyectar fallos antes y después de cada escritura.
- **Interfaz.** Probar compra cancelada, falta de conexión, ausencia de anuncios, consentimiento pendiente o cambiado, usuario sin unidades habilitadas, catálogo de pago caído, TalkBack, ES/EN, fuentes ampliadas y movimiento reducido. Verificar que cambiar de pantalla no abre publicidad pendiente.
- **Dispositivo.** Usar unidades de prueba y una copia aislada. Comparar los 12 compañeros × 2 etapas × 2 superficies, con aspecto base, pase y propiedad permanente. Incluir transición a adulto, caducidad durante cuidados o juego, teléfono bloqueado, regreso al lanzador y cambio de compañero. Comparar memoria, tiempos de dibujo y carga de atlas con el recorrido base. No realizar impresiones reales propias para validar.
- **Producto.** En debug comprobar oferta visible, elección, carga, impresión, señal de premio, entrega, abandono, fallo y regreso al objetivo. Evitar apodos, datos de salud de la mascota o identificadores publicitarios en los registros. En release, usar primero los informes agregados de Play y AdMob. Sin instrumentación adicional no se conoce la conversión exacta de cada botón.
- **Evaluación.** Comparar jornadas equivalentes con el mismo país, versión y día de semana. Calcular ingresos de todos los formatos más ventas netas, menos costes nuevos, divididos entre la suma de usuarios activos diarios. Revisar retención, ventas, cierres y errores. Con una base pequeña no sacar conclusiones de unos pocos céntimos ni dividirla entre muchas variantes. Si crece, definir muestra y duración con la variabilidad observada antes de un ensayo controlado.
- **Freno.** Interrumpir nuevas ofertas ante concesión duplicada, pérdida reproducible, compra involuntaria, problemas de consentimiento o anuncios fuera de la pantalla solicitada. Desactivar mediante banderas independientes y preparar un build de reversión. Un cambio de BuildConfig requiere distribuir otra versión. No asumir un interruptor remoto existente.

## 8. Alcance de la maqueta

El HTML simula el saldo, la compra, la pausa de diez minutos, la caducidad, los dos cupos, la repetición semanal, la falta de inventario y los retratos de ambas etapas. «Ver invitación» permite simular la elección de una app o cancelar sin enviar nada. El bono se conserva al avanzar de día y se reinicia al crear otra partida simulada o recargar el HTML. Los cuadros de simulación no son pantallas de producción. El selector de Android, las postales, el guardado y la activación del aspecto y la aurora se comprueban en la app Android. La maqueta no accede a estos servicios.
