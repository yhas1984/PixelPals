# Recompensas en Android

El [plan de producto](PLAN-RECOMPENSAS.md) y sus simuladores son referencias de diseño. Android utiliza ganancias verificadas localmente y el catálogo de facturación de la app.

El [informe del OnePlus](personalizacion/tienda/README.md) muestra los accesos desde Inicio y Tienda, el vídeo de prueba y el regreso al artículo.

## Configuración

Debug utiliza exclusivamente el bloque de prueba oficial de Google para anuncios con recompensa. La variante de pruebas instrumentadas desactiva el flujo de consentimiento interactivo por diseño. Para probar anuncios con UMP, compilar el APK debug por separado. Los precios que presenta la facturación de depuración son ficticios.

En release, las ofertas publicitarias requieren el identificador de app de AdMob ya usado por la aplicación y la variable de entorno `PIXELPALS_ADMOB_REWARDS_ENABLED=true`. Activar solo los bloques que se vayan a utilizar. Cada uno debe pertenecer al mismo editor, ser distinto y tener exactamente este tipo y cantidad de recompensa.

| Variable de entorno | Tipo en AdMob | Cantidad | Límite |
|---|---|---:|---|
| `PIXELPALS_ADMOB_REWARD_COINS_ID` | `coins` | 6 | Hasta 5 premios al día, 30 monedas en total |
| `PIXELPALS_ADMOB_REWARD_LOOK_ID` | `look_minutes` | 30 | Una experiencia al día entre ambas opciones |
| `PIXELPALS_ADMOB_REWARD_AURORA_ID` | `aurora_minutes` | 60 | Mismo cupo que el pase |

También se pueden usar las propiedades locales `pixelpals.admob.rewardsEnabled`, `pixelpals.admob.rewardCoinsId`, `pixelpals.admob.rewardLookId` y `pixelpals.admob.rewardAuroraId`. No incluir identificadores reales en el repositorio. Los cambios de configuración requieren otra compilación. El piloto utiliza inventario de Google. Antes de configurar mediación hay que verificar el orden de los avisos de premio y cierre de cada proveedor.

Antes de distribuir una versión que ofrezca monedas por vídeo, ejecutar `./gradlew :app:checkCoinVideoRelease` en el entorno de compilación. Esta comprobación local exige la activación del programa y una unidad de monedas con el formato y el editor esperados, distinta de las otras recompensas y ajena al editor de pruebas. Si falla, la compilación ordinaria sigue permitida, pero oculta la oferta de monedas. No se imprimen los identificadores. Confirmar por separado en AdMob la existencia de la unidad y el premio de 6 `coins`. La prueba local desconoce la configuración remota, la disponibilidad de anuncios y los ingresos.

Para revisar también las compras en la misma ejecución, usar `./gradlew :app:checkMonetizationRelease --continue` en el entorno que genera el paquete de distribución. El control de Play valida que la clave pública sea una clave RSA en formato X.509. Si la clave solo figura en el perfil habitual de Gradle, cambiar `GRADLE_USER_HOME` para aislar las pruebas puede producir un aviso de clave ausente. El control de anuncios rechaza el uso del mismo bloque para banner, apertura y recompensa. Consultar la [guía de distribución](../../tools/release/README.md).

El selector de invitaciones funciona independientemente de los anuncios. Otorga 10 monedas una vez por instalación al seleccionar una aplicación de destino. La selección no acredita el envío. El acceso desde Inicio permite conservar la opción de compartir solo una postal.

## Persistencia y casos límite

El límite de monedas es diario y se comparte en la instalación entre todas las mascotas, edades, looks y pantallas. El primer premio conserva la clave de las versiones anteriores. Si ya se había cobrado antes de actualizar, quedan cuatro. La reserva de cada premio consulta los cobros dentro de la misma transacción. Los intentos fallidos no gastan cupo y la pausa entre premios sigue vigente al cruzar la medianoche.

Los accesos de Inicio y de la cabecera de la tienda abren Ganar. Solo el botón «Ver vídeo» del premio inicia la solicitud y la reproducción con un toque. Si falla la carga, pasan 20 segundos sin respuesta, se abandona la oferta o se pierde el permiso, el anuncio pendiente no se muestra más tarde. Una nueva visualización requiere otra pulsación. La recuperación de privacidad tampoco solicita un anuncio.

Room 12 añade la tabla local `reward_record`. El intento reserva el día inicial. La confirmación del SDK o del selector deja la operación pendiente y una segunda transacción acredita el saldo o activa la experiencia. Los intentos publicitarios sin confirmar se descartan al arrancar. La app recupera los premios confirmados. Una caída antes de registrar la señal, borrar datos, reinstalar o adelantar el reloj son límites de la verificación local. Los pases no crean productos adquiridos. El anuncio de apertura y el banner se separan de las ofertas voluntarias.

La pausa es de 10 minutos entre premios publicitarios. Un pase concreto puede repetirse tras siete días completos. El Pack Giga conserva el SKU y el precio de Play y concede 2.625 monedas por unidad al procesar una compra nueva. Los recibos ya procesados no vuelven a abonarse.

## Pruebas

- Ejecutar las pruebas JVM de las dos variantes y las clases de migración, facturación y `feature.rewards` en Android.
- Las pruebas de interfaz y dibujo que alteran el monedero o seleccionan aspectos requieren una copia de QA con sufijo `.backupqarewards`. Probar con una instalación limpia, separada de la partida real.
- Comprobar el aviso de consentimiento, la carga, el cierre y el retorno con anuncios de prueba. Para verificar una invitación usar un receptor de QA local sin mensajes ni contactos.
- Antes de publicar, revisar las declaraciones de publicidad y privacidad de Play y el texto de los bloques de recompensa. La activación en Play y AdMob queda fuera de esta implementación.

### Cómo repetir el recorrido de anuncio de prueba

Usar solo los APK debug de la copia desechable y el bloque de muestra de Google. Para esta prueba instrumentada se puede aplicar temporalmente el siguiente script de inicialización de Gradle con `-I` al compilar juntos `:app:assembleDebug :app:assembleDebugAndroidTest`. Así la aplicación y la prueba comparten el mismo valor de `UMP_FLOW_ENABLED`. Para las pruebas sin formulario omitir la línea de `buildConfigField`.

```groovy
allprojects { project ->
    project.plugins.withId("com.android.application") {
        project.androidComponents.finalizeDsl { dsl ->
            dsl.buildTypes.debug.applicationIdSuffix = ".debug.backupqarewards"
            dsl.buildTypes.debug.buildConfigField("boolean", "UMP_FLOW_ENABLED", "true")
        }
    }
}
```

Comprobar el nombre de paquete de ambos APK antes de instalar. Con la recompensa diaria aún disponible, ejecutar esta prueba solo en la copia aislada. El formulario de privacidad, si aparece, lo decide la persona que prueba la app.

```sh
adb shell am instrument -w -e watchSample true \
  -e class com.pixelpals.app.feature.store.CoinSectionsTest#earnWithGoogleSample \
  com.pixelpals.app.debug.backupqarewards.test/androidx.test.runner.AndroidJUnitRunner
```

La prueba parte de un día sin premios de vídeo. Comprueba que abrir Ganar no inicia la carga, que un solo toque reproduce el anuncio de muestra y que se abonan seis monedas. Al regresar se ve el primer premio de cinco con la pausa activa. Las pruebas de `RewardLedgerTest` comprueban el límite completo con un reloj controlado, sin generar impresiones de pago. Retirar al terminar ambos paquetes temporales.
