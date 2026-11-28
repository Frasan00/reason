# Changelog

Every release gets a section here, however small the change. The release workflow reads the section
that matches the tag, and fails the build if it is missing or empty, so a release cannot ship without
one.

## 0.1.10

- The update APK is fetched by the Android download manager instead of a bare HTTP connection, so
  the release redirect and a VPN no longer break it, and the system shows the download progress.
- A failed download now reports why.

## 0.1.9

- The stamp can sit in any of nine cells of the frame, picked from a grid in Settings, so a phone
  that reports an unusual buffer can still be set up by eye.
- Fixed the visible video area being worked out in the wrong orientation, which pushed the stamp
  outside the frame on a portrait phone.

## 0.1.8

- The sensitivity test shows the live jolt against the threshold; the hit counter is gone.
- Downloading an update posts a notification with the percentage and how much is left, next to the
  progress dialog in the app.

## 0.1.7

- Car start can be limited to chosen weekdays, Monday to Sunday, separate from the signal switches.
- The stamp carries a temporary red outline of the computed video area plus its real sizes, so the
  placement can be diagnosed from a clip.

## 0.1.6

- The stamp is placed on the area the video actually covers, worked out from the video resolution.
- Update downloads show a progress dialog with a bar and a percentage.

## 0.1.5

- Fixed the stamp being cut at the right edge by anchoring it to the frame crop.
- The sensitivity test counts every jolt that crosses the line instead of stopping at one.

## 0.1.4

- reason checks GitHub for a new release once a day on open, or on demand from Settings, and can
  download and hand the APK to the Android installer.

## 0.1.3

- The burned-in timestamp now really reaches the file: the overlay was attached in a way CameraX
  ignores.
- Settings has a sensitivity test: shake the phone and watch the jolt against the threshold.

## 0.1.2

- Date and time can be burned into the bottom right of the frame, in the phone's zone or any zone the
  phone knows.
- Optional microphone audio, off by default.

## 0.1.1

- First signed release: loop recording, crash lock, library, car start, storage folder, retention and
  five languages.
- The app has its own launcher icon.
