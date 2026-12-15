# App font

Gabarito (OFL-1.1, `OFL.txt`), from google/fonts at `8b0a1d0f5983c89bc2b93f1b5fb55f9e252744b5`
(`ofl/gabarito/Gabarito[wght].ttf`, sha256 `8650e2bd…7ca5`). The kit loads static fonts, so the two
weights were cut from the variable font with fontTools, nothing else changed:

    fonttools varLib.instancer 'Gabarito[wght].ttf' wght=500 -o Gabarito-Medium.ttf
    fonttools varLib.instancer 'Gabarito[wght].ttf' wght=700 -o Gabarito-Bold.ttf

Characters it lacks come from the kit's Atkinson Hyperlegible, then the fallback fonts in `main.cpp`.
