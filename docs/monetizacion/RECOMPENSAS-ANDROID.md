# Recompensas en Android

El [plan de producto](PLAN-RECOMPENSAS.md) y sus simuladores son referencias de diseño. Android utiliza ganancias verificadas localmente y el catálogo de facturación de la app.

## Configuración

Debug utiliza exclusivamente el bloque de prueba oficial de Google para anuncios con recompensa. La variante de pruebas instrumentadas desactiva el flujo de consentimiento interactivo por diseño. Para probar anuncios con UMP, compilar el APK debug por separado. Los precios que presenta la facturación de depuración son ficticios.

En release, las ofertas publicitarias requieren el identificador de app de AdMob ya usado por la aplicación y la variable de entorno `PIXELPALS_ADMOB_REWARDS_ENABLED=true`. Activar solo los bloques que se vayan a utilizar. Cada uno debe pertenecer al mismo editor, ser distinto y tener exactamente este tipo y cantidad de recompensa.

| Variable de entorno | Tipo en AdMob | Cantidad | Límite |
|---|---|---:|---|
| `PIXELPALS_ADMOB_REWARD_COINS_ID` | `coins` | 6 | Una al día |
| `PIXELPALS_ADMOB_REWARD_LOOK_ID` | `look_minutes` | 30 | Una experiencia al día entre ambas opciones |
| `PIXELPALS_ADMOB_REWARD_AURORA_ID` | `aurora_minutes` | 60 | Mismo cupo que el pase |

También se pueden usar las propiedades locales `pixelpals.admob.rewardsEnabled`, `pixelpals.admob.rewardCoinsId`, `pixelpals.admob.rewardLookId` y `pixelpals.admob.rewardAuroraId`. No incluir identificadores reales en el repositorio. Los cambios de configuración requieren otra compilación. El piloto utiliza inventario de Google. Antes de configurar mediación hay que verificar el orden de los avisos de premio y cierre de cada proveedor.

El selector de invitaciones funciona independientemente de los anuncios. Otorga 10 monedas una vez por instalación al seleccionar una aplicación de destino. La selección no acredita el envío. El acceso desde Inicio permite conservar la opción de compartir solo una postal.

## Persistencia y casos límite

Room 12 añade la tabla local `reward_record`. El intento reserva el día inicial. La confirmación del SDK o del selector deja la operación pendiente y una segunda transacción acredita el saldo o activa la experiencia. Los intentos publicitarios sin confirmar se descartan al arrancar. La app recupera los premios confirmados. Una caída antes de registrar la señal, borrar datos, reinstalar o adelantar el reloj son límites de la verificación local. Los pases no crean productos adquiridos. El anuncio de apertura y el banner se separan de las ofertas voluntarias.

La pausa es de 10 minutos entre premios publicitarios. Un pase concreto puede repetirse tras siete días completos. El Pack Giga conserva el SKU y el precio de Play y concede 2.625 monedas por unidad al procesar una compra nueva. Los recibos ya procesados no vuelven a abonarse.

## Pruebas

- Ejecutar las pruebas JVM de las dos variantes y las clases de migración, facturación y `feature.rewards` en Android.
- Las pruebas de interfaz y dibujo que alteran el monedero o seleccionan aspectos requieren una copia de QA con sufijo `.backupqarewards`. Probar con una instalación limpia, separada de la partida real.
- Comprobar el aviso de consentimiento, la carga, el cierre y el retorno con anuncios de prueba. Para verificar una invitación usar un receptor de QA local sin mensajes ni contactos.
- Antes de publicar, revisar las declaraciones de publicidad y privacidad de Play y el texto de los bloques de recompensa. La activación en Play y AdMob queda fuera de esta implementación.
