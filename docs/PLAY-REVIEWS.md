# Invitación de PixelPals a valorar la aplicación

## Experiencia

La invitación se presenta dentro de Inicio o Aventuras. La mascota activa aparece con su apodo, su etapa, su look y el efecto cosmético equipado. Los eventos del escritorio se guardan para el próximo momento adecuado dentro de la aplicación. La invitación no genera una notificación ni una ventana sobre otras aplicaciones.

- **Valorar en Google Play** abre la ficha pública de PixelPals. Si Android acepta la apertura de la tienda o del navegador, se desactivan las invitaciones automáticas. Si ambos fallan, se puede reintentar o cerrar. No se registra que la persona haya valorado la app.
- **Quizás más tarde**, Atrás o tocar fuera cierran el diálogo. Se puede mostrar otra invitación transcurridos 14 días si hay un momento vigente.
- **No volver a mostrar** desactiva las invitaciones automáticas en los datos locales de la instalación.
- En **Ajustes → Valorar PixelPals**, una pulsación breve abre la misma ficha y una pulsación larga muestra el diagnóstico. En debug, **Ver invitación** permite inspeccionar el diseño sin gastar intentos ni guardar decisiones. El botón de Google Play de la vista previa abre la ficha real.

## Condiciones

Se requieren 24 horas desde la primera sesión o adopción conocida, al menos 3 sesiones de la actividad principal en 2 días locales y 8 puntos de vínculo con la mascota del evento. Se cuenta otra sesión cuando han pasado 30 minutos desde el comienzo de la última contabilizada. Tener la mascota en el escritorio no inicia sesiones de la actividad principal.

Hay un único momento pendiente por instalación, válido hasta 72 horas. Puede proceder de cuidados completados, racha, recuerdos, hitos de vínculo, respuesta a un ritual, evolución confirmada, tesoro, decoración o recompensa de expedición. Un toque del escritorio que aumenta el vínculo también cuenta. Las animaciones espontáneas y las compras no generan solicitudes.

La pantalla debe tener el foco y estar libre de cuidados, edición, introducción, diálogos, consentimiento y anuncios de apertura. Hay una pausa adicional de 30 segundos tras cerrar un anuncio de apertura. Si la espera breve termina, se vuelve a evaluar al regresar, recuperar el foco, cambiar de pantalla o registrar otro momento.

El límite local es de 3 intentos. Se conserva el contador de la versión anterior para que una actualización no vuelva a molestar a usuarios recientes. Los intentos históricos de la API anterior no permiten saber cuántas tarjetas se mostraron. Con el popup se registra el intento al abrir el diálogo. Solo se consume el mismo evento. No hay filtros por opinión, premios, estrellas propias ni segunda tarjeta nativa.

## Arte y validación

`ReviewPortrait` usa el arte de etapa de las doce mascotas (incluidos los retratos completos del hogar de Corgi, Patito y Diablillo adultos), el apodo del hogar y el catálogo de cosméticos. Lee la selección en `pixelpals_wardrobe`. Las diez poses WebP de los cinco looks (303 804 bytes) proceden de `feat/extras-corgi` (6917744) con los mismos nombres y rutas. La rama de valoraciones no incluye la compra ni el equipamiento de esos looks. En ausencia de selección o de un retrato válido se utiliza el arte de etapa. La animación de bienvenida respeta movimiento reducido.

`ReviewPromptPolicyTest` comprueba la política local. En una instalación de pruebas con identificador `com.pixelpals.app.backupqareview`, ejecutar `PendingReviewMomentStoreTest`, `PlayReviewLauncherTest`, `ReviewJourneyTest`, `ReviewArtworkTest` y `AdventuresEventPersistenceTest`. Se requiere una instalación desechable por los datos de prueba. El recorrido comprueba el cuidado con origen escritorio, el paso por Tienda e Inicio, el aplazamiento mientras hay otro diálogo, el cierre y la vista previa. El test de arte prepara las selecciones de etapa y armario y guarda los diálogos en `files/invitations`. Las pruebas de apertura usan un sustituto local y no envían reseñas.

### Evidencia en OnePlus NE2213 con Android 16

Se revisaron las [24 combinaciones de especie y etapa](reviews/pets.png), las [10 variantes de armario](reviews/looks.png) y el [detalle de Ginger Coquette](reviews/GINGER-adult-look.png). Los pares muestran primero la etapa bebé y después la adulta. Son capturas del diálogo dibujado en el dispositivo con una partida de prueba.

Pasaron 731 pruebas JVM debug, 720 JVM release y 18 instrumentadas dirigidas. La prueba de Ajustes espera el foco de su ventana y selecciona el diálogo explícitamente. En una repetición conjunta se interrumpió el proceso de instrumentación visual. El recorrido visual independiente posterior completó las 34 capturas y verificó los tres botones. No se envió ninguna reseña.
