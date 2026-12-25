#!/usr/bin/env bash
set -euo pipefail
out="$PWD/docs/companion/bloop-ilusionista/fase3/oneplus"
mkdir -p "$out"
cd build/bloop-ilusionista/fase3/android
grep 'OK (6 tests)' tests.log
cp tests.log "$out/"
cd captures
cp care/samples.csv signature.csv objects.csv "$out/"
awk -F, 'NR>1 && $8!=0 {exit 1} END{if(NR!=1057)exit 1}' care/samples.csv
bg='#252436'
magick flight-emotions.png flight-reverse.png -append "$out/emociones.png"
for host in home desktop; do
    images=()
    for stage in BABY ADULT; do
        for seq in FEED-06 PLAY-21 PET-18 CLEAN-22 REST-20 MEDICINE-14; do
            images+=("care/$stage-$host-$seq.png")
        done
    done
    crop=()
    if [[ $host == home ]]; then crop=(-crop 440x380+50+0); fi
    magick montage "${images[@]}" "${crop[@]}" -tile 3x4 -geometry +2+2 -background "$bg" "$out/$host.png"
done
magick montage unique-BLOOP-{BABY,ADULT}-{board,peak,leave,night}.png object-BLOOP-{BABY,ADULT}-{react,other,plant,lamp}.png -tile 4x4 -geometry 540x+2+2 -background "$bg" -quality 93 "$out/hogar.jpg"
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
    [0:v]crop=440:380:50:0[a];[1:v]format=rgba,pad=440:380:(ow-iw)/2:(oh-ih)/2:black@0[b];
    [2:v]crop=440:380:50:0[c];[3:v]format=rgba,pad=440:380:(ow-iw)/2:(oh-ih)/2:black@0[d];
    [a][b][c][d]xstack=inputs=4:layout=0_0|440_0|0_380|440_380,format=rgba[grid];
    color=c=0x252436:s=880x860:r=30[bg];[bg][grid]overlay=0:100:shortest=1,
    drawtext=fontfile=$font:text='Bloop Ilusionista   /   $title':fontcolor=0xffd685:fontsize=24:x=30:y=25,
    drawtext=fontfile=$font:text='Inicio':fontcolor=white:fontsize=18:x=190:y=82,
    drawtext=fontfile=$font:text='Escritorio':fontcolor=white:fontsize=18:x=610:y=82,
    drawtext=fontfile=$font:text='Bebé':fontcolor=0x9fe5dc:fontsize=17:x=30:y=130,
    drawtext=fontfile=$font:text='Adulto':fontcolor=0x9fe5dc:fontsize=17:x=30:y=510" \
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

cp magic/flight.csv "$out/"
awk -F, 'NR>1 && ($8!=0 || ($6==0 && $7!=0)){exit 1} END{if(NR<801)exit 1}' magic/flight.csv
magick montage magic/BABY-{peek-desktop-026,heart-desktop-043,prank-desktop-036,prank-desktop-063}.png \
    magic/ADULT-{peek-desktop-015,heart-desktop-043,prank-desktop-036,prank-desktop-063}.png \
    -tile 4x2 -gravity center -geometry 334x334+2+2\> -background "$bg" "$out/magia.png"
magick montage unique-BLOOP-{BABY,ADULT}-{touch,peak,settle}.png -tile 3x2 -crop 330x400+0+0 -geometry +2+2 -background "$bg" "$out/farol.png"
magick montage object-BLOOP-{BABY,ADULT}-{react,other,star-other}.png -tile 3x2 -geometry 520x+2+2 -background "$bg" "$out/juguetes.png"
: > ../magic.txt
for action in peek heart; do
    title=Escondite
    if [[ $action == heart ]]; then title="Burbuja de corazón"; fi
    sources=()
    for stage in BABY ADULT; do
        for host in home desktop; do
            sources+=(-framerate 20 -i "magic/$stage-$action-$host-%03d.png")
        done
    done
    ffmpeg -y -loglevel error "${sources[@]}" -filter_complex "
    [0:v]format=rgba[a];[1:v]format=rgba,pad=440:380:(ow-iw)/2:(oh-ih)/2:black@0[b];
    [2:v]format=rgba[c];[3:v]format=rgba,pad=440:380:(ow-iw)/2:(oh-ih)/2:black@0[d];
    [a][b][c][d]xstack=inputs=4:layout=0_0|440_0|0_380|440_380,format=rgba[grid];
    color=c=0x252436:s=880x860:r=20[bg];[bg][grid]overlay=0:100:shortest=1,
    drawtext=fontfile=$font:text='Bloop Ilusionista   /   $title':fontcolor=0xffd685:fontsize=24:x=30:y=25,
    drawtext=fontfile=$font:text='Inicio':fontcolor=white:fontsize=18:x=190:y=82,
    drawtext=fontfile=$font:text='Escritorio':fontcolor=white:fontsize=18:x=610:y=82,
    drawtext=fontfile=$font:text='Bebé':fontcolor=0x9fe5dc:fontsize=17:x=30:y=130,
    drawtext=fontfile=$font:text='Adulto':fontcolor=0x9fe5dc:fontsize=17:x=30:y=510" \
        -c:v libx264 -crf 16 -pix_fmt yuv420p -an "../$action.mp4"
    echo "file '$action.mp4'" >> ../magic.txt
done
ffmpeg -y -loglevel error -framerate 20 -i "magic/BABY-prank-desktop-%03d.png" -framerate 20 -i "magic/ADULT-prank-desktop-%03d.png" -filter_complex "
    [0:v]format=rgba,pad=440:380:(ow-iw)/2:(oh-ih)/2:black@0[a];
    [1:v]format=rgba,pad=440:380:(ow-iw)/2:(oh-ih)/2:black@0[b];
    [a][b]hstack=inputs=2,format=rgba[grid];color=c=0x252436:s=880x860:r=20[bg];
    [bg][grid]overlay=0:220:shortest=1,
    drawtext=fontfile=$font:text='Travesura autónoma   /   Escritorio':fontcolor=0xffd685:fontsize=24:x=30:y=25,
    drawtext=fontfile=$font:text='Bebé':fontcolor=0x9fe5dc:fontsize=21:x=190:y=630,
    drawtext=fontfile=$font:text='Adulto':fontcolor=0x9fe5dc:fontsize=21:x=610:y=630" \
    -c:v libx264 -crf 16 -pix_fmt yuv420p -an ../prank.mp4
echo "file 'prank.mp4'" >> ../magic.txt
ffmpeg -y -loglevel error -f concat -safe 0 -i ../magic.txt -c copy -movflags +faststart "$out/magia.mp4"

# Comparar con las imágenes históricas de la primera pasada, cuando estén disponibles.
if [[ -d ../../first/captures ]]; then
    rows=()
    for stage in BABY ADULT; do
        for pass in first final; do
            folder=.
            label=Después
            if [[ $pass == first ]]; then folder=../../first/captures; label=Antes; fi
            age=Bebé
            if [[ $stage == ADULT ]]; then age=Adulto; fi
            row="../$stage-$pass.png"
            magick -background "$bg" -fill white -font "$font" -pointsize 19 -size 145x366 -gravity center \
                caption:"$age\n$label" \
                \( "$folder"/care/"$stage"-home-{FEED-11,MEDICINE-14,PLAY-21,REST-25}.png -gravity NorthWest -crop 364x366+88+10 +repage \) \
                \( "$folder/unique-BLOOP-$stage-peak.png" -gravity NorthWest -crop 364x366+0+18 +repage \) \
                +append -alpha remove "$row"
            rows+=("$row")
        done
    done
    magick "${rows[@]}" -append "$out/ajustes.png"
fi
