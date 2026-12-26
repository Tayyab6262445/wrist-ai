cd "$(dirname "$0")"; CP=out:/usr/share/java/com.android.json-android-10.0.0.jar:base.jar:../out/cls
rm -rf to /tmp/simfiles; mkdir to; javac -nowarn -encoding UTF-8 -cp $CP -d to t/*.java 2>&1|grep -A3 error|cut -c1-220|head -30
timeout ${T:-560} java -cp to:$CP com.alphabyte.wristai.Sim "$@" 2>&1
