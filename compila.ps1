param([string]$Web,[string]$Sdk,[string]$Out,[string]$Store,[string]$Native)
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
Set-Location $PSScriptRoot

$bt="$Sdk\build-tools\36.0.0"
$jar="$Sdk\platforms\android-35\android.jar"
$win="$Out\Windows"
New-Item -ItemType Directory $win,"$Out\assets","$Out\classes" | Out-Null
Copy-Item index.html "$Out\assets"
Copy-Item LICENSE,NOTICE,"$Web\lib\net462\Microsoft.Web.WebView2.Core.dll","$Web\lib\net462\Microsoft.Web.WebView2.WinForms.dll","$Web\runtimes\win-x64\native\WebView2Loader.dll" $win
Copy-Item "$Web\LICENSE.txt" "$win\WebView2-LICENSE.txt"
Copy-Item "$Web\NOTICE.txt" "$win\WebView2-NOTICE.txt"
& "$env:WINDIR\Microsoft.NET\Framework64\v4.0.30319\csc.exe" /nologo /target:winexe /win32icon:windows/neurotron.ico /platform:x64 /resource:index.html,index.html "/out:$win\Neurotron.exe" "/r:$env:WINDIR\Microsoft.NET\assembly\GAC_MSIL\System.Speech\v4.0_4.0.0.0__31bf3856ad364e35\System.Speech.dll" /r:System.Security.dll /r:System.Net.Http.dll /r:System.Web.Extensions.dll "/r:$win\Microsoft.Web.WebView2.Core.dll" "/r:$win\Microsoft.Web.WebView2.WinForms.dll" windows\Main.cs
Copy-Item motore.py,wifi.py,skill_bridge.py,safe_skill_files.py,*.cmd,README.md,LLAMA-LICENSE.txt,"$Native\optimized\bin\llama-server.exe" $win
New-Item -ItemType Directory "$win\originale","$Out\lib\arm64-v8a" | Out-Null
Copy-Item skill "$win\skill" -Recurse
Copy-Item originale/src,originale/pyproject.toml,originale/uv.lock,originale/README.md "$win\originale" -Recurse

$cc="$Sdk\ndk\28.2.13676358\toolchains\llvm\prebuilt\windows-x86_64\bin\aarch64-linux-android26-clang++.cmd"
& $cc -std=c++17 -O3 -shared -static-libstdc++ -fPIC -s "-Wl,-z,max-page-size=16384" "-Wl,--no-undefined" "-I$Native\llama\include" "-I$Native\llama\ggml\include" android/gguf.cpp "-L$Native\arm\src" "-L$Native\arm\ggml\src" "-Wl,--start-group" -lllama -lggml -lggml-base -lggml-cpu "-Wl,--end-group" -llog -landroid -o "$Out\lib\arm64-v8a\libneuro.so"
Copy-Item originale/android/CREDITS.md,LLAMA-LICENSE.txt,LICENSE,NOTICE "$Out\assets"
& "$bt\aapt2.exe" compile --dir android/res -o "$Out\res.zip"
& "$bt\aapt2.exe" link "$Out\res.zip" -I $jar --manifest android/AndroidManifest.xml -A "$Out\assets" -o "$Out\base.apk"
$kl=(Get-Item "$env:USERPROFILE\.gradle\wrapper\dists\gradle-9.3.1-bin\*\gradle-9.3.1\lib" | Select-Object -First 1).FullName
$std="$kl\kotlin-stdlib-2.2.21.jar"
java -cp "$kl\*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 1.8 -classpath "$jar;$std" -d "$Out\classes" android/PilotRules.kt android/PilotService.kt
javac -encoding UTF-8 --release 8 -classpath "$jar;$std;$Out\classes" -d "$Out\classes" android/Main.java android/Memory.java android/Background.java android/LocalSpeech.java android/WakePhrase.java android/WakeService.java android/WakeAnswer.java android/UpdateRelease.java
jar cf "$Out\app.jar" -C "$Out\classes" .
& "$bt\d8.bat" --lib $jar --min-api 26 --output $Out "$Out\app.jar" $std
jar uf "$Out\base.apk" -C $Out classes.dex -C $Out lib
& "$bt\zipalign.exe" -f -p 4 "$Out\base.apk" "$Out\aligned.apk"
& "$bt\apksigner.bat" sign --ks $Store --ks-pass env:NEURO_PASS --out "$Out\Neurotron-Android.apk" "$Out\aligned.apk"
& "$bt\apksigner.bat" verify --verbose "$Out\Neurotron-Android.apk"
& "$bt\aapt.exe" dump badging "$Out\Neurotron-Android.apk" | Select-String 'package:|launchable-activity'
Compress-Archive "$win\*" "$Out\Neurotron-Windows-x64.zip"


