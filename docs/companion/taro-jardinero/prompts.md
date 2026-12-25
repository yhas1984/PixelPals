# Taro Jardinero · Generación artística

Se utilizó la herramienta integrada de generación de imágenes con fondo transparente. Las dos primeras instrucciones usan como primera referencia el [boceto de las dos edades](concepto.png) y como segunda la serie de poses del atlas de la edad indicada. La tercera toma la primera lámina del adulto como entrada. El resultado final utiliza las seis celdas de la versión corregida del adulto.

## Bebé

[Poses de referencia](base-bebe.png) · [Lámina final](jardinero-bebe.png)

```text
Create a production-quality transparent 1536 by 1024 PNG character pose sheet: exactly six separate matching hand illustrated turtle sprites in three equal columns by two equal rows on transparent alpha. Image 1 is the approved wardrobe and character model, image 2 is the exact intended action order and facing of the six poses. Redraw each pose from image 2 wearing the outfit of the specified age in image 1. No scenery, floor, shadows on ground, rim glow, white matte, guide lines, text, letters or labels. Each complete drawing centered within its own invisible square 512 px cell, with air all round including over the hats. Each sprite should occupy about 80 percent of the cell's longest dimension. Leave ample space between characters. Exactly the same adorable green spotted four-legged turtle throughout, smooth painterly storybook illustration with polished soft shading, glossy teal green eyes and pink cheeks, cute cream toenails, emerald domed shell with golden edging, natural overlaps where clothes meet skin, no outlines around the cutouts. Anatomically correct quadruped, just two forelegs and two hind legs, never additional feet. ONE hat per pose.
Only depict the BABY turtle on the LEFT in image 1. Baby has a big round head on a very small squat compact shell, very short little legs. Tiny light blue denim dungarees with a green sprout poking out of a single small central chest pocket, golden buttons, yellow folded neck scarf. Its oversized straw sun hat has a blue ribbon bow with one tiny WHITE DAISY and golden center. Plain green and gold shell, no flowers on shell. No sunflower, no carrot.
Order by rows:
1 top left: seated, looking straight at us, open happy smile, both front feet down and symmetrical.
2 top middle: full right-facing side profile walking with one foreleg reaching forward, rear leg extended back, shell fully visible.
3 top right: cheerful front-facing seated wave, lifting ONE of the two front legs high on viewer's RIGHT, other front foot down. Two rear feet and a single planted front foot at most. A waving front leg replaces the planted leg. No human hands.
4 bottom left: completely HIDING, pulled inside shell, no visible head, eyes, neck or face at all. Straw hat resting centered directly on top of the domed shell itself. Shell visible, toes barely visible tucked under its rim.
5 bottom middle: peeking out, facing screen RIGHT, head just peeking halfway from under shell edge, ONE big curious eye, chin close to ground, small feet, hat tips toward face but STILL perched on shell.
6 bottom right: right-facing side profile asleep, eyes fully closed, head extended OUT and lying down on forefeet, hat back ON HEAD tipping down over brow. A serene sleeping smile.
Do not crop. No detached decorations, strokes or blobs between poses. Fully transparent negative space. No accessories besides the specified costume.
```

## Adulto

[Poses de referencia](base-adulto.png) · [Lámina final](jardinero-adulto.png)

```text
Create a production-quality transparent 1536 by 1024 PNG character pose sheet: exactly six separate matching hand illustrated turtle sprites in three equal columns by two equal rows on transparent alpha. Image 1 is the approved wardrobe and character model, image 2 is the exact intended action order and facing of the six poses. Redraw each pose from image 2 wearing the outfit of the specified age in image 1. No scenery, floor, shadows on ground, rim glow, white matte, guide lines, text, letters or labels. Each complete drawing centered within its own invisible square 512 px cell, with air all round including over the hats. Each sprite should occupy about 80 percent of the cell's longest dimension. Leave ample space between characters. Exactly the same adorable green spotted four-legged turtle throughout, smooth painterly storybook illustration with polished soft shading, glossy teal green eyes and pink cheeks, cute cream toenails, emerald domed shell with golden edging, natural overlaps where clothes meet skin, no outlines around the cutouts. Anatomically correct quadruped, just two forelegs and two hind legs, never additional feet. ONE hat per pose.
Only depict the ADULT turtle on the RIGHT in image 1 in every pose. The adult is a bit taller and longer than the baby with a strong elongated shell, slightly longer sturdy legs, longish neck and a calm happy disposition. Show mature turtle proportions but keep the exact face and clothing of the right-hand character. Rich indigo blue denim dungarees with stitched hems and brass buttons, single central bib chest pocket with a little orange carrot and green leaves poking out, small honey-yellow folded neckerchief. Always wear the neatly fitted natural straw sun hat with blue ribbon band, ONE yellow SUNFLOWER with brown center and two leaves, prominent on viewer's RIGHT on the front-facing poses. Exactly one tiny white daisy with a sprig of leaves fixed to the back curve of the green and gold shell, visible on side poses. Keep the distinctly adult broad shell and leafy daisy even when hiding. Only in poses four and five hat rests on the shell. Maintain cute chibi identity, rich and vibrant, in ALL poses.
Order by rows:
1 top left: seated, looking straight at us, open happy smile, both front feet down and symmetrical.
2 top middle: full right-facing side profile walking with one foreleg reaching forward, rear leg extended back, shell fully visible.
3 top right: cheerful front-facing seated wave, lifting ONE of the two front legs high on viewer's RIGHT, other front foot down. Two rear feet and a single planted front foot at most. A waving front leg replaces the planted leg. No human hands.
4 bottom left: completely HIDING, pulled inside shell, no visible head, eyes, neck or face at all. Straw hat resting centered directly on top of the domed shell itself. Shell visible, toes barely visible tucked under its rim.
5 bottom middle: peeking out, facing screen RIGHT, head just peeking halfway from under shell edge, ONE big curious eye, chin close to ground, small feet, hat tips toward face but STILL perched on shell.
6 bottom right: right-facing side profile asleep, eyes fully closed, head extended OUT and lying down on forefeet, hat back ON HEAD tipping down over brow. A serene sleeping smile.
Do not crop. No detached decorations, strokes or blobs between poses. Fully transparent negative space. No accessories besides the specified costume.
```

## Continuidad de la margarita del adulto

```text
Edit this six-pose transparent adult turtle sticker sheet, preserving the identical 3x2 grid and transparent background. Change ONLY the two poses in the LEFT column. Move the tiny WHITE DAISY and green leaves on the SHELL from the right side to the LEFT side as seen by viewer, matching the wave in the top right and peeking in the bottom middle. Top left seated turtle needs ONE white daisy on its shell just above the shoulder at viewer LEFT instead of right. Bottom left fully hidden turtle needs ONE white daisy on the viewer LEFT edge of its shell instead of right. Remove the old daisy from the right of each shell. Very important, the golden SUNFLOWER on the straw hat stays put on the RIGHT exactly where it is. Keep all hat flowers golden. Do not change any other details, faces, denim clothing, proportions, poses or framing. Keep the turtles fully within their cells with transparent gaps all around, no outlines, no floor, no shadow, no writing.
```

## Preparación de las láminas

Sobre una cuadrícula de 3 × 2, se descartó la transparencia residual de alfa ≤ 12/255. Se trasladó cada dibujo por píxeles enteros, sin cambiar su escala, para igualar el centro horizontal y el extremo inferior de la silueta de referencia en coordenadas de 512 px. El [verificador](verificar.mjs) mide las láminas preparadas.
