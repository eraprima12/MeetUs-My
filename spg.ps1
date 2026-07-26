# spg.ps1 - MeetUs Super Fast Build, Install, Launch & Scrcpy Mirroring Script
param (
    [switch]$NoMirror,
    [switch]$OnlyMirror
)

$ADB = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"

if ($OnlyMirror) {
    Write-Host "[*] Starting scrcpy screen mirror..." -ForegroundColor Cyan
    scrcpy --max-size=1080 --stay-awake --window-title="MeetUs Live Mirror"
    exit 0
}

Write-Host "[1/3] Building MeetUs Debug APK..." -ForegroundColor Yellow
./gradlew assembleDebug

if ($LASTEXITCODE -eq 0) {
    Write-Host "[2/3] Installing to Android device..." -ForegroundColor Green
    & $ADB install -r "app/build/outputs/apk/debug/app-debug.apk"
    
    Write-Host "[3/3] Launching MeetUs..." -ForegroundColor Green
    & $ADB shell am start -n com.secoms.meetus/.presentation.splash.SplashActivity

    if (-not $NoMirror) {
        Write-Host "[*] Launching scrcpy screen mirror..." -ForegroundColor Cyan
        Start-Process scrcpy -ArgumentList "--max-size=1080 --stay-awake --window-title=`"MeetUs Live Mirror`""
    }
} else {
    Write-Host "[!] Build failed!" -ForegroundColor Red
}
