# Titan privacy policy

*Effective 1 January 2027. Also available in [français](PRIVACY.fr.md), [español](PRIVACY.es.md) and [português (Brasil)](PRIVACY.pt-BR.md).*

Titan is a workout tracker for Android. It is free, open source, and made by volunteers.
This policy covers the Titan app (`app.titan.gym`) as published on Google Play and built
from the source repository.

## The short version

- Titan **collects nothing**. There is no account, no analytics, no crash reporting and no
  advertising.
- The app **cannot connect to the internet**. It does not request Android's `INTERNET`
  permission, so the system does not let it open a network connection.
- Everything you log stays **on your phone**, in the app's private storage.
- Your data leaves the phone only when **you** export it, to a place **you** choose.
- You can **delete everything** at any time from the app.

## What the app stores, and where

Titan keeps the following on your device so that it can work as a training log:

| What | Examples |
| --- | --- |
| Workouts | sessions, exercises, sets, weights, reps, distances, times, elevation, steps, effort (RPE), rest times, calories, your rating of the workout, heart rate (only if a file you import contains it, or you allow Titan to read it from Health Connect), notes |
| Your exercise library and templates | custom exercises, notes on exercises, saved workout templates |
| Body data | body weight, body fat percentage, body measurements (waist, arms, and so on), progress photos |
| Progress | personal records, experience points, level, streaks, quests, achievements, collected items |
| Settings | units, theme, training goal, fitness level, weekly goal, rest timer, reminder days and time, bar and plates |

This is kept in the app's private database, settings files and photo folder, which Android
lets no other app read.

If you turn on **Weekly auto-backup** (Settings › Backup & restore), the app also writes a
backup file once a week into its own backup folder, the one **Export a backup** writes to. It
keeps the three most recent and deletes older ones. When those three are too large to restore,
it also keeps the newest one that is not. On Android 11 and later, which keeps other apps out
of it, that folder is on the device's shared storage
(`Android/data/app.titan.gym/files/backups`). On Android 8 to 10, where other apps with
storage access could read that location, the folder is in the app's private internal storage
instead, and a backup leaves it only when you use **Share** or **Save a copy…** in
Settings › Backup & restore. These files stay on the phone, and Android deletes them when you
uninstall the app.

### Progress photos

Progress photos are optional. **Take a photo** opens your camera app, and **Choose from
gallery** opens Android's picker, which gives Titan only the picture you choose. Titan asks for
no camera or storage permission. It keeps its own copy of the picture in its private storage,
without the metadata a camera adds, such as where it was taken. Of that metadata it reads only
the date and which way up the picture is. A picture in your gallery is not changed, and your
camera app may keep a copy of its own.

Progress photos are never part of a backup, and the app has no way to send them anywhere. You
can delete each one in the app.

### Health data

Body weight, body fat, body measurements, progress photos, calories and heart rate are
health data. Titan uses them for two purposes only: to show you your own entries and trends,
and, with your body weight, to estimate the calories a workout burned. Titan does not
measure heart rate. It keeps the heart rate a file you import contains, and only includes it
in your own backups, without showing it or using it for anything else. If you allow it, it
reads the average and highest heart rate other apps saved in Health Connect during a workout,
shows them on that workout's summary and includes them in your backups. Health data is never
transmitted, sold, or used for advertising, and never shared except with Health Connect on
your phone, if you connect it, as described below.

**Health Connect.** Titan can exchange workouts, body weight, body fat and the calories your
workouts burned with Health Connect, write the distance, elevation gained and steps of your
cardio, and read the heart rate other apps recorded during your workouts. Health Connect is Android's on-device health
store, which other fitness apps on your phone also use. It is off
until you connect it in Settings › Data & privacy › Health Connect and allow it in Health
Connect's own dialog, and you can disconnect it there, or in Health Connect, at any time. Once
connected:

- When you finish a workout, Titan writes it to Health Connect as an exercise session: its
  type, when it started and ended, its name and its notes.
- If you agree to share your sets, and your phone's Health Connect can store them, the session
  also holds each completed set: the kind of exercise, when you ticked it off, its reps, weight
  and RPE. A set without a duration is written as the second before you ticked it off. A workout
  imported from another app's file does not say when its sets were done, so their times are
  estimated, spaced evenly across the workout. Connecting after reading Titan's explanation
  agrees to this; if you connected before Titan shared sets, nothing about them is written until
  you agree on the Health Connect screen, where you can also stop. Stopping applies to what Titan
  writes from then on.
- If that workout has a calorie figure, Titan's estimate or one you entered or imported, Titan writes it
  beside the session as total calories burned, over the same time. When you change the figure
  under Effort on the workout's summary, Titan replaces it, and when you clear it, Titan removes
  it. Titan never writes calories for a workout it imported from Health Connect, nor a figure it
  read from Health Connect.
- For each cardio set of that workout with a duration, Titan writes the distance, the elevation
  gained and the steps you logged for it, each over the time the set took, beside the session.
  To replace or remove them later, Titan reads back only the ones it wrote itself. Where your
  phone or watch counted the same minutes, Health Connect's totals keep one app's figure, by the
  order you give your apps in Health Connect, rather than adding them up.
- When you open a workout's summary, and when you import workouts, Titan reads the total
  calories burned that other apps, such as your watch, saved in Health Connect during that
  workout. It takes one app's figure, never the sum of two, and never reads back its own. The
  figure replaces Titan's estimate and is labelled as coming from Health Connect; it never
  replaces a figure you entered or cleared, or one you imported from a file. For a workout
  imported from Health Connect, Titan also reads its exercise session again when you open its
  summary, to take the figure of the app that recorded it.
- At the same times, Titan reads the average and highest heart rate that other apps, such as
  your watch, saved in Health Connect during that workout, and shows them on the workout's
  summary. A later read with more of your watch's samples replaces them. Titan never writes
  heart rate to Health Connect.
- When you choose **Import the last 30 days** under Workouts, Titan reads the exercise sessions
  other apps saved in Health Connect over the last 30 days and adds them to your history.
- When you delete a workout from your history, Titan removes the exercise session, the calories,
  and the distance, elevation gained and steps it wrote for it from Health Connect. A workout Titan imported from Health Connect is
  removed from your history only: it stays in Health Connect, and Titan keeps its Health Connect
  record id, on your phone and in your backups, so the next import does not bring it back.
- When you log, edit or delete a body measurement, or import one from another app's export
  file, Titan writes its weight and body fat to Health Connect, or removes them, with the time
  you measured them. Your other measurements (neck, shoulders, chest, waist, hips, arm,
  forearm, thigh, calf) and your notes are not written.
- When you choose **Import the last 30 days** under Weight and body fat, Titan reads the
  weights and body fat readings other apps saved in Health Connect over the last 30 days and
  adds them to your body measurements.
- When you choose **Share past workouts** under Already logged, and pick how far back, Titan
  writes the workouts, weights and body fat you logged before connecting to Health Connect, the
  same things it writes for the ones you log now. Workouts you imported from another app's
  export file are left out unless you tick them in, since that app may have written them to
  Health Connect already. Titan never does this on its own, and you can stop it at any time;
  what it already wrote stays in Health Connect.

Each of these needs its own permission, which you grant or refuse in Health Connect's dialog.
Titan reads and writes exercise sessions, weight, body fat and total calories burned, writes
distance, elevation gained and steps, reads heart rate, and nothing else. It does not write your
heart rate, does not read other apps' distance, elevation or steps, and does not read or write any
other Health Connect data. Health Connect is on your phone, so
none of this sends anything off it. Data Titan reads from Health Connect is used only to show
you your own history, and is never transmitted, sold, shared, or used for advertising. What
Titan writes to Health Connect can be read there by the other apps you have allowed to, under
their own terms; you can see and delete it in Health Connect.

## What the app does not do

- **No data collection.** Neither the Titan project nor anyone else receives your data.
  We have no server that could receive it.
- **No network access.** The app does not request the `INTERNET` permission. It does
  request `ACCESS_NETWORK_STATE`, added by the Android job scheduler library it uses. That
  permission only lets it ask whether the phone is online; it cannot send or receive
  anything.
- **No third-party SDKs that collect data.** No analytics, crash reporting, advertising or
  tracking libraries are included. The full list of libraries is in the app, under
  Settings › About › Open source licences.
- **No cloud backup.** The app opts its data out of Android's automatic backup to Google
  Drive and of device-to-device transfer, so your training history and your photos are not
  copied off the phone behind your back.
- **No account and no advertising identifier.** The app does not know who you are.

## When your data leaves the phone

Only when you ask it to. **Export a backup** (Settings › Backup & restore) writes all of
your data, including your body data but not your progress photos, to a JSON file. You then
choose to save a copy somewhere or share it with another app. From that moment the copy is
handled by whatever you sent it to, under that service's own terms. The file is not
encrypted: keep it somewhere you trust.

**Restore** reads a backup file you pick and replaces the data on the phone with it, except
your progress photos, which it leaves alone. Nothing is uploaded.

**Import from another app** (Settings › Import from another app) reads a file you pick, which
you exported from another app or made yourself, and adds what it holds to your data. Titan does
not sign in to the other app, does not change the file and uploads nothing. It keeps Android's
permission to read that one file until you close the result of the import, or start another
one, so that an interrupted import can be run again.

## Notifications

Workout reminders, the rest-timer alert, the unfinished-workout note, level and reward
notifications, and the progress of an import are all created on the phone. None is sent from a
server. You can turn each one off in Settings › Notifications or in Android's settings, except
the progress of an import, which is in Android's settings only.

## Permissions

| Permission | Why the app asks for it |
| --- | --- |
| `POST_NOTIFICATIONS` | To show the notifications above. Android 13+ asks you first. |
| `SCHEDULE_EXACT_ALARM` (Android 12 and below) / `USE_EXACT_ALARM` | To end a rest timer on the second, and to fire a workout reminder at the time you set. |
| `RECEIVE_BOOT_COMPLETED` | To schedule your workout reminders and the weekly backup again after the phone restarts. |
| `health.READ_EXERCISE`, `health.WRITE_EXERCISE` | To import workouts from Health Connect, to know which app recorded one you imported, and to write the ones you finish to it, as described in § Health data. Health Connect asks you first, and neither is granted unless you connect it. |
| `health.READ_WEIGHT`, `health.WRITE_WEIGHT`, `health.READ_BODY_FAT`, `health.WRITE_BODY_FAT` | To import body weight and body fat from Health Connect and to write the ones you log to it, as described in § Health data. Granted the same way as the two above. |
| `health.WRITE_TOTAL_CALORIES_BURNED`, `health.READ_TOTAL_CALORIES_BURNED` | To write the calories of the workouts you finish to Health Connect beside them, and to read the calories other apps recorded during your workouts, as described in § Health data. Granted the same way as the ones above. |
| `health.WRITE_DISTANCE`, `health.WRITE_ELEVATION_GAINED`, `health.WRITE_STEPS` | To write the distance, elevation gained and steps of each cardio set of the workouts you finish to Health Connect beside them, as described in § Health data. Write only: Titan reads back only what it wrote. Granted the same way as the ones above, and each can be refused on its own. |
| `health.READ_HEART_RATE` | To read the average and highest heart rate other apps recorded during your workouts and show them on the workout's summary, as described in § Health data. Read only: Titan writes no heart rate. Granted the same way as the ones above, and refusing it leaves the others as they are. |
| `VIBRATE` | To buzz when a rest period ends. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` | To keep an import from another app running, with a notification, while you do something else. "Data sync" is Android's name for this kind of work: neither grants network access, and nothing is sent. |
| `WAKE_LOCK`, `ACCESS_NETWORK_STATE` | Added by Android's job scheduler library (WorkManager), which runs the weekly backup and the import. Neither grants network access. |
| `app.titan.gym.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Added by the AndroidX core library. It keeps other apps from sending the app internal messages. |

## Deleting your data

- **Settings › Delete all data** erases everything the app has stored, progress photos
  included, and resets every setting. It cannot be undone.
- **Uninstalling the app** deletes everything too, including the automatic backups and
  the progress photos.
- **Exported files** you saved or shared, and **files you imported**, are outside the app.
  Delete them wherever you put them.

Because we hold no copy of your data, there is nothing for us to delete, and no request to
send.

## Children

Titan is not directed at children under 13, and it does not knowingly collect any data
from anyone, of any age.

## Changes to this policy

If this policy changes, the new version is published at this address with a new effective
date. Every past version is kept in the project's public source history. A change that makes
the app collect or send data would be announced in the release notes of the version that
makes it, and would require your consent in the app.

## Contact

Titan is maintained in the open. For any question about this policy or your privacy, write
to [contact.titan.app@gmail.com](mailto:contact.titan.app@gmail.com).
