#!/bin/bash
# Runs the simulated phone and watch tests the way all.sh does, and fails when any group fails.
# Needs: the app built into ../out/cls, ASM jars in $ASM, org.json jar in $JSON, API 23 android.jar in $A23.
set -e
cd "$(dirname "$0")"
rm -rf out to base.jar; mkdir -p out to
javac -nowarn -encoding UTF-8 -cp "$ASM" -d to Xform.java
java -cp "to:$ASM" Xform "$A23" base.jar
rm -rf to; mkdir to
javac -nowarn -encoding UTF-8 -cp "base.jar:$JSON:../out/cls" -d out $(find src -name '*.java')
CP="out:$JSON:base.jar:../out/cls"
javac -nowarn -encoding UTF-8 -cp "$CP" -d to t/*.java
one(){ rm -rf /tmp/sf$1; c=0; timeout 900 java -Duser.timezone=Pacific/Auckland -Dsf=/tmp/sf$1 -cp "to:$CP" com.alphabyte.wristai.Sim $1 > /tmp/r$1.txt 2>&1 || c=$?; echo $c > /tmp/x$1; }
(one t0; one t2; one t6; one t7; one t96; one t97; one t98; one t99) &
(one t1; one t3; one t4; one t5; one t80; one t81; one t82; one t83; one t85; one t86; one t90; one t91; one t92; one t93; one t94; one t95) &
wait
bad=0
for f in /tmp/x*; do g=${f#/tmp/x}; c=$(cat $f); echo "== $g exit $c: $(grep 'checks passed' /tmp/r$g.txt || echo 'no result')"; [ "$c" = 0 ] || { bad=1; grep -A6 'FAIL\|TEST ERROR' /tmp/r$g.txt | head -60; echo "-- full output of $g:"; grep -v "^[[:space:]]*$" /tmp/r$g.txt | tail -400; }; done
exit $bad
