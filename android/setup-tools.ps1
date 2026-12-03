# 빌드 도구 한 번만 설치: Java 17 + Android SDK(build-tools 34, platform 34) → C:\Users\User\android-tools (약 1GB)
# 이 스크립트를 실행하면 Google Android SDK 라이선스에 동의하는 것으로 처리됩니다.
$ErrorActionPreference = "Stop"
$T = "$env:USERPROFILE\android-tools"
New-Item -ItemType Directory -Force $T | Out-Null
Set-Location $T

if (-not (Test-Path "$T\jdk\bin\java.exe")) {
    curl.exe -fSL -o jdk.zip "https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse"
    Expand-Archive jdk.zip jdk-tmp -Force
    Move-Item (Get-ChildItem jdk-tmp)[0].FullName "$T\jdk"
    Remove-Item jdk.zip, jdk-tmp -Recurse -Force
}
if (-not (Test-Path "$T\sdk\cmdline-tools\latest")) {
    curl.exe -fSL -o cmd.zip "https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip"
    Expand-Archive cmd.zip "$T\sdk\cmdline-tools" -Force
    Rename-Item "$T\sdk\cmdline-tools\cmdline-tools" latest
    Remove-Item cmd.zip
}
$env:JAVA_HOME = "$T\jdk"
("y`n" * 20) | & "$T\sdk\cmdline-tools\latest\bin\sdkmanager.bat" "--sdk_root=$T\sdk" "build-tools;34.0.0" "platforms;android-34"
if (-not (Test-Path "$T\sdk\build-tools\34.0.0\aapt2.exe")) { throw "SDK 설치 실패" }
"설치 완료: $T"
