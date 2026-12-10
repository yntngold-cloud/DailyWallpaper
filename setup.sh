set -e
P=app/src/main
J=$P/java/com/example/dailywallpaper
mkdir -p $J $P/res/values $P/res/drawable-mdpi $P/res/drawable-hdpi $P/res/drawable-xhdpi
mv MainActivity.java WallpaperChanger.java Scheduler.java AlarmReceiver.java BootReceiver.java $J/
mv AndroidManifest.xml $P/
mv strings.xml $P/res/values/
mv ic_launcher_mdpi.png $P/res/drawable-mdpi/ic_launcher.png
mv ic_launcher_hdpi.png $P/res/drawable-hdpi/ic_launcher.png
mv ic_launcher_xhdpi.png $P/res/drawable-xhdpi/ic_launcher.png
mv app_build.gradle app/build.gradle
mv root_build.gradle build.gradle
