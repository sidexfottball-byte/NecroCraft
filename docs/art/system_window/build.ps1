# Packs the mod's own pictures into template.html and writes one self-contained prototype page.
$root = (Resolve-Path "$PSScriptRoot\..\..\..").Path
$gui = "$root\src\main\resources\assets\necrocraft\textures\gui"
Add-Type -AssemblyName System.Drawing

function Get-DataUri($path, $mime) { "data:$mime;base64," + [Convert]::ToBase64String([IO.File]::ReadAllBytes($path)) }

function Get-ThiefUri {
    # The hero render is large; a square crop of the figure is enough for a card.
    $src = [Drawing.Image]::FromFile("$root\docs\art\thief\thief_vagrant_hero.png")
    $side = [Math]::Min($src.Width, $src.Height)
    $dst = New-Object Drawing.Bitmap 160, 160
    $g = [Drawing.Graphics]::FromImage($dst)
    $g.InterpolationMode = [Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $area = New-Object Drawing.Rectangle 0, 0, 160, 160
    $g.DrawImage($src, $area, [int](($src.Width - $side) / 2), [int](($src.Height - $side) / 2), $side, $side, [Drawing.GraphicsUnit]::Pixel)
    $ms = New-Object IO.MemoryStream
    $dst.Save($ms, [Drawing.Imaging.ImageFormat]::Png)
    $g.Dispose(); $dst.Dispose(); $src.Dispose()
    "data:image/png;base64," + [Convert]::ToBase64String($ms.ToArray())
}

$page = [IO.File]::ReadAllText("$PSScriptRoot\template.html")
$page = $page.Replace('@@SKILLS@@', (Get-DataUri "$gui\personal_skill_medallions.png" 'image/png'))
# The preview GIF is too heavy for one page: a dozen of its frames as small JPEGs play the same motion.
$gif = [Drawing.Image]::FromFile("$root\docs\art\shadow_preview.gif")
$dim = New-Object Drawing.Imaging.FrameDimension $gif.FrameDimensionsList[0]
$count = $gif.GetFrameCount($dim)
$cut = [int]($gif.Height * .22)   # the caption of the preview is left out
$wide = 300; $tall = [int](300 * ($gif.Height - $cut) / $gif.Width)
$jpeg = [Drawing.Imaging.ImageCodecInfo]::GetImageEncoders() | Where-Object { $_.MimeType -eq 'image/jpeg' }
$quality = New-Object Drawing.Imaging.EncoderParameters 1
$quality.Param[0] = New-Object Drawing.Imaging.EncoderParameter ([Drawing.Imaging.Encoder]::Quality), ([long]72)
$frames = @()
for ($n = 0; $n -lt 14; $n++) {
    [void]$gif.SelectActiveFrame($dim, [int][Math]::Floor($n * $count / 14))
    $small = New-Object Drawing.Bitmap $wide, $tall
    $g = [Drawing.Graphics]::FromImage($small)
    $g.DrawImage($gif, (New-Object Drawing.Rectangle 0, 0, $wide, $tall), 0, $cut, $gif.Width, ($gif.Height - $cut), [Drawing.GraphicsUnit]::Pixel)
    $ms = New-Object IO.MemoryStream
    $small.Save($ms, $jpeg, $quality)
    $frames += "data:image/jpeg;base64," + [Convert]::ToBase64String($ms.ToArray())
    $g.Dispose(); $small.Dispose()
}
$gif.Dispose()
$page = $page.Replace('@@SHADOW@@', $frames[0])
$page = $page.Replace('/*@@FRAMES@@*/', ($frames | ForEach-Object { "'$_'" }) -join ',')
$page = $page.Replace('@@THIEF@@', (Get-ThiefUri))
$i = 1
foreach ($name in 'scorpion_spider', 'acid_spider', 'crystal_spider', 'incubator', 'parasite_spider') {
    $page = $page.Replace("@@B$i@@", (Get-DataUri "$gui\spider_guide\portraits\$name.png" 'image/png'))
    $i++
}
$out = "$PSScriptRoot\system_window_prototype.html"
[IO.File]::WriteAllText($out, $page, (New-Object Text.UTF8Encoding $false))
"{0} {1} KB" -f $out, [int]((Get-Item $out).Length / 1KB)
