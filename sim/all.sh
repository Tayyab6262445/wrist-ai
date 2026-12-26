cd "$(dirname "$0")"; CP=out:/usr/share/java/com.android.json-android-10.0.0.jar:base.jar:../out/cls
rm -rf to; mkdir to; javac -nowarn -encoding UTF-8 -cp $CP -d to t/*.java 2>&1|grep -A3 error|cut -c1-220|head -30
one(){ rm -rf /tmp/sf$1; timeout 560 java -Duser.timezone=Pacific/Auckland -Dsf=/tmp/sf$1 -cp to:$CP com.alphabyte.wristai.Sim $1 > /tmp/r$1.txt 2>&1; }
(one t0; one t2; one t6; one t7; one t96; one t97; one t98; one t99)& (one t1; one t3; one t4; one t5; one t80; one t81; one t82; one t83; one t85; one t86; one t90; one t91; one t92; one t93; one t94; one t95)& wait; cat /tmp/rt*.txt
