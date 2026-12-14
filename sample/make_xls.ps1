$ErrorActionPreference = 'Stop'
$excel = New-Object -ComObject Excel.Application
$excel.Visible = $false
$excel.DisplayAlerts = $false
try {
    $wb = $excel.Workbooks.Add()
    $ws = $wb.Worksheets.Item(1)

    function Set-Text([string]$address, [string]$value) {
        $ws.Range($address).Value2 = $value
    }
    function Set-Num([string]$address, [double]$value) {
        $ws.Range($address).Value2 = $value
    }

    Set-Text 'A1' 'Дата'
    Set-Text 'B1' 'Категория'
    Set-Text 'C1' 'Сумма'
    Set-Text 'D1' 'Заметка'

    # Настоящие даты Excel, числа с копейками, формула-число, формула-текст.
    $dates = @('2026-12-06', '2026-12-03', '2026-12-02', '2026-12-01', '2026-12-07')
    for ($i = 0; $i -lt $dates.Count; $i++) {
        $r = $i + 2
        Set-Num ("A" + $r) ([datetime]::ParseExact($dates[$i], 'yyyy-MM-dd', $null).ToOADate())
        $ws.Range("A" + $r).NumberFormat = 'dd.mm.yyyy'
    }
    Set-Text 'B2' 'Кафе'
    Set-Text 'B3' 'Транспорт'
    Set-Text 'B4' 'Продукты'
    Set-Text 'B5' 'Здоровье'
    Set-Text 'B6' 'Кафе'
    Set-Num 'C2' 420
    Set-Num 'C3' 32.5
    Set-Num 'C4' 1234.56
    $ws.Range('C5').Formula = '=500+50'
    Set-Num 'C6' 99.99
    Set-Text 'D2' 'Обед'
    Set-Text 'D3' 'Такси'
    Set-Text 'D5' 'Витамины'
    $ws.Range('D6').Formula = '="Кофе"&" с собой"'

    # Побочный столбец без заголовка: сотни уникальных строк,
    # чтобы таблица общих строк не поместилась в одну запись BIFF.
    for ($i = 1; $i -le 600; $i++) {
        $text = "Служебная строка номер $i для проверки продолжения таблицы общих строк - ёжик, ünïcödé, 日本語"
        Set-Text ("F" + ($i + 1)) $text
    }

    $path = Join-Path $PSScriptRoot 'import_sample.xls'
    if (Test-Path $path) { Remove-Item $path }
    $wb.SaveAs($path, 56)
    $wb.Close($false)
    Write-Output ('saved ' + (Get-Item $path).Length + ' bytes')
} finally {
    $excel.Quit()
    [void][System.Runtime.InteropServices.Marshal]::ReleaseComObject($excel)
}
