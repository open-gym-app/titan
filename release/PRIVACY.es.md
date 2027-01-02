# Política de privacidad de Titan

*Vigente desde el 1 de enero de 2027. También disponible en [English](PRIVACY.md), [français](PRIVACY.fr.md) y [português (Brasil)](PRIVACY.pt-BR.md). En caso de discrepancia, prevalece la versión en inglés.*

Titan es un diario de entrenamiento para Android. Es gratuito, de código abierto y lo
desarrollan voluntarios. Esta política cubre la app Titan (`app.titan.gym`) tal como se
publica en Google Play y se compila desde su repositorio de código.

## En resumen

- Titan **no recopila nada**. No hay cuenta, ni estadísticas de uso, ni informes de fallos,
  ni publicidad.
- La app **no puede conectarse a internet**. No solicita el permiso `INTERNET` de Android, así
  que el sistema no le deja abrir ninguna conexión de red.
- Todo lo que registras se queda **en tu teléfono**, en el almacenamiento privado de la app.
- Tus datos solo salen del teléfono cuando **tú** los exportas, al lugar que **tú** eliges.
- Puedes **borrarlo todo** en cualquier momento desde la app.

## Qué guarda la app, y dónde

Titan guarda en tu dispositivo lo que necesita un diario de entrenamiento:

| Qué | Ejemplos |
| --- | --- |
| Entrenamientos | sesiones, ejercicios, series, pesos, repeticiones, distancias, tiempos, desnivel, pasos, esfuerzo (RPE), descansos, calorías, tu valoración del entrenamiento, frecuencia cardíaca (solo si un archivo que importas la contiene, o si permites que Titan la lea de Health Connect), notas |
| Tu biblioteca y tus plantillas | ejercicios personalizados, notas de ejercicios, plantillas de entrenamiento |
| Datos corporales | peso, porcentaje de grasa, medidas corporales (cintura, brazos, etc.), fotos de progreso |
| Progreso | récords, puntos de experiencia, nivel, rachas, misiones, logros, coleccionables |
| Ajustes | unidades, tema, objetivo, nivel, objetivo semanal, temporizador de descanso, días y hora de los recordatorios, barra y discos |

Todo ello se guarda en la base de datos, los archivos de ajustes y la carpeta de fotos privados
de la app, que Android no deja leer a ninguna otra app.

Si activas la **Copia automática semanal** (Ajustes › Copia de seguridad y restauración), la
app también escribe una vez por semana un archivo de copia en su propia carpeta de copias, la
misma en la que escribe **Exportar una copia de seguridad**. Conserva las tres más recientes y
borra las anteriores. Cuando esas tres son demasiado grandes para restaurarse, conserva también
la más reciente que sí se puede restaurar. En Android 11 y versiones posteriores, que impiden
el acceso de otras apps a esa carpeta, está en el almacenamiento compartido del dispositivo
(`Android/data/app.titan.gym/files/backups`). En Android 8 a 10, donde otras apps con acceso al
almacenamiento podrían leer esa ubicación, la carpeta está en cambio en el almacenamiento
interno privado de la app, y una copia solo sale de ella cuando usas **Compartir** o **Guardar
una copia…** en Ajustes › Copia de seguridad y restauración. Esos archivos se quedan en el
teléfono, y Android los borra cuando desinstalas la app.

### Fotos de progreso

Las fotos de progreso son opcionales. **Hacer una foto** abre tu app de cámara, y **Elegir de
la galería** abre el selector de Android, que solo le da a Titan la imagen que eliges. Titan no
solicita ningún permiso de cámara ni de almacenamiento. Guarda su propia copia de la imagen en
su almacenamiento privado, sin los metadatos que añade una cámara, como el lugar donde se hizo.
De esos metadatos solo lee la fecha y la orientación de la imagen. La imagen de tu galería no
se modifica, y tu app de cámara puede guardar su propia copia.

Las fotos de progreso nunca forman parte de una copia de seguridad, y la app no tiene forma de
enviarlas a ningún sitio. Puedes borrar cada una en la app.

### Datos de salud

El peso, la grasa corporal, las medidas corporales, las fotos de progreso, las calorías y la
frecuencia cardíaca son datos de salud. Titan los usa solo para dos cosas: mostrarte tus
propios registros y su evolución y, con tu peso, estimar las calorías que quemaste en un
entrenamiento. Titan no mide la frecuencia cardíaca. Guarda la que contiene un archivo que
importas, no la muestra y no la usa para nada más que tus propias copias de seguridad. Si lo
permites, lee la frecuencia cardíaca media y máxima que otras apps guardaron en Health Connect
durante un entrenamiento, las muestra en el resumen de ese entrenamiento y las incluye en tus
copias de seguridad. Los datos de salud nunca se transmiten, venden ni usan con fines publicitarios, y
solo se comparten con Health Connect en tu teléfono, si lo conectas, como se describe a
continuación.

**Health Connect.** Titan puede intercambiar entrenamientos, tu peso, tu grasa corporal y las
calorías que quemaron tus entrenamientos con Health Connect, escribir en él la distancia, la
elevación ganada y los pasos de tu cardio, y leer de él la frecuencia cardíaca que otras apps
registraron durante tus entrenamientos. Health Connect es
el almacén de salud de Android que está en tu teléfono y que también usan otras
apps de deporte. Está desactivado hasta que lo conectas en Ajustes › Datos y privacidad ›
Health Connect y lo permites en la ventana de Health Connect, y puedes desconectarlo en
cualquier momento, ahí o en Health Connect. Una vez conectado:

- Cuando terminas un entrenamiento, Titan lo escribe en Health Connect como una sesión de
  ejercicio: su tipo, cuándo empezó y terminó, su nombre y sus notas.
- Si aceptas compartir tus series, y Health Connect en tu teléfono puede guardarlas, la sesión
  también contiene cada serie completada: el tipo de ejercicio, cuándo la marcaste, sus
  repeticiones, peso y RPE. Una serie sin duración se escribe como el segundo anterior a
  marcarla. Un entrenamiento importado desde el archivo de otra app no dice cuándo se hicieron sus
  series, así que sus horas se estiman, repartidas de forma regular a lo largo del entrenamiento.
  Conectar después de leer la explicación de Titan supone aceptarlo; si ya estabas conectado
  antes de que Titan compartiera series, no se escribe nada de ellas hasta que aceptes en la
  pantalla de Health Connect, donde también puedes dejar de hacerlo. Dejarlo se aplica a lo que
  Titan escriba desde entonces.
- Si ese entrenamiento tiene calorías, la estimación de Titan o la cifra que introdujiste o importaste, Titan
  las escribe junto a la sesión como calorías totales quemadas, en el mismo intervalo. Cuando
  cambias la cifra en Esfuerzo, en el resumen del entrenamiento, Titan la reemplaza, y cuando la
  borras, Titan la retira. Titan nunca escribe calorías de un entrenamiento que importó de Health
  Connect, ni una cifra que leyó de Health Connect.
- Por cada serie de cardio de ese entrenamiento que tenga duración, Titan escribe la distancia,
  la elevación ganada y los pasos que registraste, cada uno en el tiempo que duró la serie, junto
  a la sesión. Para reemplazarlos o quitarlos más tarde, Titan solo vuelve a leer los que escribió
  él mismo. Donde tu teléfono o tu reloj contaron los mismos minutos, los totales de Health
  Connect se quedan con la cifra de una sola app, según el orden que das a tus apps en Health
  Connect, en lugar de sumarlas.
- Cuando abres el resumen de un entrenamiento, y cuando importas entrenamientos, Titan lee las
  calorías totales quemadas que otras apps, como tu reloj, guardaron en Health Connect durante
  ese entrenamiento. Toma la cifra de una sola app, nunca la suma de dos, y nunca vuelve a leer
  la suya. Esa cifra sustituye la estimación de Titan y se indica que viene de Health Connect;
  nunca sustituye una cifra que introdujiste o borraste, ni una que importaste desde un archivo.
  Para un entrenamiento importado de Health Connect, Titan también vuelve a leer su sesión de
  ejercicio cuando abres su resumen, para tomar la cifra de la app que lo registró.
- En esos mismos momentos, Titan lee la frecuencia cardíaca media y máxima que otras apps, como
  tu reloj, guardaron en Health Connect durante ese entrenamiento, y las muestra en el resumen
  del entrenamiento. Una lectura posterior, con más mediciones de tu reloj, las reemplaza. Titan
  nunca escribe frecuencia cardíaca en Health Connect.
- Cuando eliges **Importar los últimos 30 días** en Entrenamientos, Titan lee las sesiones de
  ejercicio que otras apps guardaron en Health Connect en los últimos 30 días y las añade a tu
  historial.
- Cuando eliminas un entrenamiento de tu historial, Titan quita de Health Connect la sesión de
  ejercicio, las calorías, la distancia, la elevación ganada y los pasos que había escrito para
  él. Un entrenamiento que Titan importó de
  Health Connect solo se quita de tu historial: se queda en Health Connect, y Titan guarda su
  identificador de Health Connect, en tu teléfono y en tus copias de seguridad, para que la
  próxima importación no lo traiga de vuelta.
- Cuando registras, editas o borras una medición, o la importas desde el archivo de exportación
  de otra app, Titan escribe su peso y su grasa corporal en Health Connect, o los retira, con
  el momento en que la tomaste. Tus otras medidas (cuello, hombros, pecho, cintura, cadera,
  brazo, antebrazo, muslo, pantorrilla) y tus notas no se escriben.
- Cuando eliges **Importar los últimos 30 días** en Peso y grasa corporal, Titan lee los pesos y
  las mediciones de grasa corporal que otras apps guardaron en Health Connect en los últimos 30
  días y los añade a tus mediciones.
- Cuando eliges **Compartir entrenamientos anteriores** en Ya registrado, y hasta cuándo,
  Titan escribe en Health Connect los entrenamientos, pesos y grasa corporal que registraste
  antes de conectar, lo mismo que escribe de los que registras ahora. Los entrenamientos que
  importaste desde el archivo de exportación de otra app se quedan fuera salvo que los marques,
  porque esa app puede haberlos escrito ya en Health Connect. Titan nunca lo hace por su cuenta, y
  puedes detenerlo cuando quieras; lo que ya escribió se queda en Health Connect.

Cada uno de estos intercambios necesita su propio permiso, que concedes o rechazas en la
ventana de Health Connect. Titan solo lee y escribe sesiones de ejercicio, peso, grasa
corporal y calorías totales quemadas, solo escribe distancia, elevación ganada y pasos, y solo
lee la frecuencia cardíaca. No escribe tu frecuencia cardíaca, no lee la distancia, la elevación
ni los pasos de otras apps, y no lee ni escribe ningún otro dato de Health Connect. Health Connect está en tu
teléfono, así que nada de esto sale de él. Los datos que Titan lee de Health Connect solo se
usan para mostrarte tu propio historial, y nunca se transmiten, venden, comparten ni usan con
fines publicitarios. Lo que Titan escribe en Health Connect pueden leerlo allí las otras apps a
las que se lo hayas permitido, según sus propias condiciones; puedes verlo y borrarlo en Health
Connect.

## Qué no hace la app

- **No recopila datos.** Ni el proyecto Titan ni nadie más recibe tus datos. No tenemos
  ningún servidor que pudiera recibirlos.
- **No accede a la red.** La app no solicita el permiso `INTERNET`. Sí solicita
  `ACCESS_NETWORK_STATE`, que añade la biblioteca de planificación de tareas de Android que
  utiliza. Ese permiso solo le permite saber si el teléfono tiene conexión; no le permite
  enviar ni recibir nada.
- **No incluye SDK de terceros que recopilen datos.** Ninguna biblioteca de estadísticas,
  informes de fallos, publicidad ni rastreo. La lista completa de bibliotecas está en la app,
  en Ajustes › Acerca de › Licencias de código abierto.
- **No hace copias en la nube.** La app excluye sus datos de la copia de seguridad automática
  de Android en Google Drive y de la transferencia entre dispositivos, así que tu historial y
  tus fotos no se copian fuera del teléfono sin que lo sepas.
- **No hay cuenta ni identificador publicitario.** La app no sabe quién eres.

## Cuándo salen tus datos del teléfono

Solo cuando tú lo pides. **Exportar una copia de seguridad** (Ajustes › Copia de seguridad y
restauración) escribe todos tus datos, datos corporales incluidos pero sin tus fotos de
progreso, en un archivo JSON. Después eliges guardar una copia en algún sitio o compartirla
con otra app. Desde ese momento, esa copia queda en manos del servicio al que la enviaste,
bajo sus propias condiciones. El archivo no está cifrado: guárdalo en un lugar de confianza.

**Restaurar** lee un archivo de copia que tú eliges y sustituye con él los datos del teléfono,
salvo tus fotos de progreso, que no toca. No se envía nada.

**Importar desde otra app** (Ajustes › Importar desde otra app) lee un archivo que tú eliges,
exportado de otra app o creado por ti, y añade su contenido a tus datos. Titan no inicia sesión
en la otra app, no modifica el archivo y no envía nada. Conserva el permiso de Android para
leer ese único archivo hasta que cierras el resultado de la importación, o empiezas otra, para
que una importación interrumpida se pueda repetir.

## Notificaciones

Los recordatorios de entrenamiento, el aviso de fin de descanso, la nota de entrenamiento sin
terminar, las notificaciones de nivel y recompensas y el progreso de una importación se crean
en el teléfono. Ninguna se envía desde un servidor. Puedes desactivar cada una en Ajustes ›
Notificaciones o en los ajustes de Android, salvo el progreso de una importación, que solo está
en los ajustes de Android.

## Permisos

| Permiso | Por qué lo solicita la app |
| --- | --- |
| `POST_NOTIFICATIONS` | Para mostrar las notificaciones anteriores. Android 13 o superior te lo pregunta antes. |
| `SCHEDULE_EXACT_ALARM` (Android 12 o inferior) / `USE_EXACT_ALARM` | Para terminar un descanso al segundo exacto y lanzar un recordatorio a la hora que elegiste. |
| `RECEIVE_BOOT_COMPLETED` | Para volver a programar los recordatorios y la copia semanal después de reiniciar el teléfono. |
| `health.READ_EXERCISE`, `health.WRITE_EXERCISE` | Para importar entrenamientos de Health Connect, saber qué app registró uno importado, y escribir en él los que terminas, como se describe en § Datos de salud. Health Connect te lo pregunta antes, y ninguno se concede si no lo conectas. |
| `health.READ_WEIGHT`, `health.WRITE_WEIGHT`, `health.READ_BODY_FAT`, `health.WRITE_BODY_FAT` | Para importar el peso y la grasa corporal de Health Connect y escribir en él los que registras, como se describe en § Datos de salud. Se conceden igual que los dos anteriores. |
| `health.WRITE_TOTAL_CALORIES_BURNED`, `health.READ_TOTAL_CALORIES_BURNED` | Para escribir en Health Connect las calorías de los entrenamientos que terminas, junto a ellos, y leer las calorías que otras apps registraron durante tus entrenamientos, como se describe en § Datos de salud. Se conceden igual que los anteriores. |
| `health.WRITE_DISTANCE`, `health.WRITE_ELEVATION_GAINED`, `health.WRITE_STEPS` | Para escribir en Health Connect, junto a los entrenamientos que terminas, la distancia, la elevación ganada y los pasos de cada una de sus series de cardio, como se describe en § Datos de salud. Solo escritura: Titan solo vuelve a leer lo que escribió. Se conceden igual que los anteriores, y cada uno puede rechazarse por separado. |
| `health.READ_HEART_RATE` | Para leer la frecuencia cardíaca media y máxima que otras apps registraron durante tus entrenamientos y mostrarla en el resumen del entrenamiento, como se describe en § Datos de salud. Solo lectura: Titan no escribe ninguna frecuencia cardíaca. Se concede igual que los anteriores, y rechazarlo deja los demás como están. |
| `VIBRATE` | Para vibrar al terminar un descanso. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` | Para que una importación desde otra app siga en marcha, con una notificación, mientras haces otra cosa. «Data sync» es el nombre que Android da a este tipo de tarea: ninguno da acceso a la red, y no se envía nada. |
| `WAKE_LOCK`, `ACCESS_NETWORK_STATE` | Los añade la biblioteca de planificación de tareas de Android (WorkManager), que ejecuta la copia semanal y la importación. Ninguno da acceso a la red. |
| `app.titan.gym.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Lo añade la biblioteca AndroidX core. Impide que otras apps envíen mensajes internos a la app. |

## Borrar tus datos

- **Ajustes › Eliminar todos los datos** borra todo lo que la app ha guardado, fotos de
  progreso incluidas, y devuelve cada ajuste a su valor predeterminado. No se puede
  deshacer.
- **Desinstalar la app** también lo borra todo, copias automáticas y fotos de progreso
  incluidas.
- **Los archivos exportados** que guardaste o compartiste, y **los archivos que
  importaste**, están fuera de la app. Bórralos allí donde los pusiste.

Como no tenemos ninguna copia de tus datos, no hay nada que debamos borrar ni ninguna
solicitud que tengas que enviarnos.

## Menores

Titan no está dirigida a menores de 13 años, y no recopila a sabiendas ningún dato de nadie,
tenga la edad que tenga.

## Cambios en esta política

Si esta política cambia, la nueva versión se publica en esta dirección con una nueva fecha de
entrada en vigor. Todas las versiones anteriores se conservan en el historial público del
código del proyecto. Un cambio que hiciera que la app recopilara o enviara datos se anunciaría
en las notas de la versión correspondiente y requeriría tu consentimiento en la app.

## Contacto

Titan se desarrolla de forma abierta. Para cualquier pregunta sobre esta política o sobre tu
privacidad, escribe a [contact.titan.app@gmail.com](mailto:contact.titan.app@gmail.com).
