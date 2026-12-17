param([string]$Root = (Get-Location).Path)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem

function Get-ModuleDigest($File, [switch]$Jar) {
    if ($File.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Linked module' }
    $stream = [IO.File]::OpenRead($File.FullName)
    $sha = [Security.Cryptography.SHA256]::Create()
    try {
        $raw = [BitConverter]::ToString($sha.ComputeHash($stream)).Replace('-', '')
        if (!$Jar) { return $raw }
        $stream.Position = 0
        $zip = [IO.Compression.ZipArchive]::new($stream, [IO.Compression.ZipArchiveMode]::Read, $true)
        try {
            $entries = [Collections.Generic.SortedDictionary[string,string]]::new([StringComparer]::Ordinal)
            $total = 0L
            foreach ($entry in $zip.Entries) {
                if (!$entry.FullName.EndsWith('.class', [StringComparison]::Ordinal)) { continue }
                $total += $entry.Length
                if ($total -gt 32MB -or $entries.Count -ge 4096 -or $entry.Length -lt 4) { throw 'Invalid class size or count' }
                $inputStream = $entry.Open()
                try {
                    $bytes = [byte[]]::new([int]$entry.Length)
                    $offset = 0
                    while ($offset -lt $bytes.Length) {
                        $n = $inputStream.Read($bytes,$offset,$bytes.Length-$offset)
                        if (!$n) { throw 'Truncated class' }
                        $offset += $n
                    }
                    if ($inputStream.ReadByte() -ne -1 -or [BitConverter]::ToString($bytes,0,4) -ne 'CA-FE-BA-BE') { throw 'Invalid class' }
                    $entries.Add($entry.FullName,[BitConverter]::ToString($sha.ComputeHash($bytes)))
                } finally { $inputStream.Dispose() }
            }
            if (!$entries.ContainsKey('itmc/regedit/RegisterMain.class')) { throw 'Missing registration class' }
            $manifest = foreach ($item in $entries.GetEnumerator()) {
                [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($item.Key)) + '=' + $item.Value
            }
            $digest = $sha.ComputeHash([Text.Encoding]::UTF8.GetBytes(($manifest -join "|")))
            return @{Raw=$raw; Classes=[BitConverter]::ToString($digest)}
        } finally { $zip.Dispose() }
    } finally { $stream.Dispose(); $sha.Dispose() }
}

$rows = foreach ($site in Get-ChildItem -LiteralPath $Root -Directory) {
    try {
        if ($site.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Linked site' }
        $jars = @(foreach ($relative in 'WEB-INF/lib','WEB-INF/WEB-INF/lib') {
            $dir = Join-Path $site.FullName $relative
            if (Test-Path -LiteralPath $dir -PathType Container) {
                Get-ChildItem -LiteralPath $dir -File -Filter 'ITMCReg*.jar'
            }
        })
        $bin = Join-Path $site.FullName 'bin'
        $upper = Join-Path $bin 'ITMC.Regedit.dll'
        $lower = Join-Path $bin 'itmcRegedit.dll'
        $net = (Test-Path -LiteralPath (Join-Path $bin 'ITMC.Web.dll') -PathType Leaf) -and
            ((Test-Path -LiteralPath $upper -PathType Leaf) -or (Test-Path -LiteralPath $lower -PathType Leaf))
        if ($jars.Count -gt 1 -or ($jars.Count -and $net)) { throw 'Ambiguous layout' }
        if ($jars.Count) {
            $jar = Get-ModuleDigest $jars[0] -Jar
            [pscustomobject]@{Site=$site.Name; Runtime='Java'; Exact=$jar.Raw; Classes=$jar.Classes; Upper=''; Lower=''}
        } elseif ($net) {
            $a = if (Test-Path -LiteralPath $upper -PathType Leaf) { Get-ModuleDigest (Get-Item -LiteralPath $upper) }
            $b = if (Test-Path -LiteralPath $lower -PathType Leaf) { Get-ModuleDigest (Get-Item -LiteralPath $lower) }
            [pscustomobject]@{Site=$site.Name; Runtime='.NET'; Exact="$a/$b"; Classes=''; Upper=$a; Lower=$b}
        }
    } catch { Write-Warning "$($site.Name) skipped: $($_.Exception.Message)" }
}
foreach ($row in $rows) {
    $others = @($rows | Where-Object { $_.Site -ne $row.Site -and $_.Runtime -eq $row.Runtime })
    $different = @($others | Where-Object { $_.Exact -ne $row.Exact })
    [pscustomobject]@{
        Site=$row.Site
        Runtime=$row.Runtime
        SameModule=(@($others | Where-Object Exact -eq $row.Exact)).Count
        SameClassesOtherJar=($different | Where-Object { $row.Classes -and $_.Classes -eq $row.Classes } | Select-Object -ExpandProperty Site) -join ','
        SameUpperOnly=($different | Where-Object { $row.Upper -and $_.Upper -eq $row.Upper } | Select-Object -ExpandProperty Site) -join ','
        SameLowerOnly=($different | Where-Object { $row.Lower -and $_.Lower -eq $row.Lower } | Select-Object -ExpandProperty Site) -join ','
    }
}
