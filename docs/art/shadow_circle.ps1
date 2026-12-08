# Generates the shadow extraction rune circle: Blockbench model (editable) + game copy + texture.
# Run from the project root: powershell -File docs/art/shadow_circle.ps1
Add-Type -AssemblyName System.Drawing
$root = (Get-Location).Path
$res = "$root\src\main\resources\assets\necrocraft"
function Cube($uuid, $name, $x, $z, $w, $d, $angle) {
    $rad = $angle * [math]::PI / 180
    return [ordered]@{
        name = $name; box_uv = $false; rescale = $false; locked = $false; light_emission = 0; render_order = "default"
        allow_mirror_modeling = $true
        from = @(($x - $w / 2), 0, ($z - $d / 2)); to = @(($x + $w / 2), 0.4, ($z + $d / 2))
        autouv = 0; color = 0; origin = @($x, 0.2, $z); rotation = @(0, $angle, 0)
        faces = [ordered]@{
            north = @{ uv = @(0, 0, 0, 0); texture = $null }; east = @{ uv = @(0, 0, 0, 0); texture = $null }
            south = @{ uv = @(0, 0, 0, 0); texture = $null }; west = @{ uv = @(0, 0, 0, 0); texture = $null }
            up = @{ uv = @(0, 0, 16, 8); texture = 0 }; down = @{ uv = @(0, 0, 16, 8); texture = 0 }
        }
        type = "cube"; uuid = $uuid
    }
}
$elements = @(); $outer = @(); $inner = @(); $n = 0
for ($i = 0; $i -lt 12; $i++) {
    $a = $i * 30; $x = [math]::Round(15 * [math]::Cos($a * [math]::PI / 180), 3); $z = [math]::Round(15 * [math]::Sin($a * [math]::PI / 180), 3)
    $id = [guid]::NewGuid().ToString(); $elements += (Cube $id "rune_outer_$i" $x $z 6 3 (-$a + 90)); $outer += $id
}
for ($i = 0; $i -lt 6; $i++) {
    $a = $i * 60 + 30; $x = [math]::Round(8 * [math]::Cos($a * [math]::PI / 180), 3); $z = [math]::Round(8 * [math]::Sin($a * [math]::PI / 180), 3)
    $id = [guid]::NewGuid().ToString(); $elements += (Cube $id "rune_inner_$i" $x $z 5 2.5 (-$a + 90)); $inner += $id
}
$core = [guid]::NewGuid().ToString(); $elements += (Cube $core "core" 0 0 4 4 45)
$outliner = @(
    [ordered]@{ name = "ring_outer"; origin = @(0, 0, 0); color = 0; uuid = [guid]::NewGuid().ToString(); export = $true; isOpen = $true; children = $outer },
    [ordered]@{ name = "ring_inner"; origin = @(0, 0, 0); color = 0; uuid = [guid]::NewGuid().ToString(); export = $true; isOpen = $true; children = $inner },
    [ordered]@{ name = "core"; origin = @(0, 0, 0); color = 0; uuid = [guid]::NewGuid().ToString(); export = $true; isOpen = $true; children = @($core) }
)
function Key($channel, $time, $x, $y, $z) { return [ordered]@{ channel = $channel; data_points = @(@{ x = $x; y = $y; z = $z }); uuid = [guid]::NewGuid().ToString(); time = $time; color = -1; interpolation = "linear" } }
function Animator($name, $keys) { return [ordered]@{ name = $name; type = "bone"; keyframes = $keys } }
function Anim($name, $length, $loop, $outerKeys, $innerKeys, $coreKeys) {
    return [ordered]@{
        uuid = [guid]::NewGuid().ToString(); name = $name; loop = $loop; override = $false; length = $length; snapping = 24
        selected = $false; anim_time_update = ""; blend_weight = ""; start_delay = ""; loop_delay = ""
        animators = [ordered]@{
            (New-Guid).ToString() = (Animator "ring_outer" $outerKeys)
            (New-Guid).ToString() = (Animator "ring_inner" $innerKeys)
            (New-Guid).ToString() = (Animator "core" $coreKeys)
        }
    }
}
$animations = @(
    (Anim "spin" 6 "loop" @((Key "rotation" 0 0 0 0), (Key "rotation" 6 0 360 0)) @((Key "rotation" 0 0 0 0), (Key "rotation" 6 0 -360 0)) @((Key "rotation" 0 0 0 0), (Key "rotation" 6 0 -720 0))),
    (Anim "success" 1.2 "once" @((Key "rotation" 0 0 0 0), (Key "rotation" 1.2 0 720 0), (Key "scale" 0 1 1 1), (Key "scale" 0.5 1.5 1 1.5), (Key "scale" 1.2 0 0 0)) @((Key "rotation" 0 0 0 0), (Key "rotation" 1.2 0 -720 0), (Key "scale" 0 1 1 1), (Key "scale" 0.6 1.8 1 1.8), (Key "scale" 1.2 0 0 0)) @((Key "scale" 0 1 1 1), (Key "scale" 0.4 3 1 3), (Key "scale" 1.2 0 0 0))),
    (Anim "fail" 1 "once" @((Key "rotation" 0 0 0 0), (Key "rotation" 1 0 -90 0), (Key "scale" 0 1 1 1), (Key "scale" 1 0 0 0)) @((Key "rotation" 0 0 0 0), (Key "rotation" 1 0 90 0), (Key "scale" 0 1 1 1), (Key "scale" 1 0 0 0)) @((Key "scale" 0 1 1 1), (Key "scale" 1 0 0 0)))
)
$model = [ordered]@{
    meta = [ordered]@{ format_version = "4.10"; model_format = "free"; box_uv = $false }
    name = "shadow_circle"; model_identifier = ""; visible_box = @(1, 1, 0)
    resolution = @{ width = 32; height = 32 }
    elements = $elements; outliner = $outliner
    textures = @(@{ path = ""; name = "shadow_circle.png"; folder = "entity"; namespace = ""; id = "0"; width = 32; height = 32; uv_width = 32; uv_height = 32; particle = $false; render_mode = "default"; frame_time = 1; internal = $true; uuid = [guid]::NewGuid().ToString() })
    animations = $animations
}
$json = $model | ConvertTo-Json -Depth 20 -Compress
[IO.File]::WriteAllText("$root\models\blockbench\shadow_circle.bbmodel", $json, (New-Object Text.UTF8Encoding $false))
[IO.File]::WriteAllText("$res\models\entity\shadow_circle.bbmodel", $json, (New-Object Text.UTF8Encoding $false))
# Texture: a glowing violet tile with a carved glyph; the rest is transparent.
$bmp = New-Object Drawing.Bitmap 32, 32
for ($y = 0; $y -lt 32; $y++) { for ($x = 0; $x -lt 32; $x++) { $bmp.SetPixel($x, $y, [Drawing.Color]::FromArgb(0, 0, 0, 0)) } }
for ($y = 0; $y -lt 8; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $edge = ($x -eq 0 -or $y -eq 0 -or $x -eq 15 -or $y -eq 7)
    $glyph = ((($x % 4) -eq 2) -and $y -gt 1 -and $y -lt 6) -or (($y -eq 3) -and $x -gt 3 -and $x -lt 12)
    if ($edge) { $c = [Drawing.Color]::FromArgb(255, 190, 120, 255) } elseif ($glyph) { $c = [Drawing.Color]::FromArgb(255, 245, 225, 255) } else { $c = [Drawing.Color]::FromArgb(255, 110, 40, 190) }
    $bmp.SetPixel($x, $y, $c)
} }
$bmp.Save("$res\textures\entity\shadow_circle.png", [Drawing.Imaging.ImageFormat]::Png); $bmp.Dispose()
"ok"
