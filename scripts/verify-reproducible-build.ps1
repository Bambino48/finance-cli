$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
Push-Location -LiteralPath $repo
try {
    $output = Join-Path 'target' ('reproducibility-' + [guid]::NewGuid().ToString('N'))
    New-Item -ItemType Directory -Path $output | Out-Null
    $artifacts = @{}
    foreach ($build in 'first', 'second') {
        $directory = Join-Path $output $build
        & .\mvnw.cmd --batch-mode --no-transfer-progress '-Pquality,sbom' "-Dfinancecli.build.directory=$directory" verify
        if ($LASTEXITCODE -ne 0) { throw "Maven verification failed for $build" }
        $artifacts[$build] = @(Get-ChildItem -LiteralPath $directory -File |
            Where-Object Name -Match '\.jar$|^finance-cli-.+-distribution\.(zip|tar\.gz)$|^bom\.(json|xml)$' |
            Sort-Object Name)
        if ($artifacts[$build].Count -ne 6) { throw "Expected two JARs, two archives and two SBOMs for $build" }
    }

    $results = foreach ($file in $artifacts.first) {
        $other = Join-Path (Join-Path $output 'second') $file.Name
        $firstHash = (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash.ToLowerInvariant()
        $secondHash = (Get-FileHash -LiteralPath $other -Algorithm SHA256).Hash.ToLowerInvariant()
        [pscustomobject]@{ Artifact = $file.Name; First = $firstHash; Second = $secondHash }
    }
    $report = Join-Path $output 'sha256-comparison.csv'
    $results | Export-Csv -LiteralPath $report -NoTypeInformation -Encoding utf8
    $results | Format-Table -AutoSize
    if ($results | Where-Object { $_.First -cne $_.Second }) {
        throw "Non-reproducible artifacts. See $report"
    }
    Write-Output "SHA-256 matches for all six artifacts. See $report"
} finally {
    Pop-Location
}
