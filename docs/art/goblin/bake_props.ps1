# Turns docs/art/goblin props (.bbmodel) into game rigs (json.gz), entity textures and item icons.
Add-Type -AssemblyName System.Drawing
$kinds = $args
$res = "$PWD\src\main\resources\assets\necrocraft"
$glowSwatch = 38,41,44,45,47,48,50,52
$pal = [System.Drawing.Bitmap]::FromFile("$res\textures\entity\goblin_palette.png")
function Rot($p, $o, $r) {
    $x=$p[0]-$o[0]; $y=$p[1]-$o[1]; $z=$p[2]-$o[2]
    $a=$r[0]*[math]::PI/180; $y2=$y*[math]::Cos($a)-$z*[math]::Sin($a); $z2=$y*[math]::Sin($a)+$z*[math]::Cos($a); $y=$y2; $z=$z2
    $a=$r[1]*[math]::PI/180; $x2=$x*[math]::Cos($a)+$z*[math]::Sin($a); $z2=-$x*[math]::Sin($a)+$z*[math]::Cos($a); $x=$x2; $z=$z2
    $a=$r[2]*[math]::PI/180; $x2=$x*[math]::Cos($a)-$y*[math]::Sin($a); $y2=$x*[math]::Sin($a)+$y*[math]::Cos($a); $x=$x2; $y=$y2
    return @(($x+$o[0]), ($y+$o[1]), ($z+$o[2]))
}
foreach ($kind in $kinds) {
    $m = Get-Content "models\blockbench\goblin_prop_$kind.bbmodel" -Raw | ConvertFrom-Json
    $q = New-Object System.Collections.Generic.List[double]; $g = New-Object System.Collections.Generic.List[double]
    $boxes = @()
    foreach ($e in $m.elements) {
        $f=$e.from; $t=$e.to; $o=$e.origin; $r=$e.rotation
        $uv=$e.faces.north.uv; $u0=$uv[0]/64; $v0=$uv[1]/64; $u1=$uv[2]/64; $v1=$uv[3]/64
        $sw = [math]::Floor($uv[0]/8) + 8*[math]::Floor($uv[1]/8)
        $x0=$f[0];$y0=$f[1];$z0=$f[2];$x1=$t[0];$y1=$t[1];$z1=$t[2]
        $faces = @(
            @(@($x1,$y1,$z0),@($x0,$y1,$z0),@($x0,$y0,$z0),@($x1,$y0,$z0)),
            @(@($x1,$y1,$z1),@($x1,$y1,$z0),@($x1,$y0,$z0),@($x1,$y0,$z1)),
            @(@($x0,$y1,$z1),@($x1,$y1,$z1),@($x1,$y0,$z1),@($x0,$y0,$z1)),
            @(@($x0,$y1,$z0),@($x0,$y1,$z1),@($x0,$y0,$z1),@($x0,$y0,$z0)),
            @(@($x0,$y1,$z0),@($x1,$y1,$z0),@($x1,$y1,$z1),@($x0,$y1,$z1)),
            @(@($x0,$y0,$z1),@($x1,$y0,$z1),@($x1,$y0,$z0),@($x0,$y0,$z0)))
        $uvs = @(@($u0,$v0),@($u1,$v0),@($u1,$v1),@($u0,$v1))
        $dst = $q; if ($glowSwatch -contains $sw) { $dst = $g }
        foreach ($face in $faces) {
            for ($i=0; $i -lt 4; $i++) {
                $p = Rot $face[$i] $o $r
                foreach ($c in $p) { $dst.Add([math]::Round($c,3)) }
                $dst.Add($uvs[$i][0]); $dst.Add($uvs[$i][1])
            }
        }
        $box = Rot @($x0,$y0,$z0) $o $r
        $boxes += ,@($f,$t,$sw)
    }
    $rig = [ordered]@{ bones = @([ordered]@{ n = $kind; p = -1; o = @(0,0,0); r = @(0,0,0); q = $q.ToArray(); g = $g.ToArray() }); anims = [ordered]@{} }
    $json = $rig | ConvertTo-Json -Depth 8 -Compress
    $out = [IO.File]::Create("$res\models\entity\goblin_prop_$kind.json.gz")
    $gz = New-Object IO.Compression.GZipStream($out, [IO.Compression.CompressionMode]::Compress)
    $bytes = (New-Object Text.UTF8Encoding $false).GetBytes($json); $gz.Write($bytes,0,$bytes.Length); $gz.Close(); $out.Close()
    Copy-Item "$res\textures\entity\goblin_palette.png" "$res\textures\entity\goblin_prop_$kind.png" -Force
    # item icon: the front view painted into 16x16
    $maxX=-1e9;$minX=1e9;$maxY=-1e9
    foreach ($b in $boxes) { $minX=[math]::Min($minX,$b[0][0]); $maxX=[math]::Max($maxX,$b[1][0]); $maxY=[math]::Max($maxY,$b[1][1]) }
    $scale = 14 / [math]::Max($maxX-$minX, $maxY); $ox = 8 - ($minX+$maxX)/2*$scale
    $icon = New-Object System.Drawing.Bitmap 16,16
    foreach ($b in ($boxes | Sort-Object { -$_[0][2] })) {
        $col = $pal.GetPixel(($b[2] % 8)*8+3, [math]::Floor($b[2]/8)*8+3)
        $xa=[math]::Floor($b[0][0]*$scale+$ox); $xb=[math]::Max($xa, [math]::Ceiling($b[1][0]*$scale+$ox)-1)
        $ya=[math]::Floor(15-$b[1][1]*$scale-0.5+1); $yb=[math]::Max($ya,[math]::Ceiling(15-$b[0][1]*$scale+1)-1)
        for ($x=[math]::Max(0,$xa); $x -le [math]::Min(15,$xb); $x++) { for ($y=[math]::Max(0,$ya); $y -le [math]::Min(15,$yb); $y++) { $icon.SetPixel($x,$y,$col) } }
    }
    $icon.Save("$res\textures\items\goblin_prop_$kind.png", [System.Drawing.Imaging.ImageFormat]::Png); $icon.Dispose()
    Set-Content "$res\models\item\goblin_prop_$kind.json" "{`"parent`":`"item/generated`",`"textures`":{`"layer0`":`"necrocraft:items/goblin_prop_$kind`"}}" -Encoding ascii
    "$kind quads $($q.Count/20) glow $($g.Count/20)"
}


