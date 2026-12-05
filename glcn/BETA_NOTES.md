## Beta

Versión de pruebas de OwnTV Fanart. Se instala al lado de la normal.

- 💛 La tarjeta de la estrella de GitHub muestra un solo código (GitHub); el Ko-fi sigue en Acerca de › Comunidad.

- 📝 Acerca de y la bienvenida del primer arranque ya no dicen «reproductor IPTV»: «Tu propio reproductor para Android TV» / «Tu propio reproductor de TV».

- 🆕 Etiquetas «Nuevo» en Ajustes al día: llevan lo que llegó el 28 nov (Apariencia, formas de la barra superior y del menú lateral, foco fijo, respuesta ágil, Estanterías y TheIntroDB). La tarjeta de cada grupo mantiene «Nuevo» mientras quede dentro algún ajuste nuevo sin abrir.

- 🖼️ «Sincronizar ahora» en una lista vuelve a descargar los logos de sus canales: los picons nuevos del deco (mismos nombres de archivo) se ven sin borrar la caché. En una guía, igual con sus logos. Las actualizaciones automáticas no lo hacen.
- ⚡ **Smoother menus on every box** — the soft glow under focused cards and panels was blurred again on every frame of every move; it is now made once and reused. On weaker boxes the graphics chip spent most of each frame there.
- 🖼️ **No more blocky backdrops** — a small guide picture stretched across the screen showed as big pixel blocks; it is softened now, and backdrops always load in full colour (the light mode's banding is gone there).
- ⚡ **Settings opens a group without freezing** — a group's page is built a few rows per frame, the ones in view first, instead of all at once (on slow boxes that froze the screen for up to a second).
- 🔎 **Playback report: how the app ended, on Android 10 and older too** — a run that ended without closing is noted with the time, the screen and whether it was in use, so a freeze the system closed can be told from a normal clean-up.

- 🗂️ Las copias de seguridad que guardas en una carpeta llevan fecha y hora en el nombre (`owntv-backup-2026-11-30_1938.own`): ya no sustituyen a la anterior. La app original también las restaura.

- 🔁 Copia automática semanal (Ajustes › Copia de seguridad, desactivada al principio): repite la carpeta, el contenido y los perfiles de tu última copia a mano, sin contraseña, en la subcarpeta OwnTV-auto; se guardan las 5 últimas y las tuyas no se borran nunca.

- 🪟 Rediseño de ventanas, paso 1 (confirmaciones y avisos): esquinas 28, título con la letra de títulos, icono junto al título según la acción (salir, avisos en ámbar), botones en píldora y pie con las teclas del mando. Solo en la beta: Más › Acerca de › «Ventanas: Nuevas / Como antes» para compararlas.

- 🪟 Rediseño de ventanas, paso 2 (hojas laterales): las listas de opciones fuera de Ajustes y los menús del reproductor (audio, subtítulos, velocidad, temporizador, zoom, calidad, fuentes) entran desde la derecha a toda altura, con lo de detrás a la vista; la fila con foco es una píldora rellena con el acento y abajo van las teclas del mando. En modo accesible solo aparecen (sin deslizar); en modo ligero, sin sombra.

- 🪟 Rediseño de ventanas, paso 3 (menús contextuales): filas algo más altas y redondeadas; lo que quita o borra (ocultar, quitar del historial, quitar de la categoría o de Seguir viendo, borrar subtítulos) en el color de peligro.

- 🪟 Rediseño de ventanas, paso 4 (ventanas propias): el panel de películas y series (Información, Audio, Subtítulos…) a 24 de los bordes como las demás hojas, con filas redondeadas y las teclas del mando abajo; el selector de acento, el filtro de Deportes, los fondos de pantalla y los canales recientes con las mismas esquinas que el resto.

- 🪟 Rediseño de ventanas, paso 5 (tarjetas): siguen con el anillo separado y crecen al tener el foco; en modo ligero ya no crecen (solo el anillo), para que el foco vaya más suelto en equipos modestos.

- 🎬 Al retomar una película o un episodio con mpv ya no salta a ExoPlayer tras unos 30 s: la app lo daba por congelado porque mpv empieza en el fotograma clave anterior al punto guardado (unos segundos antes), aunque se estaba viendo bien. Ahora el avance se mide segundo a segundo.

- 🎬 Panel de películas: con la pestaña Capítulos, «Ajustes» ya no se corta en el borde (las pestañas se desplazan y van algo más juntas).

- 🔎 Informe de reproducción: cuando una película parece congelada en mpv, apunta lo que mpv ve en ese momento (reloj, audio, caché, pausa) para encontrar la causa.

- ⏭️ Un episodio que pasa de mpv a ExoPlayer ya no salta solo al siguiente: durante el minuto posterior al cambio, un «final» no se da por bueno. El informe apunta cada final de película o episodio (posición, duración y reproductor).

- ▶️ Un episodio o película ya vista empieza desde el principio. Antes «Continuar» lo abría en su último segundo: mpv se quedaba sin imagen, pasaba a ExoPlayer y este lo daba por terminado al momento.

- 🎞️ Un vídeo que la TV no decodifica por hardware (AV1 en la SHIELD) ya no pasa a ExoPlayer, que solo daba sonido: se queda en mpv. Si mpv arranca sin salida de audio con el passthrough activado, reintenta con el sonido decodificado.

- 🔁 Copia automática semanal: la fila se puede seleccionar siempre. Mientras no haya una copia a mano, explica que hay que hacer antes una con «Archivo en este televisor».

- 🪟 Rediseño de ventanas, paso 6: el menú de pulsación larga (canales, películas, series, guía) se abre al lado del elemento con foco y a su altura. Lo que quita o borra va al final, tras una línea, en el color de peligro (si no has reordenado tú el menú). En Alba (de día), las hojas y menús son blancos casi sin transparencia. Los avisos breves salen abajo a la izquierda, sin tapar el foco. Todo con «Ventanas: Nuevas»; «Como antes» lo deja como estaba.

- 🪟 El menú de Canales recientes en Inicio también se abre al lado del canal, y «Quitar» y «Borrar todos» van en el color de peligro.

- 🃏 Rediseño de ventanas, paso 7 (tarjetas): unas mismas esquinas en toda la app — ventanas 28, tarjetas 22 (pósters, episodios, canales de Inicio, cine de Live TV, deportes, extras y relacionados de la ficha), filas 18, y botones y píldoras redondos. Un mismo fondo de reposo para las tarjetas. Las ventanas centradas aparecen subiendo en 0,2 s (solo fundido en modo accesible; al momento con las animaciones desactivadas). Todo con «Ventanas: Nuevas».

- 🌤️ Detalles del programa en modo claro: los días, el programa en emisión y sus botones ya no son bloques oscuros con texto oscuro; siguen el tema claro.

- 🎞️ Pasarela: el cartel abierto deja aire a ambos lados y ya no se pega a los vecinos al crecer con el foco.

- 🎄 Sonido de Navidad al abrir: «Jingle Bells» completo en celesta, con acordes suaves, un bajo y cascabeles de trineo, en lugar de seis notas iguales.

- 🔤 Logos de películas en modo claro: el brillo o la raya de color que traen algunos logos hechos para fondo oscuro (la sombra azul de Divergente) se desvanece al pasar las letras a oscuro; las letras de color sólido se mantienen.

- 🖼️ Selectores con miniaturas fieles (con «Ventanas: Nuevas»): Aspecto dibuja cada tema como un Inicio en pequeño con su foco (contorno en degradado o anillo), su fondo y su cristal, en el modo que tengas; Modo y Fondo pasan a miniaturas (Automático mitad día, mitad noche). Diseño de Películas y Series, Diseño de TV en directo y «TV en directo se abre en» muestran cada pantalla reconocible (menú, barra y colores de tu tema). El elegido lleva ✓ sin rellenar la tarjeta; el foco del mando es un anillo.

- ⚡ Arranque más ágil (primera tanda; mídelo con un informe):
  - Las filas de Inicio empiezan a leerse mientras la app arranca, en paralelo, en lugar de esperar a que la pantalla esté montada.
  - Lo pesado del arranque espera a un momento tranquilo (unos segundos sin pulsar el mando): la precarga de la guía, la sincronización de inicio, el enlace automático de guías, los logos de la guía, el estado de Emby y los deportes. Nada se salta: solo va un poco después.
  - Las sincronizaciones largas y la escritura de la guía hacen pausas breves entre tandas mientras usas el mando.
  - Como mucho dos imágenes se decodifican a la vez, para dejar procesador a los menús.
  - El informe trae más marcas de arranque (shell-enter, shell-viewmodels, startup-sync, guide-match) para seguir afinando.

- 🎨 Aspecto nuevo (con «Ventanas: Nuevas»): hoja lateral y la propia app como vista previa. Al moverte por los temas la pantalla de detrás cambia al momento; OK lo deja puesto (✓) y al salir de la lista o con Atrás vuelve al que tenías. Cada tema: nombre, una línea y una muestra pequeña con su fondo, su foco y su color. Modo y Fondo, tres botones cada uno. Personalizar y Otros estilos, abajo.

- ⏱️ Dos marcas más en el informe de arranque (pre-shell y frame-after-ready) para localizar los ~2 s que faltan.

- 🎯 Aspecto: el foco toma al instante el color del tema sobre el que estás (también los temas con degradado); el fondo y el resto de la vista previa siguen cambiando tras la breve espera. El foco ya no se queda con el color del tema anterior ni con el de cuando abriste la hoja.

- 🖼️ Info del programa: el logo del canal se ve con sus colores originales también en modo claro (lo blanco ya no pasa a gris).

- 🎞️ Info del programa: el cambio de canal con ◀ ▶ es un fundido con un desplazamiento corto y ya no se traba. La página nueva se prepara sin verse y entra después; la anterior desaparece del todo.

- 📺 Tira de canales: con ▼, «A continuación» muestra 5 programas por canal (antes 3); la ficha de la derecha sube para dejarles sitio.

- ✅ VLC y otros reproductores externos: un capítulo o película visto hasta el final, dejando que termine solo, se marca como visto (VLC cerraba sin decir dónde se quedó y no se guardaba nada).

- 🌫️ TV en directo (diseño Cine): sin halo ni sombra detrás del título y la sinopsis, en tema claro y oscuro; el texto va directamente sobre la página.

- 📺 Series › Seguir viendo: la serie vuelve a salir la primera tras acabar un capítulo, aunque luego empieces el siguiente y no llegue a abrirse (esos arranques de pocos segundos ya no cuentan).

- 🎯 Series: al volver de la ficha de una serie abierta desde «Seguir viendo», el foco vuelve a esa tarjeta y no al póster de la fila de abajo.

- ⬛ TV en directo y Guía: al entrar desde Inicio ya no sale una franja negra detrás de la página hasta enfocar un canal (la vista previa se dibuja ahora con la página).

- 🔬 Películas y series: al dejar un título en pantalla, la app lee la cabecera del archivo (contenedor, vídeo, HDR/Dolby Vision, cada pista de audio y subtítulos) y la compara con lo que admiten la SHIELD, la tele y la barra. Por ahora va al informe de reproducción (Más › Registro de errores › Exportar) y a «Informar de este flujo»; es la base para elegir el reproductor sin probar y fallar.

- 🧾 Informe de reproducción: incluye el mapa del equipo (decodificadores de vídeo, formatos de audio que acepta el HDMI, HDR y frecuencias de la pantalla).

- 🎬 Reproductor: si la ficha técnica dice que la SHIELD no tiene decodificador por hardware para el vídeo (AV1, por ejemplo), empieza directamente en mpv por software, sin pasar antes por ExoPlayer.

- 🖼️ mpv por software a 10 bits: si la GPU admite texturas de 16 bits, se pintan los 10 bits tal cual; si no, se convierten a 8 bits. Antes podía quedarse en audio con pantalla negra.

- 🔬 Seguir viendo (Series): al enfocar una tarjeta se lee la ficha del capítulo en el que estás. El informe dice además qué imagen pinta mpv de verdad y qué admite la GPU.

- 🌈 Mapa del equipo: ahora encuentra el decodificador Dolby Vision de la SHIELD (antes salía «ninguno») y sabe que no decodifica H.264 de 10 bits por hardware (esos archivos van directos a software). Al convertir 10 bits a 8 se activa el deband para evitar bandas en degradados.

- 🧭 Películas y series: el reproductor se elige con la ficha técnica del archivo y no por su nombre. ExoPlayer para Dolby Vision, 4K, HDR y sonido Atmos/TrueHD/DTS-HD si la barra lo acepta; mpv para lo que ExoPlayer no sabe leer, VC-1, DivX/Xvid y subtítulos ASS con estilo. El informe dice qué motor eligió y por qué.
- 🔐 Las funciones ocultas (fila de Apps, arranque automático) ya no se activan solo con el gesto: el gesto pide un código de acceso, y sin él no se activa nada. Se desactivan con el mismo gesto, sin código.
- 🎞️ Películas y series: si la tele no tiene ningún decodificador para el vídeo (por ejemplo AV1 en la SHIELD), ExoPlayer lo pasa a mpv en cuanto lee el archivo, en lugar de quedarse con sonido y pantalla en negro.
- 🔐 Arreglado: al poner el código correcto no se activaba nada, porque la casilla se cerraba antes de terminar la comprobación.
- 🎯 Galería de diseños (TV en directo, Películas…): el foco ya no se sale de la ventana ni dibuja un marco doble; la tarjeta enfocada se ilumina dentro de su sitio.
- 📐 Pasarela (Películas y Series): más margen abajo; el título de la tarjeta abierta ya no queda pegado al borde de la pantalla.
- 🔍 Canales SD: los que se llaman «SD» o que la app ya ha visto en 576 líneas o menos se abren en mpv con imagen mejorada: desentrelazado a 50 imágenes por segundo, menos bandas y reescalado con RAVU-Lite por la gráfica. La primera vez que abres un canal SD sin «SD» en el nombre la app aprende que lo es; desde la segunda sale mejorado.
- 🔐 Código de acceso: la comprobación usa ahora un cálculo que da lo mismo en cualquier Android, y si el código no es correcto sale «Código incorrecto».
- 🔍 Canales SD: si un canal resulta ser SD sin decirlo en el nombre, se reabre al momento en mpv con la imagen mejorada (solo esa primera vez; después ya se abre así).
- 📺 Inicio: al volver de ver un canal, Canales recientes vuelve a la primera tarjeta (el último canal visto), a la izquierda del todo.
- 🪟 Info del programa: la ventana del canal es más grande (un tercio de la pantalla, en cualquier tamaño de TV) y la imagen encoge hasta ella con una animación más suave, sin tirones; los datos técnicos se muestran ahora a la izquierda.
- ✨ Canales SD, más mejora: en una TV 4K la imagen se dibuja a 4K (antes se quedaba en 1080 y se perdía casi todo el reescalado); se limpian los bloques y el ruido del MPEG antes de reescalar y se añade nitidez adaptativa. Cada caja recibe lo que puede mover y, si pierde fotogramas, baja de nivel sola y lo recuerda. En «Información técnica» aparece la fila «Imagen» con lo que se está aplicando.
- 🏷️ Los canales 720×576 se marcan como 576p (antes 480p).
- 🔄 Actualizar desde la app: al terminar de instalarse, la app se vuelve a abrir sola (en Fire TV se quedaba en el menú del sistema y parecía que había fallado).
- 📐 Info del programa: la ventana sube a la altura del logo y los paneles de la derecha ya no se salen por abajo; si uno no cabe entero, no se muestra.
- 🔬 Canales SD: botón «SD mejorado / SD original» en la barra del reproductor para comparar la mejora en el mismo fotograma; en cajas potentes (como la SHIELD) el reescalado pasa a FSRCNNX, una red neuronal pequeña que reconstruye mejor los bordes, y la nitidez es algo más fuerte. La fila «Imagen» de los datos técnicos ahora cabe entera.
- 🔧 El botón de comparar SD es ahora un icono ✨ como los demás (su nombre y estado salen al enfocarlo), para que quepan todas las herramientas.
- 🧽 Canales SD: la limpieza de bloques y ruido no llegaba a activarse (el filtro estaba mal escrito); ahora sí. FSRCNNX vuelve a probarse en la SHIELD: en canales entrelazados trabaja a 25 imágenes por segundo en vez de 50 para no perder fotogramas. La etiqueta de resolución pone «576p → 4K» mientras la mejora está activa.
- 🧹 Canales SD: FSRCNNX se retira (en la SHIELD 2017 perdía fotogramas y convertía el ruido de la señal en una textura de «pintura»). En su lugar, una limpieza en la gráfica que suaviza el ruido y los bloques sin tocar los bordes, antes del reescalado RAVU-Lite; la nitidez vuelve a ser suave.
- ✨ TV en directo (diseño de tarjetas): las tarjetas tienen ahora el mismo efecto que en Inicio al enfocarlas — la imagen se acerca, la cruza un reflejo y un brillo recorre el borde.
- 🖼️ Logo propio para cada lista: Ajustes › Listas › (opciones de la lista) › Logo. Se elige entre los logos de sus canales (con buscador) o una dirección de imagen; en automático, las listas llamadas Emby, Jellyfin o Plex muestran ya el logo del servicio en el selector de listas.
- ⚡ **Big lists no longer bog the box down at start** — the guide's silent auto-match scored every channel of the list against the whole guide, hidden countries included, and did it again at every launch; on a worldwide list a Fire TV Stick spent 20 minutes on it, with memory at its limit. It now skips the categories you hid and runs once per list update.
- 🖼️ Selector de listas: el logo de Emby se veía blanco sobre fondo claro y diminuto; ahora usa la versión para fondo claro cuando toca y las casillas son más anchas.
- 🎬 Películas y series: la ficha muestra ahora quién la dirige (películas) o quién la creó (series), encima del reparto. Las fichas ya guardadas se completan solas la próxima vez que se abren.
- 🔄 Incorporado lo último del autor original (OwnTV 5.2.3 y núcleo 1.0.73, con libmpv 2026.12.0):
  - Guardar historial por perfil y por sección (TV en directo, Películas, Series) en Ajustes › Viendo y grabando; «Permitir descargas» también se mueve ahí.
  - TV en directo: la tarjeta «Ahora / A continuación» y las filas cambian de programa a la hora en punto aunque no muevas el foco.
  - Catch-up: abre por la vía directa (como una película) y mantiene la duración del programa en la barra.
  - Pausa y rebobinado en directo con canales HLS cifrados (AES-128); arreglos de portales Stalker y del sonido envolvente.
  - Botón de saltar «Primeros 30 segundos»; si una película no se puede abrir, el reproductor se cierra y lo dice.
- 🪟 Ventanas nuevas para todos: se quita de la beta el botón «Ventanas: Nuevas / Como antes» de Acerca de.
- ⏭️ Saltar intro: no aparece si la intro dura menos de 10 segundos (series como «Él y ella», con solo un rótulo de unos segundos).
- 🎞️ Ventana de «Siguiente episodio» rehecha con el aspecto de las ventanas nuevas: imagen del episodio con la cuenta atrás llenándose debajo, temporada y episodio, título y dos botones claros («Reproducir ahora» y «Cancelar» o «Ver créditos»). La marca de cerrar que se veía como un punto ya no está.
- 🖼️ Picons con su color de verdad: en el tema claro ya no se vuelve gris lo blanco de los logos; los que llevan blanco se ponen sobre una pequeña placa oscura para que se lean.
- ⚽ Deportes: en la tarjeta grande de «En directo ahora» un nombre largo ya no echa fuera el escudo del visitante; la pestaña «Minuto a minuto» no aparece vacía en competiciones de las que ESPN no da el minuto a minuto (Primera FEB): la ficha abre en lo que sí hay.
