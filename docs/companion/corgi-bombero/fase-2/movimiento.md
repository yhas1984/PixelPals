# Corgi Bombero · Guía de movimiento

El piloto usa dibujos completos, con poses discretas como los atlas de PixelPals. El espacio de referencia es la celda de 256 px. La cámara de Inicio mide 1000 × 760. El tamaño del actor es 290 para adulto y 211,7 para bebé. La vista de escritorio toma una base de 80 dp. El factor de crecimiento es 0,73. Estas medidas proceden de CompanionRestPreview, PetArtworkScale y PetService.

| Acción | Tiempo y apoyo previstos | Procedencia |
|---|---|---|
| Marcha | M10–M13. Un ciclo recorre 0,44 tamaños de actor. A 130 ms por dibujo, la vuelta dura 520 ms y el avance medio es 0,846 tamaños por segundo. En Inicio son 127,6 unidades por ciclo del adulto y 93,15 del bebé. | CorgiGait y corgi_motion_v2.json. Cadencia de referencia de la vista previa, 230,77 pasos equivalentes por minuto. |
| Apoyo | Dos cambios de apoyo por vuelta, con la cabeza estable, movimientos opuestos de las parejas de patas y paso de la manga delante del cuerpo. | Decisión artística para cuatro dibujos por vuelta. La alternancia toma como referencia [la coordinación de extremidades en perros](https://pmc.ncbi.nlm.nih.gov/articles/PMC4517757/). Los valores en unidades de escena representan a PixelPals. |
| Giro | M0 → M20 → M21 → M22 → M21 → M20 → M0. Siete exposiciones de 80 ms. Una única frontal. El nudo y la linterna giran hacia el canto y se ocultan en la cara opuesta. | CorgiTurnMotion y diseño de la variante de rescate. |
| Sentarse | M0, M15, M16 y M17 a los 0, 100, 250 y 420 ms. Postura estable a los 520 ms. Parpadeo M17, M18, M19, M18 y M17. | CorgiPostureMotion. Mantener el apoyo delantero y bajar la cadera. |
| Descanso | C16, C17, C18 y C19. Entrada a los 0, 700, 1500 y 2300 ms. Salida inversa. | CorgiAdditionalCareMotion. El casco se retira al preparar el sueño. |
| Juguete | Morder a 1,04 s, iniciar el giro a 1,54 s, ofrecer de 3,48 a 5 s, depositar a 6,84 s y terminar a los 7,5 s. | CorgiBonePlay y CorgiBonePainter. Medir un agarre propio sobre cada dibujo vestido. |

La cámara de movimiento sigue el factor 0,996 con corrección 0,84 en marcha. La de descanso usa 0,96. Son las escalas de CorgiArtworkScale. Las patas se revisan sobre una línea de suelo común. Las hojas dibujadas carecen de articulaciones 3D y de ángulos de huesos medibles.
