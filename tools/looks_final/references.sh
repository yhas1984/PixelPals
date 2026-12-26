#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
work=build/looks-final
mkdir -p "$work/ref" "$work/raw"
for pet in angel diablillo yuki menta tela; do
    for age in baby adult; do
        base="app/src/main/assets/pets/$pet"
        care="app/src/carePreview/assets/pets/$pet"
        if [[ $age == baby ]]; then base="$base/baby"; care="$base"; fi
        case $pet in
            angel) m=angel_sheet_v4 ;;
            diablillo) m=diablillo_frames ;;
            yuki|menta) m=${pet}_sheet_v1 ;;
            tela) m=tela_motion_v2
                if [[ $age == adult ]]; then base="$care"; m=tela_rest_v2; fi ;;
        esac
        if [[ $age$pet == adultdiablillo ]]; then
            magick montage app/src/main/res/drawable-nodpi/diablillo_{0..9}.png -tile 5x2 -geometry 200x200+0+0 -background none "$work/ref/$pet-$age.png"
            cp "$base/baby/$m.json" "$work/ref/$pet-$age.json"
        else
            magick "$base/$m.png" -resize '960x960>' "$work/ref/$pet-$age.png"
            cp "$base/$m.json" "$work/ref/$pet-$age.json"
        fi
        magick "$care/care_v1.png" -resize 800x1200 "$work/ref/$pet-$age-care.png"
        cp "$care/care_v1.json" "$work/ref/$pet-$age-care.json"
    done
done
