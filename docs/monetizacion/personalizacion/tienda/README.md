# Objetos de escritorio, tienda y vídeos con premio

## Cómo encontrar las monedas

En Inicio, debajo de los botones de la mascota, y en las pestañas **Extras** y **Hogar** de la tienda aparece **Vídeo publicitario · +6 monedas** cuando se puede ofrecer el premio. El acceso abre **Monedas → Ganar**. También se llega a Ganar tocando el saldo. Cuando falta dinero para un extra o una decoración, la tienda conserva el artículo e indica si seis monedas cubrirían la diferencia.

![Inicio, Extras y Ganar con la misma cuenta de prueba](recorrido.jpg)

Estas tres vistas se capturaron en un OnePlus NE2213 con Android 16, simulando la disponibilidad del anuncio para comprobar la navegación. En Inicio se oculta el acceso durante la guía, los cuidados y la edición del hogar. La app consulta la configuración, el estado del consentimiento, el cupo, la pausa y los reintentos. La disponibilidad final del anuncio depende del proveedor.

**Preparar vídeo** solicita el anuncio. **Ver anuncio** permite reproducirlo. Entrar en la tienda o consultar el saldo no inicia un vídeo con premio. El botón de reproducción se habilita al terminar la protección contra toques dobles, para que responda a la primera pulsación. Hay un premio de seis monedas por día y diez minutos de pausa entre premios publicitarios. Se puede seguir jugando sin ver publicidad recompensada.

![Preparación, reproducción disponible y saldo de 200 tras cobrar el premio](video.jpg)

En esta segunda serie se usó el SDK con el anuncio de muestra de Google. Se eligió «Do not consent» en el formulario de la instalación temporal. En este dispositivo Google permitió solicitar el anuncio y confirmó el premio. El saldo pasó de 194 a 200 y apareció «Vídeo de hoy completado». Tras ajustar la habilitación del botón se repitió la prueba sin las esperas que añaden las capturas.

## Qué se puede equipar

- Los [tintes y las auras](../fase-1/README.md) se eligen por separado. El look mantiene sus colores y el tinte se recupera al volver a Original. El aura puede acompañar al look.
- Las doce mascotas pueden llevar al escritorio **un objeto propio** desde Inicio → Decorar o desde la ficha de un artículo adquirido en Tienda → Hogar. Hay 20 objetos compatibles entre camas, juguetes, cuencos, plantas y lámparas. Los cuatro expositores permanecen en el hogar. La ficha distingue ambos usos.
- El objeto aparece ocasionalmente junto a la mascota. Elegirlo o quitarlo no gasta monedas ni retira el artículo del inventario. La selección es independiente de la colocación en casa y del objeto favorito de cuidados. Se comprueba que la selección anterior siga vigente y que el artículo sea compatible y esté adquirido.
- La [calculadora](../../calculadora.html) cuenta los 44 productos de personalización de pago (4.770 monedas) y los siete desbloqueos (3.300). Excluye los doce flotantes retirados. Se conservan los precios y las compras anteriores.

[Ver las 18 vistas de los objetos en las nueve mascotas añadidas](objetos.png). Cada par de filas muestra bebé y adulto. De izquierda a derecha aparecen Bloop, Ángel y Patito, luego Diablillo, Moki y Yuki y finalmente Taro, Menta y Tela. La lámina se generó con la vista Android de escritorio `PetView` dibujada fuera de pantalla en el OnePlus. En esta ronda no se concedió un permiso de superposición ni se grabó el lanzador real.

## Verificación

Las 34 pruebas instrumentadas seleccionadas se ejecutaron en cuatro grupos sobre una copia aislada. El grupo de Google usó consentimiento interactivo y un bloque de prueba. Los demás usaron la variante de pruebas sin formulario.

| Grupo | Resultado | Qué se verificó |
|---|---:|---|
| [Secciones](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/CoinSectionsTest.kt), [registro de premios](../../../../app/src/androidTest/java/com/pixelpals/app/feature/rewards/RewardLedgerTest.kt) y [compras](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/StoreCheckoutTest.kt) | 22/22 | Acceso a Ganar, regreso a Extras y Hogar, precio pendiente, cancelación, cambio de saldo, recuperación de pagos simulados, premios confirmados, caducidad y concurrencia. |
| [Dibujo e interacción](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/DailyRoutineRenderingTest.kt), [selección](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/CompanionRepositoryTest.kt) y [copias](../../../../app/src/androidTest/java/com/pixelpals/app/data/backup/ProgressBackupManagerTest.kt) | 10/10 | Pruebas de objetos en las doce especies con ejemplos representativos, límites de la vista, interacción, retirada, propiedad y restauración. |
| [Probador](../../../../app/src/androidTest/java/com/pixelpals/app/feature/rewards/RewardStoreUiTest.kt) | 1/1 | Recrear la pantalla, volver a Corgi Explorador y recibir seis monedas sin comprar automáticamente. |
| [Vídeo de Google](../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/CoinSectionsTest.kt) | 1/1 | `earnWithGoogleSample` confirmó el abono, el regreso a la tienda y el consumo del cupo. |

En la prueba del ovillo rosa, la misma confirmación simulada se entregó dos veces. El saldo subió de 34 a 40 una sola vez. Tras regresar al producto, el usuario de prueba confirmó la compra de 40 y pudo elegir y retirar el ovillo del escritorio con el saldo en cero.

Compilaron los APK habituales de debug y de instrumentación. Las pruebas JVM pasaron en debug (805) y release (794), sin omisiones. Se retiraron los dos paquetes temporales y sus registros del teléfono. Se mantuvieron las instalaciones habituales. Esta validación cubre los recorridos indicados, sin compras reales, anuncios de producción ni envíos a contactos.

## Antes de distribuir

**AdMob.** Se creó la unidad recompensada «PixelPals - Monedas diarias - 6 coins» para `com.pixelpals.app` con un premio de 6 `coins`. Admite vídeo individual, con grupos de anuncios e interactivos desactivados. Se conservaron las unidades de banner y apertura. La configuración local de distribución ya incorpora la nueva unidad. En otro entorno hay que proporcionar la [configuración de AdMob](../../RECOMPENSAS-ANDROID.md) porque los identificadores se excluyen de Git. Las recompensas de look y aurora permanecen desactivadas en release. Debug conserva exclusivamente bloques de muestra.

**Play Billing.** El aviso de clave ausente correspondía al entorno de Gradle aislado de las pruebas. Se contrastó la clave pública de licencias de PixelPals en Play Console con la configurada en la compilación de distribución. Coincidieron. El verificador de PixelPals la aceptó y rechazó un recibo inválido.

**Comprobación de configuración.** Con el entorno habitual se ejecutaron `:app:checkMonetizationRelease`, la generación de configuración de ambas variantes y las 794 pruebas JVM de release. Se comprobó que la unidad activada coincidía con la de AdMob. Los usuarios de versiones anteriores no reciben estos cambios hasta que se distribuya una nueva compilación.

## Comprobación de servicios en el OnePlus

Se usaron dos instalaciones distintas en el mismo OnePlus NE2213. La versión descargada de Google Play era 2.7.29 (64). La copia temporal de 2.7.31 (66) sirvió para comprobar la unidad nueva de AdMob. La debug habitual usa facturación simulada y bloques de muestra.

### Carga de anuncios con el SDK

La app temporal usó el identificador de aplicación de PixelPals y el consentimiento de Google con «No consentir». Se desactivaron el banner y el anuncio de apertura de esa copia. Se comprobó el identificador de cada respuesta y que el adaptador devolviera un anuncio cargado.

| Solicitud | Protección | Respuesta | Se mostró el anuncio |
|---|---|---|---|
| Control de Google | Unidad de muestra | 10 `coins` | No |
| Unidad de monedas de PixelPals | Dispositivo de prueba confirmado por `AdRequest.isTestDevice` antes de solicitarla | 6 `coins` | No |

El segundo resultado coincide con el tipo y la cantidad que exige la versión de distribución. Se comprobó la carga, sin reproducir el anuncio ni otorgar saldo por esta prueba. No permite estimar la disponibilidad de inventario comercial ni los ingresos. Se retiraron los paquetes temporales del OnePlus y se regeneraron los APK debug habituales con sus unidades de muestra.

### Facturación de Google Play

Play Console mostraba una opción activa por cada uno de los cuatro packs. Se probó el Starter Pack (`coins_small`, 100 monedas) usando la instalación de Google Play. Antes de confirmar el pedido se exigió tanto el aviso de pedido de prueba sin cargo como la identificación de una tarjeta de prueba.

- La tarjeta que siempre rechaza produjo el error de rechazo esperado. Al volver a la tienda el saldo se mantuvo y el botón de compra volvió a estar disponible.
- La tarjeta que siempre aprueba completó el segundo pedido. El saldo aumentó en 100 monedas. Google Play confirmó el modo de prueba sin cargo antes de ambas operaciones.
- Después del abono, **Restaurar compras** devolvió «No hay compras que restaurar». El saldo permaneció estable y el botón quedó disponible. Es una comprobación de ausencia de duplicados en un consumible ya procesado.

Esta ronda cubrió el Starter Pack de la versión distribuida. No se compraron los demás packs. Las diferencias de la versión 2.7.31 en el tratamiento de pedidos pendientes, el regreso al artículo y la bonificación del Giga Pack requieren validación propia de esa versión en Play. No se subió ni se promovió una compilación. Se dejaron las 100 monedas de prueba en la instalación de Play y el teléfono en el lanzador.
