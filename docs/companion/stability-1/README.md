# Estabilidad integral de PixelPals · Fase 1

26 de diciembre de 2026. Primera ronda de regresión sobre el árbol local de `feat/extras-12`, con base en `6b94ef5` y optimizaciones locales de gráficos y cadencia. La versión instalada es **2.7.27-debug (62)**.

## Instalación y aislamiento

En el OnePlus NE2213 con Android 16 se actualizó `com.pixelpals.app.debug` en el sitio. La fecha de primera instalación se mantuvo, el permiso de superposición seguía autorizado y el inicio en frío de MainActivity devolvió OK en 1.185 ms de TotalTime. Al finalizar se cotejó el SHA-256 del APK instalado con el resultado de `bash tools/looks12/build.sh debug`.

```text
6a25d6471c31e9b1c48f3ec68784b457368da8f65327eb05a09061f1b00b72aa
```

Las pruebas con datos sintéticos, recreación de pantallas y limpieza de tablas se ejecutaron exclusivamente en `com.pixelpals.app.backupqaall12`. Se compiló la misma fuente en un directorio separado con el sufijo y el nombre de la copia de prueba, incluyendo las dependencias completas de instrumentación. Se retiraron la copia, su APK de pruebas y el emulador desechable. Se conservó la debug habitual. No se hicieron compras en Google Play.

## Resultados

| Entorno | Resultado | Alcance |
|---|---:|---|
| JVM debug | 749 de 749 | 149 clases |
| JVM release | 738 de 738 | 147 clases |
| OnePlus con Android 16 | 214 métodos distintos aprobados | 56 clases de instrumentación |
| Emulador con Android 13 | 16 métodos distintos aprobados | 5 clases, incluidas las cuatro pruebas de nombres omitidas en el OnePlus |

Los [resultados JVM](jvm.csv) proceden de los XML de Gradle 8.13 para `:app:testDebugUnitTest` y `:app:testReleaseUnitTest`. Se ensambló también `:app:assembleDebugAndroidTest`. Los [bloques de instrumentación](runs.csv) y el [detalle por método](instrumentation.csv) incluyen reintentos, interrupciones y omisiones. Se cuentan una sola vez los pares de clase y método con código individual 0, incluyendo las dos mitades de la prueba de armario como un solo método. Los bloques con prefijo `emulator-` corresponden a Android 13. El código final -1 indica que Android completó la instrumentación. Para contar aprobados se comprobó el resultado de cada método, porque el resumen del runner incluye las omisiones.

### Cobertura de esta ronda

- Migraciones, respaldo y restauración local, persistencia de decoraciones y expediciones, transacciones, economía, crecimiento y recuerdos.
- Compra de los 12 looks con monedas, saldo insuficiente, especie incorrecta, equipamiento, evolución de bebé a adulto y posterior reapertura. Dos solicitudes simultáneas con fondos para dos compras produjeron una compra y una respuesta de propiedad previa por look. El saldo, la selección y los conjuntos persistieron al cambiar de proceso.
- Navegación, pausa, recreación de pantallas, restauración de tienda, cuidados y cinco pruebas de cierre de la nube. El emulador cubrió también bienvenida, nombres, transición a cuidados de escritorio y retirada del permiso de superposición.
- Los 34 casos del bloque histórico pasaron juntos, incluidos arrastre, identidad de Lumi bebé, memoria de infancia y aniversario, estrella de Lumi, continuidad de descanso y tamaño durante el sueño. El orden de esas 12 clases difiere del lote histórico de 21 clases.
- En las cuatro pruebas de liberación de [CompanionEnduranceTest](../../../app/src/androidTest/java/com/pixelpals/app/feature/home/CompanionEnduranceTest.kt), cada trío recorrió ocho rondas alternando edades y orden. Los 96 ciclos de carga y liberación terminaron sin referencias vivas a las vistas anteriores al finalizar cada grupo. Son vistas dibujadas sobre un lienzo de prueba.
- La [prueba acelerada](accelerated.csv) simuló 20 minutos por especie para Corgi, Ginger y Lumi. Las dos vistas completaron acciones en ambas mitades. La columna `wall_ms` mide el tiempo transcurrido. Esta simulación no permite estimar autonomía de batería.

### Incidencias y repeticiones

1. El primer bloque de economía se interrumpió después de 40 aprobados. Android indicó `OTHER KILLS BY SYSTEM`, submotivo 2002, descripción `o-kill(2)`. Estaba iniciado el caso del recuerdo de infancia de Corgi. No consta una aserción fallida en ese punto. El bloque de 53 casos pasó dos veces completo. Sigue pendiente determinar por qué el sistema terminó aquel proceso.
2. Cuatro pruebas de diálogos están restringidas al emulador y devolvieron -4 en el móvil. Las cuatro pasaron en Android 13 sin modificar esas restricciones.
3. El ejecutable del emulador terminó con señal 11 (salida 139) en dos intentos de retirada de permiso y en un primer recorrido de reapertura. Con Mesa llvmpipe y pantalla virtual de 720 × 1520 se completaron la revocación, las tres pruebas de cuidados y el recorrido. Los dos cambios simultáneos impiden atribuir el cierre a uno concreto.

## Salir al lanzador y regresar

[OnePlus](oneplus.csv) y [emulador](emulator.csv) usaron la copia temporal. Se abrió MainActivity desde el lanzador, se comprobó el foco y se midió la memoria PSS del proceso tras tres segundos. Se volvió al lanzador y se repitió la medición tras tres segundos en el OnePlus y cuatro en el emulador. En la quinta vuelta se forzó la parada de la copia de pruebas antes de abrirla. Los tiempos son WaitTime de Android.

| Entorno | Arranque inicial | Tres regresos con el mismo PID | Reinicio con PID nuevo |
|---|---:|---|---:|
| OnePlus | 839 ms | 70, 70 y 77 ms | 797 ms |
| Emulador | 797 ms | 42, 79 y 52 ms | 729 ms |

La PSS del OnePlus bajó al salir en las cinco vueltas. La cuarta lectura en segundo plano fue mayor que las tres anteriores. Cinco observaciones son insuficientes para descartar una retención progresiva. Estas aperturas confirman la actividad y el foco, sin verificar visualmente el contenido de cada pantalla.

## Repetir la prueba de armario

Usar una instalación nueva de la copia desechable con la instrumentación compilada desde [WardrobeStabilityTest](../../../app/src/androidTest/java/com/pixelpals/app/feature/store/WardrobeStabilityTest.kt). Ejecutar en el mismo dispositivo ambas fases, en orden y sin reinstalar entre ellas. La prueba comprueba que el PID sea diferente. Para la siguiente tanda con datos limpios se reinstaló solo la copia desechable.

```bash
pkg=com.pixelpals.app.backupqaall12
for phase in buy reopen; do
  adb -s "$ANDROID_SERIAL" shell am instrument -w -r \
    -e class com.pixelpals.app.feature.store.WardrobeStabilityTest \
    -e wardrobePhase "$phase" "$pkg.test/androidx.test.runner.AndroidJUnitRunner"
done
```

## Alcance pendiente

La instrumentación ha sido selectiva. Quedan la batería completa por entornos compatibles, el bloqueo y desbloqueo físico prolongado, el regreso con presión de memoria y una sesión larga con la mascota sobre el lanzador real. El OnePlus estuvo conectado por USB. Las pruebas de superposición que cambian permisos se reservaron al emulador.
