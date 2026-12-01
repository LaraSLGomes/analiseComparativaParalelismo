@echo off
setlocal enabledelayedexpansion

if not exist bin mkdir bin

echo [1/2] Compilando projeto Java com jocl-2.0.4.jar...
dir /s /B src\*.java > bin\sources.txt
javac -encoding UTF-8 -cp "jocl-2.0.4.jar" -d bin @bin\sources.txt
if errorlevel 1 (
    echo Erro na compilacao! Verifique se o JDK e jocl-2.0.4.jar estao presentes.
    exit /b 1
)
del bin\sources.txt

echo [2/2] Executando analise comparativa...
java -cp "bin;jocl-2.0.4.jar" com.paralelismo.Main %*
