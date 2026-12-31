#!/usr/bin/env bash
# Run from the repository root after :core:classes. No changes to saves or game content.
set -euo pipefail
: "${GDX_JAR:?Provide the path to the core gdx jar in GDX_JAR}"
out=${1:-build/replay}
mkdir -p "$out/classes" "$out/repeats"
cp="${CORE_CLASSES:-core/build/classes/java/main}:$GDX_JAR:$out/classes"
java com.sun.tools.javac.Main -cp "$cp" -d "$out/classes" tools/replay/*.java
run_bench(){ java -Xmx512m -cp "$cp" "$@"; }
run_bench ReplayBench matrix "$out/matrix.csv" 8
run_bench ReplayBench modes "$out/modes.csv" "$out/endless.csv"
run_bench ReplayTrials "$out/trials.csv" "$out/max.csv"
run_bench ReplayThreshold "$out/threshold.csv"
run_bench ReplayTrials "$out/rush25.csv"
run_bench ReplaySiege "$out/siege.csv" 0
run_bench ReplaySiege "$out/siege25.csv" 25
run_bench ReplayJourney "$out/journey.csv" "$out/special.csv" > "$out/journey.log"
for i in 2 3 4 5; do
  run_bench ReplayJourney "$out/repeats/journey$i.csv" "$out/repeats/special$i.csv" > "$out/repeats/journey$i.log"
done
python3 tools/replay/analyze.py "$out"
