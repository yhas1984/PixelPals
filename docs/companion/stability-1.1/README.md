# Fase 1.1 · Resistencia y recuperación de PixelPals

26 de diciembre de 2026. Árbol local de `feat/extras-12`, base `6b94ef5` con cambios locales. Se probó 2.7.27-debug (62) en el OnePlus NE2213 con Android 16 y en un emulador Android 13. El teléfono estuvo conectado por USB.

## Qué cambia

Antes, al abrir MainActivity sin servicio activo, la reconciliación borraba la activación del escritorio incluso tras una muerte por falta de memoria. Ahora [DesktopRecovery](../../../app/src/main/java/com/pixelpals/app/DesktopRecovery.kt) comprueba el motivo de la última salida de Android al crear [MainActivity](../../../app/src/main/java/com/pixelpals/app/MainActivity.kt).

- Solo se intenta recuperar en Android 11 o superior si el motivo es `REASON_LOW_MEMORY`, la mascota sigue seleccionada y activada, el permiso está vigente y el PID coincide con el de la ventana previamente adjuntada. La salida debe ser posterior o igual a la activación y pertenecer al arranque actual.
- [SelectedPetStore](../../../app/src/main/java/com/pixelpals/app/data/prefs/SelectedPetStore.kt) elimina el identificador de sesión al desactivar, cambiar de mascota o iniciar una activación. [PetService](../../../app/src/main/java/com/pixelpals/app/PetService.kt) confirma la sesión al adjuntar la ventana. Ocultar manualmente cancela esa recuperación. Mostrar permite volver a registrarla.
- Si falta el historial, el motivo es ambiguo o se revoca el permiso, se mantiene la reconciliación conservadora. Si Android rechaza elevar el servicio a primer plano por seguridad o estado, se desactiva y se detiene. No hay un bucle de reinicios ni un arranque automático al encender el teléfono. La recuperación se intenta al volver a abrir PixelPals.
- [PixelPalsApplication](../../../app/src/main/java/com/pixelpals/app/PixelPalsApplication.kt) también vacía las cachés gráficas prescindibles ante avisos de memoria baja en ejecución y el aviso heredado de memoria baja. Los actores activos conservan sus recursos.

## Resultados

| Entorno | Resultado | Evidencia |
|---|---:|---|
| JVM debug | 751 de 751 | [150 clases](jvm.csv) |
| JVM release | 740 de 740 | [148 clases](jvm.csv) |
| OnePlus | 37 métodos distintos aprobados en la nueva compilación | [Ejecuciones](instrumentation.csv) |
| Android 13 | 13 métodos distintos aprobados en la nueva compilación | [Ejecuciones](instrumentation.csv) |

Se cuentan los pares de clase y método con resultado individual 0 en cada dispositivo. El CSV conserva las repeticiones y los 11 controles previos a la actualización, marcados como `baseline`. El primer intento del ciclo de pantalla devolvió -2 antes de empezar porque la prueba no reconoció el lanzador del emulador. Se cambió la detección para consultar la actividad HOME de Android y el ciclo pasó. La instrumentación fue dirigida.

### Presión de memoria en Inicio y escritorio real

Se compraron los doce conjuntos con monedas de prueba. En cada visita se verificaron mascota y etapa, se enviaron directamente al objeto Application los avisos RUNNING_LOW, RUNNING_CRITICAL y onLowMemory y se esperaron al menos dos dibujos de la jerarquía tras la secuencia. En el escritorio se envió también UI_HIDDEN. Se comprobó que la caché de BaseBehavior quedase vacía al recibir RUNNING_LOW. El dibujo del escritorio sucedió con una ventana real sobre el lanzador.

La [primera pasada](initial.csv) cubrió 24 combinaciones. Se amplió la prueba con un [recorrido de ida y vuelta](recovery.csv) en un solo proceso, PID 13985. Las 48 visitas incluyeron las dos superficies, con 96 comprobaciones de dibujo. Al final de cada vuelta se solicitó recolección de basura para comprobar mediante referencias débiles si las vistas retiradas seguían vivas.

| Vuelta | PSS máxima muestreada en Inicio | PSS máxima muestreada en escritorio | PSS tras liberar | Heap nativo tras liberar | Vistas retenidas |
|---|---:|---:|---:|---:|---:|
| Directa | 174,9 MiB | 156,6 MiB | 144,3 MiB | 32,9 MiB | 0 |
| Inversa | 169,7 MiB | 157,7 MiB | 141,6 MiB | 29,5 MiB | 0 |

Los [controles de liberación](released.csv) corresponden al proceso entero. Las muestras puntuales no miden el pico absoluto ni descartan fugas a lo largo de días. La comprobación de dibujos tampoco certifica el acabado visual de cada fotograma. En una nueva ejecución se verificaron saldo, doce prendas compradas y equipadas, etapas y mascota seleccionada.

### Recuperación y paradas

- En el OnePlus, Ginger Coquette quedó adjuntada en un proceso. En el segundo se conservó el PID anterior, la selección, el permiso y la ventana del servicio real al recuperarse. Se inyectó en la prueba el motivo de falta de memoria y se usó como hora de salida la última marca de la sesión anterior. Se comprobó una sola ventana, ocultación, reaparición y limpieza al detener. No se provocó una muerte real por agotamiento de RAM.
- En una prueba independiente, el proceso 21199 terminó con la selección de Ginger. Tras la parada explícita, MainActivity abrió con PID 21402 en 831 ms y el escritorio quedó desactivado. Se enviaron avisos de memoria por ADB y se pidió `am kill` en segundo plano. Android informó `USER REQUESTED / KILL BACKGROUND`. La siguiente apertura en frío tardó 835 ms con PID 21539, la misma selección y cero servicios de mascota. Son tiempos WaitTime de la copia temporal.
- En el emulador, retirar el permiso con el servicio activo lo detuvo. Retirarlo entre dos procesos impidió la recuperación incluso con un motivo simulado de poca memoria.
- En el [ciclo de pantalla de Android 13](emulator-screen.csv), la ventana se ocultó y la animación se detuvo durante aproximadamente 30 segundos. Volvió a dibujar con la misma instancia y PID. El emulador no tenía bloqueo seguro. Queda pendiente el ciclo con desbloqueo físico del OnePlus. No se cambiaron sus credenciales ni se apagó su pantalla.

## Reproducción y alcance

Se compilaron las dos variantes de pruebas JVM y los APK debug y androidTest con Gradle 8.13. Para instrumentación se usó la copia desechable `com.pixelpals.app.backupqaall12`, con su propio almacenamiento, permiso de superposición y datos de prueba. Utilizar solo esa copia y dejar el lanzador libre. La [prueba de armario de fase 1](../stability-1/README.md) en modo `buy` prepara el catálogo en una instalación limpia.

Ejecutar [DesktopResilienceTest](../../../app/src/androidTest/java/com/pixelpals/app/DesktopResilienceTest.kt) con `-e resilience yes`, un método de cada vez mediante AndroidJUnitRunner. Ejecutar `recordLiveSession` antes de `recoverOnceAndRespectManualHide`, y `bothSurfacesKeepDrawingAfterTrim` antes de `wardrobeAfterRelaunch`. Para probar el permiso retirado, repetir `recordLiveSession`, revocar la superposición en el emulador y ejecutar `revokedPermissionPreventsRestore` con `-e revoked yes`. La prueba `screenOffAndBack` requiere `-e screenCycle external` y un ciclo externo de apagado y encendido. Las [pruebas de decisión](../../../app/src/test/java/com/pixelpals/app/DesktopRecoveryTest.kt) cubren también motivos ambiguos, PID ajeno y tiempos incoherentes.

Se retiraron la copia temporal, su instrumentación y el emulador. La debug habitual del OnePlus mantuvo el permiso y el SHA-256 previo a la fase 1.1. La nueva compilación debug está disponible localmente. No se actualizó la instalación habitual durante esta fase.

| APK | SHA-256 |
|---|---|
| Debug habitual del OnePlus | `6a25d6471c31e9b1c48f3ec68784b457368da8f65327eb05a09061f1b00b72aa` |
| Copia de pruebas de fase 1.1 | `69f0f0ff83b336009429efc926aac73153d467b924b9b0dce461fb4b8d34e2d4` |
| Debug local de fase 1.1 | `90b90208cb635ab6b6296c31c79f970b1ac692832aed598aaaa956ec08a0f171` |
