# Run once on a trusted Windows PC. Keep the key/password offline, never share in chat.
$ErrorActionPreference = "Stop"
$repo = "SHAD0WDEM0N/PocketLauncher"
$dir = Join-Path $env:USERPROFILE ".pocketlauncher-signing"
$key = Join-Path $dir "pocketlauncher.p12"
$gh = (Get-Command gh -ErrorAction Stop).Source
$keytool = (Get-Command keytool -ErrorAction Stop).Source

function Assert-Exit([string]$message) {
    if ($LASTEXITCODE -ne 0) { throw $message }
}
function Set-Secret([string]$name, [string]$value) {
    # Send exactly the secret value through stdin, not via command-line arguments.
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $gh
    $psi.Arguments = "secret set $name --repo $repo"
    $psi.UseShellExecute = $false
    $psi.RedirectStandardInput = $true
    $proc = [System.Diagnostics.Process]::Start($psi)
    try {
        $proc.StandardInput.Write($value)
        $proc.StandardInput.Close()
        $proc.WaitForExit()
        if ($proc.ExitCode -ne 0) { throw "Could not set $name" }
    } finally { $proc.Dispose() }
}

& $gh auth status
Assert-Exit "Run gh auth login first."
# Parse JSON in PowerShell rather than passing a jq expression with embedded quotes
# through Windows PowerShell 5.1's native command argument parser.
$secretJson = & $gh secret list --repo $repo --json name
Assert-Exit "Cannot inspect repository signing secrets. Use the repository owner account."
$secretNames = @(($secretJson -join "`n" | ConvertFrom-Json) | ForEach-Object { $_.name })
$variableJson = & $gh variable list --repo $repo --json name,value
Assert-Exit "Cannot inspect repository signing variable."
$variables = @(($variableJson -join "`n" | ConvertFrom-Json) | Where-Object { $_.name -eq "POCKETLAUNCHER_SIGNER_SHA256" } | ForEach-Object { $_.value })
$pinned = ($variables -join "").Trim().ToLowerInvariant()
$hasSigningSecrets = ($secretNames -contains "POCKETLAUNCHER_KEYSTORE_BASE64") -or ($secretNames -contains "POCKETLAUNCHER_KEYSTORE_PASSWORD")
if (($hasSigningSecrets -or $pinned) -and !(Test-Path -LiteralPath $key)) {
    throw "Signing is already configured or partially configured. Restore the ORIGINAL key to $key before continuing; do not generate a replacement."
}
if ($hasSigningSecrets -and !$pinned) {
    $confirm = Read-Host "Signing secrets already exist. Only proceed if $key is the original key. Type ORIGINAL to continue"
    if ($confirm -cne "ORIGINAL") { throw "Stopped without changing credentials." }
}
New-Item -ItemType Directory -Force $dir | Out-Null
if (!(Test-Path -LiteralPath $key)) {
    Write-Host "Choose a strong, unique keystore password and keep it in your password manager."
    & $keytool -genkeypair -keystore $key -storetype PKCS12 -alias pocketlauncher -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=PocketLauncher, O=Upkite Studios, C=GB"
    Assert-Exit "Key generation failed."
}
$secure = Read-Host "Enter the exact keystore password" -AsSecureString
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
$cert = Join-Path $dir "pocketlauncher-public-cert.der"
try {
    $password = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)
    $env:POCKETLAUNCHER_SETUP_PASSWORD = $password
    & $keytool -exportcert -keystore $key -storetype PKCS12 -alias pocketlauncher -storepass:env POCKETLAUNCHER_SETUP_PASSWORD -file $cert
    Assert-Exit "Keystore password or alias is invalid."
    $fingerprint = (Get-FileHash -Algorithm SHA256 -LiteralPath $cert).Hash.ToLowerInvariant()
    if ($pinned -and ($pinned -ne $fingerprint)) {
        throw "The key does not match the repository's pinned signing certificate. No credentials changed."
    }
    if (!$pinned) {
        & $gh variable set POCKETLAUNCHER_SIGNER_SHA256 --repo $repo --body $fingerprint
        Assert-Exit "Could not pin the signing certificate."
    }
    Set-Secret "POCKETLAUNCHER_KEYSTORE_BASE64" ([Convert]::ToBase64String([IO.File]::ReadAllBytes($key)))
    Set-Secret "POCKETLAUNCHER_KEYSTORE_PASSWORD" $password
} finally {
    Remove-Item Env:POCKETLAUNCHER_SETUP_PASSWORD -ErrorAction SilentlyContinue
    Remove-Variable password -ErrorAction SilentlyContinue
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)
    $secure.Dispose()
}
Write-Host "Signing configured. Public certificate SHA-256: $fingerprint"
Write-Host "Keep an encrypted offline backup of $key and its password. NEVER regenerate it."
& $gh workflow run android.yml --repo $repo --ref master
Assert-Exit "Signing is configured; manually run PocketLauncher Android CI on master if dispatch failed."
Write-Host "First signed build queued: https://github.com/$repo/actions"
