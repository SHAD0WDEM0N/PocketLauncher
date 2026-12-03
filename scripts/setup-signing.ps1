# Run once on a trusted Windows PC with Java keytool and GitHub CLI installed.
# The private key stays outside the repository. Do not upload it to chat or commit it.
$ErrorActionPreference = "Stop"
$repo = "SHAD0WDEM0N/PocketLauncher"
$dir = Join-Path $env:USERPROFILE ".pocketlauncher-signing"
New-Item -ItemType Directory -Force $dir | Out-Null
$key = Join-Path $dir "pocketlauncher.p12"
if (-not (Test-Path $key)) {
    & keytool -genkeypair -keystore $key -storetype PKCS12 -alias pocketlauncher -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=PocketLauncher, O=Upkite Studios, C=GB"
    if ($LASTEXITCODE -ne 0) { throw "Key generation failed" }
}
& gh auth status
if ($LASTEXITCODE -ne 0) { throw "Run gh auth login first" }
[Convert]::ToBase64String([IO.File]::ReadAllBytes($key)) | & gh secret set POCKETLAUNCHER_KEYSTORE_BASE64 --repo $repo
if ($LASTEXITCODE -ne 0) { throw "Keystore secret failed" }
Write-Host "Enter the exact keystore password when GitHub CLI prompts:"
& gh secret set POCKETLAUNCHER_KEYSTORE_PASSWORD --repo $repo
if ($LASTEXITCODE -ne 0) { throw "Password secret failed" }
Write-Host "Keep an offline backup of $key and the password. Never regenerate the key for an update."
