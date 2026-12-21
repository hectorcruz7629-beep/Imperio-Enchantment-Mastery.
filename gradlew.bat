@echo off
setlocal
set "GRADLE_VERSION=8.8"
set "BOOTSTRAP_ROOT=%USERPROFILE%\.gradle\imperio-bootstrap"
set "GRADLE_HOME=%BOOTSTRAP_ROOT%\gradle-%GRADLE_VERSION%"
if exist "%GRADLE_HOME%\bin\gradle.bat" goto run_gradle
if not exist "%BOOTSTRAP_ROOT%" mkdir "%BOOTSTRAP_ROOT%"
set "ZIP_PATH=%TEMP%\gradle-%GRADLE_VERSION%-bin.zip"
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ProgressPreference='SilentlyContinue'; Invoke-WebRequest -Uri 'https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip' -OutFile '%ZIP_PATH%'; Expand-Archive -Path '%ZIP_PATH%' -DestinationPath '%BOOTSTRAP_ROOT%' -Force"
if errorlevel 1 exit /b %ERRORLEVEL%
:run_gradle
call "%GRADLE_HOME%\bin\gradle.bat" %*
exit /b %ERRORLEVEL%
