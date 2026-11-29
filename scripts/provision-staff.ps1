$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$war = Join-Path $root 'target\case-management-system.war'
if (-not (Test-Path -LiteralPath $war)) {
    throw 'Build the WAR first with Maven, then run this script again.'
}

$temporary = Join-Path ([System.IO.Path]::GetTempPath()) ("cleartrail-staff-" + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $temporary | Out-Null
try {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [System.IO.Compression.ZipFile]::ExtractToDirectory($war, $temporary)
    $classes = Join-Path $temporary 'WEB-INF\classes'
    $driver = Get-ChildItem -LiteralPath (Join-Path $temporary 'WEB-INF\lib') -Filter 'mysql-connector-j-*.jar' | Select-Object -First 1
    if (-not $driver) { throw 'The WAR does not contain the MySQL JDBC driver.' }
    Push-Location $root
    try {
        & java -cp "$classes;$($driver.FullName)" com.cybercrime.casemanagement.util.ProvisionLegacyStaff
        if ($LASTEXITCODE -ne 0) { throw "Staff provisioning failed with exit code $LASTEXITCODE." }
    }
    finally { Pop-Location }
}
finally {
    $tempRoot = [System.IO.Path]::GetFullPath([System.IO.Path]::GetTempPath())
    $resolvedTemporary = [System.IO.Path]::GetFullPath($temporary)
    if ($resolvedTemporary.StartsWith($tempRoot, [System.StringComparison]::OrdinalIgnoreCase)) {
        Remove-Item -LiteralPath $resolvedTemporary -Recurse -Force
    }
}
