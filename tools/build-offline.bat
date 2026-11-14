@echo off
rem =====================================================================
rem  SkyDeck - offline build (cmd version of build-offline.ps1)
rem  usage: tools\build-offline.bat [JDK_HOME] [VERSION]
rem     tools\build-offline.bat "C:\Program Files\Java\jdk1.8.0_202" 1.1.0
rem =====================================================================
setlocal
set "JDK=%~1"
if "%JDK%"=="" set "JDK=C:\Program Files\Java\jdk1.8.0_202"
set "VER=%~2"
if "%VER%"=="" set "VER=1.1.0"
set "MCV=1.7.10-10.13.4.1614-1.7.10"
set "GC=%USERPROFILE%\.gradle\caches"
set "FORGEDIR=%GC%\minecraft\net\minecraftforge\forge\%MCV%"
set "FORGESRC=%FORGEDIR%\forgeSrc-%MCV%.jar"
set "SRG=%FORGEDIR%\srgs\mcp-srg.srg"
set "SS=%GC%\forge_gradle\maven_downloader\net\md-5\SpecialSource\1.8.3\SpecialSource-1.8.3-shaded.jar"

if not exist "%FORGESRC%" echo [ERROR] missing %FORGESRC% & exit /b 1
if not exist "%SRG%" echo [ERROR] missing %SRG% & exit /b 1
if not exist "%SS%" echo [ERROR] missing %SS% & exit /b 1

set "ROOT=%~dp0.."
pushd "%ROOT%"

if exist build-offline rmdir /s /q build-offline
mkdir build-offline\stubs
mkdir build-offline\classes
mkdir build-offline\stage

dir /s /b tools\stubs\*.java > build-offline\stubs.txt
"%JDK%\bin\javac.exe" -encoding UTF-8 -source 1.6 -target 1.6 -nowarn -d build-offline\stubs @build-offline\stubs.txt
if errorlevel 1 goto fail

dir /s /b src\main\java\*.java > build-offline\src.txt
"%JDK%\bin\javac.exe" -encoding UTF-8 -source 1.8 -target 1.8 -nowarn -classpath "%FORGESRC%;build-offline\stubs" -d build-offline\classes @build-offline\src.txt
if errorlevel 1 goto fail

"%JDK%\bin\jar.exe" cf build-offline\mcp.jar -C build-offline\classes .
if errorlevel 1 goto fail

"%JDK%\bin\java.exe" -cp "%SS%;%FORGESRC%" net.md_5.specialsource.SpecialSource --live --in-jar build-offline\mcp.jar --out-jar build-offline\reobf.jar --srg-in "%SRG%"
if errorlevel 1 goto fail

pushd build-offline\stage
"%JDK%\bin\jar.exe" xf ..\reobf.jar
popd
copy /y src\main\resources\mcmod.info build-offline\stage\mcmod.info >nul

if not exist build\libs mkdir build\libs
if exist "build\libs\skydeck-1.7.10-%VER%.jar" del /q "build\libs\skydeck-1.7.10-%VER%.jar"
pushd build-offline\stage
"%JDK%\bin\jar.exe" cf "..\..\build\libs\skydeck-1.7.10-%VER%.jar" .
popd
if errorlevel 1 goto fail

echo.
echo [OK] build\libs\skydeck-1.7.10-%VER%.jar
popd
exit /b 0

:fail
echo.
echo [FAILED]
popd
exit /b 1
