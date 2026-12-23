# Fase 5 · Convivencia y autonomía sin cable

23 de diciembre de 2026 · OnePlus NE2213, Android 16, API 36 · Base local `a45baa0` con los cambios de esta validación. El nombre del directorio de incidencias `internal-2.7.18` identifica el informe recibido. La compilación de desarrollo declara **2.7.17-debug (52)**.

## Diagnóstico de los cinco fallos

El [lote original](../../artifacts/internal-2.7.18/test-targeted.log) fallaba en cuatro de 97 pruebas. La ejecución aislada de la clase de memoria añadió otra firma. Antes de cambiar el código, el mismo lote pasó en una instalación limpia, con otra identidad de paquete. Para separar las causas se modificó una variable por escenario en la copia de prueba. Los ensayos demuestran condiciones suficientes para provocar los fallos. El registro original no permite reconstruir todos los valores de aquella sesión.

| Escenario | Cómo se reprodujo | Qué se cambió |
| --- | --- | --- |
| [Arrastre de Ginger](../../app/src/androidTest/java/com/pixelpals/app/feature/home/ContextRenderingTest.kt) | Al terminar el parpadeo del saludo, una elección de 0,70 inicia una siesta. El arrastre continúa pero la reacción se borra al dormir. Falló en el fotograma 57. | [Ginger](../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/GingerBehavior.kt) espera al final del saludo antes de elegir una actividad. También se comprueba la inversión de dirección en el fotograma 78 sin exigir grabar vídeo. |
| [Gesto de cariño](../../app/src/androidTest/java/com/pixelpals/app/feature/home/MemoryRenderingTest.kt) | El mismo valor hacía que Ginger se durmiese después del parpadeo corto y perdiese `SPECIAL` antes del fotograma 23. | La espera se aplica también al momento especial. Se mantienen los controles de descanso, salud y cancelación ante necesidades. |
| [Infancia de Corgi](../../app/src/androidTest/java/com/pixelpals/app/feature/home/MemoryRenderingTest.kt) | Con el registro global en bebé, el escritorio ignoraba la evolución restaurada por el ensayo y el recuerdo de juego quedaba en blanco. | Se comprueba que la etapa guardada es adulta y se pasa la etapa del hogar restaurado a la vista. En uso normal el escritorio sigue leyendo la etapa del perfil. |
| [Cansancio de Lumi bebé](../../app/src/androidTest/java/com/pixelpals/app/feature/home/SpeciesIdentityRenderingTest.kt) | Con la ventana en x = 60, dirección derecha y elección 0,75, Lumi tenía espacio para caminar antes del gesto. Empezaba a decidir a los 1,2 s y el gesto requiere 1,5 s. | [Lumi](../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/LumiBehavior.kt) espera 2,2 s al reiniciar el movimiento con energía de 29 a 49 y sin petición de sueño. Se mantiene la comprobación de ausencia de una segunda estrella. |
| [Estrella de Lumi](../../app/src/androidTest/java/com/pixelpals/app/feature/overlay/behavior/LumiDesktopStarTest.kt) | Con energía 20 el regreso no produce magia. [BondMoment.RETURN](../../app/src/main/java/com/pixelpals/app/core/motion/BondMoment.kt) sí solicita magia en condiciones adecuadas. | La prueba espera la carga del estado, verifica que Lumi descansa con energía 20 y que lanza magia con 80. Mantiene capturas sucesivas, acción accesible, arrastre y apertura explícita de cuidados. |

[PetView](../../app/src/main/java/com/pixelpals/app/PetView.kt) acepta etapa y fuente de aleatoriedad por instancia. El [soporte de reproducción](../../app/src/androidTest/java/com/pixelpals/app/feature/home/DesktopReplay.kt) permite repetir decisiones y liberar las vistas sin cambiar el registro global de etapa. En Inicio se mantiene la generación de gestos espontáneos durante el ensayo de cansancio. Fijar `reviewSeed` en ese lienzo la desactiva.

## Convivencia

El [ensayo de escritorio e Inicio](FASE-5-ESCRITORIO.md) recoge los tiempos por etapa, la espera de Corgi adulto y las comprobaciones tras reiniciar el proceso.

La [semana simulada](../../app/src/androidTest/java/com/pixelpals/app/feature/home/SharedHabitsTest.kt) ejercita la pelota de Corgi, el rincón de Ginger y las buenas noches de Lumi. Después de tres días de aprendizaje, alterna el origen de la invitación y vuelve a abrir la otra superficie. Acepta el cuarto día, ignora el quinto, cancela el sexto y acepta el séptimo. Se comprueba que el ritual no se repite al cambiar de vista, la fecha de la respuesta solo avanza al completar la acción y se contabilizan cinco días de actividad por mascota.

El [diario de convivencia](CONVIVENCIA-FASE-5.csv) queda reservado a observaciones reales. La simulación comprueba los controladores y las preferencias compartidas. Quedan por observar el reconocimiento de los gestos sin pistas, la repetición percibida y la oportunidad de los recuerdos durante siete días por mascota.

## Evidencia de regresión

- Gradle 8.13 sin conexión, Java 17 y conjuntos de fuentes comparados con el árbol de trabajo. JVM debug 618 y release 607, sin fallos, errores ni omisiones. Los conjuntos se solapan.
- Android por Wi-Fi, en un paquete de prueba independiente. El [lote inicial en limpio](../../artifacts/validacion-fase5/convivencia/beforeMixed.txt) pasó los 97 casos. El [lote final](../../artifacts/validacion-fase5/convivencia/fixedMixed.txt) pasó 98 en las mismas 21 clases y un solo proceso, incluidos seis casos de detalle, dos de iniciativa y la semana simulada. Es una selección de la batería instrumentada.
- [Infancia con etapa global de bebé](../../artifacts/validacion-fase5/convivencia/probeBefore0.txt), [energía baja](../../artifacts/validacion-fase5/convivencia/probeBefore2.txt), [siesta de Ginger](../../artifacts/validacion-fase5/convivencia/choicesBefore.txt) y [camino libre para Lumi](../../artifacts/validacion-fase5/convivencia/longWalkEdgeBefore.txt) reproducen los cinco fallos en la copia de diagnóstico. Los casos con [etapa global de bebé](../../artifacts/validacion-fase5/convivencia/probeAfter0.txt) y [energía inicial baja](../../artifacts/validacion-fase5/convivencia/probeAfter2.txt) pasaron al repetirlos. La [selección de gestos](../../artifacts/validacion-fase5/convivencia/fixedRisk.txt) pasó los tres restantes.
- Ejecuciones finales por clase en procesos independientes. [Contexto](../../artifacts/validacion-fase5/convivencia/fixedClass0.txt) 3/3, [identidad](../../artifacts/validacion-fase5/convivencia/fixedClass1.txt) 1/1, [memoria](../../artifacts/validacion-fase5/convivencia/fixedClass2.txt) 5/5 y [estrella](../../artifacts/validacion-fase5/convivencia/fixedClass3.txt) 1/1. También pasaron individualmente [infancia](../../artifacts/validacion-fase5/convivencia/fixedSingle0.txt), [aniversario y cariño](../../artifacts/validacion-fase5/convivencia/fixedSingle1.txt) y [estrella](../../artifacts/validacion-fase5/convivencia/fixedSingle2.txt).
- Retirados los dos paquetes temporales. Se actualizó PixelPals debug con la misma firma, SHA-256 de la APK `44ae8e634983958645a96ab475e590368c29d656061bb53c6293704795836234`. La instalación de producción permaneció en 2.6.9 (34).

## Primera hora sin cable · Ginger bebé en Inicio

El 23 de diciembre, de **08:10:52 a 09:10:52 CET**, se recogieron 61 muestras por Wi-Fi con el mismo proceso, la pantalla activa y la actividad principal en primer plano. Se comprobó visualmente la habitación al preparar la sesión y al terminar. Ginger estaba despierta al principio y dormida al final. No hubo interacción durante la hora. El foco de la actividad por sí solo no distingue las pestañas internas.

| Indicador | Resultado durante la hora |
| --- | --- |
| CPU acumulada de PixelPals debug | 1.736 segundos, equivalentes al 48,2 % de un núcleo en promedio |
| Memoria proporcional del proceso (PSS) | Mediana de 186,0 MiB, entre 180,6 y 190,5 MiB |
| Fotogramas tardíos de la actividad | 3.578 de 372.890, un 0,96 % |
| Temperatura de batería | Desde 27,6 hasta 25,4 °C |
| Brillo del sistema | Entre 2.412 y 3.098 en la escala del teléfono |
| Contador de carga del dispositivo | De 3.568 a 3.270 mAh, diferencia de 298 mAh. El indicador permaneció en el 81 % |

**Fiabilidad de la batería limitada.** El propietario advierte que está deteriorada. El [registro original](../../artifacts/validacion-fase5/convivencia/sesion-01-inicio-ginger.csv) contiene una subida de 204 mAh en el minuto 6 mientras Android indicaba descarga sin alimentación externa. El medidor rechaza esa serie. Su causa no se ha determinado. La [hora continua posterior](../../artifacts/validacion-fase5/convivencia/estable-01-inicio-ginger.csv) conserva las 53 muestras de los minutos 8 a 60 con el tiempo relativo ajustado al inicio de la ventana y añade ocho muestras consecutivas. Se verificaron los valores comunes, la continuidad del proceso y los intervalos reales de 59,69 a 60,54 s. Ambos archivos se solapan y cuentan como una sola sesión.

Los 298 mAh son una lectura orientativa **del teléfono completo**, con brillo variable, Wi-Fi y pantalla encendida. No permiten estimar la duración de la batería ni atribuir la descarga a PixelPals. Para comparar, repetir con brillo y condiciones equivalentes, en especial en un dispositivo con batería en buen estado. Separar el tiempo despierto del tiempo dormido de cada mascota si se comparan animaciones.

El [medidor](../../tools/companion/field_session.py) pasó sus seis pruebas. Para repetir el resumen local de esta ventana se puede ejecutar

```bash
python3 -B tools/companion/field_session.py resumen artifacts/validacion-fase5/convivencia/estable-01-inicio-ginger.csv
```

**Progreso de campo.** Una de las nueve sesiones del [protocolo](FASE-5-VALIDACION.md) está registrada, con las limitaciones anteriores. Quedan escritorio y lanzador sin mascota para Ginger, más las tres condiciones para Corgi y Lumi. Las diferencias de consumo entre superficies siguen sin determinarse. Los 21 registros humanos del diario siguen pendientes.
