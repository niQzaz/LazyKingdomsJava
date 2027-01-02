#!/usr/bin/env bash
# From the project root after :core:classes, GDX_JAR points to gdx-1.14.2.jar.
set -euo pipefail
: "${GDX_JAR:?Set GDX_JAR first}"
out=${1:-build/orders}
mkdir -p "$out/classes"
cp="$out/classes:${CORE_CLASSES:-core/build/classes/java/main}:$GDX_JAR"
java com.sun.tools.javac.Main -cp "$cp" -d "$out/classes" tools/replay/ReplayBench.java tools/orders/OrderBench.java
java -Xmx512m -cp "$cp" OrderBench "$out/orders.csv"
python3 tools/orders/coverage.py "$out/orders.csv"
