#!/usr/bin/env bash
set -euo pipefail
out="$PWD/docs/companion/patito-marinero/fase3/oneplus"
mkdir -p "$out"
cd build/patito-marinero/fase3/android
grep 'OK (5 tests)' tests.log
cp tests.log "$out/"
cd captures
cp care/samples.csv signature.csv objects.csv "$out/"
awk -F, 'NR>1 && $8!=0 {exit 1} END{if(NR!=1057)exit 1}' care/samples.csv
bg='#252436'
magick emotions.png reverse.png -append "$out/emociones.png"
for host in home desktop; do
    images=()
    for stage in BABY ADULT; do
        for seq in FEED-06 PLAY-21 PET-18 CLEAN-22 REST-20 MEDICINE-14; do
            images+=("care/$stage-$host-$seq.png")
        done
    done
    crop=()
    if [[ $host == home ]]; then crop=(-crop 338x312+101+62); fi
    magick montage "${images[@]}" "${crop[@]}" -tile 3x4 -geometry +2+2 -background "$bg" "$out/$host.png"
done
magick montage unique-PATITO-{BABY,ADULT}-water{0,2,1,3}.png -tile 4x2 -crop 265x200+0+155 -geometry +1+1 -background "$bg" "$out/estanque.png"
magick montage unique-PATITO-{BABY,ADULT}-{board,peak,leave,night}.png object-PATITO-{BABY,ADULT}-{react,other,plant,lamp}.png -tile 4x4 -geometry 540x+2+2 -background "$bg" -quality 93 "$out/hogar.jpg"
magick montage care/{BABY,ADULT}-desktop-{FEED-05,PLAY-22,PET-19,CLEAN-22,REST-20,MEDICINE-12}.png -tile 6x2 -crop 238x257+31+38 -geometry +0+0 -background "$bg" "$out/resumen.png"
font=/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf
: > ../clips.txt
clip() {
    local action=$1 seconds=$2 title=$3
    local sources=()
    for stage in BABY ADULT; do
        for host in home desktop; do
            sources+=(-framerate "40/$seconds" -i "care/$stage-$host-$action-%02d.png")
        done
    done
    ffmpeg -y -loglevel error "${sources[@]}" -filter_complex "
    [0:v]crop=340:320:100:60[a];[1:v]pad=340:320:20:10:black@0[b];
    [2:v]crop=340:320:100:60[c];[3:v]pad=340:320:20:10:black@0[d];
    [a][b][c][d]xstack=inputs=4:layout=0_0|340_0|0_320|340_320,format=rgba[grid];
    color=c=0x252436:s=680x760:r=30[bg];[bg][grid]overlay=0:100:shortest=1,
    drawtext=fontfile=$font:text='Patito Marinero   /   $title':fontcolor=0xffd685:fontsize=24:x=30:y=25,
    drawtext=fontfile=$font:text='Inicio':fontcolor=white:fontsize=18:x=145:y=82,
    drawtext=fontfile=$font:text='Escritorio':fontcolor=white:fontsize=18:x=460:y=82,
    drawtext=fontfile=$font:text='Bebé':fontcolor=0x9fe5dc:fontsize=17:x=30:y=130,
    drawtext=fontfile=$font:text='Adulto':fontcolor=0x9fe5dc:fontsize=17:x=30:y=450" \
        -t "$seconds" -c:v libx264 -crf 16 -pix_fmt yuv420p -an "../$action.mp4"
    echo "file '$action.mp4'" >> ../clips.txt
}
clip FEED 4 Comida
clip PLAY 5 Juego
clip PET 3 Caricias
clip CLEAN 4 Baño
clip REST 5 Descanso
clip MEDICINE 3 Medicina
ffmpeg -y -loglevel error -f concat -safe 0 -i ../clips.txt -c copy -movflags +faststart "$out/cuidados.mp4"
