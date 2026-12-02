param(
    [int[]]$Ports = @(8083, 8089, 8761)
)

$killed = 0

foreach ($port in $Ports) {
    $connections = Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue
    if (-not $connections) {
        Write-Host "Port $port : libre" -ForegroundColor Green
        continue
    }

    $processIds = $connections | Select-Object -ExpandProperty OwningProcess -Unique
    foreach ($processId in $processIds) {
        if ($processId -eq 0) { continue }
        try {
            $process = Get-Process -Id $processId -ErrorAction Stop
            Write-Host "Port $port : kill PID $processId ($($process.ProcessName))" -ForegroundColor Yellow
            Stop-Process -Id $processId -Force -ErrorAction Stop
            $killed++
        }
        catch {
            Write-Host "Port $port : impossible de tuer PID $processId -> $($_.Exception.Message)" -ForegroundColor Red
        }
    }
}

Start-Sleep -Milliseconds 400

$stillBusy = @()
foreach ($port in $Ports) {
    if (Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue) {
        $stillBusy += $port
    }
}

if ($stillBusy.Count -eq 0) {
    Write-Host "OK - ports liberes : $($Ports -join ', ') ($killed processus tue(s))" -ForegroundColor Green
}
else {
    Write-Host "Encore occupes : $($stillBusy -join ', ')" -ForegroundColor Red
    exit 1
}
