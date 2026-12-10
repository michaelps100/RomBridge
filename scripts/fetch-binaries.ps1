# Baixa os binarios arm64 do rclone e do fusermount3 (builds Android/Termux usados pelo
# modulo karilaa-dev/rclone-mount-magisk v1.15) e coloca em app/src/main/jniLibs/arm64-v8a/.
# Os arquivos sao conferidos por SHA-256 antes de serem usados.
$ErrorActionPreference = 'Stop'

$url  = 'https://github.com/karilaa-dev/rclone-mount-magisk/releases/download/v1.15/rclone.mount-v1.15.zip'
$want = @{
    'rclone'      = @{ out = 'librclone.so';      sha = '8bbe63deff4b124b643183e3f30e2f3f6ce64bfa51c1630f912921423bee648e' }
    'fusermount3' = @{ out = 'libfusermount3.so'; sha = '39d23d876f871de720b8fe8d82b32f852895373eba80401fe5f9224c40fdbe44' }
}

$root = Split-Path -Parent $PSScriptRoot
$dest = Join-Path $root 'app\src\main\jniLibs\arm64-v8a'
New-Item -ItemType Directory -Force $dest | Out-Null

$tmp = Join-Path ([IO.Path]::GetTempPath()) ('rombridge-' + [guid]::NewGuid())
New-Item -ItemType Directory $tmp | Out-Null
try {
    $zip = Join-Path $tmp 'module.zip'
    Write-Host "Baixando $url ..."
    Invoke-WebRequest -Uri $url -OutFile $zip -UseBasicParsing

    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $z = [IO.Compression.ZipFile]::OpenRead($zip)
    try {
        foreach ($name in $want.Keys) {
            $entry = $z.GetEntry("common/binary/arm64/$name")
            if (-not $entry) { throw "common/binary/arm64/$name nao encontrado no zip" }
            $target = Join-Path $dest $want[$name].out
            [IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $target, $true)
            $hash = (Get-FileHash -Algorithm SHA256 $target).Hash.ToLower()
            if ($hash -ne $want[$name].sha) {
                Remove-Item $target
                throw "SHA-256 diferente para $name (esperado $($want[$name].sha), obtido $hash)"
            }
            Write-Host "OK  $($want[$name].out)  $hash"
        }
    } finally { $z.Dispose() }
} finally {
    Remove-Item -Recurse -Force $tmp
}
