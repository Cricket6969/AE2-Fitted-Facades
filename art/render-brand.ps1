# Regenerate the loader icon from the same 32px pixel grid used by the Creative tab.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$root = Split-Path -Parent $PSScriptRoot
$art = Get-Content -LiteralPath "$PSScriptRoot/tab_icon.json" -Raw | ConvertFrom-Json
$brushes = @{}
function Fill-Pixels($x, $y, $width, $height, $color) {
    if (!$brushes.ContainsKey($color)) {
        $brushes[$color] = [Drawing.SolidBrush]::new([Drawing.ColorTranslator]::FromHtml($color))
    }
    $g.FillRectangle($brushes[$color], [int]$x, [int]$y, [int]$width, [int]$height)
}
function Draw-Symbol($x, $y, $scale) {
    for ($j=0; $j -lt 32; $j++) {
        for ($i=0; $i -lt 32; $i++) {
            $key=[string]$art.rows[$j][$i]
            if ($key -ne '.') { Fill-Pixels ($x+$i*$scale) ($y+$j*$scale) $scale $scale $art.palette.$key }
        }
    }
}
$canvas=[Drawing.Bitmap]::new(256,256)
$g=[Drawing.Graphics]::FromImage($canvas)
Draw-Symbol 0 0 8
$canvas.Save("$root/src/main/resources/logo.png", [Drawing.Imaging.ImageFormat]::Png)
$g.Dispose()
$canvas.Dispose()
# A pixel wordmark, cable traces and the four selectable bracket finishes.
$canvas=[Drawing.Bitmap]::new(1600,400)
$g=[Drawing.Graphics]::FromImage($canvas)
$glyphs=@{
 'F'='111111/111111/110000/111110/111110/110000/110000/110000/110000'
 'I'='1111/1111/0110/0110/0110/0110/0110/1111/1111'
 'T'='111111/111111/001100/001100/001100/001100/001100/001100/001100'
 'E'='111111/111111/110000/111110/111110/110000/110000/111111/111111'
 'D'='1111100/1111110/1100111/1100011/1100011/1100011/1100111/1111110/1111100'
 'A'='0011100/0111110/1110111/1100011/1100011/1111111/1111111/1100011/1100011'
 'C'='0111110/1111111/1100011/1100000/1100000/1100000/1100011/1111111/0111110'
 'S'='0111111/1111111/1100000/1111110/0111111/0000011/0000011/1111111/1111110'
 '2'='0111110/1111111/1100011/0000111/0011110/0111000/1110000/1111111/1111111'
}
function Draw-Word($text,$ox,$oy,$sx,$sy,$inks) {
    $left=$ox
    foreach($letter in $text.ToCharArray()){
        $rows=$glyphs[[string]$letter].Split('/')
        for($y=0;$y -lt 9;$y++){
            for($x=0;$x -lt $rows[$y].Length;$x++){
                if($rows[$y][$x] -eq '0'){continue}
                $px=$left+$x*$sx
                $py=$oy+$y*$sy
                if($y -eq 8 -or $rows[$y+1][$x] -eq '0'){
                    Fill-Pixels $px ($py+$sy) $sx $sx $inks[3]
                }
                $ink=if($y -lt 4){$inks[1]}else{$inks[2]}
                Fill-Pixels $px $py $sx $sy $ink
                if(!$y -or $rows[$y-1][$x] -eq '0'){Fill-Pixels $px $py $sx ([int]($sy/3)) $inks[0]}
            }
        }
        $left+=($rows[0].Length+1)*$sx
    }
}
Fill-Pixels 0 0 1600 400 '#131225'
# Quantized halo and stepped, mirrored cable traces.
$tones=@('#131225','#17142b','#1d1735','#241b42','#2d2050','#39265e','#453072','#563789')
for ($j=0; $j -lt 40; $j++){
    for ($i=0; $i -lt 62; $i++){
        $d = [math]::Sqrt([math]::Pow(($i-25)*.86,2) + [math]::Pow(($j-19.5),2))
        $st = [int][math]::Max(0,[math]::Min(7, 7.6-$d/3.6))
        Fill-Pixels ($i*10) ($j*10) 10 10 $tones[$st]
    }
}
foreach($sign in -1,1) {
    for ($i=0;$i -lt 3;$i++) {
        $x=80+$i*46
        $y=196+$sign*(62+$i*47)
        $color=if($i -eq 1){'#583c83'}else{'#362759'}
        Fill-Pixels 0 $y $x 8 $color
        for($step=0;$step -lt 6;$step++){
            Fill-Pixels ($x+8*$step) ($y-8*$sign*$step) 10 10 $color
        }
        Fill-Pixels ($x+40) ($y-$sign*40) 100 8 $color
        Fill-Pixels ($x-32) ($y-4) 16 16 '#744ba6'
        Fill-Pixels ($x-28) $y 8 8 '#cc95ff'
    }
    for($i=0;$i -lt 3;$i++){
        $x=1516+$i*32
        $y=196+$sign*(64+$i*32)
        $color=if($i -eq 1){'#392857'}else{'#291f45'}
        Fill-Pixels $x $y (1600-$x) 8 $color
        for ($step=0;$step -lt 11;$step++){
            Fill-Pixels ($x-8*$step) ($y+$sign*$step*8) 10 10 $color
        }
        Fill-Pixels ($x-316+$i*48) ($y+$sign*80) (238-$i*48) 8 $color
        Fill-Pixels ($x-320+$i*48) ($y+$sign*80-5) 18 18 $color
        Fill-Pixels ($x-315+$i*48) ($y+$sign*80) 8 8 '#614684'
    }
}
Fill-Pixels 0 191 235 14 '#8547cf'
Fill-Pixels 0 191 235 4 '#d38bff'
Draw-Symbol 94 40 10
$white=@('#ffffff','#edf4ff','#c6d3e6','#606989')
$violet=@('#f6d5ff','#d298ff','#b376f5','#573999')
Draw-Word 'AE2' 500 76 5 5 $violet
Fill-Pixels 630 98 844 4 '#413659'
Fill-Pixels 630 98 126 4 '#8451ce'
Fill-Pixels 1470 92 16 16 '#6d4bad'
Fill-Pixels 1474 96 8 8 '#dda7ff'
Draw-Word 'FITTED' 500 151 10 12 $white
Draw-Word 'FACADES' 940 151 10 12 $violet
Fill-Pixels 500 314 984 4 '#413659'
Fill-Pixels 500 308 16 16 '#6d4bad'
Fill-Pixels 504 312 8 8 '#dda7ff'
$low=@('#8a95ac','#c18222','#1b9f9e','#654956')
$high=@('#dce5f4','#ffdf54','#71f8ee','#ac8c9c')
for($i=0;$i -lt 4;$i++){
    $x=1300+48*$i
    Fill-Pixels ($x-6) 298 50 32 '#131225'
    Fill-Pixels $x 306 34 22 $low[$i]
    Fill-Pixels $x 304 34 15 $high[$i]
}
$canvas.Save("$root/docs/images/banner.png",[Drawing.Imaging.ImageFormat]::Png)
$g.Dispose()
$canvas.Dispose()
foreach ($brush in $brushes.Values) { $brush.Dispose() }
