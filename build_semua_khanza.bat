@echo off
setlocal EnableExtensions EnableDelayedExpansion
chcp 65001 >nul
title Rebuild SIMRS Khanza (NetBeans 15 Ant)

rem ==========================================================
rem  Konfigurasi NetBeans 15 Ant & JDK (identik dengan IDE)
rem ==========================================================
set "JAVA_HOME=C:\Program Files\BellSoft\LibericaJDK-15-Full"
set "PATH=%JAVA_HOME%\bin;%PATH%"
set "NB_ANT=C:\Program Files\NetBeans-15\netbeans\extide\ant\bin\ant.bat"
set "NB_COPYLIBS=C:\Program Files\NetBeans-15\netbeans\java\ant\extra\org-netbeans-modules-java-j2seproject-copylibstask.jar"
set "NB_USER_PROPS=C:\Users\EE-IT\AppData\Roaming\NetBeans\15\build.properties"

set "PROJ_ESTO=C:\RSIAESTOEBHU\Sourcecode\RSIA_ESTO_EBHU"
set "PROJ_AISYAH=C:\RSIA_AISYAH_BANGKALAN\sourcecode\RSIA_AISYAH_BANGKALAN"

rem Validasi environment
if not exist "%NB_ANT%" (
    echo [ERROR] NetBeans Ant tidak ditemukan: %NB_ANT%
    pause
    exit /b 1
)
if not exist "%JAVA_HOME%\bin\javac.exe" (
    echo [ERROR] JDK tidak ditemukan: %JAVA_HOME%
    pause
    exit /b 1
)

rem Dukungan argumen CLI (opsional): esto | aisyah | all | jar-esto | jar-aisyah | jar-all
set "MODE=%~1"
set "INTERACTIVE=0"
if "%MODE%"=="" (
    set "INTERACTIVE=1"
    call :MENU
)

set "OVERALL_RC=0"
set "ERR_ESTO=DILEWATI"
set "ERR_AISYAH=DILEWATI"

if /i "%MODE%"=="esto" (
    call :RUN_BUILD "RSIA ESTO EBHU" "%PROJ_ESTO%" "rebuild" "clean jar"
    if !BUILD_RC! equ 0 (set "ERR_ESTO=BERHASIL") else (set "ERR_ESTO=GAGAL [Exit Code: !BUILD_RC!]" & set "OVERALL_RC=1")
) else if /i "%MODE%"=="aisyah" (
    call :RUN_BUILD "RSIA AISYAH BANGKALAN" "%PROJ_AISYAH%" "rebuild" "clean jar"
    if !BUILD_RC! equ 0 (set "ERR_AISYAH=BERHASIL") else (set "ERR_AISYAH=GAGAL [Exit Code: !BUILD_RC!]" & set "OVERALL_RC=1")
) else if /i "%MODE%"=="all" (
    call :RUN_BUILD "RSIA ESTO EBHU" "%PROJ_ESTO%" "rebuild" "clean jar"
    if !BUILD_RC! equ 0 (set "ERR_ESTO=BERHASIL") else (set "ERR_ESTO=GAGAL [Exit Code: !BUILD_RC!]" & set "OVERALL_RC=1")

    call :RUN_BUILD "RSIA AISYAH BANGKALAN" "%PROJ_AISYAH%" "rebuild" "clean jar"
    if !BUILD_RC! equ 0 (set "ERR_AISYAH=BERHASIL") else (set "ERR_AISYAH=GAGAL [Exit Code: !BUILD_RC!]" & set "OVERALL_RC=1")
) else if /i "%MODE%"=="jar-esto" (
    call :RUN_BUILD "RSIA ESTO EBHU" "%PROJ_ESTO%" "build" "jar"
    if !BUILD_RC! equ 0 (set "ERR_ESTO=BERHASIL") else (set "ERR_ESTO=GAGAL [Exit Code: !BUILD_RC!]" & set "OVERALL_RC=1")
) else if /i "%MODE%"=="jar-aisyah" (
    call :RUN_BUILD "RSIA AISYAH BANGKALAN" "%PROJ_AISYAH%" "build" "jar"
    if !BUILD_RC! equ 0 (set "ERR_AISYAH=BERHASIL") else (set "ERR_AISYAH=GAGAL [Exit Code: !BUILD_RC!]" & set "OVERALL_RC=1")
) else if /i "%MODE%"=="jar-all" (
    call :RUN_BUILD "RSIA ESTO EBHU" "%PROJ_ESTO%" "build" "jar"
    if !BUILD_RC! equ 0 (set "ERR_ESTO=BERHASIL") else (set "ERR_ESTO=GAGAL [Exit Code: !BUILD_RC!]" & set "OVERALL_RC=1")

    call :RUN_BUILD "RSIA AISYAH BANGKALAN" "%PROJ_AISYAH%" "build" "jar"
    if !BUILD_RC! equ 0 (set "ERR_AISYAH=BERHASIL") else (set "ERR_AISYAH=GAGAL [Exit Code: !BUILD_RC!]" & set "OVERALL_RC=1")
) else if /i "%MODE%"=="exit" (
    exit /b 0
) else (
    echo [ERROR] Argumen tidak dikenal: %MODE%
    echo Penggunaan: %~nx0 [esto^|aisyah^|all^|jar-esto^|jar-aisyah^|jar-all]
    if "%INTERACTIVE%"=="1" pause
    exit /b 1
)

echo.
echo ==========================================================
echo  RINGKASAN BUILD
echo ==========================================================
echo  RSIA Esto Ebhu         : !ERR_ESTO!
echo  RSIA Aisyah Bangkalan  : !ERR_AISYAH!
echo ==========================================================
if "%INTERACTIVE%"=="1" (
    echo.
    pause
)
exit /b %OVERALL_RC%

:MENU
cls
echo ==========================================================
echo  BUILD SIMRS KHANZA - NETBEANS 15 ANT
echo ==========================================================
echo  [1] Clean and Build  - RSIA Esto Ebhu
echo  [2] Clean and Build  - RSIA Aisyah Bangkalan
echo  [3] Clean and Build  - KEDUANYA (Esto Ebhu + Aisyah)
echo  [4] Build Cepat (jar)- RSIA Esto Ebhu
echo  [5] Build Cepat (jar)- RSIA Aisyah Bangkalan
echo  [6] Build Cepat (jar)- KEDUANYA (Esto Ebhu + Aisyah)
echo  [0] Keluar
echo ==========================================================
set /p "PILIH=Pilih menu [0-6] (default 3): "
if "%PILIH%"=="" set "PILIH=3"
if "%PILIH%"=="1" set "MODE=esto" & exit /b 0
if "%PILIH%"=="2" set "MODE=aisyah" & exit /b 0
if "%PILIH%"=="3" set "MODE=all" & exit /b 0
if "%PILIH%"=="4" set "MODE=jar-esto" & exit /b 0
if "%PILIH%"=="5" set "MODE=jar-aisyah" & exit /b 0
if "%PILIH%"=="6" set "MODE=jar-all" & exit /b 0
if "%PILIH%"=="0" set "MODE=exit" & exit /b 0
echo Pilihan tidak valid!
timeout /t 2 >nul
goto MENU

:RUN_BUILD
set "PROJ_LABEL=%~1"
set "PROJ_DIR=%~2"
set "NB_ACTION=%~3"
set "ANT_TARGETS=%~4"
set "BUILD_RC=1"

echo.
echo ==========================================================
echo  [%DATE% %TIME%] MULAI: %PROJ_LABEL% (%ANT_TARGETS%)
echo  Folder: %PROJ_DIR%
echo ==========================================================

if not exist "%PROJ_DIR%\build.xml" (
    echo [ERROR] build.xml tidak ditemukan di %PROJ_DIR%
    set "BUILD_RC=1"
    exit /b 1
)

call "%NB_ANT%" ^
    -f "%PROJ_DIR%" ^
    -Dnb.internal.action.name=%NB_ACTION% ^
    -Dlibs.CopyLibs.classpath="%NB_COPYLIBS%" ^
    -Duser.properties.file="%NB_USER_PROPS%" ^
    %ANT_TARGETS%

set "BUILD_RC=%ERRORLEVEL%"

echo.
if "%BUILD_RC%"=="0" (
    echo [%DATE% %TIME%] BERHASIL: %PROJ_LABEL%
    if exist "%PROJ_DIR%\dist\SIMRSKhanza.jar" (
        for %%A in ("%PROJ_DIR%\dist\SIMRSKhanza.jar") do (
            echo   Output: %%~fA [%%~zA bytes, %%~tA]
        )
    )
) else (
    echo [%DATE% %TIME%] GAGAL: %PROJ_LABEL% [Exit Code: %BUILD_RC%]
)
exit /b %BUILD_RC%
