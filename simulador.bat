@echo off
if not exist out mkdir out
javac -encoding UTF-8 -d out src\consenso\*.java
java -cp out consenso.Simulador
pause
