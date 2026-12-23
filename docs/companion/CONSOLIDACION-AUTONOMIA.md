# Autonomía, iniciativa y variedad

Al terminar la historia del día, Moki, Taro y Patito volvían una y otra vez a la misma actividad. Bloop, Ángel, Diablillo, Yuki, Menta y Tela solían alternar dos variantes. Corgi y Ginger podían elegir la misma sucesión de planes bajo las mismas condiciones.

## Qué hace cada mascota por su cuenta

| Grupo | Qué se puede observar en Inicio y escritorio |
|---|---|
| Corgi, Ginger y Lumi | Corgi puede olfatear, caminar y regresar a saludar. Ginger busca compañía, observa y se acomoda. Lumi saluda, guía el paseo y explora. Entre dos paseos adicionales por inactividad, Lumi debe iniciar al menos dos planes normales. |
| Moki, Taro y Patito | Entre cacerías, excursiones y saltos, Moki tiende a curiosear, Taro a tranquilizarse y Patito a buscar cercanía. |
| Bloop, Ángel y Diablillo | Alternan el vuelo con expresiones propias. Bloop prefiere la cercanía, Ángel la calma y Diablillo la curiosidad. Con energía inferior a 60 conservan el vuelo suave cuando les toca volar. |
| Yuki, Menta y Tela | Aprovechan las paradas para acercarse, descansar o investigar. Yuki favorece la cercanía, Menta la calma y Tela la inspección. Se mantienen los apoyos y las paradas de la telaraña. |

Las preferencias cambian las probabilidades. Los bebés de los tres últimos grupos tienen más tendencia a buscar contacto y los adultos a retomar su actividad característica. En Inicio, el controlador de movimiento general aplica los tiempos breves de juego y descanso a cualquier bebé que lo use. Los planes de Corgi, Ginger y Lumi ya distinguen ambas edades en su alcance y sus pausas.

## Decisiones y límites

- En Inicio, `CompanionIntentSelector` evita repetir la última intención opcional y reduce el peso de la penúltima. Por debajo de 45 de energía descarta el juego espontáneo. Con enfermedad o energía de 25 o menos puede repetir descanso.
- `DailyRoutine` conserva la prioridad de las rutinas compartidas y los recuerdos. En tiempo de calma ofrece planes sin juego. En los demás turnos añade las preferencias de la especie a las de horario y personalidad.
- Para las otras nueve especies, `IdleActivities` guarda hasta cinco elecciones de tiempo libre por vista. Evita las dos últimas, recupera una alternativa ausente en las cinco anteriores y conserva la actividad característica al menos una vez cada cuatro turnos libres con energía suficiente. Las poses proceden de los atlas existentes.
- `HomeInstinct`, `PetView` y `PauseRoutine` consultan la variedad cuando queda libre el turno. Las historias, los rituales y las respuestas pendientes conservan prioridad. El historial local desaparece al recrear la vista y no se sincroniza entre superficies. Las elecciones libres no escriben recuerdos ni conceden cuidados.
- Los relojes siguen avanzando con la vista activa. Se conservan las esperas programadas. La hora exacta de cada inicio depende del movimiento, la disponibilidad y el azar.

## Comparación en Android

Se midieron seis inicios espontáneos por combinación en una instalación aislada del emulador. Son 12 mascotas × 2 edades × 2 vistas, con 288 decisiones por versión. Se contaron los planes o gestos iniciados. Dos planes distintos pueden compartir una pose, como el olfateo de Corgi.

| Medida | Antes | Después |
|---|---:|---:|
| Combinaciones con un único tipo de actividad | 12 | 0 |
| Combinaciones con alternancia exacta de dos tipos durante los seis turnos | 24 | 0 |
| Combinaciones con cuatro o más tipos | 12 | 48 |
| Repeticiones inmediatas entre 240 pares consecutivos | 61 | 0 |

En la ejecución final, 21 combinaciones mostraron cuatro tipos, 26 mostraron cinco y una mostró seis. La sexta decisión llegó entre 3 min 50 s y 11 min 38 s de tiempo simulado. Los resultados corresponden al escenario medido. No son una garantía de frecuencia durante el uso diario.

### Cómo verificarlo

1. Ejecutar `RosterAutonomyTest` en la copia de pruebas con `-e recordAutonomy true -e roomHour 14` y las animaciones habilitadas. El escenario usa energía 85, salud 91, ánimo feliz, historia cerrada, sin toques ni cuidados. Las vistas avanzan en pasos de 50 ms hasta seis decisiones o un límite de 20 minutos simulados. Se verifica que se conserven el estado y el capítulo cerrado y que la pausa interrumpa la actividad.
2. Recuperar de la caché los cuatro CSV de decisiones y las hojas `sequence-0.png` a `sequence-47.png`. Ejecutar `bash tools/companion/movement_video.sh DIRECTORIO_HOJAS DIRECTORIO_VIDEOS 10`. En esta revisión se guardaron los cuatro MP4 con prefijo `autonomy-`.
3. Comparar las columnas de cada vídeo en orden de izquierda a derecha. Aparecen Inicio bebé, Inicio adulto, escritorio bebé y escritorio adulto. Se ven los primeros 2,2 s, 2,2 s y 2 s de las tres primeras iniciativas. Los cortes omiten las esperas. Cada contador indica cuándo comenzó esa acción en su propia simulación.
4. Revisar la [comparativa por combinación](../../artifacts/consolidacion-autonomia/comparativa.csv), los [datos anteriores](../../artifacts/consolidacion-autonomia/antes/) y los vídeos locales de [Corgi, Ginger y Lumi](../../artifacts/consolidacion-autonomia/autonomy-0.mp4), [Moki, Taro y Patito](../../artifacts/consolidacion-autonomia/autonomy-1.mp4), [Bloop, Ángel y Diablillo](../../artifacts/consolidacion-autonomia/autonomy-2.mp4) y [Yuki, Menta y Tela](../../artifacts/consolidacion-autonomia/autonomy-3.mp4).

Se inspeccionaron los cuatro vídeos a los 0,80, 2,80 y 5,20 segundos. Los bebés se distinguen de los adultos. La caza de Moki puede verse invertida cuando trepa por el techo. En las 1.536 muestras del escritorio se comprobó también el [perímetro de cada vista](../../artifacts/consolidacion-autonomia/bordes.csv). Ningún píxel de ese perímetro se separó más de 20 niveles del fondo en ningún canal RGB. Esta comprobación detecta contenido que llega al límite de la ventana, pero no descarta defectos internos del arte.

La cámara sigue a la mascota en Inicio y muestra el dibujo de `PetView` sobre fondo oscuro en el escritorio. Sigue pendiente comprobar la frecuencia percibida durante horas sobre un lanzador real, los cambios de superficie y el consumo de batería.

## Regresión

- Compilaron la APK debug y la instrumentación de prueba. Pasaron 695 pruebas JVM de [debug](../../artifacts/consolidacion-autonomia/jvm-debug.csv) y 684 de [release](../../artifacts/consolidacion-autonomia/jvm-release.csv), sin omisiones.
- Pasaron [133 pruebas instrumentadas de 31 clases](../../artifacts/consolidacion-autonomia/instrumentacion.csv), ejecutadas por clase en procesos separados. Incluyen las 48 combinaciones de autonomía, gestos y arrastre, recuerdos, historias, rituales, movimientos, cuidados y diez ciclos de sueño por especie y etapa. Queda fuera la batería instrumentada completa en un único proceso.
- En la primera iteración, la variedad desplazaba el vuelo suave de Bloop con energía 59. Se corrigió la condición de selección en ambas vistas. Pasaron la prueba existente de interrupción de vuelo y las nuevas comprobaciones de energía, rotación y frecuencia de los paseos de Lumi.

Las evidencias bajo `artifacts/` se conservan localmente y están excluidas de Git.
