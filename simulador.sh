#!/bin/sh
mkdir -p out
javac -encoding UTF-8 -d out src/consenso/*.java
java -cp out consenso.Simulador
