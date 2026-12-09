# Goblin wilds furnishings v2: every piece built from many small cubes on a 64-swatch palette.
# Run from the project root:  powershell -File docs/art/goblin/goblin_wilds_props.ps1
# Then bake into the game:    powershell -File docs/art/goblin/bake_props.ps1 <kind> ...
Add-Type -AssemblyName System.Drawing
$names = 'wd0 3b2614','wd1 4f3319','wd2 6a4624','wd3 835a30','wd4 9b6e3d','wd5 b58a52',
 'fe0 26282b','fe1 3a3d42','fe2 54585e','fe3 74787f','fe4 9a9ea5','ru0 7a4a2a','ru1 5e3a22',
 'st0 4a4a4c','st1 626264','st2 7b7b7d','st3 94948f','mo1 3f5e2a','mo2 54793a',
 'g0 7a5a14','g1 a67c1f','g2 caa02e','g3 e3c04a',
 'gr0 22411f','gr1 31602b','gr2 458a3c','rd0 5c1414','rd1 7f1d1d','rd2 a22b26',
 'tn0 7d6446','tn1 a38a64','tn2 c4ad82','bo0 b0a688','bo1 e3dcc4','bo2 f2ecd9','bl0 151515',
 'em0 1d7a45','em1 2fb869','em2 7ae8a5','cy0 2a7d9c','cy1 4fc1e0','cy2 b6f0ff',
 'fl0 b83a00','fl1 e8741c','fl2 ffb43b','fl3 fff0a0','lp0 c9801f','lp1 f2b24a','lp2 ffd98a',
 'rn0 2f9e55','rn1 6dff9a','ec0 3a1a10','ec1 c2410c','lt0 4a2e1c','lt1 6e4a2e','ir0 8b6f5a','ir1 a8876c','pu0 4b2a6b','pu1 7a4fb0','wx0 d8d0b0','wx1 efe8cc'
$PAL=@{}; for($i=0;$i -lt $names.Count;$i++){ $PAL[$names[$i].Split(' ')[0]]=$i }
$glowNames='fl2','fl3','lp1','lp2','rn1','cy2','ec1','em2'
$glow = $glowNames | % { $PAL[$_] }
function Palette($path, $only) {
    $bmp = New-Object System.Drawing.Bitmap 64,64
    for ($i = 0; $i -lt 64; $i++) {
        $x = ($i % 8) * 8; $y = [math]::Floor($i / 8) * 8
        for ($px = 0; $px -lt 8; $px++) { for ($py = 0; $py -lt 8; $py++) {
            if ($i -lt $names.Count -and (-not $only -or $only -contains $i)) {
                $h = $names[$i].Split(' ')[1]
                $bmp.SetPixel($x + $px, $y + $py, [System.Drawing.Color]::FromArgb(255, [Convert]::ToInt32($h.Substring(0,2),16), [Convert]::ToInt32($h.Substring(2,2),16), [Convert]::ToInt32($h.Substring(4,2),16)))
            } else { $bmp.SetPixel($x + $px, $y + $py, [System.Drawing.Color]::FromArgb(0,0,0,0)) }
        } }
    }
    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png); $bmp.Dispose()
}
$res = 'src\main\resources\assets\necrocraft\textures\entity'
Palette "$PWD\$res\goblin_palette.png" $null
$b64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\$res\goblin_palette.png"))
$script:cubes = @(); $script:n = 0
# C from-xyz to-xyz swatch [rot]
function C($from, $to, $sw, $rot) { $script:n++; $script:cubes += ,@("c$($script:n)", $from, $to, $PAL[$sw], $rot) }
# ring of cubes around a vertical axis: Ring cx cz y0 y1 radius half-thickness swatch  (square ring of 4 bars)
function Frame([double]$x0,[double]$z0,[double]$x1,[double]$z1,[double]$y0,[double]$y1,[double]$t,$sw) {
    C @($x0,$y0,$z0) @(($x0+$t),$y1,($z0+$t)) $sw; C @(($x1-$t),$y0,$z0) @($x1,$y1,($z0+$t)) $sw
    C @($x0,$y0,($z1-$t)) @(($x0+$t),$y1,$z1) $sw; C @(($x1-$t),$y0,($z1-$t)) @($x1,$y1,$z1) $sw
}
function Build($kind) {
    $elements = @(); $ids = @()
    foreach ($c in $script:cubes) {
        $u = ($c[3] % 8) * 8; $v = [math]::Floor($c[3] / 8) * 8
        $uv = @(($u + 2), ($v + 2), ($u + 6), ($v + 6))
        $faces = [ordered]@{}
        foreach ($f in 'north','east','south','west','up','down') { $faces[$f] = [ordered]@{ uv = $uv; texture = 0 } }
        $id = [guid]::NewGuid().ToString(); $ids += $id
        $rot = if ($c[4]) { $c[4] } else { @(0,0,0) }
        $elements += [ordered]@{ name = $c[0]; box_uv = $false; rescale = $false; locked = $false; light_emission = 0; render_order = 'default'; allow_mirror_modeling = $true
            from = $c[1]; to = $c[2]; autouv = 0; color = 0; origin = @((($c[1][0]+$c[2][0])/2), (($c[1][1]+$c[2][1])/2), (($c[1][2]+$c[2][2])/2)); rotation = $rot; faces = $faces; type = 'cube'; uuid = $id }
    }
    $model = [ordered]@{
        meta = [ordered]@{ format_version = '4.9'; model_format = 'free'; box_uv = $false }
        name = "goblin_prop_$kind"; model_identifier = ''; visible_box = @(1,1,0); variable_placeholders = ''; variable_placeholder_buttons = @()
        timeline_setups = @(); unhandled_marks = @(); resolution = [ordered]@{ width = 64; height = 64 }
        elements = $elements
        outliner = @([ordered]@{ name = $kind; origin = @(0,0,0); color = 0; uuid = [guid]::NewGuid().ToString(); export = $true; mirror_uv = $false; isOpen = $true; locked = $false; visibility = $true; autouv = 0; children = $ids })
        textures = @([ordered]@{ path = ''; name = 'goblin_palette.png'; folder = ''; namespace = ''; id = '0'; width = 64; height = 64; uv_width = 64; uv_height = 64; particle = $false; use_as_default = $false; layers_enabled = $false; sync_to_project = ''; render_mode = 'default'; render_sides = 'auto'; frame_time = 1; frame_order_type = 'loop'; frame_order = ''; frame_interpolate = $false; visible = $true; internal = $true; saved = $true; uuid = [guid]::NewGuid().ToString(); source = "data:image/png;base64,$b64" })
    }
    $json = $model | ConvertTo-Json -Depth 12 -Compress
    [IO.File]::WriteAllText("$PWD\models\blockbench\goblin_prop_$kind.bbmodel", $json, (New-Object Text.UTF8Encoding $false))
    "$kind : $($script:cubes.Count) cubes"
    $script:cubes = @(); $script:n = 0
}
. "$PSScriptRoot\props_models.ps1"


