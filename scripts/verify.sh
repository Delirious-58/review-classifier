#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
command -v java >/dev/null || { echo 'Java 17+ is required'; exit 2; }
command -v javac >/dev/null || { echo 'JDK 17+ with javac is required'; exit 2; }
command -v mvn >/dev/null || { echo 'Maven is required'; exit 2; }
java -version
javac -version
mvn --batch-mode clean verify
