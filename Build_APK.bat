@echo off
setlocal
cd /d "%~dp0"
set "APK_DIR=H:\My Drive\Android Builds\Hide-and-Beep"
if not exist "H:\My Drive\Android Builds" (echo H: Google Drive Android Builds folder not available.& exit /b 1)
if not defined JAVA_HOME (where java >nul 2>nul || (echo Install JDK 17 or configure JAVA_HOME or PATH.& exit /b 1))
if not defined ANDROID_HOME if not defined ANDROID_SDK_ROOT if not exist local.properties if exist "%SystemDrive%\Android\platforms\android-37.2\android.jar" set "ANDROID_HOME=%SystemDrive%\Android"
if not defined ANDROID_HOME if not defined ANDROID_SDK_ROOT if not exist local.properties if exist "%LOCALAPPDATA%\Android\Sdk\platforms\android-37\android.jar" set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
if not defined ANDROID_HOME if not defined ANDROID_SDK_ROOT if not exist local.properties (echo Set ANDROID_HOME or create local.properties with Android SDK path.& exit /b 1)
set "GVER=9.6.0"
set "GCACHE=%LOCALAPPDATA%\HideAndBeep\gradle"
set "GRADLE=%GCACHE%\gradle-%GVER%\bin\gradle.bat"
if not exist "%GRADLE%" (
 powershell -NoProfile -Command "$ErrorActionPreference='Stop'; $d=$env:GCACHE; New-Item -ItemType Directory -Force $d | Out-Null; $u='https://services.gradle.org/distributions/gradle-'+$env:GVER+'-bin.zip'; $z=Join-Path $d 'gradle.zip'; Invoke-WebRequest $u -OutFile $z; $expected=(Invoke-RestMethod ($u+'.sha256')).Trim().ToLowerInvariant(); $stream=[IO.File]::OpenRead($z); try {$sha=[Security.Cryptography.SHA256]::Create(); try {$actual=[BitConverter]::ToString($sha.ComputeHash($stream)).Replace('-','').ToLowerInvariant()} finally {$sha.Dispose()}} finally {$stream.Dispose()}; if($actual -ne $expected){Remove-Item -Force $z; throw 'Gradle checksum mismatch'}; Expand-Archive $z $d -Force; Remove-Item -Force $z"
 if errorlevel 1 exit /b 1
)
call "%GRADLE%" :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
if errorlevel 1 exit /b 1
if not exist "app\build\outputs\apk\debug\app-debug.apk" exit /b 1
if not exist "%APK_DIR%" mkdir "%APK_DIR%"
if errorlevel 1 exit /b 1
copy /y "app\build\outputs\apk\debug\app-debug.apk" "%APK_DIR%\HideAndBeep.apk" >nul
if errorlevel 1 exit /b 1
echo APK ready: %APK_DIR%\HideAndBeep.apk
exit /b 0
