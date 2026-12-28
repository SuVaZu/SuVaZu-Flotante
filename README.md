# FLAY 2.6 Normal — Bloc de notas

- Listado de notas guardadas con título, contenido, fecha de modificación y búsqueda por título o texto.
- Crear, editar y guardar sin activar el acceso flotante; activar o desactivar solo mediante acción explícita.
- Los registros anteriores conservan texto y estado de activación; no se inventa fecha para notas antiguas.
- Desde calculadora y WhatsApp se crean notas independientes sin activar. Copiar, ajustar letra y borrar se conservan.
- Bloc flotante a media pantalla y el mismo almacenamiento desde Mi espacio.

# FLAY 2.5 Normal — Paneles de trabajo

- Calculadora minimizable: acceso activo con expresión o resultado; cerrar retira el acceso sin borrar el historial.
- A nota conserva únicamente el resultado numérico, sin etiqueta monetaria ni redondeo adicional.
- Notas y listado Historial WA/WB a media altura de pantalla, con contenido desplazable y controles compactos.
- Historial más reciente primero, búsqueda y opciones de registro/borrado; sin filtros ni estados de respuesta. Se mantienen las acciones de conversación.
- Base 2.4 Normal, derivada de 2.1; sin incorporar 2.2.

# FLAY 2.4 Normal — Herramientas, notas e historial

- Menú compacto de dos columnas, nuevos iconos nativos a color y acceso Historial WA/WB; conserva Mis apps y la organización de herramientas.
- Notas en lectura por defecto, botón Editar/Guardar también en acceso flotante. Nueva nota abre edición; se conserva guardado automático mientras se edita.
- Historial: buscar por contacto o texto, marcar todos, copiar, mandar a nota, eliminar y editar un mensaje guardado. La edición es local, etiquetada y no altera los mensajes ni envía nada a WA/WB.
- Reconectar aparece con permiso cuando falta conexión o hay lectura limitada. Se quita la simulación de parpadeo; permanecen las alertas reales.
- Base 2.3 Normal (derivada de la 2.1).

# FLAY 2.3 Normal — Historial de mensajes

- Base exclusiva: código 2.1, sin cambios de 2.2.
- Historial en Ajustes y Mi espacio: avisos de WA/WB, respuestas solicitadas desde FLAY, filtro de respuesta y borrado local individual o completo.
- El registro ampliado es voluntario: activar Guardar historial local. Se conservan registros de favoritos previos sin exigir seleccionarlos.
- Se mantienen selección múltiple, copiar, eliminar, mandar a nota, respuestas rápidas y demás herramientas. Solo hay respuesta directa si Android proporciona una acción de respuesta válida.
- Si no hay identidad estable o teléfono visible, las nuevas sesiones de notificación se registran por separado; nunca se vincula por nombre solamente. Respuesta registrada significa solicitud de envío, no entrega confirmada.
- Solo almacena vistas previas con permiso, panel activo y dispositivo desbloqueado. No importa chats antiguos ni confirma respuestas dadas fuera de FLAY.

# FLAY 2.1 — Corrección de ecos de respuesta

- Se registra qué mensajes ya existían antes de solicitar un envío. Esto evita asociar una notificación previa a una respuesta nueva.
- El reconocimiento de ecos incluye mensajes sin identificación sólida o con un nombre propio ambiguo, retrasos de las notificaciones y marcas de tiempo redondeadas, con coincidencia de texto y emparejamiento individual. Se utiliza el historial RemoteInput de Android como indicio adicional cuando está disponible.
- Los mensajes identificados como recibidos no se fusionan con los enviados. Si Android omite la identidad, una coincidencia temporal y textual sigue siendo una inferencia; no confirma la entrega.
- Se mantienen la supresión local de los mensajes eliminados y la opción de continuar en WhatsApp cuando no hay un aviso válido. Sin cambios de herramientas ni interfaz.

# FLAY 2.0 — Estabilidad

- Reconcilia respuestas entregadas a WhatsApp con los ecos de las notificaciones, conservando mensajes entrantes identificados y las repeticiones distinguibles. Si Android omite identidad y tiempo fiables no se puede garantizar una deduplicación perfecta.
- Borrado local por identificadores y aliases: también reconoce ecos posteriores de respuestas borradas. Los mensajes de WhatsApp no se modifican.
- Conserva el borrador mientras siga activa una sesión desbloqueada. Si el aviso deja de permitir responder, el botón dorado continúa en WA/WB: con número internacional conocido abre el mensaje preparado; si falta, copia el texto y abre la aplicación para elegir el chat. El envío se confirma en WhatsApp.
- Menos actualizaciones del panel cuando está inactivo. Conserva las herramientas y el diseño de la versión sencilla.

# FLAY 1.9 — Tu plataforma de trabajo

- Menú amplio (aproximadamente media altura de la pantalla), con herramientas y columna independiente de apps seleccionadas si hay alguna. Ajustes permite elegir y ordenar los accesos; se conservan las selecciones previas.
- Chats estables ante desaparición temporal de avisos: se mantienen en memoria las vistas previas observadas y borradores de sesiones abiertas; el envío se desactiva cuando no hay aviso válido. El bloqueo de pantalla o la revocación de permisos borra las vistas previas de sesión. No hay acceso al historial completo de WhatsApp.
- Selección múltiple por presión larga y toques, acciones en bloque de copiar, enviar a nota y borrar localmente. Se conservan identificadores de mensajes eliminados, sin texto plano, para filtrar nuevas publicaciones reconocibles por Android; si el aviso no identifica un mensaje de forma estable no se puede garantizar que sea el mismo.
- Respuestas rápidas integradas encima del compositor: un toque inserta texto editable; los archivos se comparten expresamente por Android. Si no hay respuestas se muestra un aviso.

# FLAY 1.8 — Tu plataforma de trabajo

- Conversaciones a pantalla completa: encabezado azul petróleo, contacto en dorado, burbujas ajustadas, fechas, compositor claro y atajos de respuesta y envío.
- Respuestas rápidas normales: hasta 10, sin categorías ni favoritos ni buscador, en orden elegido. Se conservan archivos y respuestas antiguas; si ya existían más de 10, las primeras 10 se muestran en el selector y las restantes siguen en el administrador hasta que el usuario decida qué hacer.
- Captura y grabación: autorización Android cada vez, video MP4 (pantalla completa, micrófono opcional), pausa, continuar, finalizar; duración en acceso activo, notificación con controles, guardado local y compartir. Sin audio interno. La rotación puede ajustar el contenido al tamaño inicial. Android puede ocultar contenido protegido. No se solicita captura nueva mientras se graba.
- El acceso a mensajes y a respuestas directas sigue limitado a los avisos compatibles de Android.

# FLAY · Tu plataforma de trabajo · Versión 1.7

Aplicación Android nativa sin conexión a Internet.

## Controles
- Hora (HH:mm) y batería arriba; un botón ☷ para abrir menú, mantener pulsado y arrastrar para mover, o tocar dos veces para minimizar/restaurar.
- Dos cronómetros independientes: toca Cronómetro para iniciar el primero disponible; pausa, reinicia o finaliza desde sus controles.
- Dos temporizadores: selecciona 15, 30 o 45 minutos; ajusta con −/+ (5 minutos) y pulsa Aceptar para iniciar. ▶/Ⅱ inicia/pausa; ↺ vuelve al tiempo guardado.
- Los temporizadores siguen corriendo aunque se oculten mientras el servicio esté activo. Al cerrar expresamente la aplicación se pausan; el tiempo configurado y el restante se conservan.
- Batería: avisos al bajar a 30%, 20%, 10% y 5%; si se salta un nivel se anuncia el más crítico. Cada nivel se rearma al cargar por encima. Un aviso de batería más crítico reemplaza el anterior.
- Las alarmas de batería siguen sonando hasta silenciarlas. Cada temporizador solicita sonido y vibración una vez durante cinco segundos; si coinciden, comparten el sonido durante la ventana combinada. El tiempo excedido sigue contando y parpadeando hasta finalizar ese temporizador. Silenciar sonido no finaliza temporizadores.
- El teléfono puede limitar sonido/vibración por ajustes del sistema o detener el servicio; no se garantiza supervisión con la app cerrada.
- Botón Cerrar aplicación en el menú flotante: cierra el panel y su notificación, silencia alarmas y pausa los temporizadores.
- WA y WB: entra en Permisos → Avisos de WhatsApp y WB y concede el acceso a notificaciones. Los iconos distinguen avisos activos, no necesariamente mensajes sin leer. Activa opcionalmente Ver mensajes y responder para ver las vistas previas de las notificaciones. La aplicación no accede al historial de WhatsApp.

El acceso a notificaciones permite al sistema entregar las notificaciones de otras apps al servicio: el código ignora los paquetes distintos de WhatsApp y WhatsApp Business. No hay permiso de Internet.
Mientras haya una cuenta regresiva o una alarma sonora, el servicio mantiene despierta la CPU para poder avisar con la pantalla apagada. El retraso se calcula con el reloj monotónico sin mantener la CPU despierta por sí solo.

## APK
En GitHub Actions ejecuta **Crear APK FLAY** o espera la compilación al publicar en main. Descarga **FLAY-v1.7-APK** desde Artifacts, extrae el ZIP e instala FLAY-v1.7.apk. Android 8.0+; autoriza Mostrar sobre otras aplicaciones. Si Android restringe el acceso a notificaciones de un APK instalado externamente, revisa la sección de información de esta app y habilita el ajuste solo si confías en ella.

APK de prueba, compilado en modo debug. La firma puede cambiar entre ejecuciones; si Android no admite la actualización, desinstalar la versión anterior borra los valores locales. No se ha probado en un dispositivo físico.

## Herramientas
- Doble toque en ☷: queda el botón más los accesos de las herramientas activas; mantener pulsado y arrastrar mueve el panel. En modo oculto parpadea en verde ante avisos WA/WB y en rojo ante alarma. Los temporizadores siguen funcionando.
- Menú de seis herramientas con apartados directos para los dos cronómetros y los dos temporizadores. Lámpara: necesita el permiso de cámara, usa solo el flash, se apaga al cerrar el panel si fue encendida por él. Puede estar indisponible si otra aplicación usa la cámara.
- Calculadora ampliada (350 dp, limitada al ancho disponible), resultado verde grande, teclas de 56 dp. Copia el resultado o agrega un importe a una nota de texto. Al cerrarla, se restaura el ancho normal.
- Ajustes: permiso y conexión WA/WB, recuentos, reconexión manual y automática, prueba visual de ocho segundos (simulada) y selección de los cuatro niveles de batería.
- El indicador usa las notificaciones activas de ambos paquetes y agrupa resúmenes. Solo consulta contenido con autorización explícita. Puede incluir otros avisos aparte de los mensajes. Si no aparece, comprobar estado de conexión y recuentos en Ajustes. No está garantizado que MIUI mantenga el servicio conectado.
- La aplicación no usa Internet y guarda las notas en el dispositivo. Las notas no se sincronizan entre dispositivos.

## Notas rápidas
- Toca el texto para escribir; mantén pulsado para pegar, copiar, cortar o seleccionar mediante el menú de Android. Guardado automático y letra ajustable.
- Varias notas independientes: ‹ / ›, +, copiar, activar/desactivar y borrado confirmado. Las notas nuevas se activan al introducir texto.
- En modo mini aparece un icono por nota activa. Un toque abre la nota; − la minimiza, ✕ la finaliza (retira su icono, sin borrar el texto). Desliza horizontalmente si no caben todos los iconos.

## Accesos independientes y mensajes
- Modo mini: cada cronómetro y temporizador seleccionado, en marcha o con alarma tiene su propio icono. Toca para controlar solo ese instrumento. El temporizador vencido indica el retraso y parpadea hasta pulsar Finalizar, sin afectar los demás.
- Permisos o Ajustes → Ver mensajes y responder (desactivado inicialmente). Las notificaciones de WA y WB se separan por identificador de conversación si Android lo proporciona, o por aviso individual; si solo hay un resumen, se muestra un acceso agrupado.
- Toca un icono para consultar la vista previa, copiarla explícitamente a una nota nueva, abrir la conversación o responder si la notificación ofrece una acción de respuesta directa compatible.
- Biblioteca de respuestas personalizables: selecciona una plantilla para rellenar el borrador; solo Enviar ejecuta la acción. Si el aviso cambia de destinatario o deja de estar disponible se bloquea el envío; WhatsApp gestiona el envío efectivo.
- Por defecto no se guarda historial de mensajes ni borradores; el usuario puede activar el historial local de favoritos; la vista previa requiere panel activo y dispositivo desbloqueado. Solo se guardan notas explícitas y las plantillas de respuesta. No se requiere permiso de Internet.
- La pantalla principal conserva Activar / Desactivar aplicación y el apartado único de permisos.
- Antes de publicar comercialmente, establecer una firma de producción permanente; no almacenar claves privadas en el repositorio.

## Novedades 0.9
- Calculadora: historial local de operaciones válidas, con hora, expresión y resultado. Toca un resultado para recuperarlo; × borra una operación; Borrar todo requiere confirmar. Se muestran por páginas y no se limita el número guardado.
- Chats anclados: ancla desde una conversación compatible o crea un acceso manual en Chats anclados indicando WA/WB, nombre y número internacional. Los iconos permanecen sin avisos. Si existe una notificación identificable, abre su vista previa; de lo contrario, un número explícito permite acceder al chat mediante el enlace de WhatsApp. Si no hay número, solo se puede abrir directamente mientras exista el aviso compatible. Elimina el anclaje con × sin borrar la conversación. No se deduce un destinatario a partir del nombre.
- Biblioteca: menú Respuestas, pantalla principal o selector dentro de una vista previa. Busca, filtra por categoría/favoritas, crea o edita, duplica variantes, elimina respuestas. Se migran únicamente respuestas antiguas explícitamente guardadas, sin crear sugerencias en instalaciones nuevas.
- Campos dinámicos: {nombre}, {tiempo}, {importe}, {dirección} o un campo propio escrito entre llaves. Completar mensaje resuelve los campos; puedes ajustar la vista previa antes de copiar, compartir o usar texto en el chat.
- Archivos: elige hasta 12 imágenes/PDF por respuesta desde el selector de Android (25 MB por archivo). Se copian a almacenamiento privado de la app y se comparten mediante permisos temporales de lectura, sin permisos generales de almacenamiento ni de Internet. El menú Compartir de Android permite elegir la aplicación y destinatario; algunas apps podrían manejar el texto/adjuntos por separado. La respuesta directa de WA/WB continúa limitada a texto y notificaciones compatibles; nunca adjunta archivos automáticamente.
- Al desinstalar se pierden los archivos y datos locales. APK de prueba: firma de depuración distinta de las versiones anteriores.


## Novedades 1.0
- En Respuestas rápidas → Administrar categorías: crea categorías incluso vacías, consulta su cantidad de respuestas, renómbralas o elimínalas.
- Eliminar una categoría con contenido permite trasladar todas sus respuestas (incluidos archivos, favoritos, variantes y campos) a General o borrarlas definitivamente con confirmación. Los archivos que siguen referenciados por otras respuestas se conservan.
- General es la categoría predeterminada protegida. Desde el menú ⋯ de cada respuesta puedes moverla a otra categoría sin editar su contenido.
- Se conservan categorías y respuestas de la 0.9 cuando Android mantiene los datos de la instalación. No se permite duplicar nombres de categorías, independientemente de mayúsculas y minúsculas.


## Novedades 1.1
- Las instalaciones nuevas inician sin respuestas ni categorías sugeridas; General solo se muestra cuando contiene respuestas. Las respuestas guardadas se mantienen si Android conserva los datos del usuario.
- Ajustes reúne Contactos favoritos, Respuestas rápidas, permisos y avisos. El menú se oculta al seleccionar una herramienta.
- Los favoritos son independientes del anclaje. Permite guardar un nombre y número, abrir el historial local, anclar/desanclar o vincular explícitamente una notificación existente. Las notificaciones identificables de un favorito usan su alias; los avisos con identidad insuficiente permanecen separados y no se asocian por nombre.
- X cierra el chat, retira su icono y desancla sin borrar el favorito. Un aviso nuevo vuelve a mostrarse; − conserva el acceso.
- Los mensajes se dibujan como burbujas, a la izquierda para los remitentes identificados y a la derecha para las respuestas propias. Si no se conoce el remitente se indica, sin adivinar. Mantén pulsado un mensaje para copiarlo, llevarlo a una nota u ocultarlo/eliminarlo localmente.
- Ajustes → Guardar historial local de favoritos (desactivado por defecto). Guarda solo el texto de las notificaciones visibles mientras el panel está activo, con permiso, vistas previas activadas y dispositivo desbloqueado; incluye respuestas entregadas explícitamente a WA/WB para enviar. No confirma entrega real ni lee el historial de WhatsApp. Desactivar deja de guardar, pero conserva el historial existente hasta borrarlo. No accede a archivos completos de mensajes ni a chats antiguos. El borrado local no elimina mensajes de WA/WB.
- Historial local de favoritos y mensajes individuales se pueden borrar manualmente. El texto guardado se mantiene en el almacenamiento privado de la app (sin Internet ni copias automáticas). La visualización requiere dispositivo desbloqueado.

## Novedades 1.2
- La pantalla principal agrupa Respuestas rápidas, Contactos favoritos, Notas e Historial de calculadora en Mi espacio. Permisos y Activar/Desactivar aplicación permanecen separados.
- Se puede administrar estos contenidos sin iniciar el panel. Se reutilizan los datos locales existentes; no hay bibliotecas duplicadas. Los anclajes y notas activas se reflejan en el modo mini.
- Las notas se editan directamente con guardado automático; favoritos permiten abrir chat con número, anclar/desanclar, editar y consultar o borrar historial local. El historial de calculadora permite copiar resultados, eliminar operaciones o borrar todo con confirmación.
- Mientras se administra Mi espacio o la biblioteca a pantalla completa, se oculta la vista flotante para dejar espacio al teclado y a los controles; al salir se restaura. Los cronómetros, temporizadores, avisos y alarmas siguen funcionando mientras el servicio está activo.

## Novedades 1.3
- Un botón multifunción: toque simple (tras la espera del doble toque de Android) abre/cierra el menú, mantener pulsado hasta vibrar y arrastrar mueve, doble toque minimiza/restaura. En mini el toque simple restaura y abre el menú.
- Los dos cronómetros y dos temporizadores muestran sus tiempos en vivo en modo mini; azul para cronómetro, dorado para regresiva y rojo intermitente para retraso. MM:SS hasta una hora, HH:MM:SS a partir de una hora. Toca el tiempo para abrir controles.
- Título opcional editable sobre cada instrumento, guardado localmente.
- El vencimiento no detiene el temporizador. El retraso aumenta con prefijo +. Cada alarma sonora dura cinco segundos una sola vez por ciclo; Finalizar detiene y retira ese temporizador, conservando título y duración configurada para reutilizarlo. Cerrar la app explícitamente pausa los tiempos, incluso el retraso; al reabrirlo el estado vencido permanece visible hasta finalizar.

## Novedades 1.4
- Panel normal compacto cuando solo se muestra hora, batería y menú; se adapta al ancho necesario de las herramientas. Menú y apartados no se superponen.
- Cronómetros y temporizadores abren directamente su apartado con dos instrumentos independientes; cerrar el apartado no detiene nada. Iniciar crea su acceso activo; pausarlo mantiene ese acceso, Finalizar lo retira y prepara el instrumento para otro uso.
- Notas: mayor espacio de texto, navegación y creación en controles pequeños, copiar y papelera mediante iconos, borrado confirmado.
- Accesos activos: el botón dorado de la lámpara permanece junto al menú mientras el flash esté encendido. Un toque solicita apagarlo, y desaparece cuando el flash se apaga.
- Los instrumentos se muestran antes de notas y chats; los que están en pausa se identifican con Ⅱ. Los accesos se desplazan horizontalmente si no caben. El aviso rojo de batería se puede silenciar con un toque independiente de los temporizadores.


## Novedades 1.5
- Nueva identidad FLAY – Tu plataforma de trabajo. El identificador Android permanece igual para permitir actualización sin pérdida de datos cuando Android acepta la misma firma.
- Icono de escritorio F dorada, ventanas superpuestas como botón multifunción normal y cuatro cuadros como acceso multifunción mini; un toque en mini abre solo las herramientas, sin hora ni batería. Los accesos activos siguen visibles. Doble toque restaura/cambia de modo y mantener pulsado permite arrastrar.
- Cronómetro: un toque arranca el primer espacio libre. Temporizador: abre un selector compacto de 15/30/45 minutos, ajuste −/+ de cinco minutos y Aceptar inicia el primer espacio libre. No reemplaza tiempos activos, pausados ni vencidos; si ambos están ocupados, muestra sus controles. En mini, el inicio vuelve a los accesos activos; en normal muestra los controles. Los títulos se pueden editar después de iniciar.
- El editor de duración usa el mismo selector, sin teclado. Duración mínima 1 minuto; máxima 99 h 59 min. Modificar tiempo de un temporizador pausado e iniciar con Aceptar reinicia ese ciclo. El retraso, la alarma de cinco segundos y la señal visual se conservan.


## Novedades 1.6
- Doble toque en la hora alterna Compacto, Normal y Ampliado; Ajustes → Tamaño del panel permite elegirlos también desde modo mini. Se guarda el tamaño y se aplica a hora, batería, botón e instrumentos activos. Los apartados de herramientas mantienen sus dimensiones y el panel respeta el ancho disponible.
- En modo normal los accesos activos aparecen en una sola fila bajo la hora y batería. En mini se mantienen junto al botón. La fila se oculta si no hay acciones. WA/WB, notas, favoritos, lámpara e instrumentos conservan sus accesos, sin duplicar la fila de avisos. La prueba simulada sigue disponible.
- Iniciar cronómetro o aceptar la duración de un nuevo temporizador cierra el menú sin cambiar el modo. Los tiempos aparecen inmediatamente en la fila activa.
- Tocar un cronómetro activo muestra el tiempo y título editable, con Finalizar como única acción. Tocar otra vez su acceso lo oculta sin detenerlo. Mantener pulsado un acceso de tiempo permite acceder a los controles completos (pausa, reinicio y demás opciones), sin iniciar otro instrumento.
- Los datos y el identificador de la app se conservan; la firma debug puede cambiar entre compilaciones.


## Novedades 1.7
- Cronómetro activo: Pausar/Continuar y Finalizar. Long press conserva controles completos.
- Recordatorios locales por fecha y hora, notificación sonora (si Android lo permite), icono activo al vencer, Atendido y cancelación. El aviso de Android utiliza alarma inexacta y puede retrasarse en reposo; no se garantiza la entrega con restricciones del sistema, permiso denegado o app forzada a detenerse.
- Accesos directos: elige aplicaciones con actividad de lanzamiento, sin permisos de acceso a sus contenidos.
- Captura manual de pantalla mediante permiso del sistema y servicio de proyección de una sola imagen; se oculta el panel, guarda PNG en la galería y ofrece ver/compartir. Android puede bloquear contenido protegido. No se hace grabación ni captura automática. Android 8/9 solicitan permiso de almacenamiento para guardar.
- Ajustes → Organizar herramientas: arrastra iconos para ordenarlos, elige los visibles, restablece la distribución. Ajustes siempre permanece accesible.
- Conversaciones WA/WB: panel a pantalla completa respetando barras del sistema. Opciones secundarias bajo ⋯, mensajes con espacio flexible, respuesta y respuestas rápidas abajo. Al minimizar recupera el modo y posición anteriores. Solo se ven avisos locales disponibles; no se accede al historial completo de WhatsApp.
