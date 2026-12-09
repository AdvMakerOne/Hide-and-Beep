@echo off
setlocal
cd /d "%~dp0"
if not exist H:\ (echo H: drive not available.& exit /b 1)
if not defined JAVA_HOME (where java >nul 2>nul || (echo Install JDK 17 or configure JAVA_HOME or PATH.& exit /b 1))
if not defined ANDROID_HOME if not defined ANDROID_SDK_ROOT if not exist local.properties if exist "%LOCALAPPDATA%\Android\Sdk\platforms\android-37\android.jar" set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
if not defined ANDROID_HOME if not defined ANDROID_SDK_ROOT if not exist local.properties (echo Set ANDROID_HOME or create local.properties with Android SDK path.& exit /b 1)
set "GVER=9.6.0"
set "GCACHE=%LOCALAPPDATA%\HideAndBeep\gradle"
set "GRADLE=%GCACHE%\gradle-%GVER%\bin\gradle.bat"
if not exist "%GRADLE%" (
 powershell -NoProfile -Command "$ErrorActionPreference='Stop'; $d=$env:GCACHE; New-Item -ItemType Directory -Force $d; $u='https://services.gradle.org/distributions/gradle-'+$env:GVER+'-bin.zip'; $z=Join-Path $d 'gradle.zip'; Invoke-WebRequest $u -OutFile $z; $expected=(Invoke-RestMethod ($u+'.sha256')).Trim(); if((Get-FileHash $z -Algorithm SHA256).Hash -ne $expected){throw 'Gradle checksum mismatch'}; Expand-Archive $z $d -Force; Remove-Item $z"
 if errorlevel 1 exit /b 1
)
call "%GRADLE%" :app:testDebugUnitTest :app:assembleDebug
if errorlevel 1 exit /b 1
if not exist "app\build\outputs\apk\debug\app-debug.apk" exit /b 1
copy /y "app\build\outputs\apk\debug\app-debug.apk" "H:\HideAndBeep.apk" >nul
if errorlevel 1 exit /b 1
echo APK ready: H:\HideAndBeep.apk
exit /b 0
