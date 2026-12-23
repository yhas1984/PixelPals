# Fase 5 · Validación prolongada

**Seguimiento del 23 de diciembre.** El [informe de convivencia y autonomía](FASE-5-CONVIVENCIA.md) recoge la reproducción de las cinco incidencias, los cambios y las pruebas posteriores.

El [ensayo de CPU durante el descanso](FASE-5-CPU-REPOSO.md) compara las dos superficies antes y después de ajustar el ritmo de dibujo y la simulación del sueño.

La [validación en el lanzador real](FASE-5-ESCRITORIO.md) mide la continuidad de los recuerdos al alternar con Inicio y el ritmo de las invitaciones ignoradas en tres horarios simulados.

El [refinamiento de naturalidad](FASE-5-NATURALIDAD.md) documenta el frenado de Corgi, la variación de las invitaciones y las nuevas pausas de Lumi en ambas vistas.

[Plan de trabajo](PLAN-VIDA-PROPIA.md) · [Muestras por minuto](../../artifacts/validacion-fase5/duracion.csv) · [Recargas](../../artifacts/validacion-fase5/recargas.csv) · [Resultados de Android](../../artifacts/validacion-fase5/pruebas.txt)

**Decisión provisional.** Mantener el piloto en Corgi, Ginger y Lumi. Las rutinas siguen avanzando en los dos lienzos y las vistas se liberan después de recargarlas. Faltan la comparación de autonomía, la convivencia y la revisión de las incidencias indicadas abajo antes de ampliar el catálogo.

## Qué se probó

22 de diciembre de 2026. OnePlus NE2213, Android API 36, 1080 × 2412, USB. Rama `feat/bebes-evolucion`, base `e373db8`, 2.7.17 (52) con cambios locales de las cuatro fases. Gradle 8.13 sin conexión, Java 17 y copia de prueba con identificador independiente. La fase 5 añade pruebas, herramientas y documentación. Las fuentes de la app permanecen iguales en ambas tandas.

- APK debug de rituales ya instalada, SHA-256 `e25d2962a21db4f7e4e1ab77219b252b8204f004c1616e3b7c26d14faa59163d`.
- APK de la aplicación aislada utilizada en Android, SHA-256 `ead21caea8641b646b3195c54bf4ae04d4e6e950832c9177eb806684ba73161a`. La instrumentación se recompiló al ampliar las pruebas. Las mediciones y capturas se conservaron localmente en `artifacts/validacion-fase5/`, que Git ignora.
- JVM en debug y release, respectivamente 618 y 607 pruebas con cero fallos, errores u omisiones. Los conjuntos se solapan.
- Selección de regresión en Android con **198 pruebas superadas y dos omitidas** de 200 casos distintos, descontando repeticiones. En el móvil se omiten la prueba de pausa y reenganche de `HomeScenePauseLifecycleTest` y la de carga de cuidados de `DesktopCareTransitionTest`, ambas limitadas a emulador. Sí se ejecutaron `GingerRestContinuityTest`, `GingerCareContinuityTest`, `ScheduledSleepSpeciesSizeTest` y las tres clases de continuidad de Corgi en Inicio. Quedan fuera otras pruebas, entre ellas las de continuidad de Tela. Las pasadas de duración, recargas, descanso y persistencia se registran aparte. No se ejecutó el conjunto instrumentado completo.

### Variación y continuidad

| Ensayo | Observación |
| --- | --- |
| [Decisiones](../../app/src/test/java/com/pixelpals/app/feature/home/DailyRoutineTest.kt) | 100 salidas por mascota y etapa en cada combinación de hora y semilla (8/13, 14/54, 22/86), energía 75, entorno disponible, perfil inicial e historial de juego. En 1.800 salidas ordinarias no se repitió ninguna de las dos secuencias previas ni hubo juegos consecutivos. |
| [Historia compartida](../../app/src/test/java/com/pixelpals/app/feature/home/PlayStoryTest.kt) | Se recreó el controlador 20 veces cada 350 ms por mascota, origen y desenlace. La invitación mantuvo su identificador y plazo. El controlador anterior perdió el permiso de responder. Solo se notificó una expiración al ignorarla. |
| [Cuidados](../../app/src/test/java/com/pixelpals/app/core/care/scene/CareSceneCoordinatorTest.kt) | 20 cambios de propietario por mascota con callbacks duplicados y tardíos. En cada serie se aplicaron los diez efectos que ya habían comenzado y ninguno de los diez cancelados antes de confirmarse. Se comprobó que la sesión quedó libre. |
| [Persistencia](../../app/src/androidTest/java/com/pixelpals/app/feature/home/CompanionContinuitySoakTest.kt) | Dos invocaciones con PID distinto y preferencias de prueba. Tras tres días simulados de aprendizaje y una respuesta guardada, la segunda invocación leyó la respuesta, rechazó repetir el ritual ese día y permitió el día siguiente. No se mató el proceso en mitad de una escritura. Las historias temporales terminan al morir el proceso por diseño. |
| [Nube](../../app/src/androidTest/java/com/pixelpals/app/feature/care/CareCloudWindowTest.kt) | El toque exterior retiró el panel ya adjunto. Al alternar mascotas se cerraron 60 paneles sin ejecutar acciones con botones antiguos. Los métodos del servicio retiraron la nube al ocultarse por Inicio o pantalla apagada, cambiar la configuración, desmontar la mascota y destruir el servicio. Se usaron paneles de actividad y callbacks directos, sin modificar permisos del sistema. |
| [Lienzos y teclado](../../app/src/androidTest/java/com/pixelpals/app/feature/home/SignalRenderingTest.kt) | En cada especie se alternó 20 veces entre las vistas con una única historia. Al simular la apertura del teclado se invalidaron los toques y se retiró el juguete o la estrella. En el primer intento se confundió la notificación de visibilidad de la invitación con una aceptación. Se corrigió el ensayo conectando el botón real de `InvitationRoom` y se repitió la clase completa. [Captura de las historias](../../artifacts/validacion-fase5/historias.png). |

Las reglas de variedad se aplican al selector ordinario de [DailyRoutine](../../app/src/main/java/com/pixelpals/app/feature/home/DailyRoutine.kt). Con energía inferior a 50 o durante una pausa tranquila puede alternar visita y reposo. La salud, un hábito recién detectado, un juguete solicitado o una invitación aceptada pueden priorizar una secuencia concreta.

### Descanso y revisión visual

![Dos vistas, dos tamaños, ambos sentidos y movimiento reducido](../../artifacts/validacion-fase5/descanso.png)

De arriba abajo aparecen Corgi, Ginger y Lumi bebé y después los tres adultos. Cada pareja muestra la previsualización de descanso de Inicio y el dibujo programado del escritorio. Las parejas primera y segunda usan movimiento normal, las dos últimas usan movimiento reducido. Se alternan fondos claros y oscuros, orientación y tamaño. Se dibujaron diez ciclos por combinación de etapa y mascota, con pausa, reanudación y despertar por interacción. En estas poses se ven las colas y el orbe completo de Lumi. La lámina muestra el estado final del descanso. No permite evaluar por sí sola el ritmo de todas las transiciones.

La primera versión de la prueba de descanso forzaba una excursión mientras el reloj de reposo seguía activo. Se corrigió la preparación del ensayo para finalizar ese descanso antes de volver a entrar. Se mantuvo la comprobación de que la mascota alcanza la postura de sueño.

## Rendimiento del proceso

[CompanionEnduranceTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/CompanionEnduranceTest.kt) actualiza las dos vistas fuera de pantalla en pasos de 50 ms, con un dibujo por segundo simulado. Cada pasada representa 20 minutos por mascota. Se muestrea al empezar y cada minuto. El método `bothSurfacesKeepCycling` admite `-e reverse true` para invertir el orden o `-e paced true` para dibujar a ritmo real. La prueba `answeredRitualSurvivesReopening` requiere dos ejecuciones independientes con `-e ritualProcess write` y `-e ritualProcess read` para comprobar el reinicio. El reloj de las invitaciones es sintético y se evita acumular recompensas de tiempo activo. Se completaron seis pasadas comparables, con 462 finales de rutina en Inicio y 350 en escritorio. La séptima invirtió el orden. En total fueron siete horas simuladas, con 215,4 segundos de bucles medidos. Se añadió una ejecución de un minuto real por mascota con dibujo en cada paso, objetivo de 20 Hz. Cada combinación de mascota y vista alcanzó al menos un cierre. Esta prueba no mide los FPS del lanzador.

Medianas de tres pasadas por tanda. CPU indica milisegundos de proceso para ambas vistas. Las memorias están en MiB. La PSS mide la memoria proporcional del proceso. Solo se observan máximos en los instantes de muestreo. Las cachés se comparten y se cargaron en orden Corgi, Ginger y Lumi.

| Tanda | Mascota | CPU | PSS final | PSS máx. | Java máx. | Nativa máx. | Inicio | Escritorio |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Inicial | Corgi | 14.955 | 136,2 | 217,5 | 87,7 | 47,8 | 27 | 22 |
| Inicial | Ginger | 12.845 | 146,5 | 152,2 | 5,7 | 61,3 | 24 | 19 |
| Inicial | Lumi | 13.069 | 165,5 | 171,0 | 6,7 | 86,8 | 26 | 17 |
| Repetición | Corgi | 14.938 | 136,0 | 212,6 | 85,8 | 48,0 | 28 | 22 |
| Repetición | Ginger | 12.823 | 145,1 | 151,1 | 5,7 | 61,5 | 24 | 19 |
| Repetición | Lumi | 12.784 | 164,7 | 168,0 | 6,2 | 86,3 | 25 | 17 |

**Pico de memoria.** Al invertir el orden, Lumi alcanzó 229,2 MiB de PSS en el minuto simulado 7 y bajó a 149,2 en el 8. El montón Java pasó de 86,7 a 3,8 MiB. Corgi, ya al final, alcanzó 170,2 MiB. El pico sigue a la primera carga y coincide con memoria Java recuperable. En otra prueba se crearon y liberaron 24 pares de vistas, alternando el orden en ocho rondas. Tras pedir la recolección quedaron cero de 48 vistas accesibles mediante referencias débiles. La PSS tras la última descarga de las rondas 2 y 8 fue de 139,5 y 140,4 MiB. Este ensayo no descarta retenciones de otros objetos o de ventanas reales a largo plazo.

**Seguimiento de CPU del 23 de diciembre.** Entre las dos tandas del día 22 la CPU mediana por mascota cambia menos del 3 %. Frente a los 10.488, 8.720 y 8.475 ms del [informe histórico](../../artifacts/qa-naturalidad.txt) subía aproximadamente un 42 %, 47 % y 51 %. La [comparación posterior con iluminación controlada](FASE-5-CPU.md) reproduce el salto al dibujar de noche y documenta el coste adicional de simular una ventana de escritorio sin conectar. Las cifras de esta página corresponden a la APK de rituales anterior a la optimización.

## Cómo terminar la validación en campo

1. **Sesiones sin cable.** Preparar la misma compilación debug en el mismo teléfono, con ADB inalámbrico ya autorizado y sin cargar. Alternar el orden de Inicio, escritorio y referencia a lo largo de tres tandas. En cada tanda usar la misma mascota y etapa, brillo y actividad similares, empezando a temperaturas parecidas. Por ejemplo, primera tanda con Corgi, segunda con Ginger y tercera con Lumi. Son nueve sesiones de 60 minutos. Así se compara el coste global de cada escenario. Para comparar especies por separado habría que repetir el diseño completo para cada una.
2. **Control humano.** En Inicio mantener visible la habitación. En escritorio mantener la mascota activa sobre el lanzador. Para la referencia dejar el mismo lanzador sin mascota. Registrar manualmente hora, incidencias, actividad y si la mascota se ocultó. El [medidor](../../tools/companion/field_session.py) comprueba el foco de la actividad principal en cada muestra y rechaza subidas del contador de carga al resumir. La pestaña, la identidad de la mascota y la presencia del overlay requieren comprobación visual. El programa solo lee datos. Hay que mantener visible el escenario elegido y la pantalla encendida.
3. **Una captura por sesión.** Desde la raíz usar un nombre de CSV nuevo por sesión. Los comandos siguientes muestran el primer registro y el resumen posterior de los nueve.

```bash
python3 -B tools/companion/field_session.py medir --serial "$ADB_WIFI" inicio corgi sesion-01.csv
python3 -B tools/companion/field_session.py resumen sesion-*.csv
```

El medidor lee 61 muestras, una por minuto incluyendo el inicio. Exige descarga, pantalla activa y PID estable en los puntos de muestreo. Permite que la app esté ausente en la referencia. Un error puede dejar un CSV parcial que debe excluirse. Compara mediana y rango de mAh, segundos de CPU del proceso, PSS mediana, porcentaje de fotogramas tardíos, brillo y temperatura. Los contadores de dibujo pueden faltar o reiniciarse en el escritorio. En tal caso se informa de datos insuficientes. El consumo incluye el resto del móvil y el muestreo inalámbrico. Repetir si se solapan los rangos, cambia la actividad o se interrumpe una sesión. Los cambios entre muestras pueden pasar inadvertidos.

4. **Convivencia.** Completar el [diario de 21 observaciones](CONVIVENCIA-FASE-5.csv) con siete días reales por mascota. Incluir ausencias, horarios variables, invitaciones ignoradas y cambios de vista. Anotar primero qué gesto se entendió sin ayuda y contrastarlo después con la [prueba de reconocimiento](../../artifacts/identidad/reconocimiento.html). Investigar por especie los gestos que cansan, se confunden o evocan recuerdos fuera de lugar.
5. **Ventanas reales y animación.** En una instalación de prueba con permiso de superposición, comprobar la nube con el teclado del sistema, giro físico, bloqueo, regreso desde Inicio, cambio de mascota, retirada del permiso y parada del servicio. Comprobar la navegación con TalkBack y los toques fuera del panel. Repetir los cambios durante un cuidado y después de reiniciar la app, cotejando saldo e historial. Revisar a velocidad normal y por fotogramas las transiciones en ambas etapas, fondos y sentidos, con movimiento normal y reducido.

La fase sigue abierta hasta resolver las incidencias reproducibles y disponer de observaciones reales. El móvil estaba conectado por USB durante la instrumentación. Sus contadores de carga se guardan por trazabilidad y quedan fuera de la evaluación de autonomía.
