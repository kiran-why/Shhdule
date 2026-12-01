$ErrorActionPreference = 'Stop'
$fonts = Join-Path (Split-Path -Parent $PSScriptRoot) 'android\app\src\main\assets\fonts'
New-Item -ItemType Directory -Force -Path $fonts | Out-Null
function Get-FontFile($url, $name) {
    $destination = Join-Path $fonts $name
    $temporary = "$destination.download"
    try {
        Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $temporary
        if ((Get-Item $temporary).Length -lt 100) { throw "Invalid download: $name" }
        if ($name -match '\.(ttf|otf)$') {
            $bytes = [IO.File]::ReadAllBytes($temporary)
            $signature = [BitConverter]::ToString($bytes, 0, 4)
            if ($signature -notin @('00-01-00-00','4F-54-54-4F','74-72-75-65')) { throw "Invalid font: $name" }
        }
        Move-Item -LiteralPath $temporary -Destination $destination -Force
        Write-Host "OK: $name"
    } finally {
        if (Test-Path -LiteralPath $temporary) { Remove-Item -LiteralPath $temporary -Force }
    }
}
Get-FontFile 'https://raw.githubusercontent.com/JetBrains/JetBrainsMono/19371302b95d218af43299bce79ddbddd0bc364d/fonts/ttf/JetBrainsMono-Regular.ttf' 'jetbrains_mono.ttf'
Get-FontFile 'https://raw.githubusercontent.com/JetBrains/JetBrainsMono/19371302b95d218af43299bce79ddbddd0bc364d/OFL.txt' 'jetbrains_mono-OFL.txt'
Get-FontFile 'https://raw.githubusercontent.com/google/fonts/main/ofl/firacode/FiraCode%5Bwght%5D.ttf' 'fira_code.ttf'
Get-FontFile 'https://raw.githubusercontent.com/google/fonts/main/ofl/firacode/OFL.txt' 'fira_code-OFL.txt'
Get-FontFile 'https://ftp.gnu.org/gnu/unifont/unifont-17.0.03/unifont-17.0.03.otf' 'unifont.otf'
# The Unifont license and copyright are embedded in the OpenType metadata.
Write-Host 'GNU Unifont source and license: https://ftp.gnu.org/gnu/unifont/unifont-17.0.03/'
