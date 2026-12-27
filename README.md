# Second Space
Keeps a second copy of an app in an Android work profile (Android 10+). Untested.

## Build the APK (free, on GitHub)
1. Create a new GitHub repository.
2. Upload everything in this folder, including the hidden `.github` folder.
3. Open the Actions tab, wait for "Build APK", then download `SecondSpace-apk`.
4. Unzip it and install `app-debug.apk` on your phone.

Or open the folder in Android Studio and choose Build > Build APK.

## Use
1. Open Second Space and tap "Create work profile".
2. Back in the personal app, tap the app you want to copy.
3. Allow installs when asked, tap the app again, then confirm.

## Limits
One extra copy only. Phones that already have a work profile can't make another,
and some manufacturers block or change work profiles. Some apps refuse to run there.
Remove the profile in Android settings to delete the copy and its data.
