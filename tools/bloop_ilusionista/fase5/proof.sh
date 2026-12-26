#!/usr/bin/env bash
set -euo pipefail
node tools/bloop_ilusionista/fase5/check.mjs
out="$PWD/docs/companion/bloop-ilusionista/fase5/oneplus"
mkdir -p "$out"
cd build/bloop-ilusionista/fase5/android
if grep -q "OK (11 tests)" tests.log; then :; else grep -q "OK (6 tests)" tests.log; grep -q "OK (5 tests)" tests.log; fi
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


cp illusion/{memory,touch,sizes}.csv "$out/"
LC_ALL=C awk -f "$out/../../../../../tools/bloop_ilusionista/fase5/report.awk" illusion/memory.csv > "$out/ahorro.csv"
awk -F, 'NR>1 && ($7!=1 || $8!=0){exit 1} END{if(NR!=37)exit 1}' illusion/sizes.csv
awk -F, 'NR>1 && ($3<.96 || ($4-$5)^2>9){exit 1} END{if(NR!=25)exit 1}' illusion/touch.csv
magick illusion/{BABY,ADULT}-hardware.png +append "$out/hardware.png"
magick illusion/{BABY,ADULT}-rest.png +append -background "$bg" -alpha remove "$out/nube.png"
images=()
for stage in BABY ADULT; do
    for side in $(awk -F, -v stage="$stage" '$1==stage && $3=="FEED" {print $4}' illusion/sizes.csv); do
        for seq in FEED PLAY PET CLEAN REST MEDICINE; do
            images+=("illusion/$stage-$side-$seq.png")
        done
    done
done
magick montage "${images[@]}" -tile 6x6 -gravity center -geometry 280x240+2+2 -background "$bg" "$out/ventanas.png"
magick montage care/{BABY,ADULT}-home-{FEED-11,PLAY-21,REST-25}.png -crop 310x296+115+68 -tile 3x2 -geometry +1+1 -background "$bg" "$out/previa.png"
magick illusion/{BABY,ADULT}-small.png -background "$bg" -gravity center +append -alpha remove "$out/compacto.png"
cmp "$out/../../fase4/oneplus/samples.csv" care/samples.csv

cp integration/{panel,growth,switch}.csv "$out/"
magick montage integration/evolution-{0,1,2}.png -tile 3x1 -geometry 450x+3+3 -background "$bg" -quality 94 "$out/evolucion.jpg"
magick montage integration/{BABY,ADULT}-{plain,home}.png -tile 2x2 -geometry 680x+2+2 -background "$bg" -quality 94 "$out/inicio.jpg"
magick montage integration/{BABY,ADULT}-{desktop-plain,desktop}.png -tile 2x2 -gravity center -geometry 334x334+2+2\> -background "$bg" "$out/escritorio.png"
awk -F, 'NR>1 && ($3<150 || $4/$3 < .97){exit 1} END{if(NR!=25)exit 1}' integration/switch.csv
for file in memory.csv touch.csv sizes.csv; do cmp "illusion/$file" "$out/../../fase4/oneplus/$file"; done
cmp magic/flight.csv "$out/../../fase4/oneplus/flight.csv"

cd ..
grep -q 'OK (1 test)' attached.log
cp attached.log attached/hosts/hosts.csv "$out/"
magick montage attached/hosts/{BABY,ADULT}.png -tile 2x1 -geometry 560x+2+2 -background "$bg" -quality 95 "$out/cabecera.jpg"
awk -F, 'NR>1 && ($4!=($1=="BABY"?1452:1728) || $5<=0){exit 1}END{if(NR!=9)exit 1}' attached/hosts/hosts.csv
if [[ -d ../../fase4/android/captures/care ]]; then
    magick montage ../../fase{4,5}/android/captures/care/ADULT-desktop-REST-20.png -tile 2x1 -geometry +2+2 -background "$bg" "$out/sueno.png"
fi
{
    echo 'suite,tests,skipped,failures,errors'
    sed -nE 's/^<testsuite name="([^"]+)" tests="([0-9]+)" skipped="([0-9]+)" failures="([0-9]+)" errors="([0-9]+)".*/\1,\2,\3,\4,\5/p' app/build/test-results/testDebugUnitTest/*.xml
} > "$out/jvm.csv"
