param([string]$Web,[string]$Sdk,[string]$Out,[string]$Store)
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
& "$env:WINDIR\Microsoft.NET\Framework64\v4.0.30319\csc.exe" /nologo /target:winexe /platform:x64 /resource:index.html,index.html "/out:$win\Neurotron.exe" /r:System.Security.dll /r:System.Net.Http.dll /r:System.Web.Extensions.dll "/r:$win\Microsoft.Web.WebView2.Core.dll" "/r:$win\Microsoft.Web.WebView2.WinForms.dll" windows\Main.cs
Compress-Archive "$win\*" "$Out\Neurotron-Windows-x64.zip"
& "$bt\aapt2.exe" link -I $jar --manifest android/AndroidManifest.xml -A "$Out\assets" -o "$Out\base.apk"
javac -encoding UTF-8 --release 8 -classpath $jar -d "$Out\classes" android/Main.java
jar cf "$Out\app.jar" -C "$Out\classes" .
& "$bt\d8.bat" --lib $jar --min-api 26 --output $Out "$Out\app.jar"
jar uf "$Out\base.apk" -C $Out classes.dex
& "$bt\zipalign.exe" -f -p 4 "$Out\base.apk" "$Out\aligned.apk"
& "$bt\apksigner.bat" sign --ks $Store --ks-pass env:NEURO_PASS --out "$Out\Neurotron-Android.apk" "$Out\aligned.apk"
& "$bt\apksigner.bat" verify --verbose "$Out\Neurotron-Android.apk"
& "$bt\aapt.exe" dump badging "$Out\Neurotron-Android.apk" | Select-String 'package:|launchable-activity'


