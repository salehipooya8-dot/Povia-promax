$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $PSScriptRoot
$Assets = Join-Path $Root 'app/src/main/assets'
$Temp = Join-Path $Root '.model-download'
New-Item -ItemType Directory -Force -Path $Assets, $Temp | Out-Null
function Install-Model($Name, $Url) {
    $Zip = Join-Path $Temp "$Name.zip"
    $Extract = Join-Path $Temp "extract-$Name"
    $Dest = Join-Path $Assets $Name
    Write-Host "Downloading $Name ..."
    Invoke-WebRequest -Uri $Url -OutFile $Zip
    if (Test-Path $Extract) { Remove-Item $Extract -Recurse -Force }
    if (Test-Path $Dest) { Remove-Item $Dest -Recurse -Force }
    Expand-Archive -Path $Zip -DestinationPath $Extract -Force
    $ModelRoot = Get-ChildItem $Extract -Directory | Select-Object -First 1
    if (-not $ModelRoot) { throw "Invalid model archive: $Name" }
    New-Item -ItemType Directory -Force -Path $Dest | Out-Null
    Copy-Item (Join-Path $ModelRoot.FullName '*') $Dest -Recurse -Force
}
Install-Model 'model-fa' 'https://alphacephei.com/vosk/models/vosk-model-small-fa-0.42.zip'
Install-Model 'model-en' 'https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip'
Remove-Item $Temp -Recurse -Force
Write-Host 'Offline models are ready. Rebuild the Android app.'
