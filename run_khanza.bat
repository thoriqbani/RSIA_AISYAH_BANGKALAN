@echo off
setlocal
chcp 65001 >nul
title Run SIMRS Khanza - RSIA Aisyah Bangkalan

rem ==========================================================
rem  Konfigurasi NetBeans 15 Ant & JDK (sama dengan IDE)
rem ==========================================================
set "JAVA_HOME=C:\Program Files\BellSoft\LibericaJDK-15-Full"
set "PATH=%JAVA_HOME%\bin;%PATH%"
set "NB_ANT=C:\Program Files\NetBeans-15\netbeans\extide\ant\bin\ant.bat"
set "NB_COPYLIBS=C:\Program Files\NetBeans-15\netbeans\java\ant\extra\org-netbeans-modules-java-j2seproject-copylibstask.jar"
set "NB_USER_PROPS=C:\Users\EE-IT\AppData\Roaming\NetBeans\15\build.properties"
set "PROJ_DIR=%~dp0"
if "%PROJ_DIR:~-1%"=="\" set "PROJ_DIR=%PROJ_DIR:~0,-1%"

if not exist "%JAVA_HOME%\bin\java.exe" (
    echo [ERROR] JDK tidak ditemukan: %JAVA_HOME%
    pause
    exit /b 1
)

if /i "%~1"=="jar" goto RUN_JAR
goto RUN_ANT

:RUN_JAR
if not exist "%PROJ_DIR%\dist\SIMRSKhanza.jar" (
    echo [ERROR] File JAR tidak ditemukan: %PROJ_DIR%\dist\SIMRSKhanza.jar
    pause
    exit /b 1
)
echo Menjalankan dist\SIMRSKhanza.jar ...
cd /d "%PROJ_DIR%\dist"
"%JAVA_HOME%\bin\java.exe" -Xmx2g -XX:+UseStringDeduplication -XX:G1PeriodicGCInterval=60000 -XX:MinHeapFreeRatio=10 -XX:MaxHeapFreeRatio=30 --add-opens java.base/java.lang=ALL-UNNAMED -jar "SIMRSKhanza.jar"
set "RC=%ERRORLEVEL%"
if "%RC%"=="0" exit /b 0
echo.
echo [ERROR] Gagal menjalankan SIMRSKhanza.jar [Exit Code: %RC%]
pause
exit /b %RC%

:RUN_ANT
if not exist "%NB_ANT%" (
    echo [ERROR] NetBeans Ant tidak ditemukan: %NB_ANT%
    pause
    exit /b 1
)

if not exist "%PROJ_DIR%\build.xml" (
    echo [ERROR] build.xml tidak ditemukan di %PROJ_DIR%
    pause
    exit /b 1
)

echo Menjalankan SIMRS Khanza via NetBeans Ant...
call "%NB_ANT%" ^
    -f "%PROJ_DIR%" ^
    -Dnb.internal.action.name=run ^
    -Dlibs.CopyLibs.classpath="%NB_COPYLIBS%" ^
    -Duser.properties.file="%NB_USER_PROPS%" ^
    run

set "RC=%ERRORLEVEL%"
if "%RC%"=="0" exit /b 0
echo.
echo [ERROR] Gagal menjalankan SIMRS Khanza [Exit Code: %RC%]
pause
exit /b %RC%
