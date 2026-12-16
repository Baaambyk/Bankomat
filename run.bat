@echo off
chcp 65001 >nul
cd /d "%~dp0"

if not exist "bin" mkdir "bin"
javac --release 17 -encoding UTF-8 -d "bin" src\*.java
if errorlevel 1 goto blad

java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "bin" Bankomat
echo.
pause
exit /b 0

:blad
echo Blad kompilacji. Sprawdz, czy zainstalowano JDK 17 lub nowsze.
pause
exit /b 1
