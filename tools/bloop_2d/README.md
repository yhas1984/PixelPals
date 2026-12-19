# Bloop 2D — etapa BEBÉ (blanco oficial)

- Identidad oficial: raw/identity-bloop.png (blanca, aprobada el 2026-12-19).
- Hoja de 8 poses oficial: raw/behavior-sheet.png (RGBA, fondo transparente). La fuente generada con
  fondo blanco se conserva en raw/behavior-sheet-white.png.
- Frames del overlay: app/src/main/res/drawable-nodpi/bloop_baby_2d_*.png, generados con build_frames.py.
- El Bloop ADULTO vive en tools/bloop_adult_2d/.
- El comportamiento de fantasma (BloopBehavior) es común a ambas etapas; el overlay ya elige los
  frames de bebé o adulto según PetStageRegistry.
