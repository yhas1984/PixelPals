# Convivencia cotidiana, rendimiento y estabilidad de las doce mascotas

## Resultado

Los 24 recorridos en el OnePlus terminaron con la mascota y su nube de cuidados retiradas. Se comprobaron las etapas bebé y adulta de Corgi, Ginger, Lumi, Moki, Taro, Patito, Bloop, Ángel, Diablillo, Yuki, Menta y Tela. Las mediciones de CPU en reposo indican una mejora media. Queda abierta la medición de autonomía sin alimentación externa.

[Resultados por mascota y etapa](../../artifacts/consolidacion-convivencia/por-mascota.csv) · [Recorridos del OnePlus](../../artifacts/consolidacion-convivencia/roster-windows.csv) · [Selección de pruebas Android](../../artifacts/consolidacion-convivencia/instrumentacion.csv)

## Correcciones comprobadas

- **Sueño programado.** Al intentar avanzar dos horas, el reloj se quedaba en 3.600 segundos. La nube dejaba de cambiar aunque la vista siguiera dibujando. [CompanionMotion](../../app/src/main/java/com/pixelpals/app/feature/home/CompanionMotion.kt) conserva la fracción de segundo que pierde el reloj de dibujo. En descansos de más de un día reduce la fase en un múltiplo del ciclo de sueños, sin repetir la entrada. Se verificaron ocho horas aceleradas, un segundo día, un fotograma retrasado y el paso al despertar. [Fallo original](../../artifacts/consolidacion-convivencia/diagnostico/antes-reloj.log) · [Prueba del reloj](../../app/src/test/java/com/pixelpals/app/feature/home/QuietFrameTest.kt).
- **Inicio al volver.** Al esconder un contenedor sin cambiar de actividad, el bucle podía quedarse detenido al volver a mostrarlo. [HomeSceneView](../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) cancela la tarea al perder visibilidad y vuelve a programarla al recuperarla. Una pausa explícita sigue teniendo prioridad. [Antes](../../artifacts/consolidacion-convivencia/diagnostico/antes-visibilidad.txt) · [Después](../../artifacts/consolidacion-convivencia/visibilidad.txt).
- **Trabajo en reposo.** Tras asentarse la mascota, Inicio solicita un intervalo de 80 ms en lugar de 64 ms. Un toque adelanta el siguiente dibujo. En [PetView](../../app/src/main/java/com/pixelpals/app/PetView.kt) el primer paso comprueba las condiciones de sueño y despertar. Si el sueño continúa estable, los pasos restantes se agrupan para actualizar los relojes, la presencia y las burbujas. La física de movimiento y las transiciones conservan los pasos fijos.
- **Prueba de Tela.** La comprobación de la red cargaba la edad configurada y siempre esperaba 106,14 unidades. La prueba fallaba cuando cargaba a la adulta, que mide 174. Ahora se elige explícitamente cada etapa y se verifican ambas medidas durante la caza, seguidas de la transición al reposo y el despertar. No se modificó el tamaño de Tela. [Bebé](../../artifacts/consolidacion-convivencia/tela-web-home.png) · [Adulta](../../artifacts/consolidacion-convivencia/tela-web-home-adult.png).

## Qué se comprobó en cada entorno

| Entorno | Alcance y observaciones |
|---|---|
| OnePlus NE2213, API 36, por USB | [LauncherContinuityTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/LauncherContinuityTest.kt) montó la escena de Inicio en una actividad de prueba y pasó al lanzador real. La ventana del servicio permaneció oculta y en pausa durante Inicio. En el escritorio se abrió la nube, se cerró por toque exterior y se volvió a abrir antes de detener el servicio. Las 24 paradas terminaron sin ventanas ni nubes. Se usaron eventos de prueba sobre la vista. |
| Visitas aceleradas en el emulador | [CompanionEnduranceTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/CompanionEnduranceTest.kt) alternó 20 visitas por combinación de especie y etapa, 19 cambios cada una. En total fueron **456 cambios**, 9 horas simuladas de escritorio y 3 de Inicio. Se mantuvo la salud controlada y se evitó registrar recompensas por minutos simulados. |
| Recargas en el emulador | Se hicieron 96 recargas de ambas vistas, cuatro por mascota y edad. Tras las comprobaciones de recolección quedaron cero referencias vivas de las 192 vistas. Estas muestras no descartan fugas en otras rutas ni miden la memoria de una sesión continua de todo el día. |
| Descanso y persistencia | Se completaron 240 ciclos de descanso y se leyó el último ritual desde otro proceso. [QuietRenderingTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/QuietRenderingTest.kt) avanzó ocho horas en los relojes de reposo de cada combinación. Comparó los dibujos finales separados por ocho segundos en las dos vistas y comprobó el despertar. Solo se aceleraron los relojes entre muestras. |
| Revisión visual | Se revisaron las capturas de descanso sobre fondos claros y oscuros, con las dos orientaciones. [Corgi, Ginger y Lumi](../../artifacts/consolidacion-convivencia/companion-rest.png) · [Moki, Taro y Patito](../../artifacts/consolidacion-convivencia/second-rest.png) · [Bloop, Ángel y Diablillo](../../artifacts/consolidacion-convivencia/flyer-rest.png) · [Yuki, Menta y Tela](../../artifacts/consolidacion-convivencia/fourth-rest.png). |

En el móvil se tomaron muestras de unos 1,5 segundos al entrar en cada vista. La mediana de memoria proporcional del proceso (PSS) fue de 184,9 MiB en Inicio y 166,6 MiB en escritorio. Los máximos fueron 233,3 y 195,9 MiB. Estas ventanas incluyen carga, instrumentación y cambios de vista. No representan el uso estable. Los contadores de dibujo tampoco equivalen a fotogramas presentados por la GPU.

## CPU y consumo energético

En el OnePlus se hicieron dos pasadas por versión, en orden anterior, nueva, nueva y anterior. Se usaron la misma copia aislada, el mismo teléfono y el mismo horario de iluminación de prueba. En cada comparación se suma el tiempo de CPU y se divide por el mismo volumen de trabajo o por el tiempo de pared de cada versión.

| Ensayo en reposo estable | Anterior | Nueva | Variación |
|---|---:|---:|---:|
| Inicio, 6 s simulados a 60 Hz en lienzo de prueba, 24 casos, CPU del hilo | 116,24 ms | 97,40 ms | −16,2 % |
| Escritorio, 1.800 actualizaciones sin dibujo, 24 casos, CPU del hilo | 34,48 ms | 29,68 ms | −13,9 % |
| Inicio en ventana acelerada, Corgi, Ginger y Lumi, intervalos de dibujo por segundo | 13,48 | 10,99 | −18,5 % |
| Misma ventana, CPU del proceso por segundo | 136,1 ms | 126,6 ms | −7,0 % |

La reducción en el lienzo de prueba de Inicio corresponde a pasar de 90 a 72 dibujos por seis segundos. En la ventana acelerada el mayor desfase del reloj de la escena frente al tiempo real fue de 7 ms. [Anterior 1](../../artifacts/consolidacion-convivencia/mobile-before-window.csv) · [Nueva 1](../../artifacts/consolidacion-convivencia/mobile-after-window.csv) · [Nueva 2](../../artifacts/consolidacion-convivencia/mobile-after2-window.csv) · [Anterior 2](../../artifacts/consolidacion-convivencia/mobile-before2-window.csv).

La mejora media tiene excepciones. En el lienzo de Inicio subió la CPU de Ángel adulto y Patito bebé. En el bucle del escritorio subió en Ángel adulto, Diablillo de ambas edades, Ginger adulta y Lumi adulta. Diablillo adulto mostró el mayor aumento relativo, un 24,2 %. En ventana acelerada, Ginger pasó de 112,5 a 120,5 ms de CPU por segundo. Con dos muestras cortas por versión no se puede atribuir causalidad a cada diferencia. Conviene repetir estos casos en sesiones más largas con la carga de recursos ya estabilizada.

La batería del OnePlus está deteriorada y el cable USB permaneció conectado por indicación del usuario. La carga indicada se mantuvo al 81 % y las temperaturas muestreadas fueron de 26,4 a 28,8 °C. La CPU es una señal parcial del trabajo realizado. **Falta cuantificar el consumo en mAh y la autonomía** con una batería fiable, sin cable, comparando durante una hora por escenario Inicio, escritorio y una referencia sin mascota con brillo y uso equivalentes.

## Regresión y reproducción

Se utilizó una copia aislada a partir de las fuentes locales sobre `b27476e`, con Gradle 8.13 sin conexión. Se retiraron los paquetes temporales del teléfono y del emulador. Se conservó la instalación original. Las evidencias de `artifacts/consolidacion-convivencia/` son locales y están excluidas de Git.

- [698 pruebas JVM debug](../../artifacts/consolidacion-convivencia/jvm-debug.csv) y [687 release](../../artifacts/consolidacion-convivencia/jvm-release.csv), sin fallos ni omisiones. Los conjuntos se solapan.
- [131 pruebas instrumentadas distintas de 30 clases](../../artifacts/consolidacion-convivencia/instrumentacion.csv) en la selección final, con procesos independientes. La columna `unique_tests` descuenta perfiles y repeticiones. La interrupción de una tanda durante `InstinctStoryRenderingTest` se resolvió repitiendo la clase completa y las restantes. Falta la batería instrumentada completa.
- Los perfiles de `QuietRenderingTest` se ejecutan por método con `profileQuiet=true`. Para la noche acelerada se usa `overnight=true`. Los recorridos de `CompanionEnduranceTest` usan `roomHour=14`. La prueba de persistencia usa dos procesos con `ritualProcess=write` y luego `read`. La prueba del lanzador exige un paquete desechable identificado mediante `disposablePackage` y autorización de superposición.
