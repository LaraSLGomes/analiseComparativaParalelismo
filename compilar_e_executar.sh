#!/usr/bin/env bash
set -euo pipefail

mkdir -p bin

echo "[1/2] Compilando projeto Java com jocl-2.0.4.jar..."
find src -name "*.java" > bin/sources.txt
javac -encoding UTF-8 -cp "jocl-2.0.4.jar" -d bin @bin/sources.txt
rm -f bin/sources.txt

echo "[2/2] Executando análise comparativa..."
java -cp "bin:jocl-2.0.4.jar" com.paralelismo.Main "$@"
