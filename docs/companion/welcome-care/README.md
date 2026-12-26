# Bienvenida y nube de cuidados

La [validación posterior en el escritorio real del OnePlus](oneplus/README.md) cubre las 12 mascotas en ambas etapas y recoge las correcciones finales de contraste, avisos y sugerencias. Debajo se documenta la revisión inicial en actividad.

Validación de PixelPals 2.7.28-debug (63) con los cambios locales en una copia de pruebas independiente. Las capturas en español proceden del OnePlus NE2213 con Android 16. Las de inglés proceden del emulador Android 13.

## Recorrido del primer uso

| Paso | Capturas | Qué se comprobó |
| --- | --- | --- |
| Elegir mascota | [Antes](before-first.png) · [Ahora](first.png) · [Inglés](first-en.png) | La presentación explica el crecimiento y el escritorio. Se puede deslizar o pulsar las flechas. La adopción se bloquea mientras el carrusel se desplaza. |
| Ver las cinco opciones | [Corgi](page0.png) · [Bloop](page1.png) · [Ginger](page2.png) · [Patito](page3.png) · [Moki](page4.png) | Vista previa, nombre y descripción de cada página. Se comprobaron los límites del carrusel y la vuelta a la página anterior. |
| Llegar al hogar | [Inicio](home.png) | La guía explica el toque y el arrastre. Permite llevar la mascota al escritorio, acariciarla o quedarse en Inicio. |
| Decidir sobre el permiso | [Español](permission.png) · [Inglés](permission-en.png) · [Tras omitir](return.png) | Se explica el permiso opcional. Al omitir la guía sigue disponible el acceso al escritorio. |

Las capturas muestran el nombre de la copia de pruebas y el interruptor de etapa de debug. La prueba interceptó la apertura de los ajustes de Android y simuló la cancelación. No concedió permisos ni probó una superposición sobre el lanzador real.

## Nube de cuidados

| Estado | Antes | Después |
| --- | --- | --- |
| Seis acciones | [Original](before-cloud.png) | [Actual](cloud.png) |
| Caricia sugerida y medicina atenuada | [Original](before-cloud-dim.png) | [Actual](cloud-dim.png) |

[Comparación de las doce mascotas con temas claro y oscuro alternados](clouds.png). La prueba monta la vista real en una actividad, espera a que carguen los seis iconos y captura el resultado. Fuerza la sugerencia y la disponibilidad para comprobar su aspecto. Cada nube mide 152 × 136 dp y cada control conserva sus 48 × 48 dp. Para caricia, aseo y medicina se exige que al menos el 20 % de los píxeles de cada control tengan alfa igual o superior a 128 antes de atenuarlo. Las imágenes de los botones son independientes de los objetos animados de la escena.

## Resultados

- 751 pruebas JVM de debug y 740 de release superadas, sin omisiones.
- 22 pruebas instrumentadas seleccionadas superadas en el OnePlus y las mismas 22 en el emulador. Se ejecutaron `HomeIntroductionFlowTest`, `OnboardingRestPreviewTest`, `CareCloudLegibilityTest`, `CorgiCareCloudTest`, `CareCloudWindowTest` y `PetCare3dPreviewTest`.
- El caso de pantalla pequeña usa un diseño medido a 320 × 480 dp con escala de texto 1,8. Las pruebas de ventanas usan paneles de aplicación y verifican también el cierre y la reapertura rápida.
- Para reproducir las capturas se requiere la variante aislada con identificador `com.pixelpals.app.backupqafirstdesk`. La prueba de bienvenida reinicia la selección de esta copia. Se retiraron la copia temporal y el emulador. Se verificó que el APK debug habitual del OnePlus conserva su huella original.
