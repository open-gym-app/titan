# Politique de confidentialité de Titan

*En vigueur le 1er janvier 2027. Également disponible en [English](PRIVACY.md), [español](PRIVACY.es.md) et [português (Brasil)](PRIVACY.pt-BR.md). En cas de divergence, la version anglaise fait foi.*

Titan est un carnet d’entraînement pour Android. Il est gratuit, open source et développé
par des bénévoles. Cette politique couvre l’application Titan (`app.titan.gym`) telle
qu’elle est publiée sur Google Play et compilée depuis son dépôt source.

## En bref

- Titan **ne collecte rien**. Pas de compte, pas de statistiques d’usage, pas de rapports
  de plantage, pas de publicité.
- L’application **ne peut pas se connecter à Internet**. Elle ne demande pas la permission
  Android `INTERNET` : le système ne la laisse donc ouvrir aucune connexion réseau.
- Tout ce que vous enregistrez reste **sur votre téléphone**, dans le stockage privé de
  l’application.
- Vos données ne quittent le téléphone que lorsque **vous** les exportez, vers l’endroit que
  **vous** choisissez.
- Vous pouvez **tout supprimer** à tout moment depuis l’application.

## Ce que l’application enregistre, et où

Titan conserve sur votre appareil ce dont un carnet d’entraînement a besoin :

| Quoi | Exemples |
| --- | --- |
| Séances | séances, exercices, séries, charges, répétitions, distances, durées, dénivelé, pas, effort (RPE), temps de repos, calories, votre note de la séance, fréquence cardiaque (seulement si un fichier que vous importez la contient, ou si vous autorisez Titan à la lire dans Santé Connect), notes |
| Votre bibliothèque et vos modèles | exercices personnalisés, notes sur les exercices, modèles de séance |
| Données corporelles | poids, masse grasse, mensurations (tour de taille, bras, etc.), photos de progression |
| Progression | records, points d’expérience, niveau, enchaînements, quêtes, succès, objets obtenus |
| Paramètres | unités, thème, objectif, niveau, objectif hebdomadaire, minuteur de repos, jours et heure des rappels, barre et disques |

Ces données sont stockées dans la base de données, les fichiers de paramètres et le dossier de
photos privés de l’application, qu’Android ne laisse lire à aucune autre application.

Si vous activez la **Sauvegarde auto hebdomadaire** (Paramètres › Sauvegarde & restauration),
l’application écrit aussi, une fois par semaine, un fichier de sauvegarde dans son propre
dossier de sauvegardes, celui où écrit **Exporter une sauvegarde**. Elle garde les trois plus
récents et supprime les plus anciens. Quand ces trois fichiers sont trop volumineux pour être
restaurés, elle garde aussi le plus récent qui peut l’être. Sous Android 11 et versions
ultérieures, qui interdisent l’accès des autres applications à ce dossier, il se trouve dans le
stockage partagé de l’appareil (`Android/data/app.titan.gym/files/backups`). Sous Android 8 à
10, où d’autres applications ayant accès au stockage pourraient lire cet emplacement, le
dossier se trouve plutôt dans le stockage interne privé de l’application, et une sauvegarde
n’en sort que lorsque vous utilisez **Partager** ou **Enregistrer une copie…** dans Paramètres
› Sauvegarde & restauration. Ces fichiers restent sur le téléphone, et Android les supprime
lorsque vous désinstallez l’application.

### Photos de progression

Les photos de progression sont facultatives. **Prendre une photo** ouvre votre application
appareil photo, et **Choisir dans la galerie** ouvre le sélecteur d’Android, qui ne donne à
Titan que l’image que vous choisissez. Titan ne demande aucune permission d’accès à l’appareil
photo ou au stockage. Il garde sa propre copie de l’image dans son stockage privé, sans les
métadonnées qu’ajoute un appareil photo, comme le lieu de la prise de vue. De ces métadonnées,
il ne lit que la date et l’orientation de l’image. Une image de votre galerie n’est pas
modifiée, et votre application appareil photo peut en garder sa propre copie.

Les photos de progression ne font jamais partie d’une sauvegarde, et l’application n’a aucun
moyen de les envoyer où que ce soit. Vous pouvez supprimer chacune d’elles dans l’application.

### Données de santé

Le poids, la masse grasse, les mensurations, les photos de progression, les calories et la
fréquence cardiaque sont des données de santé. Titan ne s’en sert que pour deux choses : vous
montrer vos propres mesures et leur évolution et, avec votre poids, estimer les calories
dépensées pendant une séance. Titan ne mesure pas la fréquence cardiaque. Il conserve celle
que contient un fichier que vous importez, ne l’affiche pas et ne s’en sert pour rien d’autre
que vos propres sauvegardes. Si vous l’y autorisez, il lit la fréquence cardiaque moyenne et
maximale que d’autres applis ont enregistrées dans Santé Connect pendant une séance, les
affiche dans le récapitulatif de cette séance et les inclut dans vos sauvegardes. Les données de santé ne sont jamais transmises, vendues
ni utilisées à des fins publicitaires, et ne sont partagées qu’avec Santé Connect sur votre
téléphone, si vous le connectez, comme décrit ci-dessous.

**Santé Connect (Health Connect).** Titan peut échanger des séances, votre poids, votre masse
grasse et les calories brûlées pendant vos séances avec Santé Connect, y écrire la distance, le
dénivelé positif et les pas de votre cardio, et y lire la fréquence cardiaque que d’autres
applis ont enregistrée pendant vos séances. Santé Connect
est le stockage de santé d’Android situé sur votre téléphone,
qu’utilisent aussi d’autres applis de sport. L’échange est désactivé tant que vous ne le
connectez pas dans Paramètres › Données & confidentialité › Santé Connect et ne l’autorisez pas
dans la fenêtre de Santé Connect, et vous pouvez le déconnecter à tout moment, là ou dans Santé
Connect. Une fois connecté :

- Quand vous terminez une séance, Titan l’écrit dans Santé Connect comme une session
  d’activité physique : son type, son début et sa fin, son nom et ses notes.
- Si vous acceptez de partager vos séries, et que Santé Connect sur votre téléphone peut les
  enregistrer, la session contient aussi chaque série terminée : le type d’exercice, le moment où
  vous l’avez validée, ses répétitions, sa charge et son RPE. Une série sans durée est écrite
  comme la seconde qui précède sa validation. Une séance importée depuis le fichier d’une autre
  application ne dit pas quand ses séries ont été faites : leurs horaires sont donc estimés,
  répartis régulièrement sur la séance. Vous connecter après avoir lu l’explication de
  Titan vaut accord ; si vous étiez connecté avant que Titan partage les séries, rien à leur sujet
  n’est écrit tant que vous n’avez pas accepté sur l’écran Santé Connect, où vous pouvez aussi
  arrêter. L’arrêt s’applique à ce que Titan écrit ensuite.
- Si cette séance a des calories, l’estimation de Titan ou le chiffre que vous avez saisi ou importé, Titan
  les écrit à côté de la session en calories totales brûlées, sur la même durée. Quand vous
  modifiez ce chiffre sous Effort dans le récapitulatif de la séance, Titan le remplace, et quand
  vous l’effacez, Titan le retire. Titan n’écrit jamais de calories pour une séance importée
  depuis Santé Connect, ni un chiffre qu’il y a lu.
- Pour chaque série de cardio de cette séance qui a une durée, Titan écrit la distance, le
  dénivelé positif et les pas que vous avez notés, chacun sur la durée de la série, à côté de la
  session. Pour les remplacer ou les retirer plus tard, Titan ne relit que ceux qu’il a écrits
  lui-même. Là où votre téléphone ou votre montre a compté les mêmes minutes, les totaux de Santé
  Connect gardent le chiffre d’une seule appli, selon l’ordre que vous donnez à vos applis dans
  Santé Connect, plutôt que de les additionner.
- Quand vous ouvrez le récapitulatif d’une séance, et quand vous importez des séances, Titan lit
  les calories totales brûlées que d’autres applis, comme votre montre, ont enregistrées dans
  Santé Connect pendant cette séance. Il retient le chiffre d’une seule appli, jamais la somme de
  deux, et ne relit jamais le sien. Ce chiffre remplace l’estimation de Titan et est indiqué
  comme venant de Santé Connect ; il ne remplace jamais un chiffre que vous avez saisi ou effacé,
  ni un chiffre importé depuis un fichier. Pour une séance importée depuis Santé Connect, Titan
  relit aussi sa séance d’exercice quand vous ouvrez son récapitulatif, pour retenir le chiffre de
  l’appli qui l’a enregistrée.
- Aux mêmes moments, Titan lit la fréquence cardiaque moyenne et maximale que d’autres applis,
  comme votre montre, ont enregistrées dans Santé Connect pendant cette séance, et les affiche
  dans le récapitulatif de la séance. Une lecture ultérieure, avec davantage de mesures de votre
  montre, les remplace. Titan n’écrit jamais de fréquence cardiaque dans Santé Connect.
- Quand vous choisissez **Importer les 30 derniers jours** sous Séances, Titan lit les séances
  que d’autres applis ont enregistrées dans Santé Connect au cours des 30 derniers jours et les
  ajoute à votre historique.
- Quand vous supprimez une séance de votre historique, Titan retire de Santé Connect la séance
  d’exercice, les calories, la distance, le dénivelé positif et les pas qu’il y avait écrits pour
  elle. Une séance que Titan a importée de
  Santé Connect est retirée de votre historique uniquement : elle reste dans Santé Connect, et
  Titan conserve son identifiant Santé Connect, sur votre téléphone et dans vos sauvegardes, pour
  que la prochaine importation ne la ramène pas.
- Quand vous notez, modifiez ou supprimez une mesure, ou en importez une depuis le fichier
  d’export d’une autre appli, Titan écrit son poids et sa masse grasse dans Santé Connect, ou
  les en retire, avec le moment où vous l’avez prise. Vos autres mensurations (cou, épaules,
  poitrine, taille, hanches, bras, avant-bras, cuisse, mollet) et vos notes ne sont pas écrites.
- Quand vous choisissez **Importer les 30 derniers jours** sous Poids et masse grasse, Titan lit
  les poids et les mesures de masse grasse que d’autres applis ont enregistrés dans Santé Connect
  au cours des 30 derniers jours et les ajoute à vos mesures.
- Quand vous choisissez **Partager les séances passées** sous Déjà enregistré, et jusqu’où
  remonter, Titan écrit dans Santé Connect les séances, les poids et la masse grasse enregistrés
  avant la connexion, avec ce qu’il écrit pour ceux que vous enregistrez maintenant. Les séances
  importées depuis le fichier d’export d’une autre appli sont laissées de côté sauf si vous les
  cochez, car cette appli les a peut-être déjà écrites dans Santé Connect. Titan ne le fait
  jamais de lui-même, et vous pouvez l’arrêter à tout moment ; ce qui est déjà écrit reste dans
  Santé Connect.

Chacun de ces échanges demande sa propre autorisation, que vous accordez ou refusez dans la
fenêtre de Santé Connect. Titan ne lit et n’écrit que des sessions d’activité physique, le poids,
la masse grasse et les calories totales brûlées, ne fait qu’écrire la distance, le dénivelé
positif et les pas, et ne fait que lire la fréquence cardiaque. Il n’écrit pas votre fréquence
cardiaque, ne lit pas la distance, le dénivelé ni les pas des autres applis, et ne lit ni
n’écrit aucune autre donnée de Santé Connect. Santé
Connect se trouve sur votre téléphone : rien de tout cela n’en sort. Les données que Titan lit
dans Santé Connect ne servent qu’à vous montrer votre propre historique, et ne sont jamais
transmises, vendues, partagées ni utilisées à des fins publicitaires. Ce que Titan écrit dans
Santé Connect peut y être lu par les autres applis que vous y avez autorisées, selon leurs
propres conditions ; vous pouvez le consulter et le supprimer dans Santé Connect.

## Ce que l’application ne fait pas

- **Aucune collecte de données.** Ni le projet Titan ni personne d’autre ne reçoit vos
  données. Nous n’avons aucun serveur qui pourrait les recevoir.
- **Aucun accès au réseau.** L’application ne demande pas la permission `INTERNET`. Elle
  demande `ACCESS_NETWORK_STATE`, ajoutée par la bibliothèque de planification de tâches
  d’Android qu’elle utilise. Cette permission lui permet seulement de savoir si le téléphone
  est en ligne ; elle ne permet ni d’envoyer ni de recevoir quoi que ce soit.
- **Aucun SDK tiers qui collecte des données.** Aucune bibliothèque de statistiques, de
  rapports de plantage, de publicité ou de pistage. La liste complète des bibliothèques est
  dans l’application, sous Paramètres › À propos › Licences open source.
- **Aucune sauvegarde dans le cloud.** L’application exclut ses données de la sauvegarde
  automatique d’Android sur Google Drive et du transfert d’un appareil à l’autre : votre
  historique et vos photos ne sont pas copiés hors du téléphone à votre insu.
- **Aucun compte ni identifiant publicitaire.** L’application ne sait pas qui vous êtes.

## Quand vos données quittent le téléphone

Uniquement quand vous le demandez. **Exporter une sauvegarde** (Paramètres › Sauvegarde &
restauration) écrit toutes vos données, données corporelles comprises mais sans vos photos
de progression, dans un fichier JSON. Vous choisissez ensuite d’en enregistrer une copie
quelque part ou de la partager avec une autre application. Dès lors, cette copie est traitée
par le service auquel vous l’avez envoyée, selon ses propres conditions. Le fichier n’est
pas chiffré : conservez-le dans un endroit de confiance.

**Restaurer** lit un fichier de sauvegarde que vous choisissez et remplace par son contenu les
données du téléphone, sauf vos photos de progression, auxquelles il ne touche pas. Rien n’est
envoyé.

**Importer depuis une autre application** (Paramètres › Importer depuis une autre application)
lit un fichier que vous choisissez, exporté d’une autre application ou créé par vous, et ajoute
son contenu à vos données. Titan ne se connecte pas à l’autre application, ne modifie pas le
fichier et n’envoie rien. Il garde la permission d’Android de lire ce seul fichier jusqu’à ce
que vous fermiez le résultat de l’import, ou en lanciez un autre, pour qu’un import interrompu
puisse être relancé.

## Notifications

Les rappels d’entraînement, l’alerte de fin de repos, la note de séance inachevée, les
notifications de niveau et de récompenses et la progression d’un import sont toutes créées sur
le téléphone. Aucune n’est envoyée par un serveur. Vous pouvez désactiver chacune d’elles dans
Paramètres › Notifications ou dans les paramètres d’Android, sauf la progression d’un import,
qui ne se règle que dans les paramètres d’Android.

## Permissions

| Permission | Pourquoi l’application la demande |
| --- | --- |
| `POST_NOTIFICATIONS` | Pour afficher les notifications ci-dessus. Android 13 et plus vous le demande d’abord. |
| `SCHEDULE_EXACT_ALARM` (Android 12 et antérieur) / `USE_EXACT_ALARM` | Pour terminer un repos à la seconde près, et déclencher un rappel d’entraînement à l’heure choisie. |
| `RECEIVE_BOOT_COMPLETED` | Pour reprogrammer vos rappels et la sauvegarde hebdomadaire après un redémarrage du téléphone. |
| `health.READ_EXERCISE`, `health.WRITE_EXERCISE` | Pour importer des séances depuis Santé Connect, savoir quelle appli a enregistré une séance importée, et y écrire celles que vous terminez, comme décrit dans § Données de santé. Santé Connect vous le demande d’abord, et aucune n’est accordée si vous ne le connectez pas. |
| `health.READ_WEIGHT`, `health.WRITE_WEIGHT`, `health.READ_BODY_FAT`, `health.WRITE_BODY_FAT` | Pour importer le poids et la masse grasse depuis Santé Connect et y écrire ceux que vous notez, comme décrit dans § Données de santé. Accordées de la même manière que les deux précédentes. |
| `health.WRITE_TOTAL_CALORIES_BURNED`, `health.READ_TOTAL_CALORIES_BURNED` | Pour écrire dans Santé Connect les calories des séances que vous terminez, à côté d’elles, et lire les calories que d’autres applis ont enregistrées pendant vos séances, comme décrit dans § Données de santé. Accordées de la même manière que les précédentes. |
| `health.WRITE_DISTANCE`, `health.WRITE_ELEVATION_GAINED`, `health.WRITE_STEPS` | Pour écrire dans Santé Connect, à côté des séances que vous terminez, la distance, le dénivelé positif et les pas de chacune de leurs séries de cardio, comme décrit dans § Données de santé. En écriture seule : Titan ne relit que ce qu’il a écrit. Accordées de la même manière que les précédentes, et chacune peut être refusée seule. |
| `health.READ_HEART_RATE` | Pour lire la fréquence cardiaque moyenne et maximale que d’autres applis ont enregistrées pendant vos séances et l’afficher dans le récapitulatif de la séance, comme décrit dans § Données de santé. En lecture seule : Titan n’écrit aucune fréquence cardiaque. Accordée de la même manière que les précédentes, et la refuser laisse les autres telles quelles. |
| `VIBRATE` | Pour vibrer à la fin d’un repos. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` | Pour qu’un import depuis une autre application continue, avec une notification, pendant que vous faites autre chose. « Data sync » est le nom qu’Android donne à ce type de tâche : aucune des deux ne donne accès au réseau, et rien n’est envoyé. |
| `WAKE_LOCK`, `ACCESS_NETWORK_STATE` | Ajoutées par la bibliothèque de planification de tâches d’Android (WorkManager), qui exécute la sauvegarde hebdomadaire et l’import. Aucune ne donne accès au réseau. |
| `app.titan.gym.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Ajoutée par la bibliothèque AndroidX core. Elle empêche d’autres applications d’envoyer des messages internes à l’application. |

## Supprimer vos données

- **Paramètres › Supprimer toutes les données** efface tout ce que l’application a
  enregistré, photos de progression comprises, et remet chaque paramètre à sa valeur par
  défaut. C’est irréversible.
- **Désinstaller l’application** supprime tout également, sauvegardes automatiques et photos
  de progression comprises.
- **Les fichiers exportés** que vous avez enregistrés ou partagés, et **les fichiers que vous
  avez importés**, sont hors de l’application.
  Supprimez-les là où vous les avez placés.

Comme nous ne détenons aucune copie de vos données, nous n’avons rien à supprimer, et vous
n’avez aucune demande à nous adresser.

## Enfants

Titan ne s’adresse pas aux enfants de moins de 13 ans, et ne collecte sciemment aucune
donnée auprès de qui que ce soit, quel que soit son âge.

## Modifications de cette politique

Si cette politique change, la nouvelle version est publiée à cette adresse avec une nouvelle
date d’entrée en vigueur. Toutes les versions précédentes sont conservées dans l’historique
public du code source du projet. Un changement qui amènerait l’application à collecter ou à
envoyer des données serait annoncé dans les notes de la version concernée et demanderait votre
consentement dans l’application.

## Contact

Titan est développé publiquement. Pour toute question sur cette politique ou sur votre vie
privée, écrivez à [contact.titan.app@gmail.com](mailto:contact.titan.app@gmail.com).
