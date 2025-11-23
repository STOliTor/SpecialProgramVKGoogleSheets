@echo off
chcp 65001 >nul
title SevanaLite Debug
echo Starting SevanaLite...

echo Java version:
jre\bin\java -version
echo.

echo JAR file check:
dir SevanaLite-0.0.1-SNAPSHOT.jar
echo.

echo Starting application...
jre\bin\java -jar SevanaLite-0.0.1-SNAPSHOT.jar

echo.
echo Application exited with code: %errorlevel%
pause
