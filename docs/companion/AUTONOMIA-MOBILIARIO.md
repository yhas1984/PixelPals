# Visitas espontáneas al mueble de cada mascota

[Galería del OnePlus](../../artifacts/autonomia-mobiliario/index.html) · [Tiempos de escena](../../artifacts/autonomia-mobiliario/spontaneous.csv) · [Pruebas Android](../../artifacts/autonomia-mobiliario/instrumentacion.csv)

En Inicio, cada mascota puede acercarse a [su mueble](MUEBLES-EXCLUSIVOS.md) sin que la llames. Ginger conserva el [trepador](INTERACCION-MOBILIARIO.md). Se puede seguir tocando el objeto o usando la acción del panel. Esta fase se limita a la habitación de Inicio.

La [memoria del mobiliario](MEMORIA-MOBILIARIO.md) añade preferencias y recuerdos de infancia al aprendizaje de horarios.

## Cómo decide

La escena cuenta tiempo visible y elegible. Busca una pausa natural, con la habitación enfocada y al menos el 90 % de su altura a la vista. Respeta las invitaciones y los gestos en curso, los cuidados, la edición, el descanso y el movimiento reducido. El hambre o el malestar impiden la salida. Si aparece una necesidad durante una visita espontánea, la mascota puede abandonarla. También cede el turno a una petición válida de otro objeto.

| Preferencia | Mascotas | Energía mínima bebé / adulto | Qué favorece la visita |
| --- | --- | --- | --- |
| Actividad | Corgi, Ginger, Yuki, Diablillo y Patito | 65 / 61 | Entusiasmo y hora habitual de juego |
| Exploración | Lumi, Moki, Tela y Taro | 58 / 54 | Curiosidad reciente |
| Calma | Bloop, Ángel y Menta | 50 / 46 | Serenidad y momentos tranquilos |

- Se usa la menor de las energías de la escena y del estado de la mascota. El tiempo base es de 59 segundos para bebés y 73 para adultos. Cambia según la hora local, el ánimo, la personalidad aprendida y las rutinas. El mínimo es de 32 segundos. Una actividad en curso puede retrasar la visita hasta la siguiente pausa.
- Los ritmos son suave, curioso y enérgico. Desde las 21 h hasta antes de las 7 h se usa el suave si la mascota sigue despierta. Por ejemplo, Ginger se queda en la cesta 4,5 segundos en el ritmo suave y 2,2 en el enérgico. Yuki recorre menos distancia con el trineo cuando va despacio.
- Tras iniciar una visita se reservan 150 segundos antes de otra iniciativa automática de esa mascota, incluso al volver a abrir la habitación. La acción manual sigue disponible al terminar.
- Solo una visita pedida por el jugador y completada enseña el horario. El historial local es propio de cada mascota y se mantiene al crecer. Cuenta fechas distintas en la misma franja de media hora o una contigua. Con tres fechas en catorce días y alguna en los últimos siete, adelanta la decisión hasta 18 segundos. Las visitas automáticas y las interrumpidas no enseñan horarios. El juego con el mueble no otorga cuidados.

## Comprobación en el OnePlus NE2213

La prueba montó la vista de Inicio en una actividad de la copia temporal. Avanzó la escena en pasos de 40 ms con el descanso programado desactivado durante la comparación. Tras un periodo con hambre, se probaron las 14 h con energía 95 y entusiasmo, y las 21 h con energía 69 y ánimo alegre. Se esperó a que cada mascota iniciara su visita sin pulsar el mueble.

Se completaron los 48 recorridos en ambas edades. Se revisaron 192 imágenes de la vista, cuatro por recorrido. Se comprobó el intervalo entre iniciativas, el aprendizaje manual, la interrupción por cuidados y, en Ginger, Yuki y Tela, la prioridad de otra petición o del hambre. Una prueba independiente simuló fechas para comprobar que el hábito caduca y se mantiene separado por mascota.

Los tiempos del CSV corresponden al reloj de la escena. La comparación cambia varias condiciones a la vez. Las pruebas JVM aíslan la influencia de cada una. Las capturas muestran fases concretas y no miden la fluidez de cada fotograma ni la frecuencia durante días de uso real.

La [compilación aislada](../../artifacts/autonomia-mobiliario/compilacion.log) produjo la APK debug y la de instrumentación. Pasaron 718 pruebas JVM de [debug](../../artifacts/autonomia-mobiliario/jvm-debug.csv) y 707 de [release](../../artifacts/autonomia-mobiliario/jvm-release.csv). En Android hubo 52 ejecuciones correctas en 21 tandas finales, incluida la misma prueba visual repartida en cuatro grupos. Una prueba de pausa requiere emulador y se omitió. La selección cubre la habitación y sus interacciones, sin ejecutar toda la batería instrumentada.

En los [intentos iniciales](../../artifacts/autonomia-mobiliario/historial/) hubo cierres forzados de la copia de prueba y una espera agotada de Ginger adulta con la ventana sin foco. Se añadió una espera explícita de foco a la prueba. Las tandas afectadas pasaron al repetirlas. No se pudo atribuir la causa de los cierres forzados. Se retiraron los dos paquetes temporales del teléfono.
