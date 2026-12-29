# PixelPals · Validación de la tienda

**Fase 5 del [plan de rediseño](PLAN-TIENDA.md)** · Versión de desarrollo 2.7.30 (65) · Comparación con `274374ad`, la revisión local anterior al rediseño. La versión publicada queda fuera de esta comparación.

## Cambios a partir de las pruebas

- En pantallas estrechas con letra grande se perdían el precio y la diferencia por debajo del primer pantallazo. Por encima del 130 %, Extras los coloca justo después de la imagen. Un saldo de 194 permite ver «200» y «Te faltan 6» para Corgi, y «250» y «Te faltan 56» para Lumi.
- El menú de opciones recortaba «¿Cómo gano monedas?» y «Restaurar compras». Con letra grande se abre un diálogo desplazable con acciones de varias líneas. En el probador, si una etiqueta no cabe, los botones del grupo pasan a una columna y mantienen la selección.
- En español, la navegación inferior de menos de 360 dp usa «Mascotas» y conserva «Compañeros» como descripción accesible. En inglés la pestaña de mobiliario se llama «Decor» para distinguirla de «Home» en la barra inferior.
- Hogar conserva hasta 1 MiB de miniaturas en el adaptador de la vista, identificadas por mascota y objeto. Solo la tarjeta destacada recibe el fondo y el retrato. Al llegar la imagen definitiva se actualiza la tarjeta en su sitio. Así se evita que aparezcan dos controles de vista previa del mismo objeto durante la transición.

## Alcance comprobado

| Área | Cobertura |
|---|---|
| Catálogo | 12 mascotas × dos etapas × dos estados de equipamiento. Extras, probador, Ganar, Comprar y Hogar. Saldo inicial y final de 194 monedas. |
| Variantes | Extras y el probador enseñan el look ofertado aunque la mascota todavía no lo lleve. Hogar refleja la apariencia efectiva. Se contrastaron artículos propios, la aplicación de un pase y su vencimiento con la vista previa abierta. |
| Accesibilidad | 36 configuraciones para saldo y packs. Anchos de 320, 360 y 411 dp, letra al 100, 130 y 200 %, español e inglés, tema claro y oscuro. Pruebas de pantalla completas en una selección de estas configuraciones. |
| Navegación | TalkBack en el emulador Android 13 con exploración táctil habilitada. Se observó el foco en el saldo, las opciones, Hogar y la vista previa. Atrás devolvió el foco a la tarjeta del mueble. Sin evaluación auditiva de la locución. |
| Economía | Saldos de 0, 1, 194, 199, 200, 204, 2.625 y 123.456. Los cuatro packs acreditaron 100, 350, 1.000 y 2.625 monedas. Se repitió cada comprobante sintético para verificar que el segundo intento no incrementaba el saldo. Giga incluye 125 de regalo dentro de las 2.625. |
| Recuperación | Catálogo sin precios, importes largos, saldo exacto, cambio de saldo durante la confirmación, cancelación, doble toque, pago pendiente, reconciliación y regreso al artículo. También se revisaron las recompensas agotadas y en pausa. |
| Regresión | 44 pruebas instrumentadas dirigidas en el OnePlus NE2213 con Android 16, ejecutadas en bloques de 12, 12 y 20. Las pruebas JVM sumaron 800 en debug y 789 en release, sin fallos ni omisiones. |

El lote largo perdió la conexión con ADB y dejó registros incompletos. Los resultados instrumentados de la tabla proceden exclusivamente de las repeticiones terminadas. No se ejecutó toda la batería instrumentada de PixelPals.

## Rendimiento en el OnePlus

Las dos referencias principales usan instalaciones aisladas de depuración, Corgi bebé sin look equipado y 194 monedas. Se mide desde el lanzamiento de la actividad en un proceso ya iniciado hasta que se cargan el saldo, el retrato y la acción del look. Cada vuelta incluye las tres secciones, apertura y cierre del probador. La prueba desplaza el contenido 560 dp y vuelve al origen durante un segundo cuando hay recorrido disponible.

| Medida | Base | Rediseño antes del ajuste | Rediseño con ajuste e inventario limpio |
|---|---:|---:|---:|
| Mediana de tres aperturas | 767 ms | 789 ms | 826 ms |
| P95 de duración de fotograma en Extras | 19,02 ms | 21,61 ms | 22,01 ms |
| P95 en Hogar | 10,78 ms | 16,01 ms | 17,63 ms |
| Fotogramas fuera de plazo en Extras | 11/313 | 13/311 | 9/313 |
| Fotogramas fuera de plazo en Hogar | 1/318 | 3/312 | 4/313 |
| Mayor PSS muestreado al cerrar una vuelta | 145,0 MiB | 172,2 MiB | 167,9 MiB |
| PSS tras dos solicitudes de recolección de basura | 138,8 MiB | 153,3 MiB | 150,3 MiB |
| Vistas del probador aún alcanzables de cinco | 0 | 0 | 0 |

El PSS mide la memoria proporcional del proceso. Las muestras se tomaron al finalizar cada vuelta, de modo que pueden omitir picos intermedios. Comprar cabe entero en este teléfono y no permite comparar desplazamientos con la antigua sección Monedas. Monedas se incluyó en las cinco vueltas.

**Queda margen de optimización.** La última repetición limpia terminó 11,5 MiB por encima de la base y tardó 59 ms más en la mediana de apertura. En otra tanda con inventario de pruebas, el rediseño midió 769 ms y 147,5 MiB. Tres aperturas por tanda no permiten atribuir causalidad a la caché. Los cinco probadores se liberaron en cada tanda. Conviene analizar el coste de los primeros retratos y las vistas de Hogar en una compilación optimizada antes de afirmar que se ha igualado el coste anterior.

## Seguimiento de rendimiento

La [fase 5.1](OPTIMIZACION-TIENDA.md) repite la medición sobre la tienda ya rediseñada. Separa el tiempo hasta poder probar el look del tiempo hasta ver también la primera miniatura de Extras.

## Cómo repetir la validación

Las clases de prueba están en `app/src/androidTest/java/com/pixelpals/app/feature/store/`. Utilizar un dispositivo de prueba y una instalación vacía con sufijo `.debug.backupqarewards`. Algunos escenarios alteran inventario, preferencias y saldo de esa copia.

- `StoreRosterTest` requiere los argumentos de instrumentación `roster=true` y `disposablePackage=com.pixelpals.app.debug.backupqarewards`. Con `storeScreenshots=true` escribe cinco capturas por variante. `storePets` admite una lista separada por comas. Cada mascota debe comenzar sin el look comprado para observar el precio.
- `StoreScaleTest` mide las vistas de saldo y precio, comprueba los controles de los doce probadores en ambos idiomas y verifica los 32 casos de abono repetido en la copia desechable.
- `StoreJourneyBenchmarkTest` requiere Android 12 o superior. Usa la misma clase para los dos paquetes temporales. Descarta las notificaciones repetidas para un mismo instante de sincronización de pantalla. El registro recoge tiempos, fotogramas, muestras de memoria y referencias débiles.

Las pruebas usaron importes y comprobantes simulados. Las validaciones anteriores del anuncio de muestra y del receptor local de invitaciones tienen sus propios informes. No se hicieron compras ni envíos a terceros en esta fase.

## Pendiente antes de dar por validada la comprensión

El material local incluye una prueba de cinco segundos para cinco personas sin experiencia previa. Se considera superada si al menos cuatro identifican las tres cantidades y las cinco distinguen el pago con monedas del pago real. Aún no hay respuestas de participantes. La simulación de pago muestra una advertencia de desarrollo. Conviene contrastar la decisión en Google Play con una cuenta de pruebas antes de publicar.
